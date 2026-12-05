import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// ---------------------------------------------------------------------------
// Signatura de producció OPCIONAL.
// Si existeix "signing.properties" (o les variables d'entorn correspondents),
// el build de release queda signat automàticament. Si no, el release es compila
// sense signar (assembleRelease genera app-release-unsigned.apk).
// ---------------------------------------------------------------------------
val signingPropsFile: File = rootProject.file("signing.properties")
val signingProps = Properties().apply {
    if (signingPropsFile.exists()) {
        signingPropsFile.inputStream().use { load(it) }
    }
}
fun signingValue(key: String): String? =
    signingProps.getProperty(key) ?: System.getenv(key)

val hasKeystore: Boolean =
    signingValue("STORE_FILE") != null &&
        signingValue("STORE_PASSWORD") != null &&
        signingValue("KEY_ALIAS") != null &&
        signingValue("KEY_PASSWORD") != null

android {
    namespace = "com.share2speech"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.share2speech"
        minSdk = 24
        targetSdk = 35
        versionCode = 3
        versionName = "2.0.0"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        if (hasKeystore) {
            create("releaseConfig") {
                storeFile = rootProject.file(signingValue("STORE_FILE")!!)
                storePassword = signingValue("STORE_PASSWORD")
                keyAlias = signingValue("KEY_ALIAS")
                keyPassword = signingValue("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasKeystore) {
                signingConfig = signingConfigs.getByName("releaseConfig")
            }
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
        // Sense ViewBinding/Compose: la UI usa findViewById per minimitzar dependències
        // i perquè el projecte compili sense passos addicionals de generació de codi.
        buildConfig = false
    }

    packaging {
        resources.excludes += setOf(
            "META-INF/AL2.0",
            "META-INF/LGPL2.1"
        )
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    // RCP (speech-to-text al dispositiu): JNA es porta dins del propi AAR de Vosk.
    implementation(libs.vosk.android)

    testImplementation(libs.junit)
}
