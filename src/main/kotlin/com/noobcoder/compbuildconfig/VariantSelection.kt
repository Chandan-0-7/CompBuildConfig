package com.noobcoder.compbuildconfig

import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.SetProperty
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.api.tasks.*

// One instance per app and Gradle invocation, including configuration-cache replays.
abstract class ActiveAndroidVariant : BuildService<BuildServiceParameters.None> {
    @Volatile var name: String? = null
        private set

    @Synchronized fun select(next: String) {
        check(name == null || name == next) {
            "Cannot generate shared Kotlin sources for both $name and $next. Build one variant at a time."
        }
        name = next
    }
}

abstract class SelectAndroidVariant : DefaultTask() {
    @get:Internal abstract val active: Property<ActiveAndroidVariant>
    @get:Input abstract val variantName: Property<String>
    @TaskAction fun select() = active.get().select(variantName.get())
}

abstract class ResolveAndroidVariant : DefaultTask() {
    @get:Internal abstract val active: Property<ActiveAndroidVariant>
    @get:Input abstract val available: SetProperty<String>
    @get:Optional @get:Input abstract val explicit: Property<String>
    @get:Optional @get:Input abstract val preview: Property<String>
    @get:Input abstract val xcode: Property<Boolean>
    @get:Optional @get:Input abstract val appName: Property<String>
    @get:Optional @get:Input abstract val appEnvironment: Property<String>
    @get:Input abstract val importing: Property<Boolean>
    @get:OutputFile abstract val result: RegularFileProperty

    init { outputs.upToDateWhen { false } }

    @TaskAction fun resolve() {
        val file = result.get().asFile
        val names = available.get()
        val scheduled = active.get().name
        val previous = if (file.isFile) file.readText().takeIf { it in names } else null
        val pin = if (xcode.get()) {
            xcodeVariant(names, appName.orNull, appEnvironment.orNull, explicit.orNull)
        } else explicit.orNull
        val choice = chooseAndroidVariant(names, scheduled, pin, preview.orNull, previous, importing.get())
        if (xcode.get()) logger.lifecycle("CompBuildConfig Xcode variant: $choice")
        if (choice == null) {
            logger.lifecycle("CompBuildConfig: no Android variant scheduled. Waiting for Android source generation.")
        }
        file.parentFile.mkdirs()
        if (!file.exists() || file.readText() != choice.orEmpty()) file.writeText(choice.orEmpty())
    }
}

internal fun chooseAndroidVariant(names: Set<String>, scheduled: String?, pin: String?, preview: String?,
                                 previous: String?, importing: Boolean): String? {
    fun lookup(value: String) = names.singleOrNull { it.equals(value, true) }
        ?: error("Unknown Android variant '$value'. Available variants: $names")
    val explicit = pin?.let(::lookup)
    require(explicit == null || scheduled == null || explicit == scheduled) {
        "compVariant=$explicit conflicts with scheduled Android variant $scheduled"
    }
    if (scheduled != null) return lookup(scheduled)
    if (explicit != null) return explicit
    if (names.size == 1) return names.single()
    if (importing) return previous ?: preview?.let(::lookup)
    error("No Android variant scheduled. Use -PcompVariant=<name> for standalone shared builds. Available: $names")
}

internal fun xcodeVariant(names: Set<String>, app: String?, environment: String?, pin: String?): String {
    val flavor = app?.trim().orEmpty()
    val type = environment?.trim().orEmpty()
    fun lookup(value: String) = names.singleOrNull { it.equals(value, ignoreCase = true) }
        ?: error("Unknown Xcode variant '$value'. Check APP_NAME and APP_ENV or pass -PcompVariant=<name>. Available: $names")
    if (pin != null) return lookup(pin)
    require(flavor.isNotEmpty() && type.isNotEmpty()) {
        "Xcode requires APP_NAME and APP_ENV in the target build settings or -PcompVariant=<name>."
    }
    return lookup(flavor + type)
}
