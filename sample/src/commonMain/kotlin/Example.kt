package example

import example.config.CompBuildConfig

const val appName = CompBuildConfig.APP_NAME
fun banner() = if (CompBuildConfig.DEBUG) "$appName (debug)" else appName
