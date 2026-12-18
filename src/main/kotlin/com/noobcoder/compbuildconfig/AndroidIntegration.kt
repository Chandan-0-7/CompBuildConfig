package com.noobcoder.compbuildconfig

import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.*
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.*

internal fun configureAndroid(project: Project, config: CompBuildConfigExtension) {
    val components = project.extensions.getByType(ApplicationAndroidComponentsExtension::class.java)
    components.registerExtension(com.android.build.api.variant.DslExtension.Builder("compVariantFields").build()) {
        VariantFields()
    }
    var defaults = Fields()
    val types = mutableMapOf<String, Fields>()
    val flavors = mutableMapOf<String, Fields>()
    val variants = linkedMapOf<String, Provider<String>>()
    val active = project.gradle.sharedServices.registerIfAbsent(
        "compBuildConfig:${project.path}", ActiveAndroidVariant::class.java
    ) {}
    val requests = project.gradle.startParameter.taskNames.map { it.substringAfterLast(':') }
    val xcode = requests.any { it.endsWith("ForXcode", ignoreCase = true) } ||
        (project.providers.environmentVariable("XCODE_VERSION_ACTUAL").isPresent &&
            project.providers.environmentVariable("SDK_NAME").orNull?.startsWith("iphone") == true)
    val folder = if (xcode) "xcode" else "commonMain"
    val importing = requests.isEmpty() || requests.any {
        it == "prepareKotlinIdeaImport" || it == "prepareKotlinBuildScriptModel"
    }
    components.finalizeDsl { dsl ->
        defaults = dsl.defaultConfig.defaultFields()
        dsl.buildTypes.forEach { types[it.name] = it.androidFields() }
        dsl.productFlavors.forEach { flavors[it.name] = it.androidFields() }
        config.sharedModule?.let { path ->
            val target = project.project(path)
            require(target != project) { "sharedModule must name a separate KMP module" }
            val shared = generator(project, "generateCompBuildConfig", folder)
            project.rootProject.tasks.matching { it.name == "prepareKotlinBuildScriptModel" }
                .configureEach { it.dependsOn(shared) }
            val resolve = project.tasks.register("resolveCompVariant", ResolveAndroidVariant::class.java) {
                it.active.set(active)
                it.usesService(active)
                it.available.set(project.providers.provider { variants.keys.toSet() })
                it.explicit.set(project.providers.gradleProperty("compVariant"))
                it.xcode.set(xcode)
                if (xcode) {
                    it.appName.set(project.providers.environmentVariable("APP_NAME"))
                    it.appEnvironment.set(project.providers.environmentVariable("APP_ENV"))
                }
                it.preview.set(config.syncVariant)
                it.importing.set(importing)
                val file = if (xcode) "xcode-selected.txt" else "selected.txt"
                it.result.set(project.layout.buildDirectory.file("intermediates/compBuildConfig/$file"))
                it.mustRunAfter(project.tasks.withType(SelectAndroidVariant::class.java))
            }
            shared.configure { task ->
                task.selection.set(resolve.flatMap { it.result })
                task.androidConfigs.set(project.providers.provider { variants.mapValues { it.value.get() } })
                task.onlyIf { (it as GenerateCompBuildConfig).selection.get().asFile.length() > 0 }
            }
            target.pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
                attachShared(target, shared)
            }
        }
    }
    components.onVariants(components.selector().all()) { variant ->
        val name = variant.name
        val title = name.replaceFirstChar { it.uppercase() }
        val layers = listOf(defaults) + variant.productFlavors.asReversed().map { flavors.getValue(it.second) } +
            listOfNotNull(variant.buildType?.let { types.getValue(it) }) + variant.variantFields()
        // Resolve AGP properties after all onVariants callbacks have run.
        val appId = variant.applicationId
        val buildType = variant.buildType.orEmpty()
        val flavor = variant.flavorName.orEmpty()
        val debug = variant.debuggable
        val outputs = variant.outputs
        val output = outputs.firstOrNull { it.filters.isEmpty() } ?: outputs.first()
        val code = output.versionCode
        val version = output.versionName
        val rendered = project.providers.provider {
            val builtins = Fields().apply {
                boolean("IS_DEBUG", debug)
                string("APPLICATION_ID", appId.get())
                string("BUILD_TYPE", buildType)
                string("FLAVOR", flavor)
                int("VERSION_CODE", code.orNull ?: -1)
                string("VERSION_NAME", version.orNull.orEmpty())
            }
            // Explicit plugin declarations keep their previous behavior.
            builtins.values.keys.removeAll(config.values.keys)
            config.render(null, null, listOf(builtins) + layers)
        }
        variants[name] = rendered
        if (config.sharedModule == null) {
            val task = generator(project, "generate${title}CompBuildConfig", name)
            task.configure { it.config.set(rendered) }
            variant.sources.kotlin?.addGeneratedSourceDirectory(task, GenerateCompBuildConfig::destination)
        } else {
            val guard = project.tasks.register("check${title}CompVariant", SelectAndroidVariant::class.java) {
                it.active.set(active)
                it.usesService(active)
                it.variantName.set(name)
            }
            variant.lifecycleTasks.registerPreBuild(guard)
            val shared = project.tasks.named("generateCompBuildConfig")
            project.tasks.matching {
                it.name == "generate${title}Sources" || it.name == "generate${title}BuildConfig"
            }.configureEach { it.dependsOn(shared, guard) }
        }
    }
}
