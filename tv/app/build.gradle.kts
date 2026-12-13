plugins {
    id("com.android.application")
}

android {
    namespace = "io.github.stremiocontroller.tvtest"
    compileSdk = 37
    defaultConfig {
        applicationId = "io.github.stremiocontroller.tvtest"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "0.1-teste"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.media3:media3-session:1.11.1")
    implementation("androidx.media3:media3-common:1.11.1")
}
