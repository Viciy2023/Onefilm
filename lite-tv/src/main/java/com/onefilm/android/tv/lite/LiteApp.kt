package com.onefilm.android.tv.lite

import android.app.Activity
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.util.DisplayMetrics
import com.onefilm.android.tv.App
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * LITE 的 Application。
 *
 * 低密度小屏（典型是 1024x600 @130dpi 的投影仪）上，系统密度只有 0.8125，
 * 相当于把 960dp 设计稿排到 1260dp 宽，所有 dp/sp 元素都会缩到 0.76 倍。
 *
 * TV 版的 View 界面由 `BaseActivity.autoConvertDensityOfGlobal()` 处理；
 * Compose 界面不继承 BaseActivity，所以这里在 Activity 创建时把密度对齐到
 * 「屏宽 = 960dp」。
 *
 * 注意两点（都是真机踩出来的）：
 * 1. 必须改 Activity 的 Resources，改 Application 的 base context 不生效；
 * 2. 必须同时重算 `Configuration.screenWidthDp / screenHeightDp`，否则
 *    Compose Dialog 会按「旧 dp × 新密度」得到 1347px 的超宽窗口（设置面板被切掉一半）。
 *
 * 只在 densityDpi < 160（低于 mdpi）时生效，手机/平板不受影响。
 */
class LiteApp : App() {

    /** 通过反射持有的 Coil MemoryCache（coil.memory.MemoryCache 实例），避免 lite-tv 编译期依赖 Coil。 */
    @Volatile
    private var coilMemoryCache: Any? = null

    override fun onCreate() {
        super.onCreate()
        installLiteCoilImageLoader()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                applyDesignDensity(activity)
            }

            override fun onActivityStarted(activity: Activity) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivityStopped(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }

    @Suppress("DEPRECATION")
    private fun applyDesignDensity(activity: Activity) {
        try {
            val res = activity.resources
            val dm = res.displayMetrics
            if (dm.densityDpi >= 160) return

            val widthPx = max(dm.widthPixels, dm.heightPixels)
            val heightPx = min(dm.widthPixels, dm.heightPixels)
            if (widthPx <= 0 || heightPx <= 0) return

            val targetDpi = (widthPx * 160f / DESIGN_WIDTH_DP).roundToInt()
            if (targetDpi <= dm.densityDpi) return
            val targetDensity = targetDpi / 160f

            val oldConfig = res.configuration
            val config = Configuration(oldConfig)
            config.densityDpi = targetDpi
            config.screenWidthDp = (widthPx / targetDensity).roundToInt()
            config.screenHeightDp = (heightPx / targetDensity).roundToInt()
            config.smallestScreenWidthDp = min(config.screenWidthDp, config.screenHeightDp)

            val metrics = DisplayMetrics()
            metrics.setTo(dm)
            metrics.density = targetDensity
            metrics.densityDpi = targetDpi
            metrics.scaledDensity = targetDensity * oldConfig.fontScale

            res.updateConfiguration(config, metrics)
            android.util.Log.i(
                "LiteDensity",
                "applied ${activity.javaClass.simpleName} dpi=$targetDpi density=$targetDensity " +
                        "dp=${config.screenWidthDp}x${config.screenHeightDp}",
            )
        } catch (t: Throwable) {
            // 密度调整失败不能影响启动
        }
    }

    /**
     * LITE 的 appcore-lite / lite-tv 编译 classpath 不含 Coil（compose-lite 以 implementation 引入），
     * 这里用与 Coil 2.7.0 核对过的公开 API 签名通过反射构建并设置全局 ImageLoader：
     * - MemoryCache.Builder(Context).maxSizePercent(Double).build()
     * - ImageLoader.Builder(Context).memoryCache(MemoryCache).build()
     * - Coil.setImageLoader(ImageLoader)
     * 任何一步失败都静默跳过（退回 Coil 默认配置），绝不影响 LITE 启动。
     */
    private fun installLiteCoilImageLoader() {
        try {
            val memoryCacheClass = Class.forName("coil.memory.MemoryCache")
            val builder = Class.forName("coil.memory.MemoryCache\$Builder")
                .getConstructor(Context::class.java)
                .newInstance(this)
            builder.javaClass.getMethod("maxSizePercent", java.lang.Double.TYPE)
                .invoke(builder, COIL_MEMORY_CACHE_PERCENT)
            val cache = builder.javaClass.getMethod("build").invoke(builder)
            coilMemoryCache = cache

            val loader = Class.forName("coil.ImageLoader\$Builder")
                .getConstructor(Context::class.java)
                .newInstance(this)
            loader.javaClass.getMethod("memoryCache", memoryCacheClass).invoke(loader, cache)
            val imageLoader = loader.javaClass.getMethod("build").invoke(loader)
            Class.forName("coil.Coil").getMethod("setImageLoader", Class.forName("coil.ImageLoader"))
                .invoke(null, imageLoader)
            android.util.Log.i("LiteApp", "Coil memory cache limited to 12%")
        } catch (t: Throwable) {
            android.util.Log.w("LiteApp", "init Coil cache failed", t)
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        try {
            val cache = coilMemoryCache ?: return
            if (level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND) {
                clearCoilCache(cache)
            } else if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
                Class.forName("coil.memory.MemoryCache").getMethod("trimMemory", Int::class.javaPrimitiveType)
                    .invoke(cache, level)
            }
        } catch (ignored: Throwable) {
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        try {
            coilMemoryCache?.let { clearCoilCache(it) }
        } catch (ignored: Throwable) {
        }
    }

    private fun clearCoilCache(cache: Any) {
        Class.forName("coil.memory.MemoryCache").getMethod("clear").invoke(cache)
    }

    private companion object {
        /** 与 leanback 资源里的 design_width_in_dp 保持一致 */
        const val DESIGN_WIDTH_DP = 960f

        /** LITE 老盒子内存紧，Coil 海报内存缓存上限压到可用内存的 12%（Coil 默认 25%）。 */
        const val COIL_MEMORY_CACHE_PERCENT = 0.12
    }
}
