package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory
import com.mukeshsolanki.webrtc.WebrtcBuildVersion as NativeWebrtcBuildVersion
import com.mukeshsolanki.webrtc.audio.JavaAudioDeviceModule

/** Android implementation of [PeerConnectionFactory]. */
public actual class PeerConnectionFactory actual constructor(options: PeerConnectionFactoryOptions) {
    /** Audio device module kept for pause/resume and release. */
    private val audioDeviceModule: JavaAudioDeviceModule = options.audioDevice.toNative()

    /** Underlying libwebrtc factory. */
    public val native: NativePeerConnectionFactory = NativePeerConnectionFactory.builder()
        .setOptions(options.toNative())
        .setAudioDeviceModule(audioDeviceModule)
        .setVideoEncoderFactory(options.videoCodecFactory.encoderFactory())
        .setVideoDecoderFactory(options.videoCodecFactory.decoderFactory())
        .createPeerConnectionFactory()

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
