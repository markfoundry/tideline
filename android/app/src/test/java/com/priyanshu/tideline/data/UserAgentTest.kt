package com.priyanshu.tideline.data

import org.junit.Assert.assertTrue
import org.junit.Test

class UserAgentTest {
    @Test
    fun namesTheAppItsVersionAndWhereToReachItsMaker() {
        val agent = UserAgent.value
        assertTrue(agent, Regex("""^Tideline/\S+ \(https://github\.com/markfoundry/tideline\)$""").matches(agent))
    }
}
