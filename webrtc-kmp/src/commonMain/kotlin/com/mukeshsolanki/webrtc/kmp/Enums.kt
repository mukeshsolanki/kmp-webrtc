package com.mukeshsolanki.webrtc.kmp

/** Kind of media carried by a track, transceiver or codec. */
public enum class MediaType { Audio, Video }

/** Type of an SDP session description. */
public enum class SessionDescriptionType { Offer, PrAnswer, Answer, Rollback }

/** Signaling state of a peer connection. */
public enum class SignalingState {
    Stable,
    HaveLocalOffer,
    HaveLocalPrAnswer,
    HaveRemoteOffer,
    HaveRemotePrAnswer,
    Closed,
}

/** ICE connection state of a peer connection. */
public enum class IceConnectionState { New, Checking, Connected, Completed, Failed, Disconnected, Closed }

/** ICE gathering state of a peer connection. */
public enum class IceGatheringState { New, Gathering, Complete }

/** Aggregate connection state of a peer connection. */
public enum class PeerConnectionState { New, Connecting, Connected, Disconnected, Failed, Closed }

/** Ready state of a data channel. */
public enum class DataChannelState { Connecting, Open, Closing, Closed }

/** Ready state of a media stream track. */
public enum class MediaStreamTrackState { Live, Ended }

/** Direction of an RTP transceiver. */
public enum class RtpTransceiverDirection { SendRecv, SendOnly, RecvOnly, Inactive, Stopped }

/** Which ICE candidates may be used. */
public enum class IceTransportPolicy { None, Relay, NoHost, All }

/** How media is bundled onto transports. */
public enum class BundlePolicy { Balanced, MaxBundle, MaxCompat }

/** Whether RTCP is multiplexed with RTP. */
public enum class RtcpMuxPolicy { Negotiate, Require }

/** Whether ICE gathering continues after the initial pass. */
public enum class ContinualGatheringPolicy { GatherOnce, GatherContinually }

/** Proxy protocol used to reach TURN servers. */
public enum class ProxyType { Https, Socks5 }

/** Camera lens direction. */
public enum class CameraFacing { Front, Back }

/** How video frames are scaled inside a renderer. */
public enum class VideoScaling { Fit, Fill }

/**
 * Video codec factory selection. [Default] uses hardware codecs (including H.265) with software fallback,
 * [Hardware] uses hardware codecs only (same as [Default] on iOS), [Simulcast] enables simulcast-capable encoding.
 */
public enum class VideoCodecFactoryType { Default, Hardware, Simulcast }
