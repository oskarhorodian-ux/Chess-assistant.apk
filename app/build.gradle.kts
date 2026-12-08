plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "app.chessassistant.free"
    compileSdk = 35

    defaultConfig {
        applicationId = "app.chessassistant.free"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    dependencies {
        implementation("com.github.bhlangonijr:chesslib:1.3.7")
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}
