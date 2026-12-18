# CompBuildConfig

Local Gradle plugin for Kotlin Multiplatform. Rust generates a Kotlin object at build time. The resulting application uses ordinary Kotlin constants. No Android BuildConfig, JNI or native runtime is required.

## Try the included sample

Use JDK 17, stable Rust with Cargo and internet access for the first Gradle dependency download. Run from the extracted CompBuildConfig directory. On Windows use gradlew.bat.

~~~sh
cargo test --locked --manifest-path rust-engine/Cargo.toml
./gradlew check
./gradlew -p sample generateCompBuildConfig
./gradlew -p sample jvmTest compileKotlinJs
./gradlew -p sample jvmTest -PcompFlavor=production -PcompBuildType=release
~~~

Open sample/build/generated/compBuildConfig/commonMain/CompBuildConfig.kt. The demo/debug sample expects Preview (debug). Production/release expects Sample. For IDEs without Cargo on PATH set cargoPath=/absolute/path/to/cargo in your user gradle.properties.

## Add to an existing Kotlin Multiplatform project

Place CompBuildConfig beside your application root. In the application's settings.gradle.kts add this line inside the existing pluginManagement block (create it at the beginning if absent).

~~~kotlin
pluginManagement {
    includeBuild("../CompBuildConfig")
}
~~~

In the KMP module build.gradle.kts keep the existing Kotlin Multiplatform plugin and add the second plugin in the same plugins block.

~~~kotlin
plugins {
    kotlin("multiplatform") version "2.2.10"
    id("com.noobcoder.compbuildconfig")
}

compBuildConfig {
    packageName = "org.example.config"
    className = "CompBuildConfig"
    string("APP_NAME", "Hello")
    int("VERSION_CODE", 1)
    boolean("DEBUG", false)
}
~~~

In commonMain use:

~~~kotlin
import org.example.config.CompBuildConfig

const val title = CompBuildConfig.APP_NAME
~~~

The plugin adds its output directory to commonMain. To publish only to your own Maven Local repository use ./gradlew publishToMavenLocal, replace includeBuild with plugin repositories including mavenLocal(), and specify plugin version 1.1.6. No public release has been published.

## Behavior and scope

- Use string, int, long, boolean, float or double, or buildConfigField("Long", "TIMEOUT", 5000L). Use native Kotlin values. Floating point numbers must be finite.
- Use ASCII field names beginning with a letter, an uppercase initial for class names and lowercase package segments. Keep credentials out of generated constants.
- See sample/build.gradle.kts for optional flavors and build types. Set compFlavor and compBuildType in gradle.properties or with -P when those groups exist. Defaults merge first, then flavor, then build type. Overrides must preserve the field type.
- One selection applies to every target per invocation. For independent KMP projects use compFlavor and compBuildType. The Android bridge below uses compVariant instead. Avoid concurrent builds with different selections in one module output directory.
- The plugin bundles the dependency-free Rust source and runs Cargo offline. This initial source distribution requires a host Rust installation. The included smoke project targets JVM and JS. The separate Android sample covers Android and JVM. iOS still needs integration testing.

## Android application DSL (1.1.2)

Use the root Gradle 8.14.5 wrapper to publish the plugin locally. The separate android-sample uses Gradle 9.8.1, AGP 9.2.1, Kotlin 2.4.20 and Android SDK 36. Build the plugin separately to avoid compiling its Kotlin 2.2 sources against Gradle 9.8's newer Kotlin metadata.

~~~sh
./gradlew check publishToMavenLocal
cd android-sample
./gradlew :androidApp:assembleSbstcLive
./gradlew :androidApp:assembleMsrtcTest
./gradlew :androidApp:generateCompBuildConfig -PcompVariant=sbstcLive
~~~

Read android-sample/androidApp/build.gradle.kts for the working example. Add mavenLocal() under pluginManagement.repositories in the consuming project. Declare the Android, KMP and CompBuildConfig plugins together at root with apply false. Apply CompBuildConfig only in androidApp for this bridge.

~~~kotlin
import com.noobcoder.compbuildconfig.compBuildConfigField

plugins {
    id("com.android.application")
    id("com.noobcoder.compbuildconfig")
}
compBuildConfig {
    packageName = "example.config"
    sharedModule = ":composeApp"
}
android {
    buildTypes {
        create("Live") {
            compBuildConfigField("String", "BASE_URL", "https://example.com")
        }
    }
}
~~~

Use Kotlin values. Android defaultConfig, product flavors and build types also accept quoted strings, boolean and numeric literal strings including long suffixes. Java expressions and Java-only types must stay in Android buildConfigField. The same extension works inside productFlavors. Use top-level compBuildConfig fields for defaults. Android flavors override defaults, higher-priority dimensions win, then the build type wins. Define required fields for every enabled variant. Android buildConfigField declarations are independent.

With sharedModule set, the app owns build/generated/compBuildConfig/commonMain and connects it to the other module's commonMain. One variant per invocation. For direct shared builds, iOS or ambiguous tasks, set compVariant=sbstcLive in gradle.properties or pass -PcompVariant=sbstcLive. Change or remove this property before switching variants. Use fully named variant tasks. Cross-project wiring assumes normal Gradle project configuration with both modules loaded. Isolated projects are unsupported.

For an Android-only application omit sharedModule. The plugin registers a separate Kotlin source directory and generator per Android variant. Do not combine the independent KMP flavors/buildTypes blocks with Android DSL declarations.

### Variant-specific fields in 1.1.2

Import com.noobcoder.compbuildconfig.compBuildConfigField at the top of the application build script. Call it directly on the variant in the existing callback.

~~~kotlin
androidComponents {
    onVariants { variant ->
        val customer = variant.productFlavors.firstOrNull()?.second.orEmpty()
        variant.compBuildConfigField("String", "APP_NAME", customer)
        variant.compBuildConfigField("String", "START_CONFIG_ID", variant.name)
        variant.compBuildConfigField("String", "CUST_NAME", customer.uppercase())
    }
}
~~~

Each variant has its own values. These override the build type, flavor and defaultConfig fields of the same type. This extension writes only to the Kotlin generator. Android Java BuildConfig fields use Android's own API separately.

### Android Studio and Gradle selection (1.1.5)

Leave syncVariant and compVariant unset for normal Android builds. The plugin tracks the Android variant whose source generation, BuildConfig or pre-build tasks actually run, including tasks scheduled indirectly by the IDE. The selected variant supplies all fields, including IS_DEBUG from Android's debuggable flag. Compiling multiple Android variants against the same commonMain in one invocation is rejected.

A Kotlin-only IDE import reuses the last selection recorded under the app build directory. With no selection after a clean, an import waits for Android source generation unless an optional syncVariant preview is supplied. No debug flavor is inferred. The IDE dropdown alone cannot trigger generation if Android Studio schedules no Android Gradle tasks. Build the selected variant to refresh in that case. Direct standalone shared builds with multiple variants still require -PcompVariant=<variant>. A conflicting explicit pin fails the build.

### Automatic Android fields (1.1.4)

Android application variants supply IS_DEBUG (Boolean), APPLICATION_ID, BUILD_TYPE, FLAVOR, VERSION_CODE (Int) and VERSION_NAME. IS_DEBUG follows the variant's debuggable flag. Kotlin reads Android Gradle Plugin properties directly, including application ID overrides and suffixes. No Java BuildConfig source is required. Explicit plugin fields override defaults. For split APKs, the shared object uses the unfiltered output if available, otherwise the first output. An absent version code falls back to -1 and an absent name to an empty string. Standalone KMP projects without the Android application bridge still supply their own values.

### Xcode selection (1.1.6)

For the shared Android application bridge, the normal embedAndSignAppleFrameworkForXcode task reads the APP_NAME and APP_ENV build settings exported by Xcode. Set them on the target or in its active xcconfig. For example, APP_NAME = MSRTC and APP_ENV = Test select msrtcTest. Matching ignores case. APP_NAME must identify a flavor, not a display label. The environment controls selection even for Xcode Debug configurations. No implicit Release-to-Live mapping is made. Missing or unknown values fail the build. An explicit -PcompVariant takes precedence.

Xcode uses build/generated/compBuildConfig/xcode under the Android application module. Android continues to use build/generated/compBuildConfig/commonMain. The two selections are stored independently. Values like APPLICATION_ID and IS_DEBUG describe the matched Android variant, not the iOS bundle or Xcode compilation mode.
