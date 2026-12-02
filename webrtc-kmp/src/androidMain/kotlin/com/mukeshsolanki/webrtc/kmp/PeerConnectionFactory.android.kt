package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.EglBase
import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory
import com.mukeshsolanki.webrtc.WebrtcBuildVersion as NativeWebrtcBuildVersion
import com.mukeshsolanki.webrtc.audio.JavaAudioDeviceModule

/**
 * Android implementation of [PeerConnectionFactory].
 *
 * @param eglContext shared EGL context for the codec factories; null only in host tests.
 */
public actual class PeerConnectionFactory internal constructor(
    options: PeerConnectionFactoryOptions,
    private val audioDeviceModule: JavaAudioDeviceModule,
    configure: (NativePeerConnectionFactory.Builder) -> Unit,
    eglContext: EglBase.Context?,
) {
    /**
     * Builds a factory with an optional audio device module and a builder hook.
     *
     * @param options factory options; their codec selection and audio options are the defaults that the other
     *   arguments can replace.
     * @param audioDeviceModule audio device module used for capture and playout, for [pauseAudioRecording],
     *   [resumeAudioRecording], and released by [dispose].
     * @param configure runs on the libwebrtc builder after the default options, audio device module, and video
     *   encoder and decoder factories are set, so anything it sets wins.
     */
    public constructor(
        options: PeerConnectionFactoryOptions = PeerConnectionFactoryOptions(),
        audioDeviceModule: JavaAudioDeviceModule = options.audioDevice.toNative(),
        configure: (NativePeerConnectionFactory.Builder) -> Unit = {},
    ) : this(options, audioDeviceModule, configure, WebRtc.eglBase.eglBaseContext)

    public actual constructor(options: PeerConnectionFactoryOptions) : this(options, options.audioDevice.toNative())

    /** Underlying libwebrtc factory. */
    public val native: NativePeerConnectionFactory = NativePeerConnectionFactory.builder().apply {
        setOptions(options.toNative())
        setAudioDeviceModule(audioDeviceModule)
        setVideoEncoderFactory(options.videoCodecFactory.encoderFactory(eglContext))
        setVideoDecoderFactory(options.videoCodecFactory.decoderFactory(eglContext))
        configure(this)
    }.createPeerConnectionFactory()

    public actual fun createPeerConnection(configuration: RtcConfiguration): PeerConnection =
        PeerConnection(native, configuration)

    public actual fun createLocalMediaStream(id: String): MediaStream = MediaStream(native.createLocalMediaStream(id))

    public actual fun createAudioSource(constraints: MediaConstraints): AudioSource =
        AudioSource(native.createAudioSource(constraints.toNative()))

    public actual fun createAudioTrack(id: String, source: AudioSource): AudioTrack =
        AudioTrack(native.createAudioTrack(id, source.native))

    public actual fun createVideoSource(isScreencast: Boolean): VideoSource =
        VideoSource(native.createVideoSource(isScreencast))

    public actual fun createVideoTrack(id: String, source: VideoSource): VideoTrack =
        VideoTrack(native.createVideoTrack(id, source.native))

    public actual fun createCameraCapturer(source: VideoSource, facing: CameraFacing): CameraVideoCapturer =
        CameraVideoCapturer(source.native, facing)

    public actual fun getRtpSenderCapabilities(mediaType: MediaType): RtpCapabilities =
        native.getRtpSenderCapabilities(mediaType.toNative()).toCommon()

    public actual fun getRtpReceiverCapabilities(mediaType: MediaType): RtpCapabilities =
        native.getRtpReceiverCapabilities(mediaType.toNative()).toCommon()

    public actual fun pauseAudioRecording(): Boolean = audioDeviceModule.pauseRecording()

    public actual fun resumeAudioRecording(): Boolean = audioDeviceModule.resumeRecording()

    public actual fun dispose() {
        native.dispose()
        audioDeviceModule.release()
    }
}

/** Android implementation of [webrtcBuildVersion]. */
public actual val webrtcBuildVersion: WebrtcBuildVersion? = WebrtcBuildVersion(
    branch = NativeWebrtcBuildVersion.webrtc_branch,
    commit = NativeWebrtcBuildVersion.webrtc_commit,
    revision = NativeWebrtcBuildVersion.webrtc_revision,
    maintVersion = NativeWebrtcBuildVersion.maint_version,
)
