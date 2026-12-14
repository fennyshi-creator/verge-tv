package com.xxxx.emby_tv.ui.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display

/**
 * Direct HDR window output is only for a display that clearly reports
 * PQ-capable HDR and is clearly a TV panel. Unknown, a failed query, old
 * Android, a streaming box, or an SDR screen stay off this path.
 */
object DisplayHdr {
    const val MIN_API = 26
    const val DOLBY_VISION = 1
    const val HDR10 = 2
    const val HDR10_PLUS = 4

    data class Input(
        val api: Int,
        val hdrTypes: IntArray?,
        val queryFailed: Boolean,
        val characteristics: String?,
        val hdmiDeviceType: String?,
        val manufacturer: String?,
        val model: String?,
        val hardware: String?,
    )

    data class Verdict(
        val clearHdrTv: Boolean,
        val reason: String,
    )

    fun read(context: Context): Input {
        val api = Build.VERSION.SDK_INT
        var types: IntArray? = null
        var failed = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            try {
                val manager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                val display = manager?.getDisplay(Display.DEFAULT_DISPLAY)
                val caps = display?.hdrCapabilities
                if (display == null || caps == null) {
                    failed = true
                } else {
                    @Suppress("DEPRECATION")
                    val reported = caps.supportedHdrTypes
                    types = reported ?: IntArray(0)
                }
            } catch (_: Throwable) {
                failed = true
            }
        }
        return Input(
            api = api,
            hdrTypes = types,
            queryFailed = failed,
            characteristics = systemProperty("ro.build.characteristics"),
            hdmiDeviceType = systemProperty("ro.hdmi.device_type")?.trim()?.ifBlank { null },
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            hardware = Build.HARDWARE,
        )
    }

    fun verdict(input: Input): Verdict {
        if (input.api < MIN_API) return Verdict(false, "old-android")
        if (input.queryFailed || input.hdrTypes == null) return Verdict(false, "unknown")
        if (!pqCapable(input.hdrTypes)) {
            return Verdict(false, if (input.hdrTypes.isEmpty()) "sdr" else "no-pq")
        }
        if (isBox(input)) return Verdict(false, "box")
        if (!isClearlyTv(input)) return Verdict(false, "unknown")
        return Verdict(true, "hdr-tv")
    }

    /**
     * HDR10 / PQ / Dolby Vision base layer. HLG alone is not this output:
     * the swapchain is ST.2084, and HLG values must not be labeled as PQ.
     * A generic HDR label with no transfer still counts as HDR10.
     */
    fun sourceWantsHdr10(
        videoRange: String?,
        rangeType: String?,
        transfer: String?,
        codec: String?,
    ): Boolean {
        if (!PlaybackDebug.sourceIsHdr(videoRange, rangeType, transfer, codec)) return false
        val blob = listOf(videoRange, rangeType, transfer, codec).joinToString(" ").lowercase()
        val hlg = blob.contains("hlg") || blob.contains("arib")
        val pq = blob.contains("smpte2084") || blob.contains("hdr10") ||
            blob.contains("dolby") || blob.contains("dovi") || blob.contains("pq")
        if (hlg && !pq) return false
        return true
    }

    fun decisionLine(input: Input, verdict: Verdict): String {
        return "hdr-output display result=${if (verdict.clearHdrTv) "hdr-tv" else "skip"} " +
            "reason=${verdict.reason} api=${input.api} types=${typeNames(input.hdrTypes)} " +
            "queryFailed=${if (input.queryFailed) 1 else 0} " +
            "manufacturer=${text(input.manufacturer)} model=${text(input.model)} " +
            "hardware=${text(input.hardware)} hdmi=${text(input.hdmiDeviceType)} " +
            "characteristics=${text(input.characteristics)}"
    }

    private fun pqCapable(types: IntArray): Boolean {
        return types.any { it == HDR10 || it == HDR10_PLUS || it == DOLBY_VISION }
    }

    private fun isBox(input: Input): Boolean {
        if (input.hdmiDeviceType?.trim() == "4") return true
        val blob = listOf(input.manufacturer, input.model, input.hardware).joinToString(" ").lowercase()
        return boxTokens.any { blob.contains(it) }
    }

    private fun isClearlyTv(input: Input): Boolean {
        if (input.hdmiDeviceType?.trim() == "0") return true
        val hardware = input.hardware?.lowercase().orEmpty()
        if (tvSoCs.any { hardware.contains(it) }) return true
        val manufacturer = input.manufacturer?.lowercase().orEmpty()
        val model = input.model?.lowercase().orEmpty()
        val characteristics = input.characteristics?.lowercase().orEmpty()
        if (model.contains("mitv") || model.contains("bravia")) return true
        if (!tvBrands.any { manufacturer.contains(it) }) return false
        return characteristics.contains("tv")
    }

    private fun typeNames(types: IntArray?): String {
        if (types == null) return "unknown"
        if (types.isEmpty()) return "none"
        return types.joinToString(",") { type ->
            when (type) {
                DOLBY_VISION -> "dolby"
                HDR10 -> "hdr10"
                3 -> "hlg"
                HDR10_PLUS -> "hdr10plus"
                else -> type.toString()
            }
        }
    }

    private fun text(value: String?): String {
        val trimmed = value?.trim().orEmpty()
        return if (trimmed.isEmpty()) "unknown" else trimmed.replace(' ', '_')
    }

    private fun systemProperty(name: String): String? {
        return try {
            val clazz = Class.forName("android.os.SystemProperties")
            val method = clazz.getMethod("get", String::class.java)
            (method.invoke(null, name) as? String)?.takeIf { it.isNotBlank() }
        } catch (_: Throwable) {
            null
        }
    }

    private val boxTokens = listOf(
        "mibox",
        "mi box",
        "shield",
        "firetv",
        "fire tv",
        "chromecast",
        "streamer",
        "mt8696",
        "projector",
        "tvstick",
        "tv stick",
        "dune",
        "realtek",
        "onn.",
        "nvidia",
        "stick",
    )

    private val tvBrands = listOf(
        "xiaomi",
        "redmi",
        "sony",
        "samsung",
        "lg",
        "tcl",
        "hisense",
        "philips",
        "panasonic",
        "sharp",
        "vizio",
        "skyworth",
        "changhong",
        "konka",
        "haier",
        "toshiba",
        "grundig",
        "loewe",
        "vestel",
        "thomson",
        "insignia",
        "jvc",
        "hitachi",
        "oneplus",
        "realme",
        "honor",
        "huawei",
        "oppo",
        "coocaa",
        "vidda",
    )

    /** MediaTek TV panels from the customer logs, plus the same family. Not mt8696. */
    private val tvSoCs = listOf("mt9653", "mt9655", "mt5895", "mt5897")
}
