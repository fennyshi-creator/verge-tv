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
