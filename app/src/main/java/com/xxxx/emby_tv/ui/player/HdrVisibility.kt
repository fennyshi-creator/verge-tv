package com.xxxx.emby_tv.ui.player

/**
 * One GLES failure stays on hardware decode: width at least 3840 and height
 * at least 2072, PQ, chroma location HEVC type 2 (top-left), and no HDR10
 * static metadata. 2160 still matches. A cropped 2072 picture matches too.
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
        if (width < 3840 || height < 2072) return false
        if (hasMasteringDisplay) return false
        if (contentLightMaxCll > 0 || contentLightMaxFall > 0) return false
        return true
    }
}
