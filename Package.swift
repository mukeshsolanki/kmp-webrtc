// swift-tools-version: 5.9
import PackageDescription

let package = Package(
    name: "KmpWebRTC",
    platforms: [.iOS(.v15)],
    products: [
        .library(name: "WebRTCiOS", targets: ["WebRTCiOS"]),
        .library(name: "WebRTCKmp", targets: ["WebRTCKmpSupport"]),
    ],
    targets: [
        .binaryTarget(
            name: "WebRTCiOS",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-1/WebRTCiOS.xcframework.zip",
            checksum: "52bdc245f3033ecbc68eb4c759e33dc8c6d80a2a4838bbba4a7850c4f345a166"
        ),
        .binaryTarget(
            name: "WebRTCKmp",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-1/WebRTCKmp.xcframework.zip",
            checksum: "bf5a85bf519287cf605cb2d35b0ec9fa26f145e036c699cbe88bdbf2c0cd117b"
        ),
        .binaryTarget(
            name: "WebRTCiOSStatic",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-1/WebRTCiOSStatic.xcframework.zip",
            checksum: "f5abaf4877d9364a353caad54d52e890a216d0e3ed81a05f4305ec7b2ed156f6"
        ),
        .target(
            name: "WebRTCKmpSupport",
            dependencies: ["WebRTCKmp", "WebRTCiOSStatic"],
            path: "Sources/WebRTCKmpSupport",
            linkerSettings: [
                .linkedFramework("AVFoundation"),
                .linkedFramework("AudioToolbox"),
                .linkedFramework("CoreAudio"),
                .linkedFramework("CoreMedia"),
                .linkedFramework("CoreVideo"),
                .linkedFramework("VideoToolbox"),
                .linkedFramework("Metal"),
                .linkedFramework("MetalKit"),
                .linkedFramework("Network"),
                .linkedFramework("UIKit"),
                .linkedFramework("CoreGraphics"),
                .linkedFramework("QuartzCore"),
                .linkedFramework("GLKit"),
                .linkedLibrary("c++"),
            ]
        ),
    ]
)
