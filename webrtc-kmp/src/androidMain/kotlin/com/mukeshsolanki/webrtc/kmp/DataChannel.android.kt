package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.DataChannel as NativeDataChannel
import java.nio.ByteBuffer
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** Android implementation of [DataChannel]. */
public actual class DataChannel internal constructor(
    /** Underlying libwebrtc data channel. */
    public val native: NativeDataChannel,
) {
    /** Backing state updated from the native observer. */
    private val mutableState = MutableStateFlow(native.state().toCommon())

    /** Unbounded buffer so messages received before collection are kept. */
    private val messageChannel = Channel<DataChannelMessage>(Channel.UNLIMITED)

    public actual val label: String get() = native.label()

    public actual val id: Int get() = native.id()

    public actual val bufferedAmount: Long get() = native.bufferedAmount()

    public actual val state: StateFlow<DataChannelState> = mutableState.asStateFlow()

    public actual val messages: Flow<DataChannelMessage> = messageChannel.receiveAsFlow()

    init {
        native.registerObserver(
            object : NativeDataChannel.Observer {
                /** Ignored; read [bufferedAmount] instead. */
                override fun onBufferedAmountChange(previousAmount: Long) = Unit

                /** Publishes the new ready state. */
                override fun onStateChange() {
                    mutableState.value = native.state().toCommon()
                }

                /** Copies and queues the message before the native buffer is freed. */
                override fun onMessage(buffer: NativeDataChannel.Buffer) {
                    messageChannel.trySend(buffer.toMessage())
                }
            },
        )
    }

    public actual fun send(text: String): Boolean = sendBuffer(text.encodeToByteArray(), binary = false)

    public actual fun send(data: ByteArray): Boolean = sendBuffer(data, binary = true)

    public actual fun close(): Unit = native.close()

    public actual fun dispose() {
        native.unregisterObserver()
        native.dispose()
        messageChannel.close()
    }

    /** Sends [data] flagged as text or [binary]. */
    private fun sendBuffer(data: ByteArray, binary: Boolean): Boolean =
        native.send(NativeDataChannel.Buffer(ByteBuffer.wrap(data), binary))
}
