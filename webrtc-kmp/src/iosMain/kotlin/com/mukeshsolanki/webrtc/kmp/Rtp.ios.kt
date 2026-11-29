package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.native.MSRTCPeerConnectionFactory
import com.mukeshsolanki.webrtc.native.MSRTCRtpCodecCapability
import com.mukeshsolanki.webrtc.native.MSRTCRtpReceiver
import com.mukeshsolanki.webrtc.native.MSRTCRtpSender
import com.mukeshsolanki.webrtc.native.MSRTCRtpTransceiver
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError

/** iOS implementation of [RtpSender]. */
public actual class RtpSender internal constructor(
    /** Underlying libwebrtc sender. */
    public val native: MSRTCRtpSender,
) {
    public actual val id: String get() = native.senderId

    public actual val track: MediaStreamTrack? get() = native.track?.toCommon()

    public actual fun replaceTrack(track: MediaStreamTrack?): Boolean {
        native.track = track?.native
        return true
    }

    public actual fun getParameters(): RtpParameters = native.parameters.toCommon()

    public actual fun setParameters(parameters: RtpParameters): Boolean {
        native.parameters = native.parameters.applying(parameters)
        return true
    }
}

/** iOS implementation of [RtpReceiver]. */
public actual class RtpReceiver internal constructor(
    /** Underlying libwebrtc receiver. */
    public val native: MSRTCRtpReceiver,
) {
    public actual val id: String get() = native.receiverId

    public actual val track: MediaStreamTrack? get() = native.track?.toCommon()

    public actual fun getParameters(): RtpParameters = native.parameters.toCommon()
}

/** iOS implementation of [RtpTransceiver]. */
public actual class RtpTransceiver internal constructor(
    /** Underlying libwebrtc transceiver. */
    public val native: MSRTCRtpTransceiver,
    /** Factory whose capabilities back [setCodecPreferences]. */
    private val factory: MSRTCPeerConnectionFactory,
) {
    public actual val mid: String? get() = native.mid.ifEmpty { null }

    public actual val mediaType: MediaType get() = native.mediaType.toCommon()

    public actual val sender: RtpSender get() = RtpSender(native.sender)

    public actual val receiver: RtpReceiver get() = RtpReceiver(native.receiver)

    public actual val direction: RtpTransceiverDirection get() = native.direction.toCommon()

    public actual val isStopped: Boolean get() = native.isStopped

    public actual fun setDirection(direction: RtpTransceiverDirection): Boolean = memScoped {
        val error = alloc<ObjCObjectVar<NSError?>>()
        native.setDirection(direction.toNative(), error.ptr)
        error.value == null
    }

    public actual fun setCodecPreferences(codecs: List<RtpCodecCapability>): Boolean {
        val kind = mediaType.nativeKind
        val receiverCodecs = factory.rtpReceiverCapabilitiesForKind(kind).codecs
        val senderCodecs = factory.rtpSenderCapabilitiesForKind(kind).codecs
        val available = (receiverCodecs + senderCodecs).filterIsInstance<MSRTCRtpCodecCapability>()
        return native.setCodecPreferences(codecs.resolveNative(available) { it.toCommon() }, null)
    }

    public actual fun stop(): Unit = native.stopInternal()
}
