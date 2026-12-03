plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "it.silleellie.dndsync.shared"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    api(libs.kotlinx.coroutines.play.services)
    api(libs.play.services.wearable)
}
