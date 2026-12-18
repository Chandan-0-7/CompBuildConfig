package com.noobcoder.compbuildconfig

import org.gradle.api.*
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.*
import org.gradle.process.ExecOperations
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import javax.inject.Inject
import java.io.File

open class Fields {
    internal val values = sortedMapOf<String, Pair<String, String>>()

    fun buildConfigField(type: String, name: String, value: Any) {
        require(name.matches(Regex("[A-Za-z][A-Za-z0-9_]*"))) { "Invalid field name: $name" }
        require(value is String || value is Int || value is Long || value is Boolean ||
            value is Double || value is Float) { "Unsupported type for $name" }
        require(type == value::class.simpleName) { "Expected $type for $name" }
        require(name !in values) { "Duplicate field: $name" }
        val encoded = value.toString().replace("%", "%25").replace("\n", "%0A").replace("\r", "%0D")
        values[name] = type to encoded
    }
    fun string(name: String, value: String) = buildConfigField("String", name, value)
    fun int(name: String, value: Int) = buildConfigField("Int", name, value)
    fun long(name: String, value: Long) = buildConfigField("Long", name, value)
    fun boolean(name: String, value: Boolean) = buildConfigField("Boolean", name, value)
    fun float(name: String, value: Float) = buildConfigField("Float", name, value)
    fun double(name: String, value: Double) = buildConfigField("Double", name, value)
}

class Variants {
    internal val entries = mutableMapOf<String, Fields>()
    fun create(name: String, configure: Fields.() -> Unit) {
        require(name.isNotBlank() && name !in entries) { "Invalid or duplicate variant: $name" }
        entries[name] = Fields().apply(configure)
    }
    internal fun select(key: String, name: String?): Fields {
        if (entries.isEmpty() && name == null) return Fields()
        return entries[name] ?: error("Set -P$key to one of ${entries.keys}")
    }
}

open class CompBuildConfigExtension : Fields() {
    var syncVariant: String? = null
    var sharedModule: String? = null
    var packageName = ""
    var className = "CompBuildConfig"
    private val flavors = Variants()
    private val types = Variants()
    fun defaultConfig(block: Fields.() -> Unit) = block(this)
    fun flavors(block: Variants.() -> Unit) = block(flavors)
    fun buildTypes(block: Variants.() -> Unit) = block(types)

    internal fun render(flavor: String?, type: String?, android: List<Fields> = emptyList()): String {
        require(packageName.matches(Regex("[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)*"))) { "Invalid packageName" }
        require(className.matches(Regex("[A-Z][A-Za-z0-9_]*"))) { "Invalid className" }
        val merged = values.toSortedMap()
        for (layer in listOf(flavors.select("compFlavor", flavor), types.select("compBuildType", type)) + android) {
            for ((key, field) in layer.values) {
                require(key !in merged || merged[key]?.first == field.first) { "Type changed for $key" }
                merged[key] = field
            }
        }
        require(merged.isNotEmpty()) { "Define at least one field" }
        return buildString {
            appendLine("package=$packageName")
            appendLine("class=$className")
            merged.forEach { (name, field) -> appendLine("$name:${field.first}=${field.second}") }
        }
    }
}

abstract class GenerateCompBuildConfig @Inject constructor(private val execOps: ExecOperations) : DefaultTask() {
    @get:Optional @get:Input abstract val config: Property<String>
    @get:Optional @get:InputFile @get:PathSensitive(PathSensitivity.NONE)
    abstract val selection: org.gradle.api.file.RegularFileProperty
    @get:Input abstract val androidConfigs: org.gradle.api.provider.MapProperty<String, String>
    @get:Input abstract val cargo: Property<String>
    @get:OutputDirectory abstract val destination: DirectoryProperty

    @TaskAction fun generate() {
        val dir = temporaryDir
        for (path in listOf("Cargo.toml", "Cargo.lock", "src/lib.rs", "src/main.rs")) {
            val file = dir.resolve(path)
            file.parentFile.mkdirs()
            val bytes = checkNotNull(javaClass.getResourceAsStream("/comp-engine/$path")).use { it.readBytes() }
            if (!file.exists() || !file.readBytes().contentEquals(bytes)) file.writeBytes(bytes)
        }
        val source = config.orNull ?: androidConfigs.get().getValue(selection.get().asFile.readText())
        dir.resolve("config.txt").writeText(source)
        val fileName = source.lines()[1].substringAfter("=") + ".kt"
        execOps.exec { spec ->
            spec.workingDir(dir)
            spec.commandLine(cargo.get(), "run", "--offline", "--locked", "--quiet", "--", "config.txt", fileName)
        }
        val output = destination.get().asFile
        output.mkdirs()
        output.listFiles()?.filter { it.extension == "kt" && it.name != fileName }?.forEach { it.delete() }
        dir.resolve(fileName).copyTo(output.resolve(fileName), overwrite = true)
    }
}

class CompBuildConfigPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        val extension = project.extensions.create("compBuildConfig", CompBuildConfigExtension::class.java)
        project.pluginManager.withPlugin("com.android.application") {
            configureAndroid(project, extension)
        }
        project.pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
            val task = generator(project, "generateCompBuildConfig", "commonMain")
            task.configure {
                it.config.set(project.providers.provider {
                    extension.render(project.providers.gradleProperty("compFlavor").orNull,
                        project.providers.gradleProperty("compBuildType").orNull)
                })
            }
            attachShared(project, task)
        }
    }
}

internal fun attachShared(project: Project, task: TaskProvider<GenerateCompBuildConfig>) {
    project.tasks.matching { it.name == "prepareKotlinIdeaImport" }.configureEach { it.dependsOn(task) }
    project.extensions.getByType(KotlinMultiplatformExtension::class.java)
        .sourceSets.named("commonMain").configure { it.kotlin.srcDir(task) }
}

internal fun generator(project: Project, name: String, folder: String) =
    project.tasks.register(name, GenerateCompBuildConfig::class.java) {
        it.group = "build"
        it.destination.set(project.layout.buildDirectory.dir("generated/compBuildConfig/$folder"))
        val cargoHome = project.providers.environmentVariable("CARGO_HOME")
            .orElse(project.providers.systemProperty("user.home").map { home -> File(home, ".cargo").path })
        val executable = if (File.separatorChar == '/') "cargo" else "cargo.exe"
        val fallback = cargoHome.map { home ->
            val binary = File(home, "bin/$executable")
            if (binary.isFile && binary.canExecute()) binary.absolutePath else executable
        }
        it.cargo.set(project.providers.gradleProperty("cargoPath").orElse(fallback))
    }
