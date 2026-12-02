package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCInitFieldTrialDictionary
import com.mukeshsolanki.webrtc.native.MSRTCInitializeSSL
import platform.Foundation.NSLock

/**
 * iOS process-wide setup. [PeerConnectionFactory] calls [initialize] itself, so call it first only to pass field
 * trials. iOS needs no context and has no shared EGL context, unlike the Android `WebRtc`.
 */
public object WebRtc {
    /** Guards [initialized]. */
    private val lock = NSLock()

    /** True once [initialize] has run. */
    internal var initialized: Boolean = false
        private set

    /**
     * Applies [fieldTrials] (`Name/Value/` pairs, as on Android) and initialises SSL. Only the first call has an
     * effect, so field trials passed after a factory exists are ignored.
     */
    @Suppress("DEPRECATION")
    public fun initialize(fieldTrials: String = "") {
        lock.lock()
        try {
            if (initialized) return
            MSRTCInitFieldTrialDictionary(parseFieldTrials(fieldTrials))
            check(MSRTCInitializeSSL()) { "MSRTCInitializeSSL failed" }
            initialized = true
        } finally {
            lock.unlock()
        }
    }
}

/** Splits `Name/Value/Name2/Value2/` into a name-to-value map; a trailing name without a value is dropped. */
internal fun parseFieldTrials(fieldTrials: String): Map<Any?, Any?> =
    fieldTrials.split('/').filter { it.isNotEmpty() }.chunked(2).filter { it.size == 2 }.associate { (k, v) -> k to v }
