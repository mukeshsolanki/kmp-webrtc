pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        // Serves native/out/android/libwebrtc.aar as com.mukeshsolanki:webrtc-android so the
        // KMP module resolves the same coordinates it publishes in its POM, without a prior publish step.
        exclusiveContent {
            forRepository {
                ivy {
                    name = "NativeAndroid"
                    url = settingsDir.resolve("native/out/android").toURI()
                    patternLayout { artifact("libwebrtc.[ext]") }
                    metadataSources { artifact() }
                }
            }
            filter { includeModule("com.mukeshsolanki", "webrtc-android") }
        }
    }
}

rootProject.name = "kmp-webrtc"

include(":webrtc-android", ":webrtc-kmp", ":webrtc-kmp-compose")
