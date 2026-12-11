plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "com.roshankhan.dynamicisland"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.roshankhan.dynamicisland"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"
    }
}
