package com.xxxx.emby_tv.ui

/**
 * The OK press that opens Search is still in flight when this page appears.
 * That press must not open the white input dialog. The dialog opens only
 * from a later select on the search field.
 */
class SearchEntryGate {
    var acceptsSelect: Boolean = false
        private set
    private var seenDown: Boolean = false
    private var holdOpeningUp: Boolean = true

    fun sawOpeningDown(): Boolean = seenDown

    /**
     * @return true when this key must be consumed so it cannot click the search field.
     */
    fun onKey(confirm: Boolean, keyUp: Boolean): Boolean {
        if (!confirm) return false
        if (!acceptsSelect) {
            if (!keyUp) seenDown = true
            return true
        }
        if (holdOpeningUp && keyUp && !seenDown) {
            holdOpeningUp = false
            return true
        }
        if (!keyUp) {
            seenDown = true
            holdOpeningUp = false
        }
        return false
    }

    fun arm() {
        acceptsSelect = true
    }

    companion object {
        /** Wait this long for the opening key when it never reaches this page. */
        const val OPEN_WINDOW_MS = 400L

        /** Arm after the opening event so that same key-up cannot click. */
        const val ARM_DELAY_MS = 32L
    }
}
