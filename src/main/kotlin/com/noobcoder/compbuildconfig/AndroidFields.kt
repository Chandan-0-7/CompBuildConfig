package com.noobcoder.compbuildconfig

import com.android.build.api.dsl.BuildType
import com.android.build.api.dsl.ProductFlavor
import org.gradle.api.plugins.ExtensionAware

private const val KEY = "com.noobcoder.compbuildconfig.fields"

internal fun ExtensionAware.androidFields(): Fields {
    val extras = extensions.extraProperties
    if (!extras.has(KEY)) extras.set(KEY, Fields())
    return extras.get(KEY) as Fields
}

fun BuildType.compBuildConfigField(type: String, name: String, value: Any) =
    androidFields().androidField(type, name, value)

fun ProductFlavor.compBuildConfigField(type: String, name: String, value: Any) =
    androidFields().androidField(type, name, value)

internal fun com.android.build.api.dsl.DefaultConfig.defaultFields(): Fields =
    (this as ExtensionAware).androidFields()

fun com.android.build.api.dsl.DefaultConfig.compBuildConfigField(type: String, name: String, value: Any) =
    defaultFields().androidField(type, name, value)

internal class VariantFields : Fields(), com.android.build.api.variant.VariantExtension

internal fun com.android.build.api.variant.Variant.variantFields(): Fields =
    checkNotNull(getExtension(VariantFields::class.java)) {
        "Apply com.noobcoder.compbuildconfig to the Android application module"
    }

fun com.android.build.api.variant.Variant.compBuildConfigField(type: String, name: String, value: Any) =
    variantFields().androidField(type, name, value)
