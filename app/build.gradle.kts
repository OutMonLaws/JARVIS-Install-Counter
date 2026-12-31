plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jarvis.installcounter"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jarvis.installcounter"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }

    signingConfigs {
        create("persistentDebug") {
            storeFile = rootProject.file("app/jarvis-signing.jks")
            storePassword = System.getenv("ANDROID_KEYSTORE_PASSWORD")
                ?: throw GradleException("Missing ANDROID_KEYSTORE_PASSWORD GitHub Actions secret")
            keyAlias = System.getenv("ANDROID_KEY_ALIAS")
                ?: throw GradleException("Missing ANDROID_KEY_ALIAS GitHub Actions secret")
            keyPassword = System.getenv("ANDROID_KEY_PASSWORD")
                ?: throw GradleException("Missing ANDROID_KEY_PASSWORD GitHub Actions secret")
        }
    }

    buildTypes {
        getByName("debug") {
            signingConfig = signingConfigs.getByName("persistentDebug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("org.nanohttpd:nanohttpd:2.3.1")
}
