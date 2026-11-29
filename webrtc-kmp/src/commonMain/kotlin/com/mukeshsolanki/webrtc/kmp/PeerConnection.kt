package com.mukeshsolanki.webrtc.kmp

import kotlinx.coroutines.flow.Flow

/** A connection to a remote peer. Create with [PeerConnectionFactory.createPeerConnection]. */
public expect class PeerConnection {
    /** Observer callbacks, buffered from creation so none are lost; collect from a single collector. */
    public val events: Flow<PeerConnectionEvent>

    /** Current signaling state. */
    public val signalingState: SignalingState

    /** Current ICE connection state. */
    public val iceConnectionState: IceConnectionState

    /** Current ICE gathering state. */
    public val iceGatheringState: IceGatheringState

    /** Current aggregate connection state. */
    public val connectionState: PeerConnectionState

    /** Applied local description, if any. */
    public val localDescription: SessionDescription?

    /** Applied remote description, if any. */
    public val remoteDescription: SessionDescription?

    /** All senders. */
    public val senders: List<RtpSender>

    /** All receivers. */
    public val receivers: List<RtpReceiver>

    /** All transceivers. */
    public val transceivers: List<RtpTransceiver>

    /** Creates an SDP offer. */
    public suspend fun createOffer(constraints: MediaConstraints = MediaConstraints()): SessionDescription

    /** Creates an SDP answer to the applied remote offer. */
    public suspend fun createAnswer(constraints: MediaConstraints = MediaConstraints()): SessionDescription

    /** Applies [description] locally. */
    public suspend fun setLocalDescription(description: SessionDescription)

    /** Applies the remote [description]. */
    public suspend fun setRemoteDescription(description: SessionDescription)

    /** Adds a remote ICE [candidate]. */
    public suspend fun addIceCandidate(candidate: IceCandidate)

    /** Adds [track] for sending, associated with [streamIds]. */
    public fun addTrack(track: MediaStreamTrack, streamIds: List<String> = emptyList()): RtpSender

    /** Stops sending the track of [sender]; returns true on success. */
    public fun removeTrack(sender: RtpSender): Boolean

    /** Adds a transceiver sending [track]. */
    public fun addTransceiver(track: MediaStreamTrack, init: RtpTransceiverInit = RtpTransceiverInit()): RtpTransceiver

    /** Adds a transceiver of [mediaType] without a track. */
    public fun addTransceiver(mediaType: MediaType, init: RtpTransceiverInit = RtpTransceiverInit()): RtpTransceiver

    /** Creates a data channel labelled [label]. */
    public fun createDataChannel(label: String, init: DataChannelInit = DataChannelInit()): DataChannel

    /** Collects a standard stats report. */
    public suspend fun getStats(): RtcStatsReport

    /** Updates the ICE configuration; returns true on success. */
    public fun setConfiguration(configuration: RtcConfiguration): Boolean

    /** Triggers an ICE restart on the next offer. */
    public fun restartIce()

    /** Closes the connection. */
    public fun close()

    /** Closes the connection, completes [events] and releases native resources. */
    public fun dispose()
}
