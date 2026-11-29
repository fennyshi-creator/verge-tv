package com.xxxx.emby_tv.ui.player

/**
 * Where playback continues after a stall, a rebuffer, or a dropped read.
 *
 * A long title that has only played a short way must come back at that
 * position. The opening is only correct when the resume point is past the
 * real file. A playlist that knows only the segments produced so far is
 * not that file.
 */
object PlaybackResume {
    const val PAST_END_SLACK_MS = 1_500L
    const val NATURAL_END_SLACK_MS = 5_000L
    /** A playhead this close to zero, after a real position, is the opening. */
    const val OPENING_MS = 3_000L
    const val OPENING_AFTER_MS = 15_000L

    data class OpenPlan(
        val startMs: Long,
        val contentOriginMs: Long,
        val partialPlaylist: Boolean,
    )

    /** A later reading of 0 does not erase a position the clock already reached. */
    fun rememberAdvanced(savedMs: Long, observedMs: Long): Long {
        val saved = savedMs.coerceAtLeast(0L)
        val observed = observedMs.coerceAtLeast(0L)
        return if (observed > saved) observed else saved
    }

    /**
     * The player clock fell back to the opening. A user seek updates the
     * saved position first, so a deliberate jump is not this case.
     */
    fun fellToOpening(savedMs: Long, observedMs: Long): Boolean {
        val saved = savedMs.coerceAtLeast(0L)
        val observed = observedMs.coerceAtLeast(0L)
        return saved >= OPENING_AFTER_MS && observed < OPENING_MS
    }

    /**
     * True when [reportedDurationMs] is the real title, not a growing
     * transcode playlist or a short probe of a much longer file.
     */
    fun reportedLengthIsFullTitle(
        reportedDurationMs: Long,
        titleRuntimeMs: Long,
        partialPlaylist: Boolean,
    ): Boolean {
        val reported = reportedDurationMs.coerceAtLeast(0L)
        val runtime = titleRuntimeMs.coerceAtLeast(0L)
        if (reported <= NATURAL_END_SLACK_MS) return false
        if (partialPlaylist) {
            if (runtime <= NATURAL_END_SLACK_MS) return false
            return reported + PAST_END_SLACK_MS >= runtime
        }
        // A direct container can be a little shorter than a stale library
        // runtime (a 115s file listed as 149s). A probe that is only a
        // sliver of a long title is not the file.
        if (runtime > NATURAL_END_SLACK_MS) {
            val sliver = maxOf(30_000L, runtime / 3L)
            if (reported + sliver < runtime) return false
        }
        return true
    }

    /**
     * Start at 0 only when the resume point is past the real file.
     * A long title with a short playhead never qualifies, even when the
     * stream currently reports a short length.
     */
    fun shouldStartAtZero(
        resumeMs: Long,
        reportedDurationMs: Long,
        titleRuntimeMs: Long,
        partialPlaylist: Boolean,
    ): Boolean {
        val resume = resumeMs.coerceAtLeast(0L)
        val reported = reportedDurationMs.coerceAtLeast(0L)
        val runtime = titleRuntimeMs.coerceAtLeast(0L)
        if (resume <= 0L || reported <= 0L) return false
        if (resume < reported - PAST_END_SLACK_MS) return false
        if (runtime > reported && resume + 30_000L < runtime) return false
        return reportedLengthIsFullTitle(reported, runtime, partialPlaylist)
    }

    fun prepareStartMs(
        requestedMs: Long,
        reportedDurationMs: Long,
        titleRuntimeMs: Long,
        partialPlaylist: Boolean,
    ): Long {
        val requested = requestedMs.coerceAtLeast(0L)
        if (shouldStartAtZero(requested, reportedDurationMs, titleRuntimeMs, partialPlaylist)) return 0L
        return requested
    }

    /**
     * Finished means the playhead is near the real runtime, or near the
     * container length when that length is the whole file. A dropped
     * playlist in the middle of a longer title is not the end.
     */
    fun isNaturalEnd(
        positionMs: Long,
        reportedDurationMs: Long,
        titleRuntimeMs: Long,
        partialPlaylist: Boolean,
    ): Boolean {
        val position = positionMs.coerceAtLeast(0L)
        val runtime = titleRuntimeMs.coerceAtLeast(0L)
        val reported = reportedDurationMs.coerceAtLeast(0L)
        if (runtime > NATURAL_END_SLACK_MS && position >= runtime - NATURAL_END_SLACK_MS) return true
        val full = reportedLengthIsFullTitle(reported, runtime, partialPlaylist)
        return full && position >= reported - NATURAL_END_SLACK_MS
    }

    /**
     * Emby transcode playlists are produced from the StartTimeTicks they
     * were opened with. Seeking one that was created at 0 does not land
     * on a later movie position. A direct file and a published VOD do.
     */
    fun urlCanSeek(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        if (lower.contains("master.m3u8")) return false
        if (lower.contains("/hls1/") || lower.contains("/hls/")) return false
        val playlist = lower.contains(".m3u8") || lower.contains("m3u8?")
        if (!playlist) return true
        val transcode = lower.contains("playsessionid=") &&
            (lower.contains("videocodec=") ||
                lower.contains("audiocodec=") ||
                lower.contains("transcodereasons=") ||
                lower.contains("segmentcontainer="))
        return !transcode
    }

    /**
     * [url] was just returned for PlaybackInfo at [resumeMs].
     * A seekable file starts at the beginning of the title, so the player
     * seeks. A transcode playlist already starts at that time, so the
     * player starts at 0 of the new stream and the movie offset is kept.
     */
    fun openPlan(resumeMs: Long, url: String?): OpenPlan {
        val resume = resumeMs.coerceAtLeast(0L)
        val seekable = urlCanSeek(url)
        return if (seekable) {
            OpenPlan(startMs = resume, contentOriginMs = 0L, partialPlaylist = false)
        } else {
            OpenPlan(
                startMs = 0L,
                contentOriginMs = resume,
                partialPlaylist = true,
            )
        }
    }

    fun moviePosition(contentOriginMs: Long, playerPositionMs: Long): Long =
        contentOriginMs.coerceAtLeast(0L) + playerPositionMs.coerceAtLeast(0L)

    fun streamPosition(contentOriginMs: Long, moviePositionMs: Long): Long =
        (moviePositionMs.coerceAtLeast(0L) - contentOriginMs.coerceAtLeast(0L)).coerceAtLeast(0L)

    /**
     * Total shown beside the playhead. A full file uses the container
     * length. A short playlist must not replace the known title, or the
     * current time and the total stop describing the same timeline.
     */
    fun barDurationMs(
        reportedDurationMs: Long,
        titleRuntimeMs: Long,
        partialPlaylist: Boolean,
        currentBarMs: Long,
    ): Long {
        val reported = reportedDurationMs.coerceAtLeast(0L)
        val runtime = titleRuntimeMs.coerceAtLeast(0L)
        val current = currentBarMs.coerceAtLeast(0L)
        if (reportedLengthIsFullTitle(reported, runtime, partialPlaylist)) return reported
        if (runtime > NATURAL_END_SLACK_MS) return maxOf(runtime, current)
        if (reported > current) return reported
        return current
    }
}
