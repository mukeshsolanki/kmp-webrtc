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
    }
}
