plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// La firma de lanzamiento solo se activa cuando existen estas variables (ver .github/workflows/release-aab.yml)
val ksPath: String? = System.getenv("KEYSTORE_PATH")

android {
    // IMPORTANTE: cambia este identificador por uno tuyo ANTES de subir a Play Store (no se puede cambiar después).
    namespace = "com.aso.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.aso.app"
        minSdk = 26
        targetSdk = 36
        versionCode = 2
        versionName = "0.3.0"
    }

    signingConfigs {
        if (ksPath != null) {
            create("release") {
                storeFile = file(ksPath)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (ksPath != null) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
}
