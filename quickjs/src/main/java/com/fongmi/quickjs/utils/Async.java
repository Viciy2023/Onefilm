package com.fongmi.quickjs.utils;

import com.whl.quickjs.wrapper.JSCallFunction;
import com.whl.quickjs.wrapper.JSFunction;
import com.whl.quickjs.wrapper.JSObject;

import java.util.concurrent.Future;

/**
 * 异步等待 JS Promise 结果。
 *
 * <p>不使用 CompletableFuture（API 24，L8 不改写），改用基于 CountDownLatch 的 {@link PromiseFuture}，
 * 保证 LITE 在 Android 5.x/6.0（API 21–23）上可正常加载 JS 爬虫源。</p>
 */
public class Async {

    private final PromiseFuture<Object> future = new PromiseFuture<>();

    private final JSCallFunction success = args -> {
        future.complete(args != null && args.length > 0 ? args[0] : null);
        return null;
    };

    private final JSCallFunction error = args -> {
        String msg = args != null && args.length > 0 && args[0] != null ? args[0].toString() : "";
        future.completeExceptionally(new Exception(msg));
        return null;
    };

    private Async() {
    }

    public static Future<Object> run(JSObject object, String name, Object... args) {
        return new Async().call(object, name, args);
    }

    private Future<Object> call(JSObject object, String name, Object... args) {
        JSFunction func = object.getJSFunction(name);
        if (func == null) return empty();
        call(func, args);
        return future;
    }

    private Future<Object> empty() {
        future.complete(null);
        return future;
    }

    private void call(JSFunction func, Object... args) {
        try {
            Object result = func.call(args);
            if (result instanceof JSObject) then((JSObject) result);
            else future.complete(result);
        } catch (Throwable e) {
            future.completeExceptionally(e);
        } finally {
            func.release();
        }
    }

    private void then(JSObject promise) {
        JSFunction then = promise.getJSFunction("then");
        if (then == null) {
            future.complete(promise);
        } else {
            consume(then, success);
            consume(promise.getJSFunction("catch"), error);
        }
    }

    private void consume(JSFunction func, JSCallFunction callback) {
        if (func == null) return;
        try {
            func.call(callback);
        } finally {
            func.release();
        }
    }

}
