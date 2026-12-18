package com.noobcoder.compbuildconfig

class VariantTest {
    @kotlin.test.Test fun actualSelection() {
        val names = setOf("pmpmlDebug", "sbstcDebug", "sbstcTest", "sbstcLive")
        check(chooseAndroidVariant(names, "sbstcTest", null, "sbstcDebug", null, true) == "sbstcTest")
        check(chooseAndroidVariant(names, null, null, null, "sbstcTest", true) == "sbstcTest")
        check(chooseAndroidVariant(names, null, null, null, null, true) == null)
        check(chooseAndroidVariant(names, "sbstcLive", null, null, "sbstcTest", false) == "sbstcLive")
        check(runCatching { chooseAndroidVariant(names, "sbstcLive", "sbstcTest", null, null, false) }.isFailure)
    }
    @kotlin.test.Test fun precedence() {
        val cfg = CompBuildConfigExtension().apply { packageName = "org.example"; int("N", 0) }
        val flavor = Fields().apply { int("N", 1) }
        val type = Fields().apply { int("N", 2) }
        check(cfg.render(null, null, listOf(flavor, type)).endsWith("N:Int=2\n"))
        check(runCatching { cfg.render(null, null, listOf(Fields().apply { string("N", "2") })) }.isFailure)
    }
}
