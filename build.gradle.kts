import com.android.build.api.dsl.ApplicationExtension
import java.io.StringReader
import java.util.Properties

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
}

val signingProperties = Properties().apply {
    providers.fileContents(layout.projectDirectory.file("signing.properties"))
        .asText
        .orNull
        ?.let { load(StringReader(it)) }
}

fun signingValue(key: String): String? =
    signingProperties.getProperty(key)?.takeIf { it.isNotBlank() }

val keystorePath = signingValue("storeFile")
val keystorePassword = signingValue("storePassword")
val keystoreAlias = signingValue("keyAlias")
val keystoreKeyPassword = signingValue("keyPassword")

val signingValues = listOf(keystorePath, keystorePassword, keystoreAlias, keystoreKeyPassword)
val hasSigningConfig = signingValues.all { it != null }
if (!hasSigningConfig && signingValues.any { it != null }) {
    error(
        "Incomplete signing configuration in signing.properties: " +
            "storeFile, storePassword, keyAlias, and keyPassword must all be set.",
    )
}

val customKeystoreFile = keystorePath?.let { rootProject.file(it) }

subprojects {
    plugins.withId("com.android.application") {
        extensions.configure<ApplicationExtension> {
            namespace = "com.topjohnwu.dndsync"
            compileSdk {
                version = release(37) {
                    minorApiLevel = 1
                }
            }

            defaultConfig {
                applicationId = "com.topjohnwu.dndsync"
                minSdk = 30
                // Android 15 / Wear OS 6 (API 35+) restricts NotificationManager.setInterruptionFilter()
                // to an app-owned implicit AutomaticZenRule, preventing bidirectional sync from turning
                // off manually enabled global DND. Keep targetSdk at 34 for full bidirectional DND sync.
                @Suppress("ExpiredTargetSdkVersion", "OldTargetApi")
                targetSdk = 34
                versionCode = 6
                versionName = "4.0"
            }

            if (hasSigningConfig) {
                signingConfigs {
                    create("custom") {
                        storeFile = customKeystoreFile
                        storePassword = keystorePassword
                        keyAlias = keystoreAlias
                        keyPassword = keystoreKeyPassword
                    }
                }
            }

            buildTypes {
                val activeSigningConfig = signingConfigs.findByName("custom")
                    ?: signingConfigs.getByName("debug")
                getByName("debug") {
                    signingConfig = activeSigningConfig
                }
                getByName("release") {
                    signingConfig = activeSigningConfig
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
    }
}
