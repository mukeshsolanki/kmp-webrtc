package com.mukeshsolanki.webrtc.kmp

/** Sends one track to the remote peer. */
public expect class RtpSender {
    /** Sender id. */
    public val id: String

    /** Track being sent, if any. */
    public val track: MediaStreamTrack?

    /** Replaces the sent track without renegotiation; returns true on success. */
    public fun replaceTrack(track: MediaStreamTrack?): Boolean

    /** Current send parameters. */
    public fun getParameters(): RtpParameters

    /** Applies [parameters] encodings (matched by rid, then position); returns true on success. */
    public fun setParameters(parameters: RtpParameters): Boolean
}

/** Receives one track from the remote peer. */
public expect class RtpReceiver {
    /** Receiver id. */
    public val id: String

    /** Track being received, if any. */
    public val track: MediaStreamTrack?

    /** Current receive parameters. */
    public fun getParameters(): RtpParameters
}

/** A paired sender and receiver sharing an m-line. */
public expect class RtpTransceiver {
    /** Negotiated media id, null before negotiation. */
    public val mid: String?

    /** Audio or video. */
    public val mediaType: MediaType

    /** The sending half. */
    public val sender: RtpSender

    /** The receiving half. */
    public val receiver: RtpReceiver

    /** Preferred direction. */
    public val direction: RtpTransceiverDirection

    /** Whether the transceiver is stopped. */
    public val isStopped: Boolean

    /** Changes the preferred direction; returns true on success. */
    public fun setDirection(direction: RtpTransceiverDirection): Boolean

    /** Restricts and orders negotiated codecs, e.g. with [RtpCapabilities.preferring]; returns true on success. */
    public fun setCodecPreferences(codecs: List<RtpCodecCapability>): Boolean

    /** Stops the transceiver. */
    public fun stop()
}
