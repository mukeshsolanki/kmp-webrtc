package com.mukeshsolanki.webrtc.kmp

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Covers the pure codec, encoding, format and kind helpers. */
class RtpModelsTest {
    /** Builds a codec capability with only the fields the helpers inspect. */
    private fun codec(name: String, kind: MediaType = MediaType.Video, clockRate: Int? = 90_000) = RtpCodecCapability(
        mimeType = "${kind.kind}/$name",
        name = name,
        kind = kind,
        clockRate = clockRate,
        numChannels = null,
        parameters = emptyMap(),
        preferredPayloadType = null,
    )

    /** Named codecs move to the front in request order, the rest keep their order. */
    @Test
    fun preferringMovesNamedCodecsFirst() {
        val capabilities = RtpCapabilities(listOf(codec("VP8"), codec("H264"), codec("H265"), codec("AV1")))

        val ordered = capabilities.preferring("h265", "AV1").map { it.name }

        assertEquals(listOf("H265", "AV1", "VP8", "H264"), ordered)
    }

    /** Unknown names leave the order untouched. */
    @Test
    fun preferringIgnoresUnknownNames() {
        val capabilities = RtpCapabilities(
            listOf(codec("opus", MediaType.Audio), codec("mpeg4-generic", MediaType.Audio)),
        )

        assertEquals(capabilities.codecs, capabilities.preferring("G722"))
    }

    /** Wanted codecs resolve to native entries in wanted order and unknown ones are dropped. */
    @Test
    fun resolveNativeMatchesByMimeClockAndParameters() {
        val native = listOf("VP8", "H265", "H264")
        val wanted = listOf(codec("h265"), codec("H264"), codec("VP9"))

        val resolved = wanted.resolveNative(native) { codec(it) }

        assertEquals(listOf("H265", "H264"), resolved)
    }

    /** Codecs with different clock rates are not the same codec. */
    @Test
    fun sameCodecAsRequiresMatchingClockRate() {
        assertTrue(codec("H265").sameCodecAs(codec("H265")))
        assertFalse(codec("H265").sameCodecAs(codec("H265", clockRate = 48_000)))
    }

    /** Encodings are matched by rid before falling back to position. */
    @Test
    fun forNativeEncodingPrefersRid() {
        val encodings = listOf(RtpEncodingParameters(rid = "h"), RtpEncodingParameters(rid = "l"))

        assertEquals("l", encodings.forNativeEncoding(0, "l")?.rid)
        assertEquals("l", encodings.forNativeEncoding(1, null)?.rid)
        assertEquals("h", encodings.forNativeEncoding(0, "unknown")?.rid)
        assertNull(encodings.forNativeEncoding(5, null))
    }

    /** The format with the smallest dimension distance wins. */
    @Test
    fun closestToPicksNearestDimensions() {
        val formats = listOf(CaptureFormat(640, 480, 30), CaptureFormat(1280, 720, 30), CaptureFormat(1920, 1080, 60))

        assertEquals(CaptureFormat(1280, 720, 30), formats.closestTo(CaptureFormat(1200, 700, 30)) { it })
        assertNull(emptyList<CaptureFormat>().closestTo(CaptureFormat(1, 1, 1)) { it })
    }

    /** Kind strings round-trip through [MediaType]. */
    @Test
    fun mediaTypeKindRoundTrips() {
        MediaType.entries.forEach { assertEquals(it, mediaTypeOf(it.kind)) }
    }
}
