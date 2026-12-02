package com.mukeshsolanki.webrtc.kmp

import android.content.Context
import com.mukeshsolanki.webrtc.EglBase
import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory

/**
 * Android process-wide setup; call [initialize] once before creating a [PeerConnectionFactory]. iOS has its own
 * `WebRtc` without a context, which the factory calls itself.
 */
public object WebRtc {
    /** Name of the bundled libwebrtc JNI library. */
    private const val NATIVE_LIBRARY = "jingle_peerconnection_s1"

    /** Application context captured by [initialize]. */
    @Volatile
    private var appContext: Context? = null

    /** Application context, available after [initialize]. */
    internal val context: Context
        get() = checkNotNull(appContext) { "WebRtc.initialize(context) must be called first" }

    /** EGL context shared by codecs, capturers and renderers. Android only: iOS renders with Metal and has no EGL. */
    public val eglBase: EglBase by lazy { EglBase.create() }

    /** Loads libwebrtc and applies [fieldTrials]; repeated calls are ignored. */
    @Synchronized
    public fun initialize(context: Context, fieldTrials: String = "") {
        if (appContext != null) return
        val application = context.applicationContext
        NativePeerConnectionFactory.initialize(
            NativePeerConnectionFactory.InitializationOptions.builder(application)
                .setNativeLibraryName(NATIVE_LIBRARY)
                .setFieldTrials(fieldTrials)
                .createInitializationOptions(),
        )
        appContext = application
    }
}
