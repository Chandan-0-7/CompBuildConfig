plugins {
    kotlin("jvm") version "2.2.10"
    `java-gradle-plugin`
    `maven-publish`
}
group = "com.noobcoder"
version = "1.1.6"
repositories { google(); mavenCentral() }
dependencies {
    compileOnly("com.android.tools.build:gradle-api:8.8.2") { isTransitive = false }
    compileOnly("org.jetbrains.kotlin:kotlin-gradle-plugin:2.2.10")
    testImplementation(kotlin("test-junit"))
}
kotlin { jvmToolchain(17) }
gradlePlugin {
    plugins {
        create("compBuildConfig") {
            id = "com.noobcoder.compbuildconfig"
            implementationClass = "com.noobcoder.compbuildconfig.CompBuildConfigPlugin"
        }
    }
}
tasks.processResources {
    from("rust-engine") {
        include("Cargo.toml", "Cargo.lock", "src/*.rs")
        into("comp-engine")
    }
}

// Stage both the Gradle plugin marker and its implementation for Maven Central.
java { withSourcesJar() }
tasks.named<Jar>("sourcesJar") {
    from("rust-engine") {
        include("Cargo.toml", "Cargo.lock", "src/*.rs")
        into("comp-engine")
    }
}
val apiDocs by tasks.registering(Jar::class) {
    archiveClassifier.set("javadoc")
    from("publishing/index.html")
    from("README.md")
}
val sourceRepo = providers.gradleProperty("centralRepoUrl").orNull?.trimEnd('/')
val releaseLicense = providers.gradleProperty("centralLicense").orNull
val releaseLicenseUrl = providers.gradleProperty("centralLicenseUrl").orNull
publishing {
    repositories {
        maven {
            name = "CentralStaging"
            url = layout.buildDirectory.dir("central-staging").get().asFile.toURI()
        }
    }
    publications.withType<MavenPublication>().configureEach {
        val marker = name.endsWith("PluginMarkerMaven")
        if (name == "pluginMaven") artifact(apiDocs)
        pom {
            name.set(if (marker) "CompBuildConfig Gradle Plugin Marker" else "CompBuildConfig")
            description.set("Gradle plugin generating typed Kotlin build constants for Kotlin Multiplatform and Android using a build-time Rust generator.")
            developers {
                developer { name.set("Chandan Gupta") }
            }
            if (sourceRepo != null) {
                url.set(sourceRepo)
                scm {
                    url.set(sourceRepo)
                    connection.set("scm:git:$sourceRepo.git")
                    developerConnection.set("scm:git:$sourceRepo.git")
                }
            }
            if (releaseLicense != null && releaseLicenseUrl != null) {
                licenses {
                    license {
                        name.set(releaseLicense)
                        url.set(releaseLicenseUrl)
                        distribution.set("repo")
                    }
                }
            }
        }
    }
}
tasks.withType<PublishToMavenRepository>().configureEach {
    if (name.endsWith("ToCentralStagingRepository")) doFirst {
        require(sourceRepo?.startsWith("https://") == true && !releaseLicense.isNullOrBlank() &&
            releaseLicenseUrl?.startsWith("https://") == true) {
            "Set centralRepoUrl, centralLicense and centralLicenseUrl. See publishing/README.md."
        }
    }
}

// Configure GitHub Packages only inside a GitHub Actions checkout.
providers.environmentVariable("GITHUB_REPOSITORY").orNull?.let { repo ->
    publishing.repositories.maven {
        name = "GitHubPackages"
        url = uri("https://maven.pkg.github.com/${repo.lowercase()}")
        credentials {
            username = providers.environmentVariable("GITHUB_ACTOR").orNull
            password = providers.environmentVariable("GITHUB_TOKEN").orNull
        }
    }
}
