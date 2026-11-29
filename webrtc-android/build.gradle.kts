plugins {
    `maven-publish`
}

publishing {
    publications {
        create<MavenPublication>("release") {
            artifactId = "webrtc-android"
            artifact(rootProject.file("native/out/android/libwebrtc.aar")) {
                extension = "aar"
            }
            pom {
                name.set("webrtc-android")
                description.set("libwebrtc for Android with H.265 and AAC (package com.mukeshsolanki.webrtc)")
                packaging = "aar"
            }
        }
    }
}
