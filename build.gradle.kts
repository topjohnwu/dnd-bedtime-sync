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
                }
            }
        }
    }
}
