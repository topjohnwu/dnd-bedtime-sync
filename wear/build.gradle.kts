plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "it.silleellie.dndsync"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "it.silleellie.dndsync"
        minSdk = 30
        // Android 15 / Wear OS 6 (API 35+) restricts NotificationManager.setInterruptionFilter()
        // to an app-owned implicit AutomaticZenRule, preventing Phone -> Watch from turning off
        // manually enabled global DND. Keep targetSdk at 34 for full bidirectional DND sync.
        @Suppress("ExpiredTargetSdkVersion", "OldTargetApi")
        targetSdk = 34
        versionCode = 5
        versionName = "3.2"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    implementation(project(":common"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)

    implementation(libs.androidx.wear.compose.foundation)
    implementation(libs.androidx.wear.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)

    implementation(libs.kotlinx.coroutines.play.services)
    implementation(libs.play.services.wearable)
}
