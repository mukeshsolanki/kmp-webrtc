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
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-3/WebRTCiOS.xcframework.zip",
            checksum: "e3cd76cbb313aba2f271c96b20f31b56e59978a3ef5c9db340ff0642457dbd8e"
        ),
        .binaryTarget(
            name: "WebRTCKmp",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-3/WebRTCKmp.xcframework.zip",
            checksum: "a793f36034d71878628db7518e5874f31f2b12fff0104437ff5dccab0f2a1965"
        ),
        .binaryTarget(
            name: "WebRTCiOSStatic",
            url: "https://github.com/mukeshsolanki/kmp-webrtc/releases/download/158.8127.1.0-3/WebRTCiOSStatic.xcframework.zip",
            checksum: "edfbc2491de70e2917e563517fddb5254f74fb8371e9686ecab6c47e922623f6"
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
