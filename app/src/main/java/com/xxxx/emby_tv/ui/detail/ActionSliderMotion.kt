package com.xxxx.emby_tv.ui.detail

/**
 * The detail action row uses one white slider.
 * The first placement, and a size change of the button that is already
 * selected, follows that button's layout. Moving to another button slides.
 */
internal object ActionSliderMotion {
    fun followsLayout(ready: Boolean, trackedSlot: Int, slot: Int): Boolean =
        !ready || trackedSlot == slot
}
