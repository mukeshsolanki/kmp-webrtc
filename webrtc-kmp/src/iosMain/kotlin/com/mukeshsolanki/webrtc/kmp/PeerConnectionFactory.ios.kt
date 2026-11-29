package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCAudioDeviceModule
import com.mukeshsolanki.webrtc.native.MSRTCDefaultVideoDecoderFactory
import com.mukeshsolanki.webrtc.native.MSRTCInitializeSSL
import com.mukeshsolanki.webrtc.native.MSRTCPeerConnectionFactory

/** Initialises SSL once per process. */
private val sslInitialized: Boolean by lazy { MSRTCInitializeSSL() }

/** iOS implementation of [PeerConnectionFactory]. */
public actual class PeerConnectionFactory actual constructor(options: PeerConnectionFactoryOptions) {
    /** Audio device module kept for pause/resume. */
    private val audioDeviceModule = MSRTCAudioDeviceModule(
        bypassVoiceProcessing = !options.audioDevice.useHardwareAcousticEchoCanceler,
        stereoPlayoutEnabled = options.audioDevice.stereoOutput,
    )

    /** Underlying libwebrtc factory. */
    public val native: MSRTCPeerConnectionFactory = createNative(options)

    public actual fun createPeerConnection(configuration: RtcConfiguration): PeerConnection =
        PeerConnection(native, configuration)

    public actual fun createLocalMediaStream(id: String): MediaStream = MediaStream(native.mediaStreamWithStreamId(id))

    public actual fun createAudioSource(constraints: MediaConstraints): AudioSource =
        AudioSource(native.audioSourceWithConstraints(constraints.toNative()))

    public actual fun createAudioTrack(id: String, source: AudioSource): AudioTrack =
        AudioTrack(native.audioTrackWithSource(source.native, trackId = id))

    public actual fun createVideoSource(isScreencast: Boolean): VideoSource =
        VideoSource(native.videoSourceForScreenCast(isScreencast))

    public actual fun createVideoTrack(id: String, source: VideoSource): VideoTrack =
        VideoTrack(native.videoTrackWithSource(source.native, trackId = id))

    public actual fun createCameraCapturer(source: VideoSource, facing: CameraFacing): CameraVideoCapturer =
        CameraVideoCapturer(source.native, facing)

    public actual fun getRtpSenderCapabilities(mediaType: MediaType): RtpCapabilities =
        native.rtpSenderCapabilitiesForKind(mediaType.nativeKind).toCommon()

    public actual fun getRtpReceiverCapabilities(mediaType: MediaType): RtpCapabilities =
        native.rtpReceiverCapabilitiesForKind(mediaType.nativeKind).toCommon()

    public actual fun pauseAudioRecording(): Boolean = native.runOnWorker { audioDeviceModule.pauseRecording() } == 0L

    public actual fun resumeAudioRecording(): Boolean = native.runOnWorker { audioDeviceModule.resumeRecording() } == 0L

    public actual fun dispose(): Unit = Unit

    /** Builds the native factory with the selected codecs and audio device module. */
    private fun createNative(options: PeerConnectionFactoryOptions): MSRTCPeerConnectionFactory {
        check(sslInitialized) { "MSRTCInitializeSSL failed" }
        return MSRTCPeerConnectionFactory(
            encoderFactory = options.videoCodecFactory.encoderFactory(),
            decoderFactory = MSRTCDefaultVideoDecoderFactory(),
            audioDeviceModule = audioDeviceModule,
        ).apply { setOptions(options.toNative()) }
    }
}

/** iOS implementation of [webrtcBuildVersion]. */
public actual val webrtcBuildVersion: WebrtcBuildVersion? = null
