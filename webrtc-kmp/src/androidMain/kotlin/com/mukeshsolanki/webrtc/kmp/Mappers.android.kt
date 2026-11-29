package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.DataChannel as NativeDataChannel
import com.mukeshsolanki.webrtc.DefaultVideoDecoderFactory
import com.mukeshsolanki.webrtc.DefaultVideoEncoderFactory
import com.mukeshsolanki.webrtc.HardwareVideoDecoderFactory
import com.mukeshsolanki.webrtc.HardwareVideoEncoderFactory
import com.mukeshsolanki.webrtc.IceCandidate as NativeIceCandidate
import com.mukeshsolanki.webrtc.MediaConstraints as NativeMediaConstraints
import com.mukeshsolanki.webrtc.MediaStreamTrack as NativeMediaStreamTrack
import com.mukeshsolanki.webrtc.PeerConnection as NativePeerConnection
import com.mukeshsolanki.webrtc.PeerConnectionDependencies
import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory
import com.mukeshsolanki.webrtc.ProxyType as NativeProxyType
import com.mukeshsolanki.webrtc.RTCStatsReport
import com.mukeshsolanki.webrtc.RendererCommon
import com.mukeshsolanki.webrtc.RtcCertificatePem
import com.mukeshsolanki.webrtc.RtpCapabilities as NativeRtpCapabilities
import com.mukeshsolanki.webrtc.RtpParameters as NativeRtpParameters
import com.mukeshsolanki.webrtc.RtpTransceiver as NativeRtpTransceiver
import com.mukeshsolanki.webrtc.SSLCertificateVerifier
import com.mukeshsolanki.webrtc.SessionDescription as NativeSessionDescription
import com.mukeshsolanki.webrtc.SimulcastVideoEncoderFactory
import com.mukeshsolanki.webrtc.SoftwareVideoEncoderFactory
import com.mukeshsolanki.webrtc.VideoDecoderFactory
import com.mukeshsolanki.webrtc.VideoEncoderFactory
import com.mukeshsolanki.webrtc.audio.JavaAudioDeviceModule
import java.nio.ByteBuffer

/** Converts to the native session description. */
internal fun SessionDescription.toNative(): NativeSessionDescription = NativeSessionDescription(
    when (type) {
        SessionDescriptionType.Offer -> NativeSessionDescription.Type.OFFER
        SessionDescriptionType.PrAnswer -> NativeSessionDescription.Type.PRANSWER
        SessionDescriptionType.Answer -> NativeSessionDescription.Type.ANSWER
        SessionDescriptionType.Rollback -> NativeSessionDescription.Type.ROLLBACK
    },
    sdp,
)

/** Converts from the native session description. */
internal fun NativeSessionDescription.toCommon(): SessionDescription = SessionDescription(
    when (type) {
        NativeSessionDescription.Type.OFFER -> SessionDescriptionType.Offer
        NativeSessionDescription.Type.PRANSWER -> SessionDescriptionType.PrAnswer
        NativeSessionDescription.Type.ANSWER -> SessionDescriptionType.Answer
        NativeSessionDescription.Type.ROLLBACK -> SessionDescriptionType.Rollback
    },
    description,
)

/** Converts to the native ICE candidate. */
internal fun IceCandidate.toNative(): NativeIceCandidate = NativeIceCandidate(sdpMid, sdpMLineIndex, candidate)

/** Converts from the native ICE candidate. */
internal fun NativeIceCandidate.toCommon(): IceCandidate = IceCandidate(sdpMid, sdpMLineIndex, sdp)

/** Converts to native constraints. */
internal fun MediaConstraints.toNative(): NativeMediaConstraints = NativeMediaConstraints().also { native ->
    mandatory.forEach { (key, value) -> native.mandatory.add(NativeMediaConstraints.KeyValuePair(key, value)) }
    optional.forEach { (key, value) -> native.optional.add(NativeMediaConstraints.KeyValuePair(key, value)) }
}

/** Converts to a native RTC configuration using Unified Plan. */
internal fun RtcConfiguration.toNative(): NativePeerConnection.RTCConfiguration =
    NativePeerConnection.RTCConfiguration(iceServers.map { it.toNative() }).also { native ->
        native.sdpSemantics = NativePeerConnection.SdpSemantics.UNIFIED_PLAN
        native.iceTransportsType = iceTransportPolicy.toNative()
        native.bundlePolicy = bundlePolicy.toNative()
        native.rtcpMuxPolicy = rtcpMuxPolicy.toNative()
        native.continualGatheringPolicy = continualGatheringPolicy.toNative()
        native.iceCandidatePoolSize = iceCandidatePoolSize
        native.certificate = certificate?.let { RtcCertificatePem(it.privateKey, it.certificate) }
    }

/** Builds peer connection dependencies carrying [observer], the certificate verifier and the proxy. */
internal fun RtcConfiguration.dependencies(observer: NativePeerConnection.Observer): PeerConnectionDependencies {
    val builder = PeerConnectionDependencies.builder(observer)
    certificateVerifier?.let { builder.setSSLCertificateVerifier(CertificateVerifier(it)) }
    proxy?.let { builder.setProxy(it.type.toNative(), it.agent, it.hostname, it.port, it.username, it.password) }
    return builder.createPeerConnectionDependencies()
}

/** Converts to a native ICE server. */
private fun IceServer.toNative(): NativePeerConnection.IceServer =
    NativePeerConnection.IceServer.builder(urls).setUsername(username).setPassword(password).createIceServer()

/** Converts to the native ICE transport type. */
private fun IceTransportPolicy.toNative(): NativePeerConnection.IceTransportsType = when (this) {
    IceTransportPolicy.None -> NativePeerConnection.IceTransportsType.NONE
    IceTransportPolicy.Relay -> NativePeerConnection.IceTransportsType.RELAY
    IceTransportPolicy.NoHost -> NativePeerConnection.IceTransportsType.NOHOST
    IceTransportPolicy.All -> NativePeerConnection.IceTransportsType.ALL
}

/** Converts to the native bundle policy. */
private fun BundlePolicy.toNative(): NativePeerConnection.BundlePolicy = when (this) {
    BundlePolicy.Balanced -> NativePeerConnection.BundlePolicy.BALANCED
    BundlePolicy.MaxBundle -> NativePeerConnection.BundlePolicy.MAXBUNDLE
    BundlePolicy.MaxCompat -> NativePeerConnection.BundlePolicy.MAXCOMPAT
}

/** Converts to the native RTCP mux policy. */
private fun RtcpMuxPolicy.toNative(): NativePeerConnection.RtcpMuxPolicy = when (this) {
    RtcpMuxPolicy.Negotiate -> NativePeerConnection.RtcpMuxPolicy.NEGOTIATE
    RtcpMuxPolicy.Require -> NativePeerConnection.RtcpMuxPolicy.REQUIRE
}

/** Converts to the native continual gathering policy. */
private fun ContinualGatheringPolicy.toNative(): NativePeerConnection.ContinualGatheringPolicy = when (this) {
    ContinualGatheringPolicy.GatherOnce -> NativePeerConnection.ContinualGatheringPolicy.GATHER_ONCE
    ContinualGatheringPolicy.GatherContinually -> NativePeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
}

/** Converts to the native proxy type. */
private fun ProxyType.toNative(): NativeProxyType = when (this) {
    ProxyType.Https -> NativeProxyType.HTTPS
    ProxyType.Socks5 -> NativeProxyType.SOCKS5
}

/** Converts from the native signaling state. */
internal fun NativePeerConnection.SignalingState.toCommon(): SignalingState = when (this) {
    NativePeerConnection.SignalingState.STABLE -> SignalingState.Stable
    NativePeerConnection.SignalingState.HAVE_LOCAL_OFFER -> SignalingState.HaveLocalOffer
    NativePeerConnection.SignalingState.HAVE_LOCAL_PRANSWER -> SignalingState.HaveLocalPrAnswer
    NativePeerConnection.SignalingState.HAVE_REMOTE_OFFER -> SignalingState.HaveRemoteOffer
    NativePeerConnection.SignalingState.HAVE_REMOTE_PRANSWER -> SignalingState.HaveRemotePrAnswer
    NativePeerConnection.SignalingState.CLOSED -> SignalingState.Closed
}

/** Converts from the native ICE connection state. */
internal fun NativePeerConnection.IceConnectionState.toCommon(): IceConnectionState = when (this) {
    NativePeerConnection.IceConnectionState.NEW -> IceConnectionState.New
    NativePeerConnection.IceConnectionState.CHECKING -> IceConnectionState.Checking
    NativePeerConnection.IceConnectionState.CONNECTED -> IceConnectionState.Connected
    NativePeerConnection.IceConnectionState.COMPLETED -> IceConnectionState.Completed
    NativePeerConnection.IceConnectionState.FAILED -> IceConnectionState.Failed
    NativePeerConnection.IceConnectionState.DISCONNECTED -> IceConnectionState.Disconnected
    NativePeerConnection.IceConnectionState.CLOSED -> IceConnectionState.Closed
}

/** Converts from the native ICE gathering state. */
internal fun NativePeerConnection.IceGatheringState.toCommon(): IceGatheringState = when (this) {
    NativePeerConnection.IceGatheringState.NEW -> IceGatheringState.New
    NativePeerConnection.IceGatheringState.GATHERING -> IceGatheringState.Gathering
    NativePeerConnection.IceGatheringState.COMPLETE -> IceGatheringState.Complete
}

/** Converts from the native peer connection state. */
internal fun NativePeerConnection.PeerConnectionState.toCommon(): PeerConnectionState = when (this) {
    NativePeerConnection.PeerConnectionState.NEW -> PeerConnectionState.New
    NativePeerConnection.PeerConnectionState.CONNECTING -> PeerConnectionState.Connecting
    NativePeerConnection.PeerConnectionState.CONNECTED -> PeerConnectionState.Connected
    NativePeerConnection.PeerConnectionState.DISCONNECTED -> PeerConnectionState.Disconnected
    NativePeerConnection.PeerConnectionState.FAILED -> PeerConnectionState.Failed
    NativePeerConnection.PeerConnectionState.CLOSED -> PeerConnectionState.Closed
}

/** Converts from the native data channel state. */
internal fun NativeDataChannel.State.toCommon(): DataChannelState = when (this) {
    NativeDataChannel.State.CONNECTING -> DataChannelState.Connecting
    NativeDataChannel.State.OPEN -> DataChannelState.Open
    NativeDataChannel.State.CLOSING -> DataChannelState.Closing
    NativeDataChannel.State.CLOSED -> DataChannelState.Closed
}

/** Converts to the native data channel init. */
internal fun DataChannelInit.toNative(): NativeDataChannel.Init = NativeDataChannel.Init().also { native ->
    native.ordered = ordered
    native.maxRetransmitTimeMs = maxPacketLifeTimeMs ?: -1
    native.maxRetransmits = maxRetransmits ?: -1
    native.protocol = protocol
    native.negotiated = negotiated
    native.id = id ?: -1
}

/** Copies the received buffer into a common message. */
internal fun NativeDataChannel.Buffer.toMessage(): DataChannelMessage {
    val bytes = data.toByteArray()
    return if (binary) DataChannelMessage.Binary(bytes) else DataChannelMessage.Text(bytes.decodeToString())
}

/** Copies the remaining bytes without moving this buffer's position. */
internal fun ByteBuffer.toByteArray(): ByteArray = ByteArray(remaining()).also { duplicate().get(it) }

/** Converts from the native track state. */
internal fun NativeMediaStreamTrack.State.toCommon(): MediaStreamTrackState = when (this) {
    NativeMediaStreamTrack.State.LIVE -> MediaStreamTrackState.Live
    NativeMediaStreamTrack.State.ENDED -> MediaStreamTrackState.Ended
}

/** Converts to the native media type. */
internal fun MediaType.toNative(): NativeMediaStreamTrack.MediaType = when (this) {
    MediaType.Audio -> NativeMediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
    MediaType.Video -> NativeMediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
}

/** Converts from the native media type. */
internal fun NativeMediaStreamTrack.MediaType.toCommon(): MediaType = when (this) {
    NativeMediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO -> MediaType.Audio
    NativeMediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO -> MediaType.Video
}

/** Converts to the native transceiver direction. */
internal fun RtpTransceiverDirection.toNative(): NativeRtpTransceiver.RtpTransceiverDirection = when (this) {
    RtpTransceiverDirection.SendRecv -> NativeRtpTransceiver.RtpTransceiverDirection.SEND_RECV
    RtpTransceiverDirection.SendOnly -> NativeRtpTransceiver.RtpTransceiverDirection.SEND_ONLY
    RtpTransceiverDirection.RecvOnly -> NativeRtpTransceiver.RtpTransceiverDirection.RECV_ONLY
    RtpTransceiverDirection.Inactive -> NativeRtpTransceiver.RtpTransceiverDirection.INACTIVE
    RtpTransceiverDirection.Stopped -> NativeRtpTransceiver.RtpTransceiverDirection.STOPPED
}

/** Converts from the native transceiver direction. */
internal fun NativeRtpTransceiver.RtpTransceiverDirection.toCommon(): RtpTransceiverDirection = when (this) {
    NativeRtpTransceiver.RtpTransceiverDirection.SEND_RECV -> RtpTransceiverDirection.SendRecv
    NativeRtpTransceiver.RtpTransceiverDirection.SEND_ONLY -> RtpTransceiverDirection.SendOnly
    NativeRtpTransceiver.RtpTransceiverDirection.RECV_ONLY -> RtpTransceiverDirection.RecvOnly
    NativeRtpTransceiver.RtpTransceiverDirection.INACTIVE -> RtpTransceiverDirection.Inactive
    NativeRtpTransceiver.RtpTransceiverDirection.STOPPED -> RtpTransceiverDirection.Stopped
}

/** Converts to a native transceiver init. */
internal fun RtpTransceiverInit.toNative(): NativeRtpTransceiver.RtpTransceiverInit =
    NativeRtpTransceiver.RtpTransceiverInit(
        direction.toNative(),
        streamIds,
        sendEncodings.map { encoding ->
            NativeRtpParameters.Encoding(encoding.rid, encoding.active, encoding.scaleResolutionDownBy)
                .also { it.update(encoding) }
        },
    )

/** Copies the writable fields of [from] onto this native encoding. */
internal fun NativeRtpParameters.Encoding.update(from: RtpEncodingParameters) {
    active = from.active
    maxBitrateBps = from.maxBitrateBps
    minBitrateBps = from.minBitrateBps
    maxFramerate = from.maxFramerate
    scaleResolutionDownBy = from.scaleResolutionDownBy
    scalabilityMode = from.scalabilityMode
}

/** Converts from native RTP parameters. */
internal fun NativeRtpParameters.toCommon(): RtpParameters = RtpParameters(
    transactionId = transactionId,
    encodings = encodings.map {
        RtpEncodingParameters(
            rid = it.rid,
            active = it.active,
            maxBitrateBps = it.maxBitrateBps,
            minBitrateBps = it.minBitrateBps,
            maxFramerate = it.maxFramerate,
            scaleResolutionDownBy = it.scaleResolutionDownBy,
            scalabilityMode = it.scalabilityMode,
        )
    },
)

/** Applies [parameters] encodings onto these freshly fetched native parameters. */
internal fun NativeRtpParameters.applying(parameters: RtpParameters): NativeRtpParameters = also {
    encodings.forEachIndexed { index, encoding ->
        parameters.encodings.forNativeEncoding(index, encoding.rid)?.let { encoding.update(it) }
    }
}

/** Converts from native capabilities. */
internal fun NativeRtpCapabilities.toCommon(): RtpCapabilities = RtpCapabilities(codecs.map { it.toCommon() })

/** Converts from a native codec capability. */
internal fun NativeRtpCapabilities.CodecCapability.toCommon(): RtpCodecCapability = RtpCodecCapability(
    mimeType = mimeType,
    name = name,
    kind = kind.toCommon(),
    clockRate = clockRate,
    numChannels = numChannels,
    parameters = parameters.orEmpty(),
    preferredPayloadType = preferredPayloadType,
)

/** Converts from a native stats report. */
internal fun RTCStatsReport.toCommon(): RtcStatsReport = RtcStatsReport(
    timestampUs = timestampUs,
    stats = statsMap.mapValues { (_, stats) -> RtcStats(stats.id, stats.type, stats.timestampUs, stats.members) },
)

/** Converts to the native renderer scaling type. */
internal fun VideoScaling.toNative(): RendererCommon.ScalingType = when (this) {
    VideoScaling.Fit -> RendererCommon.ScalingType.SCALE_ASPECT_FIT
    VideoScaling.Fill -> RendererCommon.ScalingType.SCALE_ASPECT_FILL
}

/** Builds the native video encoder factory for this selection. */
internal fun VideoCodecFactoryType.encoderFactory(): VideoEncoderFactory {
    val egl = WebRtc.eglBase.eglBaseContext
    return when (this) {
        VideoCodecFactoryType.Default -> DefaultVideoEncoderFactory(egl, true, true)
        VideoCodecFactoryType.Hardware -> HardwareVideoEncoderFactory(egl, true, true)
        VideoCodecFactoryType.Simulcast ->
            SimulcastVideoEncoderFactory(HardwareVideoEncoderFactory(egl, true, true), SoftwareVideoEncoderFactory())
    }
}

/** Builds the native video decoder factory for this selection. */
internal fun VideoCodecFactoryType.decoderFactory(): VideoDecoderFactory {
    val egl = WebRtc.eglBase.eglBaseContext
    return if (this == VideoCodecFactoryType.Hardware) {
        HardwareVideoDecoderFactory(egl)
    } else {
        DefaultVideoDecoderFactory(egl)
    }
}

/** Builds the Java audio device module. */
internal fun AudioDeviceOptions.toNative(): JavaAudioDeviceModule = JavaAudioDeviceModule.builder(WebRtc.context)
    .setUseHardwareAcousticEchoCanceler(useHardwareAcousticEchoCanceler)
    .setUseHardwareNoiseSuppressor(useHardwareNoiseSuppressor)
    .setUseStereoInput(stereoInput)
    .setUseStereoOutput(stereoOutput)
    .createAudioDeviceModule()

/** Converts to native factory options. */
internal fun PeerConnectionFactoryOptions.toNative(): NativePeerConnectionFactory.Options =
    NativePeerConnectionFactory.Options().also {
        it.disableEncryption = disableEncryption
        it.disableNetworkMonitor = disableNetworkMonitor
    }

/** Adapts a common verifier to the native interface, including full-chain verification. */
private class CertificateVerifier(private val verifier: SslCertificateVerifier) : SSLCertificateVerifier {
    /** Verifies a single leaf certificate. */
    override fun verify(certificate: ByteArray): Boolean = verifier.verify(listOf(certificate))

    /** Verifies the full chain, leaf first. */
    override fun verifyChain(certificateChain: Array<ByteArray>): Boolean = verifier.verify(certificateChain.toList())
}
