plugins { id("com.android.application") }
android {
    namespace = "com.asif.gamespace"
    compileSdk = 34
    defaultConfig {
        applicationId = "com.asif.gamespace"
        minSdk = 30
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }
}
dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
}
