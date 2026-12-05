plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.initindia.ghostscroll"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.initindia.ghostscroll"
        minSdk = 26
        targetSdk = 35
        versionCode = 2
        versionName = "0.2.0"
    }

    // Direct-download APKs are signed with Ghost Scroll's own private key, given to the build as
    // GitHub secrets (GS_KEYSTORE / GS_KEYSTORE_PASSWORD). Without them the release build is
    // unsigned, which is what F-Droid expects (F-Droid signs with its own key).
    val gsKeystore = System.getenv("GS_KEYSTORE")
    val gsPassword = System.getenv("GS_KEYSTORE_PASSWORD")
    signingConfigs {
        if (gsKeystore != null && gsPassword != null) {
            create("sideload") {
                storeFile = file(gsKeystore)
                storePassword = gsPassword
                keyAlias = "ghostscroll"
                keyPassword = gsPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (gsKeystore != null && gsPassword != null) signingConfig = signingConfigs.getByName("sideload")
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
        buildConfig = true
    }

    // F-Droid: don't embed Google's encrypted dependency-info block in the APK
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
}
