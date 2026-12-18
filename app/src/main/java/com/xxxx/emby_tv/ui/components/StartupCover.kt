package com.xxxx.emby_tv.ui.components

/**
 * One startup mark stays up from the first frame until home has data, or until
 * the app leaves for login. The loading-to-home navigation does not slide.
 */
object StartupCover {
    fun shows(route: String?, homeReady: Boolean): Boolean {
        if (route == "login") return false
        if (homeReady && route != "loading") return false
        return route == null || route == "loading" || route == "home"
    }

    fun skipsMotion(from: String?, to: String?): Boolean = from == "loading" && to == "home"
}
