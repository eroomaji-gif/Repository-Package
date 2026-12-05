plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// ฝัง Node.js ได้ก็ต่อเมื่อรัน setup.mjs แล้ว (มี libnode.so ใน app/libnode/bin/<abi>/)
val nodeAbis = listOf("arm64-v8a", "armeabi-v7a").filter { file("libnode/bin/$it/libnode.so").exists() }
val hasNode = nodeAbis.isNotEmpty()

android {
    namespace = "com.chang.tiklive"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.chang.tiklive"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        if (hasNode) {
            ndk { abiFilters += nodeAbis }
        }
    }

    if (hasNode) {
        externalNativeBuild {
            cmake { path = file("src/main/cpp/CMakeLists.txt") }
        }
        sourceSets["main"].jniLibs.srcDir("libnode/bin")
    }

    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
    }
    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
}
