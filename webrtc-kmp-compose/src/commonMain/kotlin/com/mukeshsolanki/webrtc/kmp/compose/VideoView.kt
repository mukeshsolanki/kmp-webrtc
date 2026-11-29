package com.mukeshsolanki.webrtc.kmp.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mukeshsolanki.webrtc.kmp.VideoScaling
import com.mukeshsolanki.webrtc.kmp.VideoTrack

/** Renders [track] using the platform WebRTC view; the track is attached while in composition. */
@Composable
public expect fun VideoView(
    track: VideoTrack,
    modifier: Modifier = Modifier,
    mirror: Boolean = false,
    scaling: VideoScaling = VideoScaling.Fit,
)
