plugins {
    kotlin("multiplatform")
    id("com.android.kotlin.multiplatform.library")
}
kotlin {
    android {
        namespace = "example.shared"
        compileSdk = 36
        minSdk = 24
    }
    jvm()
}
