package com.mukeshsolanki.webrtc.kmp

/** Callback events emitted by a [PeerConnection]. */
public sealed interface PeerConnectionEvent {
    /** The signaling state changed to [state]. */
    public data class SignalingStateChanged(val state: SignalingState) : PeerConnectionEvent

    /** The ICE connection state changed to [state]. */
    public data class IceConnectionStateChanged(val state: IceConnectionState) : PeerConnectionEvent

    /** The ICE gathering state changed to [state]. */
    public data class IceGatheringStateChanged(val state: IceGatheringState) : PeerConnectionEvent

    /** The aggregate connection state changed to [state]. */
    public data class ConnectionStateChanged(val state: PeerConnectionState) : PeerConnectionEvent

    /** A local ICE [candidate] was gathered and should be sent to the remote peer. */
    public data class IceCandidateGenerated(val candidate: IceCandidate) : PeerConnectionEvent

    /** Previously gathered local [candidates] were removed. */
    public data class IceCandidatesRemoved(val candidates: List<IceCandidate>) : PeerConnectionEvent

    /** A remote track arrived on [receiver], associated with [streams]. */
    public class TrackAdded(public val receiver: RtpReceiver, public val streams: List<MediaStream>) :
        PeerConnectionEvent

    /** The remote track on [receiver] was removed. */
    public class TrackRemoved(public val receiver: RtpReceiver) : PeerConnectionEvent

    /** The remote peer opened [dataChannel]. */
    public class DataChannelOpened(public val dataChannel: DataChannel) : PeerConnectionEvent

    /** Negotiation is needed, typically after adding or removing tracks. */
    public data object RenegotiationNeeded : PeerConnectionEvent
}
