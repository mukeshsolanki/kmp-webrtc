package com.mukeshsolanki.webrtc.kmp

import android.content.Context
import com.mukeshsolanki.webrtc.SurfaceViewRenderer

/**
 * Renders a [VideoTrack] into a [SurfaceViewRenderer] on the shared EGL context; call [release] when done. Takes a
 * [Context] because Android views need one; the iOS renderer has a no-argument constructor.
 */
public class VideoRenderer(context: Context) {
    /** The view to place in the layout. */
    public val view: SurfaceViewRenderer = SurfaceViewRenderer(context).apply {
        init(WebRtc.eglBase.eglBaseContext, null)
    }

    /** Track currently feeding [view]. */
    private var track: VideoTrack? = null

    /** Shows [track], detaching the previous one; null detaches only. */
    public fun attach(track: VideoTrack?) {
        if (this.track?.native === track?.native) return
        this.track?.native?.removeSink(view)
        this.track = track
        track?.native?.addSink(view)
    }

    /** Mirrors frames horizontally, typically for the front camera. */
    public fun setMirror(mirror: Boolean): Unit = view.setMirror(mirror)

    /** Sets how frames fit the view. */
    public fun setScaling(scaling: VideoScaling): Unit = view.setScalingType(scaling.toNative())

    /** Detaches the track and releases the EGL renderer. */
    public fun release() {
        attach(null)
        view.release()
    }
}
