package com.xxxx.emby_tv.ui.player

/**
 * One GLES failure stays on hardware decode: full-frame 2160p PQ whose chroma
 * location is HEVC type 2 (top-left) and which has no HDR10 static metadata.
 * The window surface is black on an SDR projector. The OES texture can show
 * a picture; the color may be gray. The HDR-SDR switch does not choose this path.
 */
object HdrVisibility {
    const val OES = "gles-oes"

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
        if (width < 3840 || height < 2160) return false
        if (hasMasteringDisplay) return false
        if (contentLightMaxCll > 0 || contentLightMaxFall > 0) return false
        return true
    }
}
