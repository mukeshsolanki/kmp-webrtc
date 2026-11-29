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
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/0.0.0/WebRTCiOS.xcframework.zip",
            checksum: "0000000000000000000000000000000000000000000000000000000000000000"
        ),
        .binaryTarget(
            name: "WebRTCKmp",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/0.0.0/WebRTCKmp.xcframework.zip",
            checksum: "0000000000000000000000000000000000000000000000000000000000000000"
        ),
        .binaryTarget(
            name: "WebRTCiOSStatic",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/0.0.0/WebRTCiOSStatic.xcframework.zip",
            checksum: "0000000000000000000000000000000000000000000000000000000000000000"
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
