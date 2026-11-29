package com.mukeshsolanki.webrtc.kmp

import kotlin.math.abs

/**
 * Per-layer send encoding, used for bitrate control and simulcast.
 *
 * @property rid RTP stream id identifying a simulcast layer.
 * @property active whether the layer is sent.
 * @property maxBitrateBps maximum bitrate.
 * @property minBitrateBps minimum bitrate.
 * @property maxFramerate maximum frame rate.
 * @property scaleResolutionDownBy resolution divisor relative to the source.
 * @property scalabilityMode SVC scalability mode, for example `L1T3`.
 */
public data class RtpEncodingParameters(
    val rid: String? = null,
    val active: Boolean = true,
    val maxBitrateBps: Int? = null,
    val minBitrateBps: Int? = null,
    val maxFramerate: Int? = null,
    val scaleResolutionDownBy: Double? = null,
    val scalabilityMode: String? = null,
)

/**
 * Snapshot of sender or receiver parameters.
 *
 * @property transactionId id of the native parameters this snapshot came from.
 * @property encodings per-layer encodings.
 */
public data class RtpParameters(val transactionId: String, val encodings: List<RtpEncodingParameters>)

/**
 * Options for adding a transceiver.
 *
 * @property direction initial direction.
 * @property streamIds stream ids associated with the sender.
 * @property sendEncodings initial send encodings; several entries with distinct rids enable simulcast.
 */
public data class RtpTransceiverInit(
    val direction: RtpTransceiverDirection = RtpTransceiverDirection.SendRecv,
    val streamIds: List<String> = emptyList(),
    val sendEncodings: List<RtpEncodingParameters> = emptyList(),
)

/**
 * A codec supported by the factory.
 *
 * @property mimeType MIME type, for example `video/H265` or `audio/mpeg4-generic`.
 * @property name codec name, for example `H265` or `mpeg4-generic`.
 * @property kind audio or video.
 * @property clockRate RTP clock rate.
 * @property numChannels channel count for audio codecs.
 * @property parameters fmtp parameters.
 * @property preferredPayloadType preferred RTP payload type.
 */
public data class RtpCodecCapability(
    val mimeType: String,
    val name: String,
    val kind: MediaType,
    val clockRate: Int?,
    val numChannels: Int?,
    val parameters: Map<String, String>,
    val preferredPayloadType: Int?,
)

/**
 * Codecs supported for sending or receiving one media kind.
 *
 * @property codecs supported codecs in default preference order.
 */
public data class RtpCapabilities(val codecs: List<RtpCodecCapability>)

/**
 * Returns all [RtpCapabilities.codecs] with those named in [names] (case-insensitive) moved to the front in the
 * given order, ready for [RtpTransceiver.setCodecPreferences], e.g. `preferring("H265")`.
 */
public fun RtpCapabilities.preferring(vararg names: String): List<RtpCodecCapability> {
    val ranking = names.map(String::lowercase)
    return codecs.sortedBy { codec -> ranking.indexOf(codec.name.lowercase()).takeIf { it >= 0 } ?: ranking.size }
}

/** True when both capabilities describe the same codec configuration. */
internal fun RtpCodecCapability.sameCodecAs(other: RtpCodecCapability): Boolean =
    mimeType.equals(other.mimeType, ignoreCase = true) &&
        clockRate == other.clockRate &&
        numChannels == other.numChannels &&
        parameters == other.parameters

/** Maps each wanted codec to the first native codec that [describe]s the same configuration, dropping unknown ones. */
internal fun <T> List<RtpCodecCapability>.resolveNative(
    available: List<T>,
    describe: (T) -> RtpCodecCapability,
): List<T> {
    val described = available.map { it to describe(it) }
    return mapNotNull { wanted -> described.firstOrNull { it.second.sameCodecAs(wanted) }?.first }
}

/** Finds the encoding to apply to the native encoding at [index], matching by [rid] first and position second. */
internal fun List<RtpEncodingParameters>.forNativeEncoding(index: Int, rid: String?): RtpEncodingParameters? =
    rid?.let { wanted -> firstOrNull { it.rid == wanted } } ?: getOrNull(index)

/** Picks the element whose [describe]d dimensions are closest to [target]. */
internal fun <T> List<T>.closestTo(target: CaptureFormat, describe: (T) -> CaptureFormat): T? =
    minByOrNull { candidate ->
        val format = describe(candidate)
        abs(format.width - target.width) + abs(format.height - target.height)
    }

/** libwebrtc kind string for this media type. */
internal val MediaType.kind: String
    get() = if (this == MediaType.Audio) "audio" else "video"

/** Parses a libwebrtc kind string. */
internal fun mediaTypeOf(kind: String): MediaType = if (kind == "audio") MediaType.Audio else MediaType.Video
