package com.mukeshsolanki.webrtc.kmp

import kotlin.test.Test
import kotlin.test.assertTrue

/** Smoke test against the bundled libwebrtc build. */
class CodecSupportTest {
    /** The custom build must offer H.265 video and AAC (mpeg4-generic) audio for sending. */
    @Test
    fun senderCapabilitiesIncludeH265AndAac() {
        val factory = PeerConnectionFactory()
        try {
            val video = factory.getRtpSenderCapabilities(MediaType.Video).codecs.map { it.name.lowercase() }
            val audio = factory.getRtpSenderCapabilities(MediaType.Audio).codecs.map { it.name.lowercase() }

            assertTrue("h265" in video, "video codecs: $video")
            assertTrue("mpeg4-generic" in audio, "audio codecs: $audio")
        } finally {
            factory.dispose()
        }
    }
}
