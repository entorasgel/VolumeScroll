plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.volumescroll.app"
    compileSdk = 35

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    defaultConfig {
        applicationId = "com.volumescroll.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 24
        versionName = "1.7.5-test"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file("app/release-key.jks")
            storePassword = System.getenv("VS_KEYSTORE_PASSWORD") ?: ""
            keyAlias = System.getenv("VS_KEY_ALIAS") ?: ""
            keyPassword = System.getenv("VS_KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        getByName("release") {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
