plugins {
    id("com.android.application") version "9.2.1" apply false
    id("com.android.kotlin.multiplatform.library") version "9.2.1" apply false
    kotlin("multiplatform") version "2.4.20" apply false
    id("com.noobcoder.compbuildconfig") version "1.1.6" apply false
}
allprojects { repositories { google(); mavenCentral() } }
