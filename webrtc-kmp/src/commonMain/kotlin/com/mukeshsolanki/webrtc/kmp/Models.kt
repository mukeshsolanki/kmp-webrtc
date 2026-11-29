package com.mukeshsolanki.webrtc.kmp

/**
 * An SDP description exchanged during negotiation.
 *
 * @property type offer, answer, provisional answer or rollback.
 * @property sdp raw SDP text.
 */
public data class SessionDescription(val type: SessionDescriptionType, val sdp: String)

/**
 * A trickled ICE candidate.
 *
 * @property sdpMid media stream identification tag the candidate belongs to.
 * @property sdpMLineIndex index of the m-line the candidate belongs to.
 * @property candidate candidate attribute line.
 */
public data class IceCandidate(val sdpMid: String?, val sdpMLineIndex: Int, val candidate: String)

/**
 * A STUN or TURN server.
 *
 * @property urls server URLs, for example `stun:stun.l.google.com:19302`.
 * @property username TURN username.
 * @property password TURN credential.
 */
public data class IceServer(val urls: List<String>, val username: String = "", val password: String = "")

/**
 * A PEM encoded DTLS certificate and private key.
 *
 * @property privateKey PEM private key.
 * @property certificate PEM certificate.
 */
public data class RtcCertificate(val privateKey: String, val certificate: String)

/**
 * Proxy used to reach TURN servers.
 *
 * @property type proxy protocol.
 * @property hostname proxy host.
 * @property port proxy port.
 * @property username optional proxy username.
 * @property password optional proxy password.
 * @property agent user agent sent to the proxy.
 */
public data class ProxyConfig(
    val type: ProxyType,
    val hostname: String,
    val port: Int,
    val username: String = "",
    val password: String = "",
    val agent: String = "",
)

/** Decides whether a remote TLS certificate chain (DER, leaf first) used by TURN over TLS is trusted. */
public fun interface SslCertificateVerifier {
    /** Returns true when [chain] is trusted. */
    public fun verify(chain: List<ByteArray>): Boolean
}

/**
 * Peer connection configuration. SDP semantics are always Unified Plan.
 *
 * @property iceServers STUN and TURN servers.
 * @property iceTransportPolicy which candidates may be used.
 * @property bundlePolicy media bundling policy.
 * @property rtcpMuxPolicy RTCP multiplexing policy.
 * @property continualGatheringPolicy whether gathering continues after the first pass.
 * @property iceCandidatePoolSize number of candidates pre-gathered before negotiation.
 * @property certificate DTLS certificate, generated automatically when null.
 * @property proxy proxy used to reach TURN servers.
 * @property certificateVerifier custom TLS chain verifier for TURN over TLS.
 */
public data class RtcConfiguration(
    val iceServers: List<IceServer> = emptyList(),
    val iceTransportPolicy: IceTransportPolicy = IceTransportPolicy.All,
    val bundlePolicy: BundlePolicy = BundlePolicy.Balanced,
    val rtcpMuxPolicy: RtcpMuxPolicy = RtcpMuxPolicy.Require,
    val continualGatheringPolicy: ContinualGatheringPolicy = ContinualGatheringPolicy.GatherOnce,
    val iceCandidatePoolSize: Int = 0,
    val certificate: RtcCertificate? = null,
    val proxy: ProxyConfig? = null,
    val certificateVerifier: SslCertificateVerifier? = null,
)

/**
 * Legacy key/value constraints passed to offer, answer and audio source creation.
 *
 * @property mandatory mandatory constraints.
 * @property optional optional constraints.
 */
public data class MediaConstraints(
    val mandatory: Map<String, String> = emptyMap(),
    val optional: Map<String, String> = emptyMap(),
)

/**
 * Data channel creation options.
 *
 * @property ordered whether delivery is ordered.
 * @property maxPacketLifeTimeMs maximum retransmit time, unlimited when null.
 * @property maxRetransmits maximum retransmit count, unlimited when null.
 * @property protocol sub-protocol name.
 * @property negotiated whether the channel is negotiated out of band.
 * @property id channel id for negotiated channels.
 */
public data class DataChannelInit(
    val ordered: Boolean = true,
    val maxPacketLifeTimeMs: Int? = null,
    val maxRetransmits: Int? = null,
    val protocol: String = "",
    val negotiated: Boolean = false,
    val id: Int? = null,
)

/** A message received on a data channel. */
public sealed interface DataChannelMessage {
    /** A UTF-8 text message. */
    public data class Text(val text: String) : DataChannelMessage

    /** A binary message carrying [data]. */
    public class Binary(public val data: ByteArray) : DataChannelMessage
}

/**
 * A block of decoded PCM audio delivered by an audio track sink.
 *
 * @property data interleaved PCM samples.
 * @property bitsPerSample bits per sample, usually 16.
 * @property sampleRate sample rate in Hz.
 * @property numberOfChannels channel count.
 * @property numberOfFrames frames per channel in [data].
 */
public class AudioFrame(
    public val data: ByteArray,
    public val bitsPerSample: Int,
    public val sampleRate: Int,
    public val numberOfChannels: Int,
    public val numberOfFrames: Int,
)

/**
 * Camera capture format request.
 *
 * @property width frame width in pixels.
 * @property height frame height in pixels.
 * @property fps frames per second.
 */
public data class CaptureFormat(val width: Int, val height: Int, val fps: Int)

/**
 * Audio device module options.
 *
 * @property useHardwareAcousticEchoCanceler use the platform echo canceller (iOS: voice processing I/O).
 * @property useHardwareNoiseSuppressor use the platform noise suppressor (Android only).
 * @property stereoInput record in stereo (Android only).
 * @property stereoOutput play out in stereo.
 */
public data class AudioDeviceOptions(
    val useHardwareAcousticEchoCanceler: Boolean = true,
    val useHardwareNoiseSuppressor: Boolean = true,
    val stereoInput: Boolean = false,
    val stereoOutput: Boolean = false,
)

/**
 * Options used to build a [PeerConnectionFactory].
 *
 * @property videoCodecFactory video encoder and decoder factory selection.
 * @property audioDevice audio device module options.
 * @property disableEncryption disables SRTP, for testing only.
 * @property disableNetworkMonitor disables the platform network monitor.
 */
public data class PeerConnectionFactoryOptions(
    val videoCodecFactory: VideoCodecFactoryType = VideoCodecFactoryType.Default,
    val audioDevice: AudioDeviceOptions = AudioDeviceOptions(),
    val disableEncryption: Boolean = false,
    val disableNetworkMonitor: Boolean = false,
)

/**
 * Version information of the bundled libwebrtc build.
 *
 * @property branch libwebrtc milestone branch, for example `M138`.
 * @property commit libwebrtc commit hash.
 * @property revision libwebrtc revision.
 * @property maintVersion maintenance version of the build.
 */
public data class WebrtcBuildVersion(
    val branch: String,
    val commit: String,
    val revision: String,
    val maintVersion: String,
)

/**
 * A statistics object from a stats report.
 *
 * @property id stats object id.
 * @property type stats type, for example `outbound-rtp`.
 * @property timestampUs timestamp in microseconds.
 * @property members stat values keyed by name.
 */
public data class RtcStats(val id: String, val type: String, val timestampUs: Double, val members: Map<String, Any?>)

/**
 * A full stats report.
 *
 * @property timestampUs report timestamp in microseconds.
 * @property stats stats objects keyed by id.
 */
public data class RtcStatsReport(val timestampUs: Double, val stats: Map<String, RtcStats>)

/** Raised when a libwebrtc operation reports an error. */
public class WebRtcException(message: String) : Exception(message)
