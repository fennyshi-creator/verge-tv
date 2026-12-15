package com.xxxx.emby_tv.ui.player

/**
 * OpenGL is the video output. Vulkan is not selected here.
 * HDR-SDR off stays on hardware decode. Mapping on prefers the API 31
 * color-transfer request and otherwise the shader. Vendor GLES does not
 * use that shader: software tonemap stutters and stayed black.
 * A 3840-wide PQ top-left frame at least 2072 tall, with no static metadata,
 * on a vendor device uses hardware OES instead of the window surface.
 *
 * A confirmed HDR display, an HDR source, and the switch off uses the
 * OpenGL hardware-decoder window. The decoder picture goes to the window.
 * An SDR display, an unknown display, or the switch on does not.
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
        @Suppress("UNUSED_PARAMETER") sourcePq: Boolean = true,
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
        val vendorWindow = vendorGles && sourceHdr && !map && !request
        val directWindow = !vendorGles && wantsDirectWindow(sourceHdr, displayClearHdr, manualOn)
        val applied = if (vendorGles && shader) HdrMap.DIRECT else mode
        return Choice(
            mode = applied,
            mapHdrToSdr = map,
            requestHardwareSdr = request,
            windowSurface = vendorWindow || directWindow,
            softwareVideo = map,
            vulkanHdr = false,
        )
    }

    /**
     * Open-time label. Unknown container metadata is not SDR: the decoded
     * frame color decides HDR later. A real BT.709 or SDR tag stays SDR.
     */
    fun openSource(
        videoRange: String?,
        rangeType: String?,
        transfer: String?,
        codec: String?,
    ): String {
        if (PlaybackDebug.sourceIsHdr(videoRange, rangeType, transfer, codec)) return "hdr"
        val parts = listOf(videoRange, rangeType, transfer, codec)
            .map { it?.trim().orEmpty() }
            .filter { it.isNotEmpty() }
        if (parts.isEmpty()) return "unknown"
        if (parts.all { it.equals("unknown", true) || it.equals("unspecified", true) }) {
            return "unknown"
        }
        return "sdr"
    }

    private fun wantsDirectWindow(sourceHdr: Boolean, displayHdr: Boolean, mapOn: Boolean): Boolean {
        return sourceHdr && displayHdr && !mapOn
    }

    fun planLine(choice: Choice, reason: String, source: String, display: String): String {
        val route = when {
            choice.windowSurface -> "window"
            choice.mapHdrToSdr || choice.requestHardwareSdr || choice.softwareVideo -> "map"
            else -> "gles"
        }
        return "hdr-output route result=$route reason=$reason " +
            "source=$source display=$display map=${choice.mapHdrToSdr} " +
            "window=${choice.windowSurface} direct=${choice.windowSurface} " +
            "vulkan=${choice.vulkanHdr} mode=${choice.mode} software=${choice.softwareVideo}"
    }
}
