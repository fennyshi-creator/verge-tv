package com.xxxx.emby_tv.ui

/**
 * The search page opens on the QR code and the search box.
 * The on-screen keyboard follows focus on the search field and is not shown
 * just because the page opened.
 */
object SearchKeyboard {
    fun visible(searchFieldFocused: Boolean): Boolean = searchFieldFocused
}
