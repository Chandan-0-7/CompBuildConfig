package com.noobcoder.compbuildconfig

class ConfigTest {
    @kotlin.test.Test fun overrides() {
        val cfg = CompBuildConfigExtension().apply {
            packageName = "org.test"
            string("NAME", "base")
            flavors { create("demo") { string("NAME", "demo") } }
            buildTypes { create("debug") { boolean("DEBUG", true) } }
        }
        check(cfg.render("demo", "debug") ==
            "package=org.test\nclass=CompBuildConfig\nDEBUG:Boolean=true\nNAME:String=demo\n")
        check(runCatching { cfg.render("unknown", "debug") }.isFailure)
        check(runCatching { cfg.int("NAME", 5) }.isFailure)
        check(runCatching { cfg.buildConfigField("Int", "X", "5") }.isFailure)
        cfg.string("TEXT", "hello%0A\n")
        check("TEXT:String=hello%250A%0A" in cfg.render("demo", "debug"))
    }
}
