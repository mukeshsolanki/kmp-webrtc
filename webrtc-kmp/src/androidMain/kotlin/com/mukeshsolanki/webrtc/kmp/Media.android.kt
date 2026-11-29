package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.AudioSource as NativeAudioSource
import com.mukeshsolanki.webrtc.AudioTrack as NativeAudioTrack
import com.mukeshsolanki.webrtc.AudioTrackSink
import com.mukeshsolanki.webrtc.Camera2Enumerator
import com.mukeshsolanki.webrtc.CameraVideoCapturer as NativeCameraVideoCapturer
import com.mukeshsolanki.webrtc.MediaStream as NativeMediaStream
import com.mukeshsolanki.webrtc.MediaStreamTrack as NativeMediaStreamTrack
import com.mukeshsolanki.webrtc.SurfaceTextureHelper
import com.mukeshsolanki.webrtc.VideoSource as NativeVideoSource
import com.mukeshsolanki.webrtc.VideoTrack as NativeVideoTrack
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/** Android implementation of [MediaStream]. */
public actual class MediaStream internal constructor(
    /** Underlying libwebrtc stream. */
    public val native: NativeMediaStream,
) {
    public actual val id: String get() = native.id

    public actual val audioTracks: List<AudioTrack> get() = native.audioTracks.map(::AudioTrack)

    public actual val videoTracks: List<VideoTrack> get() = native.videoTracks.map(::VideoTrack)

    public actual fun addTrack(track: MediaStreamTrack): Boolean = when (track) {
        is AudioTrack -> native.addTrack(track.native)
        is VideoTrack -> native.addTrack(track.native)
        else -> false
    }

    public actual fun removeTrack(track: MediaStreamTrack): Boolean = when (track) {
        is AudioTrack -> native.removeTrack(track.native)
        is VideoTrack -> native.removeTrack(track.native)
        else -> false
    }

    public actual fun dispose(): Unit = native.dispose()
}

/** Android implementation of [MediaStreamTrack]. */
public actual open class MediaStreamTrack internal constructor(
    /** Underlying libwebrtc track. */
    public open val native: NativeMediaStreamTrack,
) {
    public actual val id: String get() = native.id()

    public actual val kind: MediaType get() = mediaTypeOf(native.kind())

    public actual var enabled: Boolean
        get() = native.enabled()
        set(value) {
            native.setEnabled(value)
        }

    public actual val state: MediaStreamTrackState get() = native.state().toCommon()

    public actual fun dispose(): Unit = native.dispose()
}

/** Android implementation of [AudioTrack]. */
public actual class AudioTrack internal constructor(
    /** Underlying libwebrtc audio track. */
    override val native: NativeAudioTrack,
) : MediaStreamTrack(native) {
    public actual val audioFrames: Flow<AudioFrame> = callbackFlow {
        val sink = AudioTrackSink { data, bitsPerSample, sampleRate, channels, frames ->
            trySend(AudioFrame(data.toByteArray(), bitsPerSample, sampleRate, channels, frames))
        }
        native.addSink(sink)
        awaitClose { native.removeSink(sink) }
    }

    public actual fun setVolume(volume: Double): Unit = native.setVolume(volume)
}

/** Android implementation of [VideoTrack]. */
public actual class VideoTrack internal constructor(
    /** Underlying libwebrtc video track. */
    override val native: NativeVideoTrack,
) : MediaStreamTrack(native)

/** Wraps a native track in the matching common type. */
internal fun NativeMediaStreamTrack.toCommon(): MediaStreamTrack = when (this) {
    is NativeAudioTrack -> AudioTrack(this)
    is NativeVideoTrack -> VideoTrack(this)
    else -> MediaStreamTrack(this)
}

/** Android implementation of [AudioSource]. */
public actual class AudioSource internal constructor(
    /** Underlying libwebrtc audio source. */
    public val native: NativeAudioSource,
) {
    public actual fun dispose(): Unit = native.dispose()
}

/** Android implementation of [VideoSource]. */
public actual class VideoSource internal constructor(
    /** Underlying libwebrtc video source. */
    public val native: NativeVideoSource,
) {
    public actual fun dispose(): Unit = native.dispose()
}

/** Android implementation of [CameraVideoCapturer]. */
public actual class CameraVideoCapturer internal constructor(source: NativeVideoSource, facing: CameraFacing) {
    /** Enumerates Camera2 devices. */
    private val enumerator = Camera2Enumerator(WebRtc.context)

    /** Texture helper delivering camera frames on the shared EGL context. */
    private val textureHelper = SurfaceTextureHelper.create("CameraCapture", WebRtc.eglBase.eglBaseContext)

    /** Camera currently in use, updated by [switchCamera]. */
    private var current: CameraFacing = facing

    /** Camera currently in use. */
    public actual val facing: CameraFacing get() = current

    /** Underlying libwebrtc camera capturer. */
    public val native: NativeCameraVideoCapturer = enumerator.createCapturer(deviceName(facing), null).apply {
        initialize(textureHelper, WebRtc.context, source.capturerObserver)
    }

    public actual fun startCapture(format: CaptureFormat): Unit =
        native.startCapture(format.width, format.height, format.fps)

    public actual fun stopCapture(): Unit = native.stopCapture()

    public actual suspend fun switchCamera(): CameraFacing = suspendCancellableCoroutine { cont ->
        native.switchCamera(
            object : NativeCameraVideoCapturer.CameraSwitchHandler {
                /** Records and returns the new facing. */
                override fun onCameraSwitchDone(isFrontCamera: Boolean) {
                    current = if (isFrontCamera) CameraFacing.Front else CameraFacing.Back
                    cont.resume(facing)
                }

                /** Fails with the native error. */
                override fun onCameraSwitchError(errorDescription: String) =
                    cont.resumeWithException(WebRtcException(errorDescription))
            },
        )
    }

    public actual fun dispose() {
        native.stopCapture()
        native.dispose()
        textureHelper.dispose()
    }

    /** Device name for [facing], falling back to any available camera. */
    private fun deviceName(facing: CameraFacing): String {
        val names = enumerator.deviceNames
        return names.firstOrNull {
            if (facing == CameraFacing.Front) enumerator.isFrontFacing(it) else enumerator.isBackFacing(it)
        }
            ?: names.firstOrNull()
            ?: throw WebRtcException("No camera available")
    }
}
