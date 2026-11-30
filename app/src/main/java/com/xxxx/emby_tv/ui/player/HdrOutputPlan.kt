package com.xxxx.emby_tv.ui.player

/**
 * Mapping off stays on hardware decode and direct HDR, including on an SDR display.
 * Mapping on prefers the API 31+ MediaCodec color-transfer-request hook.
 * If that hook is unavailable, the shader tonemap runs, including on GLES.
 * GLES must not fold that request into a silent direct-unmapped output: a
 * 2160p PQ frame with no static metadata then plays as audio over a black picture.
 */
object HdrOutputPlan {
    data class Choice(
        val mode: String,
        val mapHdrToSdr: Boolean,
        val requestHardwareSdr: Boolean,
        val windowSurface: Boolean,
        val softwareVideo: Boolean,
    )

    fun choose(
        manualOn: Boolean,
        sourceHdr: Boolean,
        vendorGles: Boolean,
        api: Int,
        hardwareRequestAvailable: Boolean,
    ): Choice {
        val mode = HdrMap.mode(
            manualOn = manualOn,
            displayHdr = false,
            sourceHdr = sourceHdr,
            api = api,
            hardwareRequestAvailable = hardwareRequestAvailable,
        )
        val shader = mode == HdrMap.SHADER
        val request = mode == HdrMap.HARDWARE
        // Direct HDR on GLES uses the window surface. A shader tonemap and a
        // color-transfer request both leave that surface so the picture is mapped.
        val window = vendorGles && sourceHdr && mode == HdrMap.DIRECT
        return Choice(
            mode = mode,
            mapHdrToSdr = shader,
            requestHardwareSdr = request,
            windowSurface = window,
            softwareVideo = shader,
        )
    }
}
