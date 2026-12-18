package com.xxxx.emby_tv.data.remote

import com.google.gson.annotations.SerializedName
import com.xxxx.emby_tv.data.model.BaseItemDto

/**
 * Clears one continue-watching card for the signed-in user on Emby 4.9.
 *
 * `/Users/{userId}/Items/Resume` returns the movie or episode that still has
 * PlaybackPositionTicks. DELETE `/Users/{userId}/PlayedItems/{id}` only marks
 * that item unplayed and does not set the resume position, so the card can
 * stay. POST `/Users/{userId}/Items/{itemId}/UserData` writes the position,
 * played flag, and play count. Favorite state is left out of the body, and
 * the call does not delete the media file.
 *
 * A series episode card is that episode. The resume row does not stand in
 * for the series, so the series id is not the target.
 */
object ResumeWatch {
    data class Body(
        @SerializedName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0,
        @SerializedName("Played") val played: Boolean = false,
        @SerializedName("PlayCount") val playCount: Int = 0,
    )

    fun path(userId: String, itemId: String): String =
        "/Users/$userId/Items/$itemId/UserData"

    fun targetId(item: BaseItemDto): String? = item.id?.takeIf { it.isNotBlank() }

    /**
     * Index to focus after [removedIndex] leaves a row of [countBefore] cards.
     * The next card slides into the hole. The previous card takes over when
     * the last card was removed. -1 means the row is gone.
     */
    fun nextFocus(removedIndex: Int, countBefore: Int): Int {
        val remain = countBefore - 1
        if (remain <= 0 || removedIndex < 0) return -1
        return removedIndex.coerceAtMost(remain - 1)
    }
}
