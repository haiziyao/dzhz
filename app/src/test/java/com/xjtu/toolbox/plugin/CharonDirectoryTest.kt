package com.xjtu.toolbox.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CharonDirectoryTest {
    private val valid = """{"group":"prod","campus_ip":"10.1.2.3","services":[{"service_name":"openlife","port":8080,"protocol":"http","healthy":true}]}"""

    private fun lookup(nodes: String) =
        CharonDirectory.select("openlife", """{"nodes":[$nodes]}""")

    @Test fun onlyExactRoots() {
        assertEquals("openlife", CharonDirectory.service("https://openlife.hub.xjtu.cn/"))
        for (label in listOf("", "-foo", "foo-", "a.b", "alice@foo", "a".repeat(64))) {
            assertNull(CharonDirectory.service("https://$label.hub.xjtu.cn/"))
        }
        assertNull(CharonDirectory.service("https://openlife.hub.xjtu.cn/?ticket=example"))
    }

    @Test fun skipsUnusableNodes() {
        val bad = valid.replace("true", "false")
        assertEquals("http://10.1.2.3:8080/", lookup("$bad,$valid"))
        assertEquals("https://10.1.2.3:8080/", lookup(valid.replace("http", "https")))
    }

    @Test fun rejectsInvalidEndpoints() {
        for (ip in listOf("127.0.0.1", "10.1.2.256", "10.01.2.3", "10.1.2.3@other")) {
            assertNull(lookup(valid.replace("10.1.2.3", ip)))
        }
        for (port in listOf("0", "65536", "-1", "\"80\"")) {
            assertNull(lookup(valid.replace("8080", port)))
        }
        assertNull(lookup(valid.replace("prod", "test")))
        assertNull(lookup(valid.replace("openlife", "other")))
        assertNull(lookup(valid.replace("http", "tcp")))
        assertNull(lookup(valid.replace("true", "\"true\"")))
        assertNull(lookup("broken"))
    }
}
