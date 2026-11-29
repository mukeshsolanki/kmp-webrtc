package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.AddIceObserver
import com.mukeshsolanki.webrtc.DataChannel as NativeDataChannel
import com.mukeshsolanki.webrtc.IceCandidate as NativeIceCandidate
import com.mukeshsolanki.webrtc.MediaStream as NativeMediaStream
import com.mukeshsolanki.webrtc.PeerConnection as NativePeerConnection
import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory
import com.mukeshsolanki.webrtc.RTCStatsCollectorCallback
import com.mukeshsolanki.webrtc.RtpReceiver as NativeRtpReceiver
import com.mukeshsolanki.webrtc.SdpObserver
import com.mukeshsolanki.webrtc.SessionDescription as NativeSessionDescription
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.suspendCancellableCoroutine

/** Android implementation of [PeerConnection]. */
public actual class PeerConnection internal constructor(
    /** Factory used to resolve codec capabilities for transceivers. */
    private val factory: NativePeerConnectionFactory,
    configuration: RtcConfiguration,
) {
    /** Unbounded buffer so callbacks fired before collection are kept. */
    private val eventChannel = Channel<PeerConnectionEvent>(Channel.UNLIMITED)

    public actual val events: Flow<PeerConnectionEvent> = eventChannel.receiveAsFlow()

    /** Underlying libwebrtc peer connection. */
    public val native: NativePeerConnection = factory.createPeerConnection(
        configuration.toNative(),
        configuration.dependencies(EventObserver(eventChannel)),
    ) ?: throw WebRtcException("Failed to create peer connection")

    public actual val signalingState: SignalingState get() = native.signalingState().toCommon()

    public actual val iceConnectionState: IceConnectionState get() = native.iceConnectionState().toCommon()

    public actual val iceGatheringState: IceGatheringState get() = native.iceGatheringState().toCommon()

    public actual val connectionState: PeerConnectionState get() = native.connectionState().toCommon()

    public actual val localDescription: SessionDescription? get() = native.localDescription?.toCommon()

    public actual val remoteDescription: SessionDescription? get() = native.remoteDescription?.toCommon()

    public actual val senders: List<RtpSender> get() = native.senders.map(::RtpSender)

    public actual val receivers: List<RtpReceiver> get() = native.receivers.map(::RtpReceiver)

    public actual val transceivers: List<RtpTransceiver>
        get() = native.transceivers.map { RtpTransceiver(it, factory) }

    public actual suspend fun createOffer(constraints: MediaConstraints): SessionDescription =
        suspendCancellableCoroutine { native.createOffer(CreateObserver(it), constraints.toNative()) }

    public actual suspend fun createAnswer(constraints: MediaConstraints): SessionDescription =
        suspendCancellableCoroutine { native.createAnswer(CreateObserver(it), constraints.toNative()) }

    public actual suspend fun setLocalDescription(description: SessionDescription): Unit =
        suspendCancellableCoroutine { native.setLocalDescription(SetObserver(it), description.toNative()) }

    public actual suspend fun setRemoteDescription(description: SessionDescription): Unit =
        suspendCancellableCoroutine { native.setRemoteDescription(SetObserver(it), description.toNative()) }

    public actual suspend fun addIceCandidate(candidate: IceCandidate): Unit = suspendCancellableCoroutine { cont ->
        native.addIceCandidate(
            candidate.toNative(),
            object : AddIceObserver {
                /** Resumes once the candidate is applied. */
                override fun onAddSuccess() = cont.resume(Unit)

                /** Fails with the native [error]. */
                override fun onAddFailure(error: String) = cont.resumeWithException(WebRtcException(error))
            },
        )
    }

    public actual fun addTrack(track: MediaStreamTrack, streamIds: List<String>): RtpSender =
        RtpSender(native.addTrack(track.native, streamIds) ?: throw WebRtcException("Failed to add track"))

    public actual fun removeTrack(sender: RtpSender): Boolean = native.removeTrack(sender.native)

    public actual fun addTransceiver(track: MediaStreamTrack, init: RtpTransceiverInit): RtpTransceiver =
        RtpTransceiver(native.addTransceiver(track.native, init.toNative()), factory)

    public actual fun addTransceiver(mediaType: MediaType, init: RtpTransceiverInit): RtpTransceiver =
        RtpTransceiver(native.addTransceiver(mediaType.toNative(), init.toNative()), factory)

    public actual fun createDataChannel(label: String, init: DataChannelInit): DataChannel =
        DataChannel(
            native.createDataChannel(label, init.toNative())
                ?: throw WebRtcException("Failed to create data channel"),
        )

    public actual suspend fun getStats(): RtcStatsReport = suspendCancellableCoroutine { cont ->
        native.getStats(RTCStatsCollectorCallback { report -> cont.resume(report.toCommon()) })
    }

    public actual fun setConfiguration(configuration: RtcConfiguration): Boolean =
        native.setConfiguration(configuration.toNative())

    public actual fun restartIce(): Unit = native.restartIce()

    public actual fun close(): Unit = native.close()

    public actual fun dispose() {
        native.dispose()
        eventChannel.close()
    }
}

/** Resumes [cont] with the created description or fails with the native error. */
private class CreateObserver(private val cont: CancellableContinuation<SessionDescription>) : SdpObserver {
    /** Delivers the created description. */
    override fun onCreateSuccess(sdp: NativeSessionDescription) = cont.resume(sdp.toCommon())

    /** Unused for create operations. */
    override fun onSetSuccess() = Unit

    /** Fails with the native [error]. */
    override fun onCreateFailure(error: String) = cont.resumeWithException(WebRtcException(error))

    /** Unused for create operations. */
    override fun onSetFailure(error: String) = Unit
}

/** Resumes [cont] once a description is applied or fails with the native error. */
private class SetObserver(private val cont: CancellableContinuation<Unit>) : SdpObserver {
    /** Unused for set operations. */
    override fun onCreateSuccess(sdp: NativeSessionDescription) = Unit

    /** Signals that the description was applied. */
    override fun onSetSuccess() = cont.resume(Unit)

    /** Unused for set operations. */
    override fun onCreateFailure(error: String) = Unit

    /** Fails with the native [error]. */
    override fun onSetFailure(error: String) = cont.resumeWithException(WebRtcException(error))
}

/** Forwards native observer callbacks to [events]. */
private class EventObserver(private val events: SendChannel<PeerConnectionEvent>) : NativePeerConnection.Observer {
    /** Forwards signaling changes. */
    override fun onSignalingChange(newState: NativePeerConnection.SignalingState) =
        emit(PeerConnectionEvent.SignalingStateChanged(newState.toCommon()))

    /** Forwards ICE connection changes. */
    override fun onIceConnectionChange(newState: NativePeerConnection.IceConnectionState) =
        emit(PeerConnectionEvent.IceConnectionStateChanged(newState.toCommon()))

    /** Forwards aggregate connection changes. */
    override fun onConnectionChange(newState: NativePeerConnection.PeerConnectionState) =
        emit(PeerConnectionEvent.ConnectionStateChanged(newState.toCommon()))

    /** Ignored; covered by ICE connection state. */
    override fun onIceConnectionReceivingChange(receiving: Boolean) = Unit

    /** Forwards ICE gathering changes. */
    override fun onIceGatheringChange(newState: NativePeerConnection.IceGatheringState) =
        emit(PeerConnectionEvent.IceGatheringStateChanged(newState.toCommon()))

    /** Forwards gathered candidates. */
    override fun onIceCandidate(candidate: NativeIceCandidate) =
        emit(PeerConnectionEvent.IceCandidateGenerated(candidate.toCommon()))

    /** Forwards removed candidates. */
    override fun onIceCandidatesRemoved(candidates: Array<out NativeIceCandidate>) =
        emit(PeerConnectionEvent.IceCandidatesRemoved(candidates.map { it.toCommon() }))

    /** Forwards remotely opened data channels. */
    override fun onDataChannel(dataChannel: NativeDataChannel) =
        emit(PeerConnectionEvent.DataChannelOpened(DataChannel(dataChannel)))

    /** Forwards renegotiation requests. */
    override fun onRenegotiationNeeded() = emit(PeerConnectionEvent.RenegotiationNeeded)

    /** Forwards remote tracks. */
    override fun onAddTrack(receiver: NativeRtpReceiver, mediaStreams: Array<out NativeMediaStream>) =
        emit(PeerConnectionEvent.TrackAdded(RtpReceiver(receiver), mediaStreams.map(::MediaStream)))

    /** Forwards removed remote tracks. */
    override fun onRemoveTrack(receiver: NativeRtpReceiver) =
        emit(PeerConnectionEvent.TrackRemoved(RtpReceiver(receiver)))

    /** Ignored; Unified Plan reports remote media through [onAddTrack]. */
    override fun onAddStream(stream: NativeMediaStream) = Unit

    /** Ignored; Unified Plan reports removed media through [onRemoveTrack]. */
    override fun onRemoveStream(stream: NativeMediaStream) = Unit

    /** Queues [event]; the channel is unbounded so this only fails after dispose. */
    private fun emit(event: PeerConnectionEvent) {
        events.trySend(event)
    }
}
