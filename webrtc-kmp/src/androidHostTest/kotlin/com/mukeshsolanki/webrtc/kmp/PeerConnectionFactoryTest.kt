package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory
import com.mukeshsolanki.webrtc.VideoEncoderFactory
import com.mukeshsolanki.webrtc.audio.JavaAudioDeviceModule
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import io.mockk.verifyOrder
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Covers the Android factory hooks: the provided audio device module and the builder [configure] step. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PeerConnectionFactoryTest {
    /** libwebrtc builder handed out by the mocked `PeerConnectionFactory.builder()`. */
    private val builder = mockk<NativePeerConnectionFactory.Builder>(relaxed = true)

    /** Audio device module passed to the factory. */
    private val module = mockk<JavaAudioDeviceModule>(relaxed = true)

    /** Options that keep codec construction free of native calls. */
    private val options = PeerConnectionFactoryOptions(videoCodecFactory = VideoCodecFactoryType.Hardware)

    /** Replaces the native builder with a mock. */
    @Before
    fun setUp() {
        mockkStatic(NativePeerConnectionFactory::class)
        every { NativePeerConnectionFactory.builder() } returns builder
    }

    /** Restores the real builder. */
    @After
    fun tearDown() {
        unmockkAll()
    }

    /** The configure step sees the builder after every default is set, so its encoder factory wins. */
    @Test
    fun configureRunsAfterDefaults() {
        val custom = mockk<VideoEncoderFactory>()

        PeerConnectionFactory(options, module, { it.setVideoEncoderFactory(custom) }, eglContext = null)

        verifyOrder {
            builder.setOptions(any())
            builder.setAudioDeviceModule(module)
            builder.setVideoEncoderFactory(match { it !== custom })
            builder.setVideoDecoderFactory(any())
            builder.setVideoEncoderFactory(custom)
            builder.createPeerConnectionFactory()
        }
    }

    /** Pause, resume and dispose act on the module passed in. */
    @Test
    fun pauseUsesTheProvidedModule() {
        val factory = PeerConnectionFactory(options, module, {}, eglContext = null)

        factory.pauseAudioRecording()
        factory.resumeAudioRecording()
        factory.dispose()

        verify {
            module.pauseRecording()
            module.resumeRecording()
            module.release()
        }
    }
}
