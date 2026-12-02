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
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-2/WebRTCiOS.xcframework.zip",
            checksum: "90b9a57250d124c6d02c301feed08ef1b592e388a638b6f9aafbc736fad6fea0"
        ),
        .binaryTarget(
            name: "WebRTCKmp",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-2/WebRTCKmp.xcframework.zip",
            checksum: "fe182894bf8aedf4e06a7159042ba64ba2a4f542af59162932b9d8bab21f7f5e"
        ),
        .binaryTarget(
            name: "WebRTCiOSStatic",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-2/WebRTCiOSStatic.xcframework.zip",
            checksum: "73ab61d9751054b379d81db4658e930682035217820ac4f7551d7bc0072a1bf8"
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
