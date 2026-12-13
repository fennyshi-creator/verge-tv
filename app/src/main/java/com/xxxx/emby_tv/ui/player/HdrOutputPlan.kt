package com.xxxx.emby_tv.ui.player

/**
 * HDR-SDR off stays on hardware decode. On a non-GLES device, mapping on
 * prefers the API 31 color-transfer request and otherwise the shader.
 * GLES does not use that shader: software tonemap stutters and stayed black.
 * A 3840-wide PQ top-left frame at least 2072 tall, with no static metadata,
 * uses hardware OES instead of the window surface, with the switch on or off.
 *
 * A clear HDR TV, a PQ source, and the switch off keeps Vulkan and asks for
 * an HDR10 swapchain. That flag does not select the window surface or the
 * hdr_direct shader. Unknown or SDR displays leave it off.
 */
object HdrOutputPlan {
    data class Choice(
        val mode: String,
        val mapHdrToSdr: Boolean,
        val requestHardwareSdr: Boolean,
        val windowSurface: Boolean,
        val softwareVideo: Boolean,
        val vulkanHdr: Boolean = false,
    )

    fun choose(
        manualOn: Boolean,
        sourceHdr: Boolean,
        vendorGles: Boolean,
        api: Int,
        hardwareRequestAvailable: Boolean,
        frameWidth: Int = 0,
        frameHeight: Int = 0,
        pq: Boolean = false,
        chromaTopLeft: Boolean = false,
        hasMasteringDisplay: Boolean = false,
        contentLightMaxCll: Int = 0,
        contentLightMaxFall: Int = 0,
        displayClearHdr: Boolean = false,
        sourcePq: Boolean = true,
    ): Choice {
        if (HdrVisibility.hardwareOes(
                vendorGles,
                frameWidth,
                frameHeight,
                pq,
                chromaTopLeft,
                hasMasteringDisplay,
                contentLightMaxCll,
                contentLightMaxFall,
            )
        ) {
            return Choice(
                mode = HdrVisibility.OES,
                mapHdrToSdr = false,
                requestHardwareSdr = false,
                windowSurface = false,
                softwareVideo = false,
                vulkanHdr = false,
            )
        }
        val mode = HdrMap.mode(
            manualOn = manualOn,
            displayHdr = false,
            sourceHdr = sourceHdr,
            api = api,
            hardwareRequestAvailable = hardwareRequestAvailable,
        )
        val shader = mode == HdrMap.SHADER
        val map = shader && !vendorGles
        val request = mode == HdrMap.HARDWARE
        val window = vendorGles && sourceHdr && !map && !request
        val applied = if (vendorGles && shader) HdrMap.DIRECT else mode
        val vulkanHdr = displayClearHdr && sourcePq && sourceHdr && !manualOn && !vendorGles
        return Choice(
            mode = applied,
            mapHdrToSdr = map,
            requestHardwareSdr = request,
            windowSurface = window,
            softwareVideo = map,
            vulkanHdr = vulkanHdr,
        )
    }

    fun planLine(choice: Choice, reason: String): String {
        return "hdr-output vulkan plan result=${if (choice.vulkanHdr) "choose" else "skip"} " +
            "reason=$reason mode=${choice.mode} map=${choice.mapHdrToSdr} " +
            "window=${choice.windowSurface} software=${choice.softwareVideo}"
    }
}
