package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HdrOutputPlanTest {
    @Test
    fun mapOffOnRealtekApi28StaysHardwareDirect() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
        )
        assertEquals(HdrMap.DIRECT, choice.mode)
        assertFalse(choice.mapHdrToSdr)
        assertFalse(choice.requestHardwareSdr)
        assertFalse(choice.softwareVideo)
        assertTrue(choice.windowSurface)
    }

    @Test
    fun fullFramePqTopLeftUsesHardwareOesWithTheSwitchOff() {
        val choice = chooseProblem(manualOn = false)
        assertEquals(HdrVisibility.OES, choice.mode)
        assertFalse(choice.mapHdrToSdr)
        assertFalse(choice.requestHardwareSdr)
        assertFalse(choice.softwareVideo)
        assertFalse(choice.windowSurface)
    }

    @Test
    fun fullFramePqTopLeftUsesHardwareOesWithTheSwitchOn() {
        val choice = chooseProblem(manualOn = true)
        assertEquals(HdrVisibility.OES, choice.mode)
        assertFalse(choice.softwareVideo)
        assertFalse(choice.windowSurface)
        assertFalse(choice.mapHdrToSdr)
    }

    @Test
    fun glesMappingOnDoesNotSoftwareDecode() {
        val choice = HdrOutputPlan.choose(
            manualOn = true,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
        )
        assertEquals(HdrMap.DIRECT, choice.mode)
        assertFalse(choice.softwareVideo)
        assertFalse(choice.mapHdrToSdr)
        assertTrue(choice.windowSurface)
    }

    @Test
    fun glesHookUnavailableStaysOnHardware() {
        val choice = HdrOutputPlan.choose(
            manualOn = true,
            sourceHdr = true,
            vendorGles = true,
            api = 31,
            hardwareRequestAvailable = false,
        )
        assertEquals(HdrMap.DIRECT, choice.mode)
        assertFalse(choice.softwareVideo)
        assertTrue(choice.windowSurface)
    }

    @Test
    fun decisionLineNamesEachFailedConditionAndDoesNotChangeTheResult() {
        val line = HdrVisibility.decisionLine(
            vendorGles = false,
            width = 0,
            height = 0,
            pq = false,
            chromaTopLeft = false,
            hasMasteringDisplay = false,
            streamWidth = 3840,
            streamHeight = 2072,
            streamTransfer = "smpte2084",
            streamPrimaries = "bt2020",
            streamColorspace = "bt2020nc",
        )
        assertTrue(line.startsWith("hdr-output plan result=fail "))
        assertTrue(line.contains("failed=vendor-gles,pq,chroma-top-left,width,height"))
        assertTrue(line.contains("streamW=3840 streamH=2072 streamTrc=smpte2084"))
        assertFalse(HdrVisibility.hardwareOes(false, 0, 0, false, false, false))
        val pass = HdrVisibility.decisionLine(
            vendorGles = true,
            width = 3840,
            height = 2072,
            pq = true,
            chromaTopLeft = true,
            hasMasteringDisplay = false,
        )
        assertTrue(pass.contains("result=pass"))
        assertTrue(pass.contains("trc=smpte2084"))
        assertTrue(pass.contains("chroma=topleft"))
        assertTrue(pass.contains("failed=none"))
        assertTrue(HdrVisibility.hardwareOes(true, 3840, 2072, true, true, false))
    }

    @Test
    fun cropped2072UsesHardwareOes() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 2072,
            pq = true,
            chromaTopLeft = true,
        )
        assertEquals(HdrVisibility.OES, choice.mode)
        assertFalse(choice.windowSurface)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun height2071StaysOnTheWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 2071,
            pq = true,
            chromaTopLeft = true,
        )
        assertTrue(choice.windowSurface)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun cropped2072WithoutPqStaysOnTheWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 2072,
            pq = false,
            chromaTopLeft = true,
        )
        assertTrue(choice.windowSurface)
    }

    @Test
    fun trialClipStaysOnTheHardwareWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 1608,
            pq = true,
            chromaTopLeft = false,
        )
        assertEquals(HdrMap.DIRECT, choice.mode)
        assertTrue(choice.windowSurface)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun type0FullFrameStaysOnTheWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 2160,
            pq = true,
            chromaTopLeft = false,
        )
        assertTrue(choice.windowSurface)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun masteringDisplayStaysOnTheWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 2160,
            pq = true,
            chromaTopLeft = true,
            hasMasteringDisplay = true,
        )
        assertTrue(choice.windowSurface)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun glesApi31MappingOnPrefersColorTransferRequest() {
        val choice = HdrOutputPlan.choose(
            manualOn = true,
            sourceHdr = true,
            vendorGles = true,
            api = 31,
            hardwareRequestAvailable = true,
        )
        assertEquals(HdrMap.HARDWARE, choice.mode)
        assertTrue(choice.requestHardwareSdr)
        assertFalse(choice.mapHdrToSdr)
        assertFalse(choice.softwareVideo)
        assertFalse(choice.windowSurface)
    }

    @Test
    fun explicitShaderOffGlesStillUsesSoftware() {
        val choice = HdrOutputPlan.choose(
            manualOn = true,
            sourceHdr = true,
            vendorGles = false,
            api = 28,
            hardwareRequestAvailable = false,
        )
        assertEquals(HdrMap.SHADER, choice.mode)
        assertTrue(choice.mapHdrToSdr)
        assertTrue(choice.softwareVideo)
        assertFalse(choice.windowSurface)
    }

    @Test
    fun api31ExplicitMapUsesHardwareRequest() {
        val choice = HdrOutputPlan.choose(
            manualOn = true,
            sourceHdr = true,
            vendorGles = false,
            api = 31,
            hardwareRequestAvailable = true,
        )
        assertEquals(HdrMap.HARDWARE, choice.mode)
        assertTrue(choice.requestHardwareSdr)
        assertFalse(choice.softwareVideo)
        assertFalse(choice.windowSurface)
    }

    @Test
    fun sdrDoesNotOpenHdrWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = false,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            frameWidth = 3840,
            frameHeight = 1600,
            pq = false,
        )
        assertEquals(HdrMap.SDR, choice.mode)
        assertFalse(choice.windowSurface)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun xiaomiHdrTvUsesTheOpenGlWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = false,
            api = 30,
            hardwareRequestAvailable = false,
            displayClearHdr = true,
            sourcePq = true,
        )
        assertEquals(HdrMap.DIRECT, choice.mode)
        assertFalse(choice.mapHdrToSdr)
        assertFalse(choice.requestHardwareSdr)
        assertFalse(choice.softwareVideo)
        assertTrue(choice.windowSurface)
        assertFalse(choice.vulkanHdr)
        val line = HdrOutputPlan.planLine(choice, "hdr-display", "hdr", "hdr-tv")
        assertTrue(line.startsWith("hdr-output route result=window "))
        assertTrue(line.contains("reason=hdr-display"))
        assertTrue(line.contains("source=hdr"))
        assertTrue(line.contains("display=hdr-tv"))
        assertTrue(line.contains("direct=true"))
        assertTrue(line.contains("vulkan=false"))
    }

    @Test
    fun sonyHdrTvWithTheSwitchOffOpensTheWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = false,
            api = 31,
            hardwareRequestAvailable = true,
            displayClearHdr = true,
        )
        assertFalse(choice.vulkanHdr)
        assertTrue(choice.windowSurface)
        assertFalse(choice.mapHdrToSdr)
        assertFalse(choice.softwareVideo)
    }

    @Test
    fun hdrToSdrOnAClearTvKeepsTheExistingMap() {
        val choice = HdrOutputPlan.choose(
            manualOn = true,
            sourceHdr = true,
            vendorGles = false,
            api = 31,
            hardwareRequestAvailable = true,
            displayClearHdr = true,
            sourcePq = true,
        )
        assertEquals(HdrMap.HARDWARE, choice.mode)
        assertTrue(choice.requestHardwareSdr)
        assertFalse(choice.vulkanHdr)
        assertFalse(choice.windowSurface)
    }

    @Test
    fun unknownDisplayDoesNotRequestHdrVulkan() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = false,
            api = 30,
            hardwareRequestAvailable = false,
            displayClearHdr = false,
            sourcePq = true,
        )
        assertFalse(choice.vulkanHdr)
        assertFalse(choice.windowSurface)
        assertFalse(choice.mapHdrToSdr)
        assertEquals(HdrMap.DIRECT, choice.mode)
    }

    @Test
    fun hlgSourceDoesNotRequestPqSwapchain() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = false,
            api = 31,
            hardwareRequestAvailable = false,
            displayClearHdr = true,
            sourcePq = false,
        )
        assertFalse(choice.vulkanHdr)
        assertTrue(choice.windowSurface)
    }

    @Test
    fun sdrOnAnHdrTvStaysOnGles() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = false,
            vendorGles = false,
            api = 31,
            hardwareRequestAvailable = true,
            displayClearHdr = true,
            sourcePq = false,
        )
        assertFalse(choice.windowSurface)
        assertFalse(choice.vulkanHdr)
        assertEquals(HdrMap.SDR, choice.mode)
        val line = HdrOutputPlan.planLine(choice, "sdr-source", "sdr", "hdr-tv")
        assertTrue(line.contains("result=gles"))
        assertTrue(line.contains("direct=false"))
    }

    @Test
    fun unknownOpenMetadataIsNotLabeledSdr() {
        assertEquals("unknown", HdrOutputPlan.openSource(null, null, "unknown", null))
        assertEquals("unknown", HdrOutputPlan.openSource("unknown", "unknown", "unknown", null))
        assertEquals("hdr", HdrOutputPlan.openSource(null, null, "smpte2084", null))
        assertEquals("sdr", HdrOutputPlan.openSource(null, null, "bt709", null))
    }

    @Test
    fun clearHdrTvDoesNotMoveGlesOffTheWindow() {
        val choice = HdrOutputPlan.choose(
            manualOn = false,
            sourceHdr = true,
            vendorGles = true,
            api = 28,
            hardwareRequestAvailable = false,
            displayClearHdr = true,
            sourcePq = true,
        )
        assertEquals(HdrMap.DIRECT, choice.mode)
        assertTrue(choice.windowSurface)
        assertFalse(choice.vulkanHdr)
        assertFalse(choice.softwareVideo)
    }

    private fun chooseProblem(manualOn: Boolean) = HdrOutputPlan.choose(
        manualOn = manualOn,
        sourceHdr = true,
        vendorGles = true,
        api = 28,
        hardwareRequestAvailable = false,
        frameWidth = 3840,
        frameHeight = 2160,
        pq = true,
        chromaTopLeft = true,
        hasMasteringDisplay = false,
        contentLightMaxCll = 0,
        contentLightMaxFall = 0,
    )
}
