# kmp-webrtc

A WebRTC build with **H.265 (HEVC)** and **AAC** for Android and iOS, available as:

| Artifact | For | Coordinates |
|---|---|---|
| Android AAR | Android apps | `com.mukeshsolanki:webrtc-android` |
| iOS framework | Swift / ObjC apps | SPM product `WebRTCiOS` |
| Kotlin Multiplatform | KMP projects | `com.mukeshsolanki:webrtc-kmp`, `com.mukeshsolanki:webrtc-kmp-compose` |
| KMP API for Swift | Swift apps using the Kotlin API | SPM product `WebRTCKmp` |

Every artifact is renamed so it can live next to another WebRTC in the same app:
- **Android:** the Java package is `com.mukeshsolanki.webrtc` and the native library is `libjingle_peerconnection_s1.so`.
- **iOS:** classes are prefixed `MSRTC`, and the static library exposes no C++ symbols.

Based on [shiguredo-webrtc-build/webrtc-build](https://github.com/shiguredo-webrtc-build/webrtc-build). The version is the upstream tag plus a revision, for example `158.8127.1.0-1`.

## Install

### Gradle (Android or KMP)
Artifacts are served from a Maven repository on GitHub Pages; no token is needed.

```kotlin
repositories {
    maven("https://mukeshsolanki.github.io/kmp-webrtc")
}

// Android only
implementation("com.mukeshsolanki:webrtc-android:<version>")

// Kotlin Multiplatform (commonMain)
implementation("com.mukeshsolanki:webrtc-kmp:<version>")
implementation("com.mukeshsolanki:webrtc-kmp-compose:<version>") // optional VideoView
```

The KMP iOS targets carry the native library inside the klib, so nothing else needs to be added in Xcode.

### Swift Package Manager
Add `https://github.com/mukeshsolanki/kmp-webrtc` and pick **one** product:
- `WebRTCiOS`: the native ObjC API (`MSRTCPeerConnectionFactory`, ...).
- `WebRTCKmp`: the Kotlin API compiled for Swift.

Both products contain WebRTC, so don't add both.

## Usage (KMP)

```kotlin
// Android: call once, for example in Application.onCreate
WebRtc.initialize(context)

val factory = PeerConnectionFactory()
val pc = factory.createPeerConnection(
    RtcConfiguration(iceServers = listOf(IceServer(urls = listOf("stun:stun.l.google.com:19302"))))
)

val video = factory.getRtpSenderCapabilities(MediaType.Video)
val h265 = video.codecs.filter { it.mimeType.endsWith("H265", ignoreCase = true) }

val offer = pc.createOffer()
pc.setLocalDescription(offer)
pc.events.collect { event -> /* ICE candidates, tracks, state changes */ }
```

```kotlin
@Composable
fun Remote(track: VideoTrack) = VideoView(track, Modifier.fillMaxSize())
```

AAC is negotiated as `mpeg4-generic`. H.265 uses the hardware encoder and decoder (MediaCodec on Android, VideoToolbox on iOS).

### Platform setup and hooks

On iOS, `PeerConnectionFactory` sets up WebRTC itself. Call `WebRtc.initialize(fieldTrials)` first only to pass field trials. Only the first call counts, and the string uses the Android `Name/Value/` format.

To replace a default, use the platform constructors. Android also needs `WebRtc.initialize(context)` first.

```kotlin
// Android: your own audio device module, then any libwebrtc builder change, applied after the defaults
val factory = PeerConnectionFactory(options, audioDeviceModule = myAdm) { builder ->
    builder.setVideoEncoderFactory(myEncoderFactory)
}
```

```kotlin
// iOS: null keeps the default for that piece
val factory = PeerConnectionFactory(
    options,
    encoderFactory = myEncoderFactory,
    decoderFactory = null,
    audioDeviceModule = myAudioDeviceModule,
)
```

`pauseAudioRecording()`, `resumeAudioRecording()` and, on Android, `dispose()` act on the audio device module you pass. On iOS, `webrtcBuildVersion` comes from the library version, and the revision comes from `webrtcRevision` in `gradle.properties`.

## Building

The Android `classes.jar` targets Java 17 bytecode (`native/scripts/java17_android.sh` lowers Chromium's `--release 25`), so JDK 17+ host tests and AGP 8+ consumers can load it; `build-android.yml` fails the build if any class is newer.

Everything is built and published by one workflow, **Release** (Actions → Release → Run workflow), with the upstream tag and our revision as inputs. It runs the first three reusable workflows below, which can't be started on their own:

| Workflow | Output |
|---|---|
| `build-android.yml` | `webrtc-android` artifact (arm64-v8a, armeabi-v7a, x86_64) |
| `build-ios.yml` | `webrtc-ios` artifact (dynamic and static xcframeworks, device + simulator arm64) |
| `build-kmp.yml` | Lints, tests and assembles the Kotlin modules from the two artifacts above |
| `check.yml` | Runs on every push and pull request: downloads release `158.8127.1.0-1`'s static xcframework and Android AAR into `native/out/`, then lints, tests and assembles like `build-kmp.yml` |

Release then publishes the Maven repository to the `gh-pages` branch, updates `Package.swift`, tags the version and creates the GitHub Release.

To build the Kotlin modules locally:
1. Download a native build.
2. Put `libwebrtc.aar` in `native/out/android/`.
3. Unzip `WebRTCiOSStatic.xcframework.zip` into `native/out/ios/`.
4. Run `./gradlew build`.

To build the native libraries yourself:
1. Clone `webrtc-build` at the wanted tag.
2. Run `native/setup.sh <checkout>`.
3. Run `python3 run.py build android_sdk` (Linux x86_64) or `python3 run.py build ios_sdk` (macOS).
4. For iOS, also run `native/scripts/package_ios.sh <source>/webrtc/src <out>`.

To check the iOS packaging script without building WebRTC, run `native/scripts/test_package_ios.sh` on a Mac (a few seconds).

## License
WebRTC is BSD-3-Clause; bundled third-party licenses (including FFmpeg, LGPL) ship with each artifact.
