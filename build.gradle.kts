plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.android.kmp.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.compose.multiplatform) apply false
    alias(libs.plugins.detekt) apply false
}

subprojects {
    group = "com.mukeshsolanki"
    version = providers.gradleProperty("libVersion").getOrElse("0.0.0-SNAPSHOT")

    pluginManager.withPlugin("maven-publish") {
        configure<PublishingExtension> {
            providers.gradleProperty("releaseRepoDir").orNull?.let { dir ->
                repositories.maven {
                    name = "Release"
                    url = uri(dir)
                }
            }
            publications.withType<MavenPublication>().configureEach {
                pom {
                    url.set("https://github.com/mukeshsolanki/kmp-webrtc")
                    licenses {
                        license {
                            name.set("BSD-3-Clause")
                            url.set("https://webrtc.googlesource.com/src/+/main/LICENSE")
                            comments.set("WebRTC-derived binaries")
                        }
                    }
                    scm {
                        url.set("https://github.com/mukeshsolanki/kmp-webrtc")
                    }
                }
            }
        }
    }

    pluginManager.withPlugin("dev.detekt") {
        configure<dev.detekt.gradle.extensions.DetektExtension> {
            buildUponDefaultConfig.set(true)
            config.setFrom(rootProject.file("config/detekt/detekt.yml"))
            source.setFrom(
                "src/commonMain/kotlin",
                "src/commonTest/kotlin",
                "src/androidMain/kotlin",
                "src/iosMain/kotlin",
                "src/iosTest/kotlin",
            )
        }
        tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
            exclude("**/generated/**")
        }
    }
}
