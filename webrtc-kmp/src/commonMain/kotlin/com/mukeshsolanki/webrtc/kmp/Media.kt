package com.mukeshsolanki.webrtc.kmp

import kotlinx.coroutines.flow.Flow

/** A collection of audio and video tracks sharing an id. */
public expect class MediaStream {
    /** Stream id. */
    public val id: String

    /** Audio tracks in the stream. */
    public val audioTracks: List<AudioTrack>

    /** Video tracks in the stream. */
    public val videoTracks: List<VideoTrack>

    /** Adds [track]; returns true on success. */
    public fun addTrack(track: MediaStreamTrack): Boolean

    /** Removes [track]; returns true on success. */
    public fun removeTrack(track: MediaStreamTrack): Boolean

    /** Releases native resources. */
    public fun dispose()
}

/** A single audio or video track. */
public expect open class MediaStreamTrack {
    /** Track id. */
    public val id: String

    /** Audio or video. */
    public val kind: MediaType

    /** Whether the track produces media; disabled tracks send silence or black frames. */
    public var enabled: Boolean

    /** Ready state. */
    public val state: MediaStreamTrackState

    /** Releases native resources. */
    public fun dispose()
}

/** An audio track. */
public expect class AudioTrack : MediaStreamTrack {
    /** Decoded PCM audio passing through the track; the sink is attached while collected. */
    public val audioFrames: Flow<AudioFrame>

    /** Sets playout volume from 0 to 10 for remote tracks. */
    public fun setVolume(volume: Double)
}

/** A video track; render it with the platform `VideoRenderer` or the Compose `VideoView`. */
public expect class VideoTrack : MediaStreamTrack

/** Microphone audio source. */
public expect class AudioSource {
    /** Releases native resources. */
    public fun dispose()
}

/** Video frame source fed by a capturer. */
public expect class VideoSource {
    /** Releases native resources. */
    public fun dispose()
}

/** Captures camera frames into a [VideoSource]. */
public expect class CameraVideoCapturer {
    /** Lens currently capturing. */
    public val facing: CameraFacing

    /** Starts capturing using the supported format closest to [format]. */
    public fun startCapture(format: CaptureFormat)

    /** Stops capturing. */
    public fun stopCapture()

    /** Switches between front and back cameras and returns the new facing. */
    public suspend fun switchCamera(): CameraFacing

    /** Stops capture and releases native resources. */
    public fun dispose()
}
