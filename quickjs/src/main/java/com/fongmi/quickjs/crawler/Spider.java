package com.fongmi.quickjs.crawler;

import android.content.Context;

import com.fongmi.quickjs.bean.Res;
import com.fongmi.quickjs.method.Console;
import com.fongmi.quickjs.method.Global;
import com.fongmi.quickjs.method.Local;
import com.fongmi.quickjs.utils.Async;
import com.fongmi.quickjs.utils.JSUtil;
import com.fongmi.quickjs.utils.Module;
import com.github.catvod.utils.Asset;
import com.github.catvod.utils.Json;
import com.github.catvod.utils.UriUtil;
import com.github.catvod.utils.Util;
import com.whl.quickjs.wrapper.JSArray;
import com.whl.quickjs.wrapper.JSObject;
import com.whl.quickjs.wrapper.QuickJSContext;

import org.json.JSONArray;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;

import dalvik.system.DexClassLoader;

public class Spider extends com.github.catvod.crawler.Spider {

    /** 普通 JS 函数单次调用内层超时：须小于聚合搜索层 JS_SITE_TIMEOUT_MS(15s)。 */
    private static final long CALL_TIMEOUT_MS = 10_000L;
    /** init 调用预算（稍宽松，兼容初始化加载脚本较重的源）。 */
    private static final long INIT_TIMEOUT_MS = 14_000L;
    /** destroy() 整体最长阻塞上限：到点必返回，绝不卡死外层回收线程。 */
    private static final long DESTROY_TIMEOUT_MS = 3_000L;

    private final ExecutorService executor;
    private final DexClassLoader dex;
    private final String api;
    private final AtomicBoolean destroyed = new AtomicBoolean(false);

    /** 发生调用超时后标记废弃：不再向可能已卡死的 JS 线程继续投递任务。 */
    private volatile boolean broken;

    private QuickJSContext ctx;
    private JSObject jsObject;
    private Global global;
    private boolean cat;

    public Spider(String api, DexClassLoader dex) {
        this.executor = Executors.newSingleThreadExecutor();
        this.api = api;
        this.dex = dex;
    }

    private <T> Future<T> submit(Callable<T> callable) {
        return executor.submit(callable);
    }

    private <T> T await(Future<T> future, long timeoutMs) throws Exception {
        try {
            return future.get(timeoutMs, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            broken = true;
            future.cancel(true);
            throw new Exception("QuickJS task timeout after " + timeoutMs + "ms", e);
        }
    }

    private void ensureUsable() throws IllegalStateException {
        if (destroyed.get() || broken) throw new IllegalStateException("QuickJS spider closed or broken");
    }

    private Object call(String func, Object... args) throws Exception {
        return callWithTimeout(CALL_TIMEOUT_MS, func, args);
    }

    private Object callWithTimeout(long timeoutMs, String func, Object... args) throws Exception {
        ensureUsable();
        // 外层超时覆盖「func.call 本身死循环导致 Async.run 未返回」；内层超时覆盖「Promise 迟迟未 resolve」。
        // 总预算上限约 timeoutMs + 1s，保证先于聚合搜索层超时返回。
        Future<Object> task = submit(() -> Async.run(jsObject, func, args).get(timeoutMs, TimeUnit.MILLISECONDS));
        try {
            return task.get(timeoutMs + 1_000L, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            broken = true;
            task.cancel(true);
            throw new Exception("JS call timeout: " + func, e);
        }
    }

    @Override
    public void init(Context context, String extend) throws Exception {
        initializeJS();
        callWithTimeout(INIT_TIMEOUT_MS, "init", await(submit(() -> getExt(extend)), INIT_TIMEOUT_MS));
    }

    @Override
    public String homeContent(boolean filter) throws Exception {
        return (String) call("home", filter);
    }

    @Override
    public String homeVideoContent() throws Exception {
        return (String) call("homeVod");
    }

    @Override
    public String categoryContent(String tid, String pg, boolean filter, HashMap<String, String> extend) throws Exception {
        JSObject obj = await(submit(() -> JSUtil.toObject(ctx, extend)), CALL_TIMEOUT_MS);
        return (String) call("category", tid, pg, filter, obj);
    }

    @Override
    public String detailContent(List<String> ids) throws Exception {
        return (String) call("detail", ids.get(0));
    }

    @Override
    public String searchContent(String key, boolean quick) throws Exception {
        return (String) call("search", key, quick);
    }

    @Override
    public String searchContent(String key, boolean quick, String pg) throws Exception {
        return (String) call("search", key, quick, pg);
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        JSArray array = await(submit(() -> JSUtil.toArray(ctx, vipFlags)), CALL_TIMEOUT_MS);
        return (String) call("play", flag, id, array);
    }

    @Override
    public String liveContent(String url) throws Exception {
        return (String) call("live", url);
    }

    @Override
    public boolean manualVideoCheck() throws Exception {
        return (Boolean) call("sniffer");
    }

    @Override
    public boolean isVideoFormat(String url) throws Exception {
        return (Boolean) call("isVideo", url);
    }

    @Override
    public Object[] proxy(Map<String, String> params) throws Exception {
        return "catvod".equals(params.get("from")) ? proxy2(params) : proxy1(params);
    }

    @Override
    public String action(String action) throws Exception {
        return (String) call("action", action);
    }

    @Override
    public void destroy() {
        if (!destroyed.compareAndSet(false, true)) return;
        // Java 侧定时器可立即跨线程安全停止，防止释放期间继续触发回调。
        try {
            if (global != null) global.destroy();
        } catch (Throwable ignored) {
        }
        try {
            // 所有 JS/QuickJS native 释放都投递到 JS 专属单线程 executor 内串行执行（保证 native 线程亲和性，
            // 禁止跨线程强 destroy 卡死的 native ctx），并设 3 秒上限，超时立即返回。
            submit(() -> {
                try {
                    if (!broken && jsObject != null) Async.run(jsObject, "destroy").get(800, TimeUnit.MILLISECONDS);
                } catch (Throwable ignored) {
                }
                releaseJSInternal();
                return null;
            }).get(DESTROY_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (Throwable ignored) {
        } finally {
            executor.shutdownNow();
        }
    }

    /** 只能在 JS 单线程 executor 内调用。 */
    private void releaseJSInternal() {
        try {
            if (global != null) global.destroy();
        } catch (Throwable ignored) {
        }
        try {
            if (jsObject != null) jsObject.release();
        } catch (Throwable ignored) {
        }
        try {
            if (ctx != null) ctx.destroy();
        } catch (Throwable ignored) {
        }
    }

    private void initializeJS() throws Exception {
        await(submit(() -> {
            createCtx();
            createFun();
            createObj();
            return null;
        }), INIT_TIMEOUT_MS);
    }

    private void createCtx() {
        ctx = QuickJSContext.create();
        // 限制单 JS 上下文栈深与内存上限，避免死递归爆 native 栈或吃光 32 位老盒子内存。
        ctx.setMaxStackSize(2 * 1024 * 1024);
        ctx.setMemoryLimit(128 * 1024 * 1024);
        ctx.setConsole(new Console());
        ctx.evaluate(Asset.read("js/lib/http.js"));
        ctx.getGlobalObject().setProperty("local", Local.class);
        ctx.setModuleLoader(new QuickJSContext.BytecodeModuleLoader() {
            @Override
            public String moduleNormalizeName(String baseModuleName, String moduleName) {
                return UriUtil.resolve(baseModuleName, moduleName);
            }

            @Override
            public byte[] getModuleBytecode(String moduleName) {
                return ctx.compileModule(Module.get().fetch(moduleName), moduleName);
            }
        });
    }

    private void createFun() {
        try {
            global = Global.create(ctx, executor);
            Class<?> clz = dex.loadClass("com.github.catvod.js.Function");
            clz.getDeclaredConstructor(QuickJSContext.class).newInstance(ctx);
        } catch (Throwable ignored) {
        }
    }

    private void createObj() {
        String spider = "__JS_SPIDER__";
        String global = "globalThis." + spider;
        String content = Module.get().fetch(api);
        cat = content.contains("__jsEvalReturn");
        ctx.evaluateModule(content.replace(spider, global), api);
        ctx.evaluateModule(String.format(Asset.read("js/lib/spider.js"), api));
        jsObject = (JSObject) ctx.getProperty(ctx.getGlobalObject(), spider);
    }

    private Object getExt(String ext) {
        if (!cat) return Json.isObj(ext) ? ctx.parse(ext) : ext;
        JSObject obj = ctx.createNewJSObject();
        obj.setProperty("stype", 3);
        obj.setProperty("skey", siteKey);
        if (!Json.isObj(ext)) obj.setProperty("ext", ext);
        else obj.setProperty("ext", (JSObject) ctx.parse(ext));
        return obj;
    }

    private Object[] proxy1(Map<String, String> params) throws Exception {
        JSObject obj = await(submit(() -> JSUtil.toObject(ctx, params)), CALL_TIMEOUT_MS);
        JSArray proxy = (JSArray) call("proxy", obj);
        String json = await(submit(proxy::stringify), CALL_TIMEOUT_MS);
        JSONArray array = new JSONArray(json);
        Map<String, String> headers = array.length() > 3 ? Json.toMap(array.optString(3)) : null;
        boolean base64 = array.length() > 4 && array.optInt(4) == 1;
        Object[] result = new Object[4];
        result[0] = array.optInt(0);
        result[1] = array.optString(1);
        result[2] = getStream(array.opt(2), base64);
        result[3] = headers;
        return result;
    }

    private Object[] proxy2(Map<String, String> params) throws Exception {
        String url = params.get("url");
        String header = params.get("header");
        JSArray array = await(submit(() -> JSUtil.toArray(ctx, Arrays.asList(url.split("/")))), CALL_TIMEOUT_MS);
        Object object = await(submit(() -> ctx.parse(header)), CALL_TIMEOUT_MS);
        String proxy = (String) call("proxy", array, object);
        Res res = Res.objectFrom(proxy);
        Object[] result = new Object[3];
        result[0] = res.getCode();
        result[1] = res.getContentType();
        result[2] = res.getStream();
        return result;
    }

    private ByteArrayInputStream getStream(Object o, boolean base64) {
        if (o instanceof byte[]) {
            return new ByteArrayInputStream((byte[]) o);
        } else {
            String content = o.toString();
            if (base64 && content.contains("base64,")) content = content.split("base64,")[1];
            return new ByteArrayInputStream(base64 ? Util.decode(content) : content.getBytes());
        }
    }
}
