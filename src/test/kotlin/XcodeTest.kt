package com.noobcoder.compbuildconfig

class XcodeTest {
    private val names = setOf("msrtcLive", "msrtcTest", "sbstcDebug", "sbstcTest")
    @kotlin.test.Test fun selectsExactVariant() {
        check(xcodeVariant(names, " MSRTC ", "Live", null) == "msrtcLive")
        check(xcodeVariant(names, "MSRTC", "TEST", null) == "msrtcTest")
        check(xcodeVariant(names, "sbstc", "debug", null) == "sbstcDebug")
        check(xcodeVariant(names, null, null, "sbstcTest") == "sbstcTest")
    }
    @kotlin.test.Test fun noImplicitLiveFallback() {
        for (env in listOf(null, "", "Release", "Unknown")) {
            check(runCatching { xcodeVariant(names, "MSRTC", env, null) }.isFailure)
        }
        check(runCatching { xcodeVariant(names, null, "Live", null) }.isFailure)
    }
}
