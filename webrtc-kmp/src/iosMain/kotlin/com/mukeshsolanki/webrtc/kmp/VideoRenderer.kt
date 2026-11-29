package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCMTLVideoView
import platform.CoreGraphics.CGAffineTransformMakeScale
import platform.UIKit.UIViewContentMode

/** Renders a [VideoTrack] into a Metal backed [MSRTCMTLVideoView]; call [release] when done. */
public class VideoRenderer {
    /** The view to place in the hierarchy. */
    public val view: MSRTCMTLVideoView = MSRTCMTLVideoView()

    /** Track currently feeding [view]. */
    private var track: VideoTrack? = null

    /** Shows [track], detaching the previous one; null detaches only. */
    public fun attach(track: VideoTrack?) {
        if (this.track?.native === track?.native) return
        this.track?.native?.removeRenderer(view)
        this.track = track
        track?.native?.addRenderer(view)
    }

    /** Mirrors frames horizontally, typically for the front camera. */
    public fun setMirror(mirror: Boolean) {
        view.transform = CGAffineTransformMakeScale(if (mirror) -1.0 else 1.0, 1.0)
    }

    /** Sets how frames fit the view. */
    public fun setScaling(scaling: VideoScaling) {
        view.videoContentMode = when (scaling) {
            VideoScaling.Fit -> UIViewContentMode.UIViewContentModeScaleAspectFit
            VideoScaling.Fill -> UIViewContentMode.UIViewContentModeScaleAspectFill
        }
    }

    /** Detaches the track. */
    public fun release(): Unit = attach(null)
}
