package com.mukeshsolanki.webrtc.kmp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Covers the iOS process setup and build version. */
class WebRtcTest {
    /** A second initialize is a no-op, and a factory still builds afterwards. */
    @Test
    fun initializeIsIdempotent() {
        WebRtc.initialize("WebRTC-Test/Enabled/")
        WebRtc.initialize()

        assertTrue(WebRtc.initialized)
        PeerConnectionFactory().dispose()
    }

    /** Field trials split into name-value pairs, dropping a dangling name. */
    @Test
    fun fieldTrialsParseIntoPairs() {
        assertEquals(mapOf<Any?, Any?>("A" to "Enabled", "B" to "1"), parseFieldTrials("A/Enabled/B/1/C"))
        assertEquals(emptyMap(), parseFieldTrials(""))
    }

    /** The build version is reported with Android's field meaning. */
    @Test
    fun buildVersionIsReported() {
        val version = assertNotNull(webrtcBuildVersion)

        assertTrue(version.branch.matches(Regex("M\\d+")), "branch: ${version.branch}")
        assertTrue(version.revision.matches(Regex("[0-9a-f]{40}")), "revision: ${version.revision}")
        assertTrue(version.commit.isNotEmpty() && version.maintVersion.isNotEmpty())
    }
}
