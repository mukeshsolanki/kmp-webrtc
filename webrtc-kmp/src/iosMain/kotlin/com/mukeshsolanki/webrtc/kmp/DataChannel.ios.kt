package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCDataBuffer
import com.mukeshsolanki.webrtc.native.MSRTCDataChannel
import com.mukeshsolanki.webrtc.native.MSRTCDataChannelDelegateProtocol
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import platform.darwin.NSObject

/** iOS implementation of [DataChannel]. */
public actual class DataChannel internal constructor(
    /** Underlying libwebrtc data channel. */
    public val native: MSRTCDataChannel,
) {
    /** Backing state updated from the native delegate. */
    private val mutableState = MutableStateFlow(native.readyState.toCommon())

    /** Unbounded buffer so messages received before collection are kept. */
    private val messageChannel = Channel<DataChannelMessage>(Channel.UNLIMITED)

    /** Strong reference; the native delegate property is weak. */
    private val delegate = DataChannelDelegate(
        onState = { mutableState.value = it },
        onMessage = { messageChannel.trySend(it) },
    )

    public actual val label: String get() = native.label

    public actual val id: Int get() = native.channelId

    public actual val bufferedAmount: Long get() = native.bufferedAmount.toLong()

    public actual val state: StateFlow<DataChannelState> = mutableState.asStateFlow()

    public actual val messages: Flow<DataChannelMessage> = messageChannel.receiveAsFlow()

    init {
        native.delegate = delegate
    }

    public actual fun send(text: String): Boolean =
        native.sendData(MSRTCDataBuffer(data = text.encodeToByteArray().toNSData(), isBinary = false))

    public actual fun send(data: ByteArray): Boolean =
        native.sendData(MSRTCDataBuffer(data = data.toNSData(), isBinary = true))

    public actual fun close(): Unit = native.close()

    public actual fun dispose() {
        native.delegate = null
        messageChannel.close()
    }
}

/** Forwards native data channel callbacks to [onState] and [onMessage]. */
private class DataChannelDelegate(
    private val onState: (DataChannelState) -> Unit,
    private val onMessage: (DataChannelMessage) -> Unit,
) : NSObject(),
    MSRTCDataChannelDelegateProtocol {
    /** Publishes the new ready state. */
    override fun dataChannelDidChangeState(dataChannel: MSRTCDataChannel) = onState(dataChannel.readyState.toCommon())

    /** Copies and forwards a received message. */
    override fun dataChannel(dataChannel: MSRTCDataChannel, didReceiveMessageWithBuffer: MSRTCDataBuffer) =
        onMessage(didReceiveMessageWithBuffer.toMessage())
}
