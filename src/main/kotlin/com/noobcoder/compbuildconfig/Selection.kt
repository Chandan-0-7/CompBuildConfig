package com.noobcoder.compbuildconfig

internal fun Fields.androidField(type: String, name: String, value: Any) {
    val text = value.toString().trim()
    val parsed: Any? = when (type.lowercase()) {
        "string" -> (value as? String)?.removeSurrounding("\"")
        "int" -> text.toIntOrNull()
        "long" -> text.removeSuffix("L").removeSuffix("l").toLongOrNull()
        "boolean" -> text.toBooleanStrictOrNull()
        "float" -> text.toFloatOrNull()
        "double" -> text.toDoubleOrNull()
        else -> null
    }
    require(parsed != null) { "Invalid Android field $name of type $type" }
    val field = Fields().apply { buildConfigField(parsed::class.simpleName!!, name, parsed) }
    require(name !in values || values[name]?.first == field.values.getValue(name).first) {
        "Type changed for $name"
    }
    values.putAll(field.values)
}
