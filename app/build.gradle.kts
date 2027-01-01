plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "id.kuota.tester"
    compileSdk = 34
    defaultConfig { applicationId = "id.kuota.tester"; minSdk = 29; targetSdk = 33; versionCode = 1; versionName = "1.0" }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
}
