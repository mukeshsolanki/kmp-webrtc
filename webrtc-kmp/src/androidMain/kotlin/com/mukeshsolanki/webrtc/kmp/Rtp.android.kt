package com.mukeshsolanki.webrtc.kmp

import com.mukeshsolanki.webrtc.PeerConnectionFactory as NativePeerConnectionFactory
import com.mukeshsolanki.webrtc.RtpReceiver as NativeRtpReceiver
import com.mukeshsolanki.webrtc.RtpSender as NativeRtpSender
import com.mukeshsolanki.webrtc.RtpTransceiver as NativeRtpTransceiver

/** Android implementation of [RtpSender]. */
public actual class RtpSender internal constructor(
    /** Underlying libwebrtc sender. */
    public val native: NativeRtpSender,
) {
    public actual val id: String get() = native.id()

    public actual val track: MediaStreamTrack? get() = native.track()?.toCommon()

    public actual fun replaceTrack(track: MediaStreamTrack?): Boolean = native.setTrack(track?.native, false)

    public actual fun getParameters(): RtpParameters = native.parameters.toCommon()

    public actual fun setParameters(parameters: RtpParameters): Boolean =
        native.setParameters(native.parameters.applying(parameters))
}

/** Android implementation of [RtpReceiver]. */
public actual class RtpReceiver internal constructor(
    /** Underlying libwebrtc receiver. */
    public val native: NativeRtpReceiver,
) {
    public actual val id: String get() = native.id()

    public actual val track: MediaStreamTrack? get() = native.track()?.toCommon()

    public actual fun getParameters(): RtpParameters = native.parameters.toCommon()
}

/** Android implementation of [RtpTransceiver]. */
public actual class RtpTransceiver internal constructor(
    /** Underlying libwebrtc transceiver. */
    public val native: NativeRtpTransceiver,
    /** Factory whose capabilities back [setCodecPreferences]. */
    private val factory: NativePeerConnectionFactory,
) {
    public actual val mid: String? get() = native.mid

    public actual val mediaType: MediaType get() = native.mediaType.toCommon()

    public actual val sender: RtpSender get() = RtpSender(native.sender)

    public actual val receiver: RtpReceiver get() = RtpReceiver(native.receiver)

    public actual val direction: RtpTransceiverDirection get() = native.direction.toCommon()

    public actual val isStopped: Boolean get() = native.isStopped

    public actual fun setDirection(direction: RtpTransceiverDirection): Boolean =
        native.setDirection(direction.toNative())

    public actual fun setCodecPreferences(codecs: List<RtpCodecCapability>): Boolean {
        val type = native.mediaType
        val available = factory.getRtpReceiverCapabilities(type).codecs + factory.getRtpSenderCapabilities(type).codecs
        return native.setCodecPreferences(codecs.resolveNative(available) { it.toCommon() }).isSuccess
    }

    public actual fun stop(): Unit = native.stopStandard()
}
