package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayHdrTest {
    @Test
    fun xiaomiMitvOnAndroid11IsAClearHdrTv() {
        val input = tv(
            api = 30,
            types = intArrayOf(DisplayHdr.HDR10),
            manufacturer = "Xiaomi",
            model = "MiTV-MFTR0",
            hardware = "mt9653",
        )
        val verdict = DisplayHdr.verdict(input)
        assertTrue(verdict.clearHdrTv)
        assertEquals("hdr-tv", verdict.reason)
        val line = DisplayHdr.decisionLine(input, verdict)
        assertTrue(line.startsWith("hdr-output display result=hdr-tv "))
        assertTrue(line.contains("types=hdr10"))
        assertTrue(line.contains("model=MiTV-MFTR0"))
    }

    @Test
    fun sonyBraviaOnAndroid12IsAClearHdrTv() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 31,
                types = intArrayOf(DisplayHdr.HDR10, DisplayHdr.DOLBY_VISION),
                manufacturer = "Sony",
                model = "BRAVIA 4K VH21",
                hardware = "mt5895",
                characteristics = "tv",
            )
        )
        assertTrue(verdict.clearHdrTv)
    }

    @Test
    fun socAloneIsEnoughWhenTheModelStringIsOdd() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 30,
                types = intArrayOf(DisplayHdr.HDR10),
                manufacturer = "unknown",
                model = "MFTR0",
                hardware = "mt9653",
            )
        )
        assertTrue(verdict.clearHdrTv)
    }

    @Test
    fun emptyHdrTypesAreSdr() {
        val verdict = DisplayHdr.verdict(
            tv(api = 30, types = intArrayOf(), manufacturer = "Sony", model = "BRAVIA 4K VH21", hardware = "mt5895")
        )
        assertFalse(verdict.clearHdrTv)
        assertEquals("sdr", verdict.reason)
    }

    @Test
    fun hlgOnlyIsNotPq() {
        val verdict = DisplayHdr.verdict(
            tv(api = 31, types = intArrayOf(3), manufacturer = "Sony", model = "BRAVIA 4K VH21", hardware = "mt5895")
        )
        assertFalse(verdict.clearHdrTv)
        assertEquals("no-pq", verdict.reason)
    }

    @Test
    fun failedQueryIsUnknown() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 31,
                types = null,
                queryFailed = true,
                manufacturer = "Sony",
                model = "BRAVIA 4K VH21",
                hardware = "mt5895",
            )
        )
        assertFalse(verdict.clearHdrTv)
        assertEquals("unknown", verdict.reason)
    }

    @Test
    fun oldAndroidStaysOff() {
        val verdict = DisplayHdr.verdict(
            tv(api = 25, types = intArrayOf(DisplayHdr.HDR10), manufacturer = "Sony", model = "BRAVIA", hardware = "mt5895")
        )
        assertEquals("old-android", verdict.reason)
    }

    @Test
    fun googleStreamerIsABoxEvenWhenTheSinkReportsHdr() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 34,
                types = intArrayOf(DisplayHdr.HDR10),
                manufacturer = "Google",
                model = "Google TV Streamer",
                hardware = "mt8696",
                characteristics = "tv",
            )
        )
        assertFalse(verdict.clearHdrTv)
        assertEquals("box", verdict.reason)
    }

    @Test
    fun miBoxIsNotTheTvPath() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 28,
                types = intArrayOf(DisplayHdr.HDR10),
                manufacturer = "Xiaomi",
                model = "Mi Box",
                hardware = "qcom",
                hdmi = "4",
            )
        )
        assertEquals("box", verdict.reason)
    }

    @Test
    fun hdmiSourceDeviceIsABox() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 31,
                types = intArrayOf(DisplayHdr.HDR10),
                manufacturer = "Generic",
                model = "Box",
                hardware = "amlogic",
                hdmi = "4",
            )
        )
        assertEquals("box", verdict.reason)
    }

    @Test
    fun hdmiSinkWithHdrIsATv() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 29,
                types = intArrayOf(DisplayHdr.HDR10_PLUS),
                manufacturer = "Generic",
                model = "Panel",
                hardware = "board",
                hdmi = "0",
            )
        )
        assertTrue(verdict.clearHdrTv)
    }

    @Test
    fun unknownBrandWithoutATvSignalIsNotHdr() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 31,
                types = intArrayOf(DisplayHdr.HDR10),
                manufacturer = "Generic",
                model = "Panel",
                hardware = "board",
            )
        )
        assertFalse(verdict.clearHdrTv)
        assertEquals("unknown", verdict.reason)
    }

    @Test
    fun projectorWithNoHdrStaysSdr() {
        val verdict = DisplayHdr.verdict(
            tv(
                api = 28,
                types = intArrayOf(),
                manufacturer = "Dune",
                model = "Projector",
                hardware = "rtd1619",
            )
        )
        assertEquals("sdr", verdict.reason)
    }

    @Test
    fun sourceTransferSelectsPqNotHlg() {
        assertTrue(DisplayHdr.sourceWantsHdr10("HDR", "HDR10", "smpte2084", "hevc"))
        assertTrue(DisplayHdr.sourceWantsHdr10("HDR", null, null, "hevc"))
        assertTrue(DisplayHdr.sourceWantsHdr10("DOVI", null, "smpte2084", "hevc"))
        assertFalse(DisplayHdr.sourceWantsHdr10("HDR", "HLG", "arib-std-b67", "hevc"))
        assertFalse(DisplayHdr.sourceWantsHdr10(null, null, "hlg", null))
        assertFalse(DisplayHdr.sourceWantsHdr10("SDR", null, "bt709", "hevc"))
    }

    private fun tv(
        api: Int,
        types: IntArray?,
        manufacturer: String,
        model: String,
        hardware: String,
        queryFailed: Boolean = false,
        characteristics: String? = null,
        hdmi: String? = null,
    ) = DisplayHdr.Input(
        api = api,
        hdrTypes = types,
        queryFailed = queryFailed,
        characteristics = characteristics,
        hdmiDeviceType = hdmi,
        manufacturer = manufacturer,
        model = model,
        hardware = hardware,
    )
}