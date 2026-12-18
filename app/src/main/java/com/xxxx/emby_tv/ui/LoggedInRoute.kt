package com.xxxx.emby_tv.ui

/**
 * The login observer may only replace the current screen with Home from the
 * boot and signed-out login routes. Settings, account switching, and server
 * reconfiguration stay where they are so Back can cancel without logging out.
 */
object LoggedInRoute {
    fun opensHome(route: String?): Boolean {
        return route == null || route == "loading" || route == "login"
    }
}
