package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCAudioSource
import com.mukeshsolanki.webrtc.native.MSRTCAudioTrack
import com.mukeshsolanki.webrtc.native.MSRTCAudioTrackSinkProtocol
import com.mukeshsolanki.webrtc.native.MSRTCCameraVideoCapturer
import com.mukeshsolanki.webrtc.native.MSRTCMediaStream
import com.mukeshsolanki.webrtc.native.MSRTCMediaStreamTrack
import com.mukeshsolanki.webrtc.native.MSRTCVideoSource
import com.mukeshsolanki.webrtc.native.MSRTCVideoTrack
import kotlin.math.min
import kotlinx.cinterop.useContents
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVCaptureDeviceFormat
import platform.AVFoundation.AVCaptureDevicePositionBack
import platform.AVFoundation.AVCaptureDevicePositionFront
import platform.AVFoundation.AVFrameRateRange
import platform.AVFoundation.position
import platform.CoreMedia.CMVideoFormatDescriptionGetDimensions
import platform.Foundation.NSData
import platform.darwin.NSInteger
import platform.darwin.NSObject

/** iOS implementation of [MediaStream]. */
public actual class MediaStream internal constructor(
    /** Underlying libwebrtc stream. */
    public val native: MSRTCMediaStream,
) {
    public actual val id: String get() = native.streamId

    public actual val audioTracks: List<AudioTrack>
        get() = native.audioTracks.filterIsInstance<MSRTCAudioTrack>().map(::AudioTrack)

    public actual val videoTracks: List<VideoTrack>
        get() = native.videoTracks.filterIsInstance<MSRTCVideoTrack>().map(::VideoTrack)

    public actual fun addTrack(track: MediaStreamTrack): Boolean = when (track) {
        is AudioTrack -> true.also { native.addAudioTrack(track.native) }
        is VideoTrack -> true.also { native.addVideoTrack(track.native) }
        else -> false
    }

    public actual fun removeTrack(track: MediaStreamTrack): Boolean = when (track) {
        is AudioTrack -> true.also { native.removeAudioTrack(track.native) }
        is VideoTrack -> true.also { native.removeVideoTrack(track.native) }
        else -> false
    }

    public actual fun dispose(): Unit = Unit
}

/** iOS implementation of [MediaStreamTrack]. */
public actual open class MediaStreamTrack internal constructor(
    /** Underlying libwebrtc track. */
    public open val native: MSRTCMediaStreamTrack,
) {
    public actual val id: String get() = native.trackId

    public actual val kind: MediaType get() = mediaTypeOf(native.kind)

    public actual var enabled: Boolean
        get() = native.isEnabled
        set(value) {
            native.isEnabled = value
        }

    public actual val state: MediaStreamTrackState get() = native.readyState.toCommon()

    public actual fun dispose(): Unit = Unit
}

/** iOS implementation of [AudioTrack]. */
public actual class AudioTrack internal constructor(
    /** Underlying libwebrtc audio track. */
    override val native: MSRTCAudioTrack,
) : MediaStreamTrack(native) {
    public actual val audioFrames: Flow<AudioFrame> = callbackFlow {
        val sink = FrameSink { trySend(it) }
        native.addSink(sink)
        awaitClose { native.removeSink(sink) }
    }

    public actual fun setVolume(volume: Double) {
        native.source.volume = volume
    }
}

/** iOS implementation of [VideoTrack]. */
public actual class VideoTrack internal constructor(
    /** Underlying libwebrtc video track. */
    override val native: MSRTCVideoTrack,
) : MediaStreamTrack(native)

/** Wraps a native track in the matching common type. */
internal fun MSRTCMediaStreamTrack.toCommon(): MediaStreamTrack = when (this) {
    is MSRTCAudioTrack -> AudioTrack(this)
    is MSRTCVideoTrack -> VideoTrack(this)
    else -> MediaStreamTrack(this)
}

/** Copies PCM blocks from the native sink into [onFrame]. */
private class FrameSink(private val onFrame: (AudioFrame) -> Unit) : NSObject(), MSRTCAudioTrackSinkProtocol {
    /** Receives one block of PCM audio. */
    override fun onData(
        audioData: NSData,
        bitsPerSample: NSInteger,
        sampleRate: NSInteger,
        numberOfChannels: NSInteger,
        numberOfFrames: NSInteger,
    ) = onFrame(
        AudioFrame(
            audioData.toByteArray(),
            bitsPerSample.toInt(),
            sampleRate.toInt(),
            numberOfChannels.toInt(),
            numberOfFrames.toInt(),
        ),
    )
}

/** iOS implementation of [AudioSource]. */
public actual class AudioSource internal constructor(
    /** Underlying libwebrtc audio source. */
    public val native: MSRTCAudioSource,
) {
    public actual fun dispose(): Unit = Unit
}

/** iOS implementation of [VideoSource]. */
public actual class VideoSource internal constructor(
    /** Underlying libwebrtc video source. */
    public val native: MSRTCVideoSource,
) {
    public actual fun dispose(): Unit = Unit
}

/** iOS implementation of [CameraVideoCapturer]. */
public actual class CameraVideoCapturer internal constructor(source: MSRTCVideoSource, facing: CameraFacing) {
    /** Underlying libwebrtc camera capturer. */
    public val native: MSRTCCameraVideoCapturer = MSRTCCameraVideoCapturer(delegate = source)

    /** Camera currently in use, updated by [switchCamera]. */
    private var current: CameraFacing = facing

    /** Camera currently in use. */
    public actual val facing: CameraFacing get() = current

    /** Last requested format, reused when switching cameras. */
    private var requested: CaptureFormat? = null

    public actual fun startCapture(format: CaptureFormat) {
        requested = format
        val device = device(facing) ?: throw WebRtcException("No $facing camera available")
        val formats = MSRTCCameraVideoCapturer.supportedFormatsForDevice(device)
            .filterIsInstance<AVCaptureDeviceFormat>()
        val chosen = formats.closestTo(format) { it.toCaptureFormat() }
            ?: throw WebRtcException("Camera reports no formats")
        native.startCaptureWithDevice(device, chosen, min(format.fps, chosen.toCaptureFormat().fps).toLong())
    }

    public actual fun stopCapture(): Unit = native.stopCapture()

    public actual suspend fun switchCamera(): CameraFacing {
        current = if (current == CameraFacing.Front) CameraFacing.Back else CameraFacing.Front
        requested?.let(::startCapture)
        return facing
    }

    public actual fun dispose(): Unit = stopCapture()

    /** First capture device with the lens position matching [facing]. */
    private fun device(facing: CameraFacing): AVCaptureDevice? {
        val position = if (facing == CameraFacing.Front) AVCaptureDevicePositionFront else AVCaptureDevicePositionBack
        return MSRTCCameraVideoCapturer.captureDevices().filterIsInstance<AVCaptureDevice>()
            .firstOrNull { it.position == position }
    }

    /** Dimensions and highest frame rate of this device format. */
    private fun AVCaptureDeviceFormat.toCaptureFormat(): CaptureFormat {
        val maxFps = videoSupportedFrameRateRanges.filterIsInstance<AVFrameRateRange>()
            .maxOfOrNull { it.maxFrameRate } ?: 0.0
        return CMVideoFormatDescriptionGetDimensions(formatDescription).useContents {
            CaptureFormat(width, height, maxFps.toInt())
        }
    }
}
