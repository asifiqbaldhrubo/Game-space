plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "com.dhrubo.gameengine"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.dhrubo.gameengine"
        minSdk = 30
        targetSdk = 34
        versionCode = (System.getenv("BUILD_NUMBER") ?: "1").toInt()
        versionName = "3.0.${System.getenv("BUILD_NUMBER") ?: "0"}"
    }
    signingConfigs {
        getByName("debug") {
            System.getenv("KEYSTORE")?.let { storeFile = file(it) }
        }
    }
    // A release build runs far smoother than a debug one. It keeps the same key so it installs over.
    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            // R8 removes unused code and resources: a smaller, faster app.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    lint { checkReleaseBuilds = false }
    buildFeatures { compose = true; buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
