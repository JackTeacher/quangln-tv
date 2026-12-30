import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.quangln.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.quangln.tv"
        minSdk = 26
        targetSdk = 35
        versionCode = 47
        versionName = "4.8.1"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    flavorDimensions += "platform"
    productFlavors {
        create("mobile") {
            dimension = "platform"
            versionNameSuffix = "-mobile"
            buildConfigField("Boolean", "IS_TV_FLAVOR", "false")
        }
        create("tv") {
            dimension = "platform"
            versionNameSuffix = "-tv"
            buildConfigField("Boolean", "IS_TV_FLAVOR", "true")
        }
    }

    signingConfigs {
        val localKeystoreProps = Properties().apply {
            val propsFile = rootProject.file("keystore.properties")
            if (propsFile.exists()) {
                propsFile.inputStream().use { stream -> load(stream) }
            }
        }
        val keystorePath = System.getenv("ANDROID_KEYSTORE_PATH")?.takeIf { it.isNotBlank() }
            ?: localKeystoreProps.getProperty("storeFile")?.takeIf { it.isNotBlank() }
            ?: "release.keystore"
        val keystoreFile = file(keystorePath)
        val storePasswordVal = System.getenv("ANDROID_KEYSTORE_PASSWORD").orEmpty()
            .ifBlank { localKeystoreProps.getProperty("storePassword").orEmpty() }
        val keyAliasVal = System.getenv("ANDROID_KEY_ALIAS").orEmpty()
            .ifBlank { localKeystoreProps.getProperty("keyAlias").orEmpty() }
        val keyPasswordVal = System.getenv("ANDROID_KEY_PASSWORD").orEmpty()
            .ifBlank { localKeystoreProps.getProperty("keyPassword").orEmpty() }
            .ifBlank { storePasswordVal }
        if (keystoreFile.exists() && storePasswordVal.isNotBlank() && keyAliasVal.isNotBlank()) {
            create("release") {
                storeFile = keystoreFile
                storePassword = storePasswordVal
                keyAlias = keyAliasVal
                keyPassword = keyPasswordVal
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    kotlinOptions {
        jvmTarget = "21"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-text-google-fonts")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    // Android TV 10-foot UI (scoped strictly to the TV flavor)
    "tvImplementation"("androidx.tv:tv-material:1.0.0")

    // Mobile CameraX QR Scanner (scoped strictly to the Mobile flavor)
    "mobileImplementation"("androidx.camera:camera-core:1.4.1")
    "mobileImplementation"("androidx.camera:camera-camera2:1.4.1")
    "mobileImplementation"("androidx.camera:camera-lifecycle:1.4.1")
    "mobileImplementation"("androidx.camera:camera-view:1.4.1")

    // Media3 ExoPlayer (Strictly androidx.media3, zero legacy exoplayer2)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-effect:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-common:1.5.1")

    // YouTube Live Fallback Player
    implementation("com.pierfrancescosoffritti.androidyoutubeplayer:core:12.1.1")

    // Networking, JSON Serialization, QR & Preferences
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("io.coil-kt:coil-svg:2.7.0")
    implementation("com.google.zxing:core:3.5.3")

    // Deep Festive 2027 UI (Lottie, Konfetti physics, Haze frosted glass)
    implementation("com.airbnb.android:lottie-compose:6.6.7")
    implementation("nl.dionsegijn:konfetti-compose:2.0.5")
    implementation("dev.chrisbanes.haze:haze:1.1.1")

    // Zero-API-Key On-Device Vietsub AI (Silero VAD + SenseVoice ONNX + ML Kit Offline Translate & Multi-Script Hardsub OCR)
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.20.0")
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-chinese:16.0.1")
    implementation("com.google.mlkit:text-recognition-japanese:16.0.1")
    implementation("com.google.mlkit:text-recognition-korean:16.0.1")

    testImplementation("junit:junit:4.13.2")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
