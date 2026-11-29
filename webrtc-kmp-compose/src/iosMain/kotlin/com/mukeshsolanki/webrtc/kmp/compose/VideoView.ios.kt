package com.mukeshsolanki.webrtc.kmp.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.mukeshsolanki.webrtc.kmp.VideoRenderer
import com.mukeshsolanki.webrtc.kmp.VideoScaling
import com.mukeshsolanki.webrtc.kmp.VideoTrack

/** iOS implementation of [VideoView]. */
@Composable
public actual fun VideoView(track: VideoTrack, modifier: Modifier, mirror: Boolean, scaling: VideoScaling) {
    val renderer = remember { VideoRenderer() }
    DisposableEffect(renderer) { onDispose { renderer.release() } }
    DisposableEffect(renderer, track) {
        renderer.attach(track)
        onDispose { renderer.attach(null) }
    }
    UIKitView(
        factory = { renderer.view },
        modifier = modifier,
        update = {
            renderer.setMirror(mirror)
            renderer.setScaling(scaling)
        },
    )
}
