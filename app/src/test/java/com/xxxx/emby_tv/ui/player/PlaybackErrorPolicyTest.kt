package com.xxxx.emby_tv.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackErrorPolicyTest {
    @Test
    fun engineCreateStopsWithoutReopen() {
        val message = "engine-create: mpjni: native_setup: ijkmp_create() failed"
        assertTrue(PlaybackErrorPolicy.stopsWithoutReopen(message))
    }

    @Test
    fun hardwareHdrFailureStopsWithoutSoftwareVideo() {
        assertTrue(PlaybackErrorPolicy.stopsWithoutReopen("video-decode: mediacodec-hdr"))
    }

    @Test
    fun audioReleaseStopsWithoutOpeningAnotherTrack() {
        assertTrue(PlaybackErrorPolicy.stopsWithoutReopen("audio-release: previous output still closing"))
    }

    @Test
    fun iecFailureStopsWithoutPretendingDolby() {
        assertTrue(PlaybackErrorPolicy.stopsWithoutReopen("audio-passthrough: iec-unavailable"))
    }

    @Test
    fun audioReleaseRecordsHowLongTheEngineWaited() {
        val message = "audio-release: previous output still closing waitedMs=12000"
        assertTrue(PlaybackErrorPolicy.stopsWithoutReopen(message))
        assertEquals(12_000L, PlaybackErrorPolicy.waitedMs(message))
    }

    @Test
    fun decoderErrorsCanStillRecover() {
        assertFalse(PlaybackErrorPolicy.stopsWithoutReopen("FSPlayer 100/1"))
        assertFalse(PlaybackErrorPolicy.stopsWithoutReopen("prepare"))
    }

    @Test
    fun midStreamReadOrBufferFailureKeepsTheAudioMode() {
        assertTrue(PlaybackErrorPolicy.resumesSameAudioMode("FSPlayer -10000/-5"))
        assertTrue(PlaybackErrorPolicy.resumesSameAudioMode("FSPlayer -10000/-110"))
        assertTrue(PlaybackErrorPolicy.resumesSameAudioMode("FSPlayer 100/1"))
        assertTrue(PlaybackErrorPolicy.resumesSameAudioMode("prepare"))
        assertFalse(PlaybackErrorPolicy.isAudioDeviceFailure("FSPlayer -10000/-5"))
        assertFalse(PlaybackErrorPolicy.isAudioDeviceFailure("prepare"))
    }

    @Test
    fun audioDeviceFailureStillDoesNotPretendToBeANetworkStall() {
        assertTrue(PlaybackErrorPolicy.isAudioDeviceFailure("audio-passthrough: iec-unavailable"))
        assertFalse(PlaybackErrorPolicy.resumesSameAudioMode("audio-passthrough: iec-unavailable"))
        assertTrue(PlaybackErrorPolicy.isAudioDeviceFailure("AudioTrack DEAD_OBJECT"))
        assertFalse(PlaybackErrorPolicy.resumesSameAudioMode("AudioTrack DEAD_OBJECT"))
        assertTrue(PlaybackErrorPolicy.isAudioDeviceFailure("audio open failed"))
        assertFalse(PlaybackErrorPolicy.resumesSameAudioMode("audio-release: previous output still closing"))
    }
}
