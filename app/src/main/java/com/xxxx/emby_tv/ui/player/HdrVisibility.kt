package com.xxxx.emby_tv.ui.player

import com.debugly.fsplayer.audio.FsPassthroughLog

/**
 * One GLES failure stays on hardware decode: width at least 3840 and height
 * at least 2072, PQ, chroma location HEVC type 2 (top-left), and no HDR10
 * static metadata. 2160 still matches. A cropped 2072 picture matches too.
 * The window surface is black on an SDR projector. The OES texture can show
 * a picture; the color may be gray. The HDR-SDR switch does not choose this path.
 */
object HdrVisibility {
    const val OES = "gles-oes"
    private var lastDecisionLine: String? = null

    /** One line when the evaluated inputs change. Not once per frame. */
    fun noteDecision(line: String) {
        if (line == lastDecisionLine) return
        lastDecisionLine = line
        FsPassthroughLog.note(line)
    }

    fun hardwareOes(
        vendorGles: Boolean,
        width: Int,
        height: Int,
        pq: Boolean,
        chromaTopLeft: Boolean,
        hasMasteringDisplay: Boolean,
        contentLightMaxCll: Int = 0,
        contentLightMaxFall: Int = 0,
    ): Boolean {
        if (!vendorGles || !pq || !chromaTopLeft) return false
        if (width < 3840 || height < 2072) return false
        if (hasMasteringDisplay) return false
        if (contentLightMaxCll > 0 || contentLightMaxFall > 0) return false
        return true
    }

    /**
     * Text of the decision. The boolean is still [hardwareOes]. Stream fields
     * are reported beside it and are not inputs.
     */
    fun decisionLine(
        vendorGles: Boolean,
        width: Int,
        height: Int,
        pq: Boolean,
        chromaTopLeft: Boolean,
        hasMasteringDisplay: Boolean,
        contentLightMaxCll: Int = 0,
        contentLightMaxFall: Int = 0,
        streamWidth: Int? = null,
        streamHeight: Int? = null,
        streamTransfer: String? = null,
        streamPrimaries: String? = null,
        streamColorspace: String? = null,
    ): String {
        val failed = ArrayList<String>(8)
        if (!vendorGles) failed += "vendor-gles"
        if (!pq) failed += "pq"
        if (!chromaTopLeft) failed += "chroma-top-left"
        if (width < 3840) failed += "width"
        if (height < 2072) failed += "height"
        if (hasMasteringDisplay) failed += "mastering-display"
        if (contentLightMaxCll > 0) failed += "max-cll"
        if (contentLightMaxFall > 0) failed += "max-fall"
        val pass = hardwareOes(
            vendorGles, width, height, pq, chromaTopLeft, hasMasteringDisplay,
            contentLightMaxCll, contentLightMaxFall,
        )
        return "hdr-output plan result=${if (pass) "pass" else "fail"} " +
            "vendorGles=$vendorGles w=$width h=$height " +
            "trc=${if (pq) "smpte2084" else "not-pq"} " +
            "chroma=${if (chromaTopLeft) "topleft" else "not-top-left"} " +
            "mastering=${if (hasMasteringDisplay) 1 else 0} " +
            "cll=$contentLightMaxCll fall=$contentLightMaxFall " +
            "failed=${if (failed.isEmpty()) "none" else failed.joinToString(",")} " +
            "streamW=${streamWidth ?: -1} streamH=${streamHeight ?: -1} " +
            "streamTrc=${streamTransfer?.ifBlank { "unknown" } ?: "unknown"} " +
            "streamPrimaries=${streamPrimaries?.ifBlank { "unknown" } ?: "unknown"} " +
            "streamColorspace=${streamColorspace?.ifBlank { "unknown" } ?: "unknown"}"
    }
}
