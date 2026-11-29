package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCCertificate
import com.mukeshsolanki.webrtc.native.MSRTCConfiguration
import com.mukeshsolanki.webrtc.native.MSRTCDataBuffer
import com.mukeshsolanki.webrtc.native.MSRTCDataChannelConfiguration
import com.mukeshsolanki.webrtc.native.MSRTCDefaultVideoEncoderFactory
import com.mukeshsolanki.webrtc.native.MSRTCIceCandidate
import com.mukeshsolanki.webrtc.native.MSRTCIceServer
import com.mukeshsolanki.webrtc.native.MSRTCMediaConstraints
import com.mukeshsolanki.webrtc.native.MSRTCPeerConnectionFactoryOptions
import com.mukeshsolanki.webrtc.native.MSRTCRtpCapabilities
import com.mukeshsolanki.webrtc.native.MSRTCRtpCodecCapability
import com.mukeshsolanki.webrtc.native.MSRTCRtpEncodingParameters
import com.mukeshsolanki.webrtc.native.MSRTCRtpParameters
import com.mukeshsolanki.webrtc.native.MSRTCRtpTransceiverInit
import com.mukeshsolanki.webrtc.native.MSRTCSSLCertificateVerifierProtocol
import com.mukeshsolanki.webrtc.native.MSRTCSessionDescription
import com.mukeshsolanki.webrtc.native.MSRTCStatistics
import com.mukeshsolanki.webrtc.native.MSRTCStatisticsReport
import com.mukeshsolanki.webrtc.native.MSkRTCMediaStreamTrackKindAudio
import com.mukeshsolanki.webrtc.native.MSkRTCMediaStreamTrackKindVideo
import com.mukeshsolanki.webrtc.native.MSRTCVideoEncoderFactoryProtocol
import com.mukeshsolanki.webrtc.native.MSRTCVideoEncoderFactorySimulcast
import com.mukeshsolanki.webrtc.native.RTCBundlePolicy
import com.mukeshsolanki.webrtc.native.RTCContinualGatheringPolicy
import com.mukeshsolanki.webrtc.native.RTCDataChannelState
import com.mukeshsolanki.webrtc.native.RTCIceConnectionState
import com.mukeshsolanki.webrtc.native.RTCIceGatheringState
import com.mukeshsolanki.webrtc.native.RTCIceTransportPolicy
import com.mukeshsolanki.webrtc.native.RTCMediaStreamTrackState
import com.mukeshsolanki.webrtc.native.RTCPeerConnectionState
import com.mukeshsolanki.webrtc.native.RTCProxyType
import com.mukeshsolanki.webrtc.native.RTCRtcpMuxPolicy
import com.mukeshsolanki.webrtc.native.RTCRtpMediaType
import com.mukeshsolanki.webrtc.native.RTCRtpTransceiverDirection
import com.mukeshsolanki.webrtc.native.RTCSdpSemantics
import com.mukeshsolanki.webrtc.native.RTCSdpType
import com.mukeshsolanki.webrtc.native.RTCSignalingState
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.NSError
import platform.Foundation.NSNumber
import platform.Foundation.create
import platform.darwin.NSObject

/** Converts to the native session description. */
internal fun SessionDescription.toNative(): MSRTCSessionDescription = MSRTCSessionDescription(
    type = when (type) {
        SessionDescriptionType.Offer -> RTCSdpType.RTCSdpTypeOffer
        SessionDescriptionType.PrAnswer -> RTCSdpType.RTCSdpTypePrAnswer
        SessionDescriptionType.Answer -> RTCSdpType.RTCSdpTypeAnswer
        SessionDescriptionType.Rollback -> RTCSdpType.RTCSdpTypeRollback
    },
    sdp = sdp,
)

/** Converts from the native session description. */
internal fun MSRTCSessionDescription.toCommon(): SessionDescription = SessionDescription(
    when (type) {
        RTCSdpType.RTCSdpTypeOffer -> SessionDescriptionType.Offer
        RTCSdpType.RTCSdpTypePrAnswer -> SessionDescriptionType.PrAnswer
        RTCSdpType.RTCSdpTypeAnswer -> SessionDescriptionType.Answer
        else -> SessionDescriptionType.Rollback
    },
    sdp,
)

/** Converts to the native ICE candidate. */
internal fun IceCandidate.toNative(): MSRTCIceCandidate =
    MSRTCIceCandidate(sdp = candidate, sdpMLineIndex = sdpMLineIndex, sdpMid = sdpMid)

/** Converts from the native ICE candidate. */
internal fun MSRTCIceCandidate.toCommon(): IceCandidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)

/** Converts to native constraints. */
internal fun MediaConstraints.toNative(): MSRTCMediaConstraints =
    MSRTCMediaConstraints(mandatory.toMap<Any?, Any?>(), optional.toMap<Any?, Any?>())

/** Converts to a native configuration using Unified Plan. */
internal fun RtcConfiguration.toNative(): MSRTCConfiguration {
    val source = this
    return MSRTCConfiguration().apply {
        iceServers = source.iceServers.map { MSRTCIceServer(it.urls, it.username, it.password) }
        sdpSemantics = RTCSdpSemantics.RTCSdpSemanticsUnifiedPlan
        iceTransportPolicy = source.iceTransportPolicy.toNative()
        bundlePolicy = source.bundlePolicy.toNative()
        rtcpMuxPolicy = source.rtcpMuxPolicy.toNative()
        continualGatheringPolicy = source.continualGatheringPolicy.toNative()
        iceCandidatePoolSize = source.iceCandidatePoolSize
        certificate = source.certificate?.let { MSRTCCertificate(it.privateKey, it.certificate) }
    }
}

/** Converts to the native ICE transport policy. */
private fun IceTransportPolicy.toNative(): RTCIceTransportPolicy = when (this) {
    IceTransportPolicy.None -> RTCIceTransportPolicy.RTCIceTransportPolicyNone
    IceTransportPolicy.Relay -> RTCIceTransportPolicy.RTCIceTransportPolicyRelay
    IceTransportPolicy.NoHost -> RTCIceTransportPolicy.RTCIceTransportPolicyNoHost
    IceTransportPolicy.All -> RTCIceTransportPolicy.RTCIceTransportPolicyAll
}

/** Converts to the native bundle policy. */
private fun BundlePolicy.toNative(): RTCBundlePolicy = when (this) {
    BundlePolicy.Balanced -> RTCBundlePolicy.RTCBundlePolicyBalanced
    BundlePolicy.MaxBundle -> RTCBundlePolicy.RTCBundlePolicyMaxBundle
    BundlePolicy.MaxCompat -> RTCBundlePolicy.RTCBundlePolicyMaxCompat
}

/** Converts to the native RTCP mux policy. */
private fun RtcpMuxPolicy.toNative(): RTCRtcpMuxPolicy = when (this) {
    RtcpMuxPolicy.Negotiate -> RTCRtcpMuxPolicy.RTCRtcpMuxPolicyNegotiate
    RtcpMuxPolicy.Require -> RTCRtcpMuxPolicy.RTCRtcpMuxPolicyRequire
}

/** Converts to the native continual gathering policy. */
private fun ContinualGatheringPolicy.toNative(): RTCContinualGatheringPolicy = when (this) {
    ContinualGatheringPolicy.GatherOnce -> RTCContinualGatheringPolicy.RTCContinualGatheringPolicyGatherOnce
    ContinualGatheringPolicy.GatherContinually ->
        RTCContinualGatheringPolicy.RTCContinualGatheringPolicyGatherContinually
}

/** Converts to the native proxy type; null means no proxy. */
internal fun ProxyType?.toNative(): RTCProxyType = when (this) {
    null -> RTCProxyType.RTCProxyTypeNone
    ProxyType.Https -> RTCProxyType.RTCProxyTypeHttps
    ProxyType.Socks5 -> RTCProxyType.RTCProxyTypeSocks5
}

/** Converts from the native signaling state. */
internal fun RTCSignalingState.toCommon(): SignalingState = when (this) {
    RTCSignalingState.RTCSignalingStateStable -> SignalingState.Stable
    RTCSignalingState.RTCSignalingStateHaveLocalOffer -> SignalingState.HaveLocalOffer
    RTCSignalingState.RTCSignalingStateHaveLocalPrAnswer -> SignalingState.HaveLocalPrAnswer
    RTCSignalingState.RTCSignalingStateHaveRemoteOffer -> SignalingState.HaveRemoteOffer
    RTCSignalingState.RTCSignalingStateHaveRemotePrAnswer -> SignalingState.HaveRemotePrAnswer
    else -> SignalingState.Closed
}

/** Converts from the native ICE connection state. */
internal fun RTCIceConnectionState.toCommon(): IceConnectionState = when (this) {
    RTCIceConnectionState.RTCIceConnectionStateNew -> IceConnectionState.New
    RTCIceConnectionState.RTCIceConnectionStateChecking -> IceConnectionState.Checking
    RTCIceConnectionState.RTCIceConnectionStateConnected -> IceConnectionState.Connected
    RTCIceConnectionState.RTCIceConnectionStateCompleted -> IceConnectionState.Completed
    RTCIceConnectionState.RTCIceConnectionStateFailed -> IceConnectionState.Failed
    RTCIceConnectionState.RTCIceConnectionStateDisconnected -> IceConnectionState.Disconnected
    else -> IceConnectionState.Closed
}

/** Converts from the native ICE gathering state. */
internal fun RTCIceGatheringState.toCommon(): IceGatheringState = when (this) {
    RTCIceGatheringState.RTCIceGatheringStateNew -> IceGatheringState.New
    RTCIceGatheringState.RTCIceGatheringStateGathering -> IceGatheringState.Gathering
    else -> IceGatheringState.Complete
}

/** Converts from the native peer connection state. */
internal fun RTCPeerConnectionState.toCommon(): PeerConnectionState = when (this) {
    RTCPeerConnectionState.RTCPeerConnectionStateNew -> PeerConnectionState.New
    RTCPeerConnectionState.RTCPeerConnectionStateConnecting -> PeerConnectionState.Connecting
    RTCPeerConnectionState.RTCPeerConnectionStateConnected -> PeerConnectionState.Connected
    RTCPeerConnectionState.RTCPeerConnectionStateDisconnected -> PeerConnectionState.Disconnected
    RTCPeerConnectionState.RTCPeerConnectionStateFailed -> PeerConnectionState.Failed
    else -> PeerConnectionState.Closed
}

/** Converts from the native data channel state. */
internal fun RTCDataChannelState.toCommon(): DataChannelState = when (this) {
    RTCDataChannelState.RTCDataChannelStateConnecting -> DataChannelState.Connecting
    RTCDataChannelState.RTCDataChannelStateOpen -> DataChannelState.Open
    RTCDataChannelState.RTCDataChannelStateClosing -> DataChannelState.Closing
    else -> DataChannelState.Closed
}

/** Converts to a native data channel configuration, leaving unset limits at their defaults. */
internal fun DataChannelInit.toNative(): MSRTCDataChannelConfiguration {
    val source = this
    return MSRTCDataChannelConfiguration().apply {
        isOrdered = source.ordered
        isNegotiated = source.negotiated
        protocol = source.protocol
        source.maxPacketLifeTimeMs?.let { maxPacketLifeTime = it }
        source.maxRetransmits?.let { maxRetransmits = it }
        source.id?.let { channelId = it }
    }
}

/** Converts a received buffer into a common message. */
internal fun MSRTCDataBuffer.toMessage(): DataChannelMessage {
    val bytes = data.toByteArray()
    return if (isBinary) DataChannelMessage.Binary(bytes) else DataChannelMessage.Text(bytes.decodeToString())
}

/** Converts from the native track state. */
internal fun RTCMediaStreamTrackState.toCommon(): MediaStreamTrackState = when (this) {
    RTCMediaStreamTrackState.RTCMediaStreamTrackStateLive -> MediaStreamTrackState.Live
    else -> MediaStreamTrackState.Ended
}

/** Native kind constant; libwebrtc compares kinds by pointer, so string literals are not recognised. */
internal val MediaType.nativeKind: String
    get() = when (this) {
        MediaType.Audio -> MSkRTCMediaStreamTrackKindAudio
        MediaType.Video -> MSkRTCMediaStreamTrackKindVideo
    }

/** Converts to the native RTP media type. */
internal fun MediaType.toNative(): RTCRtpMediaType = when (this) {
    MediaType.Audio -> RTCRtpMediaType.RTCRtpMediaTypeAudio
    MediaType.Video -> RTCRtpMediaType.RTCRtpMediaTypeVideo
}

/** Converts from the native RTP media type; non media kinds map to video. */
internal fun RTCRtpMediaType.toCommon(): MediaType =
    if (this == RTCRtpMediaType.RTCRtpMediaTypeAudio) MediaType.Audio else MediaType.Video

/** Converts to the native transceiver direction. */
internal fun RtpTransceiverDirection.toNative(): RTCRtpTransceiverDirection = when (this) {
    RtpTransceiverDirection.SendRecv -> RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionSendRecv
    RtpTransceiverDirection.SendOnly -> RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionSendOnly
    RtpTransceiverDirection.RecvOnly -> RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionRecvOnly
    RtpTransceiverDirection.Inactive -> RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionInactive
    RtpTransceiverDirection.Stopped -> RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionStopped
}

/** Converts from the native transceiver direction. */
internal fun RTCRtpTransceiverDirection.toCommon(): RtpTransceiverDirection = when (this) {
    RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionSendRecv -> RtpTransceiverDirection.SendRecv
    RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionSendOnly -> RtpTransceiverDirection.SendOnly
    RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionRecvOnly -> RtpTransceiverDirection.RecvOnly
    RTCRtpTransceiverDirection.RTCRtpTransceiverDirectionInactive -> RtpTransceiverDirection.Inactive
    else -> RtpTransceiverDirection.Stopped
}

/** Converts to a native transceiver init. */
internal fun RtpTransceiverInit.toNative(): MSRTCRtpTransceiverInit {
    val source = this
    return MSRTCRtpTransceiverInit().apply {
        direction = source.direction.toNative()
        streamIds = source.streamIds
        sendEncodings = source.sendEncodings.map { encoding ->
            MSRTCRtpEncodingParameters().also {
                it.rid = encoding.rid
                it.update(encoding)
            }
        }
    }
}

/** Copies the writable fields of [from] onto this native encoding. */
internal fun MSRTCRtpEncodingParameters.update(from: RtpEncodingParameters) {
    isActive = from.active
    maxBitrateBps = from.maxBitrateBps?.let { NSNumber(int = it) }
    minBitrateBps = from.minBitrateBps?.let { NSNumber(int = it) }
    maxFramerate = from.maxFramerate?.let { NSNumber(int = it) }
    scaleResolutionDownBy = from.scaleResolutionDownBy?.let { NSNumber(double = it) }
    scalabilityMode = from.scalabilityMode
}

/** Converts from native RTP parameters. */
internal fun MSRTCRtpParameters.toCommon(): RtpParameters = RtpParameters(
    transactionId = transactionId,
    encodings = encodings.filterIsInstance<MSRTCRtpEncodingParameters>().map {
        RtpEncodingParameters(
            rid = it.rid,
            active = it.isActive,
            maxBitrateBps = it.maxBitrateBps?.intValue,
            minBitrateBps = it.minBitrateBps?.intValue,
            maxFramerate = it.maxFramerate?.intValue,
            scaleResolutionDownBy = it.scaleResolutionDownBy?.doubleValue,
            scalabilityMode = it.scalabilityMode,
        )
    },
)

/** Applies [parameters] encodings onto these freshly fetched native parameters. */
internal fun MSRTCRtpParameters.applying(parameters: RtpParameters): MSRTCRtpParameters = also {
    encodings.filterIsInstance<MSRTCRtpEncodingParameters>().forEachIndexed { index, encoding ->
        parameters.encodings.forNativeEncoding(index, encoding.rid)?.let { encoding.update(it) }
    }
}

/** Converts from native capabilities. */
internal fun MSRTCRtpCapabilities.toCommon(): RtpCapabilities =
    RtpCapabilities(codecs.filterIsInstance<MSRTCRtpCodecCapability>().map { it.toCommon() })

/** Converts from a native codec capability. */
internal fun MSRTCRtpCodecCapability.toCommon(): RtpCodecCapability = RtpCodecCapability(
    mimeType = mimeType,
    name = name,
    kind = mediaTypeOf(kind),
    clockRate = clockRate?.intValue,
    numChannels = numChannels?.intValue,
    parameters = parameters.entries.associate { (key, value) -> key.toString() to value.toString() },
    preferredPayloadType = preferredPayloadType?.intValue,
)

/** Converts a native stats report, normalising numbers to Double. */
internal fun MSRTCStatisticsReport?.toCommon(): RtcStatsReport = RtcStatsReport(
    timestampUs = this?.timestamp_us ?: 0.0,
    stats = this?.statistics.orEmpty().entries.mapNotNull { (key, value) ->
        (value as? MSRTCStatistics)?.let { key.toString() to it.toCommon() }
    }.toMap(),
)

/** Converts a native stats object. */
private fun MSRTCStatistics.toCommon(): RtcStats = RtcStats(
    id = id,
    type = type,
    timestampUs = timestamp_us,
    members = values.entries.associate { (key, value) -> key.toString() to value.normalized() },
)

/** Replaces Foundation numbers with Double, recursing into collections. */
private fun Any?.normalized(): Any? = when (this) {
    is NSNumber -> doubleValue
    is List<*> -> map { it.normalized() }
    is Map<*, *> -> entries.associate { (key, value) -> key.toString() to value.normalized() }
    else -> this
}

/** Builds the native video encoder factory for this selection; iOS hardware codecs are part of the default. */
internal fun VideoCodecFactoryType.encoderFactory(): MSRTCVideoEncoderFactoryProtocol = when (this) {
    VideoCodecFactoryType.Default, VideoCodecFactoryType.Hardware -> MSRTCDefaultVideoEncoderFactory()
    VideoCodecFactoryType.Simulcast -> MSRTCVideoEncoderFactorySimulcast(
        primary = MSRTCDefaultVideoEncoderFactory(),
        fallback = MSRTCDefaultVideoEncoderFactory(),
    )
}

/** Converts to native factory options. */
internal fun PeerConnectionFactoryOptions.toNative(): MSRTCPeerConnectionFactoryOptions {
    val source = this
    return MSRTCPeerConnectionFactoryOptions().apply {
        disableEncryption = source.disableEncryption
        disableNetworkMonitor = source.disableNetworkMonitor
    }
}

/** Copies the bytes of this buffer. */
internal fun NSData.toByteArray(): ByteArray =
    bytes?.reinterpret<ByteVar>()?.readBytes(length.toInt()) ?: ByteArray(0)

/** Wraps a copy of these bytes in NSData. */
internal fun ByteArray.toNSData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }

/** Converts a completion error into an exception. */
internal fun NSError?.toException(): WebRtcException =
    WebRtcException(this?.localizedDescription ?: "Unknown WebRTC error")

/** Adapts a common verifier to the native protocol, including full-chain verification. */
internal class CertificateVerifier(private val verifier: SslCertificateVerifier) :
    NSObject(),
    MSRTCSSLCertificateVerifierProtocol {
    /** Verifies a single leaf certificate. */
    override fun verify(derCertificate: NSData): Boolean = verifier.verify(listOf(derCertificate.toByteArray()))

    /** Verifies the full chain, leaf first. */
    override fun verifyChain(derCertificateChain: List<*>): Boolean =
        verifier.verify(derCertificateChain.filterIsInstance<NSData>().map { it.toByteArray() })
}
