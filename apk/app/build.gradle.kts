plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.askpico.pico"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.askpico.pico"
        minSdk = 26
        targetSdk = 36
        // Phones are ARM; x86/x86_64 only serve emulators and cost ~35 MB of ML Kit JNI.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        versionCode = 1
        versionName = "1.0.0-beta.1"
    }

    buildTypes {
        debug {
            // Local test login is compiled in only for debug builds (see data/MockRepository.kt).
            buildConfigField("Boolean", "TEST_LOGIN", "true")
            // Mock backend switch: demo data works offline when the server is unreachable.
            // Build a live-backend debug APK with ./gradlew assembleDebug -PUSE_MOCK_BACKEND=false.
            val useMockBackend = (project.findProperty("USE_MOCK_BACKEND") as? String)?.toBoolean() ?: true
            buildConfigField("Boolean", "USE_MOCK_BACKEND", useMockBackend.toString())
            buildConfigField("String", "API_BASE_URL", "\"https://api.askpico.app\"")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            buildConfigField("Boolean", "TEST_LOGIN", "false")
            buildConfigField("Boolean", "USE_MOCK_BACKEND", "false")
            buildConfigField("String", "API_BASE_URL", "\"https://api.askpico.app\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += setOf("META-INF/DEPENDENCIES", "META-INF/LICENSE", "META-INF/LICENSE.txt", "META-INF/INDEX.LIST")
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.core:core-splashscreen:1.0.1")
    // Needed for the supported per-app language API on Android versions below 13.
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    // Needed for the outlined line icons in the design (Phase 2). Only new library in this phase.
    implementation("androidx.compose.material:material-icons-extended")
    // Chat thumbnails and QR/tool result images.
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.navigation:navigation-compose:2.8.2")

    // Networking: OkHttp for REST + hand-rolled SSE streaming of generation responses.
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    // JSON parsing of API payloads.
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    // Chat cache (conversation list + last transcripts) for the offline banner.
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")
    // On-device display translation of chat messages (never blocks voice).
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    // Bridges Google Tasks to coroutines for ML Kit translation calls.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    // Play Billing for Go/Pro subscriptions.
    implementation("com.android.billingclient:billing-ktx:7.1.1")
    // QR generation (ZXing core is Apache-2.0, no camera/scanning code included).
    implementation("com.google.zxing:core:3.5.3")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.8.1")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
