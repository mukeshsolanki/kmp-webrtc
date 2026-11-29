package com.mukeshsolanki.webrtc.kmp

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** A bidirectional SCTP data channel. */
public expect class DataChannel {
    /** Channel label. */
    public val label: String

    /** Negotiated channel id. */
    public val id: Int

    /** Bytes queued but not yet sent. */
    public val bufferedAmount: Long

    /** Current and future ready states. */
    public val state: StateFlow<DataChannelState>

    /** Received messages, buffered from creation; collect from a single collector. */
    public val messages: Flow<DataChannelMessage>

    /** Sends a text message; returns true when queued. */
    public fun send(text: String): Boolean

    /** Sends a binary message; returns true when queued. */
    public fun send(data: ByteArray): Boolean

    /** Closes the channel. */
    public fun close()

    /** Completes [messages] and releases native resources. */
    public fun dispose()
}
