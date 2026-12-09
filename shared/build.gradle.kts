plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.nexus.remote.shared"
    compileSdk = 36
    defaultConfig { minSdk = 29 }
}
