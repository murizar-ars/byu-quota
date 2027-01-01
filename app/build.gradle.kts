plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "id.kuota.widget"
    compileSdk = 34
    defaultConfig { applicationId = "id.kuota.widget"; minSdk = 29; targetSdk = 33; versionCode = 4; versionName = "0.4" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
