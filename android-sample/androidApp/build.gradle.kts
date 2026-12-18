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
    namespace = "example.android"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
        applicationId = "example.app"
        versionCode = 27
        versionName = "27"
        compBuildConfigField("long", "BUILD_DATE", "1234567890123L")
        compBuildConfigField("String", "IOS_VERSION", "\"1.2.3\"")
        compBuildConfigField("String", "user_name", "demo")
        compBuildConfigField("boolean", "DEBUG", "true")
        compBuildConfigField("int", "COUNT", "42")
        compBuildConfigField("String", "APP_NAME", "Default")
    }
    buildTypes {
        create("Live") {
            isDebuggable = false
            compBuildConfigField("String", "PAYTM_URL", "https://secure.paytmpayments.com/theia/api/v1/showPaymentPage")
            compBuildConfigField("Boolean", "DEBUG", false)
        }
        create("Test") {
            isDebuggable = true
            compBuildConfigField("String", "PAYTM_URL", "https://securestage.paytmpayments.com/theia/api/v1/showPaymentPage")
            compBuildConfigField("Boolean", "DEBUG", true)
        }
    }
    flavorDimensions += "customer"
    productFlavors {
        create("sbstc") {
            applicationIdSuffix = ".sbstc"
            versionNameSuffix = "-sbstc"
            dimension = "customer"
            compBuildConfigField("String", "APP_NAME", "SBSTC")
        }
        create("msrtc") {
            dimension = "customer"
            compBuildConfigField("String", "APP_NAME", "MSRTC")
        }
    }
}
androidComponents {
    onVariants { variant ->
        val flv = variant.productFlavors.first().second
        variant.compBuildConfigField("String", "APP_NAME", flv)
        variant.compBuildConfigField("String", "START_CONFIG_ID", variant.name)
        variant.compBuildConfigField("String", "CUST_NAME", flv.uppercase())
    }
    beforeVariants { if (it.buildType in listOf("debug", "release")) it.enable = false }
}
dependencies { implementation(project(":composeApp")) }
