import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.apple.XCFramework

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.detekt)
    `maven-publish`
}

val webrtcXcframework = rootProject.layout.projectDirectory
    .dir("native/out/ios/WebRTCiOSStatic.xcframework")

val generateWebrtcBuildVersion = tasks.register("generateWebrtcBuildVersion") {
    description = "Writes the iOS webrtcBuildVersion constants from the library version."
    val libVersion = version.toString()
    val fallbackVersion = providers.gradleProperty("webrtcBuildVersion")
    val revision = providers.gradleProperty("webrtcRevision")
    val outputDir = layout.buildDirectory.dir("generated/webrtcBuildVersion/kotlin")
    inputs.property("libVersion", libVersion)
    inputs.property("fallbackVersion", fallbackVersion)
    inputs.property("revision", revision)
    outputs.dir(outputDir)
    doLast {
        val release = Regex("""^(\d+)\.(\d+)\.(\d+)\.(\d+)-\d+$""").matchEntire(libVersion)
        val (milestone, _, commit, maint) = release?.destructured?.toList() ?: fallbackVersion.get().split('.')
        val file = outputDir.get().file("com/mukeshsolanki/webrtc/kmp/WebrtcBuildInfo.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            """
            |package com.mukeshsolanki.webrtc.kmp
            |
            |/** libwebrtc milestone branch, as Android's `webrtc_branch`. */
            |internal const val WEBRTC_BRANCH: String = "M$milestone"
            |
            |/** libwebrtc branch commit, as Android's `webrtc_commit`. */
            |internal const val WEBRTC_COMMIT: String = "$commit"
            |
            |/** libwebrtc revision hash, as Android's `webrtc_revision`. */
            |internal const val WEBRTC_REVISION: String = "${revision.get()}"
            |
            |/** Maintenance version, as Android's `maint_version`. */
            |internal const val WEBRTC_MAINT_VERSION: String = "$maint"
            |""".trimMargin(),
        )
    }
}

kotlin {
    explicitApi()

    android {
        namespace = "com.mukeshsolanki.webrtc.kmp"
        compileSdk = 37
        minSdk = 24
        compilerOptions.jvmTarget.set(JvmTarget.JVM_11)
        withHostTest {}
    }

    val xcFramework = XCFramework("WebRTCKmp")
    mapOf(iosArm64() to "ios-arm64", iosSimulatorArm64() to "ios-arm64-simulator").forEach { (target, slice) ->
        val sliceDir = webrtcXcframework.dir(slice)
        target.compilations.getByName("main").cinterops.create("WebRTCiOS") {
            includeDirs(sliceDir.dir("Headers"))
            extraOpts("-libraryPath", sliceDir.asFile.absolutePath)
        }
        target.binaries.framework {
            baseName = "WebRTCKmp"
            isStatic = true
            xcFramework.add(this)
        }
    }

    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")

    sourceSets {
        matching { it.name.startsWith("ios") }.configureEach {
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlinx.cinterop.BetaInteropApi")
        }
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
        }
        androidMain.dependencies {
            api("com.mukeshsolanki:webrtc-android:$version@aar")
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
        }
        iosMain.configure {
            kotlin.srcDir(generateWebrtcBuildVersion)
        }
        getByName("androidHostTest").dependencies {
            implementation(libs.junit4)
            implementation(libs.mockk)
            implementation(libs.robolectric)
        }
    }
}
