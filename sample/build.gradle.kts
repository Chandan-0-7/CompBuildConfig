plugins {
    kotlin("multiplatform") version "2.2.10"
    id("com.noobcoder.compbuildconfig")
}
repositories { mavenCentral() }
kotlin {
    jvm()
    js(IR) { nodejs() }
    sourceSets.commonTest.dependencies { implementation(kotlin("test")) }
}
compBuildConfig {
    packageName = "example.config"
    string("APP_NAME", "Sample")
    int("VERSION_CODE", 1)
    long("TIMEOUT_MS", 30000L)
    flavors {
        create("demo") { string("APP_NAME", "Preview") }
        create("production") { string("APP_NAME", "Sample") }
    }
    buildTypes {
        create("debug") { boolean("DEBUG", true) }
        create("release") { boolean("DEBUG", false) }
    }
}
tasks.withType<Test>().configureEach {
    val name = if (providers.gradleProperty("compFlavor").get() == "demo") "Preview" else "Sample"
    val suffix = if (providers.gradleProperty("compBuildType").get() == "debug") " (debug)" else ""
    systemProperty("expectedBanner", name + suffix)
}
