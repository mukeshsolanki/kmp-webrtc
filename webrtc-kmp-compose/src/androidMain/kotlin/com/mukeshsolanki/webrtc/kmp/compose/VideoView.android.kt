package com.mukeshsolanki.webrtc.kmp.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.mukeshsolanki.webrtc.kmp.VideoRenderer
import com.mukeshsolanki.webrtc.kmp.VideoScaling
import com.mukeshsolanki.webrtc.kmp.VideoTrack

/** Android implementation of [VideoView]. */
@Composable
public actual fun VideoView(track: VideoTrack, modifier: Modifier, mirror: Boolean, scaling: VideoScaling) {
    val context = LocalContext.current
    val renderer = remember(context) { VideoRenderer(context) }
    DisposableEffect(renderer) { onDispose { renderer.release() } }
    DisposableEffect(renderer, track) {
        renderer.attach(track)
        onDispose { renderer.attach(null) }
    }
    AndroidView(
        factory = { renderer.view },
        modifier = modifier,
        update = {
            renderer.setMirror(mirror)
            renderer.setScaling(scaling)
        },
    )
}
