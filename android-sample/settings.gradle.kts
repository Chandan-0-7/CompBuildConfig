pluginManagement {
    repositories { mavenLocal { content { includeGroupByRegex("com[.]noobcoder.*") } } }
    repositories { google(); mavenCentral(); gradlePluginPortal() }
    resolutionStrategy.eachPlugin {
        if (requested.id.id.startsWith("com.android.") && requested.version != null)
            useModule("com.android.tools.build:gradle:${requested.version}")
    }
}
rootProject.name = "AndroidExample"
include(":androidApp", ":composeApp")
