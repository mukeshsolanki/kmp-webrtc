package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCAudioDeviceModule
import com.mukeshsolanki.webrtc.native.MSRTCDefaultVideoDecoderFactory
import com.mukeshsolanki.webrtc.native.MSRTCPeerConnectionFactory
import com.mukeshsolanki.webrtc.native.MSRTCVideoDecoderFactoryProtocol
import com.mukeshsolanki.webrtc.native.MSRTCVideoEncoderFactoryProtocol

/**
 * iOS implementation of [PeerConnectionFactory]. Each null argument keeps the default built from [options].
 *
 * @param options factory options.
 * @param encoderFactory video encoder factory replacing the one selected by
 *   [PeerConnectionFactoryOptions.videoCodecFactory].
 * @param decoderFactory video decoder factory replacing `MSRTCDefaultVideoDecoderFactory`.
 * @param audioDeviceModule audio device module replacing the one built from
 *   [PeerConnectionFactoryOptions.audioDevice], used by [pauseAudioRecording] and [resumeAudioRecording]. libwebrtc
 *   rejects a module already used by another factory.
 */
public actual class PeerConnectionFactory(
    options: PeerConnectionFactoryOptions,
    encoderFactory: MSRTCVideoEncoderFactoryProtocol? = null,
    decoderFactory: MSRTCVideoDecoderFactoryProtocol? = null,
    audioDeviceModule: MSRTCAudioDeviceModule? = null,
) {
    public actual constructor(options: PeerConnectionFactoryOptions) : this(options, null)

    /** Audio device module kept for pause/resume. */
    private val audioDeviceModule = audioDeviceModule ?: MSRTCAudioDeviceModule(
        bypassVoiceProcessing = !options.audioDevice.useHardwareAcousticEchoCanceler,
        stereoPlayoutEnabled = options.audioDevice.stereoOutput,
    )

    /** Underlying libwebrtc factory. */
    public val native: MSRTCPeerConnectionFactory = createNative(
        options,
        encoderFactory ?: options.videoCodecFactory.encoderFactory(),
        decoderFactory ?: MSRTCDefaultVideoDecoderFactory(),
    )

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

    /** Initialises [WebRtc] if needed, then builds the native factory with these codecs and the audio device module. */
    private fun createNative(
        options: PeerConnectionFactoryOptions,
        encoderFactory: MSRTCVideoEncoderFactoryProtocol,
        decoderFactory: MSRTCVideoDecoderFactoryProtocol,
    ): MSRTCPeerConnectionFactory {
        WebRtc.initialize()
        return MSRTCPeerConnectionFactory(
            encoderFactory = encoderFactory,
            decoderFactory = decoderFactory,
            audioDeviceModule = audioDeviceModule,
        ).apply { setOptions(options.toNative()) }
    }
}

/** iOS implementation of [webrtcBuildVersion], generated from the library version at build time. */
public actual val webrtcBuildVersion: WebrtcBuildVersion? = WebrtcBuildVersion(
    branch = WEBRTC_BRANCH,
    commit = WEBRTC_COMMIT,
    revision = WEBRTC_REVISION,
    maintVersion = WEBRTC_MAINT_VERSION,
)
