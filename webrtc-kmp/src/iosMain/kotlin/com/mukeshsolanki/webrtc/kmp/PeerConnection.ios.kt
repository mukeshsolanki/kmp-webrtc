package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCDataChannel
import com.mukeshsolanki.webrtc.native.MSRTCIceCandidate
import com.mukeshsolanki.webrtc.native.MSRTCMediaStream
import com.mukeshsolanki.webrtc.native.MSRTCPeerConnection
import com.mukeshsolanki.webrtc.native.MSRTCPeerConnectionDelegateProtocol
import com.mukeshsolanki.webrtc.native.MSRTCPeerConnectionFactory
import com.mukeshsolanki.webrtc.native.MSRTCRtpReceiver
import com.mukeshsolanki.webrtc.native.MSRTCRtpSender
import com.mukeshsolanki.webrtc.native.MSRTCRtpTransceiver
import com.mukeshsolanki.webrtc.native.MSRTCSessionDescription
import com.mukeshsolanki.webrtc.native.RTCIceConnectionState
import com.mukeshsolanki.webrtc.native.RTCIceGatheringState
import com.mukeshsolanki.webrtc.native.RTCPeerConnectionState
import com.mukeshsolanki.webrtc.native.RTCSignalingState
import com.mukeshsolanki.webrtc.native.dataChannelForLabel
import com.mukeshsolanki.webrtc.native.statisticsWithCompletionHandler
import kotlin.coroutines.resume
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSError
import platform.darwin.NSObject

/** iOS implementation of [PeerConnection]. */
public actual class PeerConnection internal constructor(
    /** Factory used to resolve codec capabilities for transceivers. */
    private val factory: MSRTCPeerConnectionFactory,
    configuration: RtcConfiguration,
) {
    /** Unbounded buffer so callbacks fired before collection are kept. */
    private val eventChannel = Channel<PeerConnectionEvent>(Channel.UNLIMITED)

    /** Strong reference; the native delegate property is weak. */
    private val delegate = EventDelegate(eventChannel)

    /** Strong reference to the optional certificate verifier. */
    private val certificateVerifier = configuration.certificateVerifier?.let(::CertificateVerifier)

    public actual val events: Flow<PeerConnectionEvent> = eventChannel.receiveAsFlow()

    /** Underlying libwebrtc peer connection. */
    public val native: MSRTCPeerConnection = factory.peerConnectionWithConfiguration(
        configuration = configuration.toNative(),
        constraints = MediaConstraints().toNative(),
        certificateVerifier = certificateVerifier,
        delegate = delegate,
        proxyType = configuration.proxy?.type.toNative(),
        proxyAgent = configuration.proxy?.agent.orEmpty(),
        proxyHostname = configuration.proxy?.hostname.orEmpty(),
        proxyPort = configuration.proxy?.port ?: 0,
        proxyUsername = configuration.proxy?.username.orEmpty(),
        proxyPassword = configuration.proxy?.password.orEmpty(),
    ) ?: throw WebRtcException("Failed to create peer connection")

    public actual val signalingState: SignalingState get() = native.signalingState.toCommon()

    public actual val iceConnectionState: IceConnectionState get() = native.iceConnectionState.toCommon()

    public actual val iceGatheringState: IceGatheringState get() = native.iceGatheringState.toCommon()

    public actual val connectionState: PeerConnectionState get() = native.connectionState.toCommon()

    public actual val localDescription: SessionDescription? get() = native.localDescription?.toCommon()

    public actual val remoteDescription: SessionDescription? get() = native.remoteDescription?.toCommon()

    public actual val senders: List<RtpSender>
        get() = native.senders.filterIsInstance<MSRTCRtpSender>().map(::RtpSender)

    public actual val receivers: List<RtpReceiver>
        get() = native.receivers.filterIsInstance<MSRTCRtpReceiver>().map(::RtpReceiver)

    public actual val transceivers: List<RtpTransceiver>
        get() = native.transceivers.filterIsInstance<MSRTCRtpTransceiver>().map { RtpTransceiver(it, factory) }

    public actual suspend fun createOffer(constraints: MediaConstraints): SessionDescription =
        suspendCancellableCoroutine { cont ->
            native.offerForConstraints(constraints.toNative()) { sdp, error -> cont.resumeWithDescription(sdp, error) }
        }

    public actual suspend fun createAnswer(constraints: MediaConstraints): SessionDescription =
        suspendCancellableCoroutine { cont ->
            native.answerForConstraints(constraints.toNative()) { sdp, error -> cont.resumeWithDescription(sdp, error) }
        }

    public actual suspend fun setLocalDescription(description: SessionDescription): Unit =
        suspendCancellableCoroutine { cont ->
            native.setLocalDescription(description.toNative()) { error -> cont.resumeWithError(error) }
        }

    public actual suspend fun setRemoteDescription(description: SessionDescription): Unit =
        suspendCancellableCoroutine { cont ->
            native.setRemoteDescription(description.toNative()) { error -> cont.resumeWithError(error) }
        }

    public actual suspend fun addIceCandidate(candidate: IceCandidate): Unit = suspendCancellableCoroutine { cont ->
        native.addIceCandidate(candidate.toNative()) { error -> cont.resumeWithError(error) }
    }

    public actual fun addTrack(track: MediaStreamTrack, streamIds: List<String>): RtpSender =
        RtpSender(native.addTrack(track.native, streamIds) ?: throw WebRtcException("Failed to add track"))

    public actual fun removeTrack(sender: RtpSender): Boolean = native.removeTrack(sender.native)

    public actual fun addTransceiver(track: MediaStreamTrack, init: RtpTransceiverInit): RtpTransceiver =
        RtpTransceiver(
            native.addTransceiverWithTrack(track.native, init.toNative())
                ?: throw WebRtcException("Failed to add transceiver"),
            factory,
        )

    public actual fun addTransceiver(mediaType: MediaType, init: RtpTransceiverInit): RtpTransceiver = RtpTransceiver(
        native.addTransceiverOfType(mediaType.toNative(), init.toNative())
            ?: throw WebRtcException("Failed to add transceiver"),
        factory,
    )

    public actual fun createDataChannel(label: String, init: DataChannelInit): DataChannel = DataChannel(
        native.dataChannelForLabel(label, configuration = init.toNative())
            ?: throw WebRtcException("Failed to create data channel"),
    )

    public actual suspend fun getStats(): RtcStatsReport = suspendCancellableCoroutine { cont ->
        native.statisticsWithCompletionHandler { report -> cont.resume(report.toCommon()) }
    }

    public actual fun setConfiguration(configuration: RtcConfiguration): Boolean =
        native.setConfiguration(configuration.toNative())

    public actual fun restartIce(): Unit = native.restartIce()

    public actual fun close(): Unit = native.close()

    public actual fun dispose() {
        native.close()
        eventChannel.close()
    }
}

/** Resumes with the created description or the native error. */
private fun CancellableContinuation<SessionDescription>.resumeWithDescription(
    sdp: MSRTCSessionDescription?,
    error: NSError?,
) = resumeWith(sdp?.let { Result.success(it.toCommon()) } ?: Result.failure(error.toException()))

/** Resumes successfully when [error] is null, otherwise fails with it. */
private fun CancellableContinuation<Unit>.resumeWithError(error: NSError?) =
    resumeWith(if (error == null) Result.success(Unit) else Result.failure(error.toException()))

/** Forwards native delegate callbacks to [events]. */
private class EventDelegate(private val events: SendChannel<PeerConnectionEvent>) :
    NSObject(),
    MSRTCPeerConnectionDelegateProtocol {
    /** Forwards signaling changes. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didChangeSignalingState: RTCSignalingState) =
        emit(PeerConnectionEvent.SignalingStateChanged(didChangeSignalingState.toCommon()))

    /** Forwards renegotiation requests. */
    override fun peerConnectionShouldNegotiate(peerConnection: MSRTCPeerConnection) =
        emit(PeerConnectionEvent.RenegotiationNeeded)

    /** Forwards ICE connection changes. */
    @ObjCSignatureOverride
    override fun peerConnection(
        peerConnection: MSRTCPeerConnection,
        didChangeIceConnectionState: RTCIceConnectionState,
    ) = emit(PeerConnectionEvent.IceConnectionStateChanged(didChangeIceConnectionState.toCommon()))

    /** Forwards ICE gathering changes. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didChangeIceGatheringState: RTCIceGatheringState) =
        emit(PeerConnectionEvent.IceGatheringStateChanged(didChangeIceGatheringState.toCommon()))

    /** Forwards aggregate connection changes. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didChangeConnectionState: RTCPeerConnectionState) =
        emit(PeerConnectionEvent.ConnectionStateChanged(didChangeConnectionState.toCommon()))

    /** Forwards gathered candidates. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didGenerateIceCandidate: MSRTCIceCandidate) =
        emit(PeerConnectionEvent.IceCandidateGenerated(didGenerateIceCandidate.toCommon()))

    /** Forwards removed candidates. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didRemoveIceCandidates: List<*>) = emit(
        PeerConnectionEvent.IceCandidatesRemoved(
            didRemoveIceCandidates.filterIsInstance<MSRTCIceCandidate>().map { it.toCommon() },
        ),
    )

    /** Forwards remotely opened data channels. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didOpenDataChannel: MSRTCDataChannel) =
        emit(PeerConnectionEvent.DataChannelOpened(DataChannel(didOpenDataChannel)))

    /** Forwards remote tracks. */
    @ObjCSignatureOverride
    override fun peerConnection(
        peerConnection: MSRTCPeerConnection,
        didAddReceiver: MSRTCRtpReceiver,
        streams: List<*>,
    ) = emit(
        PeerConnectionEvent.TrackAdded(
            RtpReceiver(didAddReceiver),
            streams.filterIsInstance<MSRTCMediaStream>().map(::MediaStream),
        ),
    )

    /** Forwards removed remote tracks. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didRemoveReceiver: MSRTCRtpReceiver) =
        emit(PeerConnectionEvent.TrackRemoved(RtpReceiver(didRemoveReceiver)))

    /** Ignored; Unified Plan reports remote media through receiver callbacks. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didAddStream: MSRTCMediaStream) = Unit

    /** Ignored; Unified Plan reports removed media through receiver callbacks. */
    @ObjCSignatureOverride
    override fun peerConnection(peerConnection: MSRTCPeerConnection, didRemoveStream: MSRTCMediaStream) = Unit

    /** Queues [event]; the channel is unbounded so this only fails after dispose. */
    private fun emit(event: PeerConnectionEvent) {
        events.trySend(event)
    }
}
