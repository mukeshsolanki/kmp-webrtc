package com.mukeshsolanki.webrtc.kmp

/**
 * Creates peer connections, sources and tracks. On Android call `WebRtc.initialize(context)` first.
 */
public expect class PeerConnectionFactory(options: PeerConnectionFactoryOptions = PeerConnectionFactoryOptions()) {
    /** Creates a peer connection configured by [configuration]. */
    public fun createPeerConnection(configuration: RtcConfiguration): PeerConnection

    /** Creates an empty local media stream with [id]. */
    public fun createLocalMediaStream(id: String): MediaStream

    /** Creates a microphone audio source. */
    public fun createAudioSource(constraints: MediaConstraints = MediaConstraints()): AudioSource

    /** Creates an audio track with [id] fed by [source]. */
    public fun createAudioTrack(id: String, source: AudioSource): AudioTrack

    /** Creates a video source that capturers feed frames into. */
    public fun createVideoSource(isScreencast: Boolean = false): VideoSource

    /** Creates a video track with [id] fed by [source]. */
    public fun createVideoTrack(id: String, source: VideoSource): VideoTrack

    /** Creates a camera capturer for [facing] that feeds [source]. */
    public fun createCameraCapturer(source: VideoSource, facing: CameraFacing = CameraFacing.Front): CameraVideoCapturer

    /** Codecs this factory can send for [mediaType]. */
    public fun getRtpSenderCapabilities(mediaType: MediaType): RtpCapabilities

    /** Codecs this factory can receive for [mediaType]. */
    public fun getRtpReceiverCapabilities(mediaType: MediaType): RtpCapabilities

    /** Pauses microphone capture without renegotiating; returns true on success. */
    public fun pauseAudioRecording(): Boolean

    /** Resumes microphone capture paused by [pauseAudioRecording]; returns true on success. */
    public fun resumeAudioRecording(): Boolean

    /** Releases native resources. */
    public fun dispose()
}

/** Version of the bundled libwebrtc build, or null when the platform build does not expose it. */
public expect val webrtcBuildVersion: WebrtcBuildVersion?
