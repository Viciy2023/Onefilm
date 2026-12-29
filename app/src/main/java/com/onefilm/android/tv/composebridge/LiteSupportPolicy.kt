package com.onefilm.android.tv.composebridge

import com.onefilm.android.tv.bean.Site

/** LITE 能力策略：无 Python 运行库，所有入口统一按同一规则识别与拦截 .py 源（纯逻辑可单测）。 */
object LiteSupportPolicy {

    fun isPythonSite(site: Site?): Boolean {
        if (site == null) return false
        return isPythonSpec(site.api, site.key)
    }

    fun isPythonSpec(api: String?, key: String?): Boolean =
        (api?.contains(".py") == true) || (key?.contains(".py") == true)

    /** 仅当运行包名为 .lite 且站点为 Python 源时返回 true。 */
    fun isLiteUnsupportedPythonSite(site: Site?, isLitePackage: Boolean): Boolean =
        isLitePackage && isPythonSite(site)
}
