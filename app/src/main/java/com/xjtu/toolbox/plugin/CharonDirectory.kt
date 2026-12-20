package com.xjtu.toolbox.plugin

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/** 只解析插件声明的 Olympus 根地址。结果只能交给 WebVPN，不能直接加载到 WebView。 */
internal object CharonDirectory {
    private const val DIRECTORY = "https://atlas.xjtu-launcher.cn/api/v1/nodes?group=prod"
    // Atlas 公开协议标记，值与头名相同。
    private const val MARKER = "X-XJTU-Atlas-Secret"
    private const val LIMIT = 1024L * 1024
    private val root = Regex("""https://([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)\.hub\.xjtu\.cn/""")
    private val campus = Regex("""10(?:\.(?:0|[1-9][0-9]{0,2})){3}""")

    // 独立客户端，不共享登录会话或 Cookie。
    private val client by lazy {
        OkHttpClient.Builder().followRedirects(false).callTimeout(10, TimeUnit.SECONDS).build()
    }

    fun service(url: String): String? = root.matchEntire(url)?.groupValues?.get(1)

    fun resolve(url: String): String? {
        val name = service(url) ?: return null
        val request = Request.Builder().url(DIRECTORY).header(MARKER, MARKER).build()
        return try {
            client.newCall(request).execute().use { response ->
                if (response.code != 200) return null
                val body = response.peekBody(LIMIT + 1)
                if (body.contentLength() > LIMIT) return null
                select(name, body.string())
            }
        } catch (_: IOException) {
            null
        }
    }

    fun select(name: String, payload: String): String? {
        val directory = try {
            Json.parseToJsonElement(payload) as? JsonObject
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
        for (item in directory["nodes"] as? JsonArray ?: return null) {
            val node = item as? JsonObject ?: continue
            if (node["group"] != JsonPrimitive("prod")) continue
            val ip = (node["campus_ip"] as? JsonPrimitive)?.content ?: continue
            if (!campus.matches(ip) || ip.split('.').any { it.toInt() > 255 }) continue
            for (entry in node["services"] as? JsonArray ?: continue) {
                val service = entry as? JsonObject ?: continue
                if (service["service_name"] != JsonPrimitive(name) ||
                    service["healthy"] != JsonPrimitive(true)
                ) continue
                val scheme = (service["protocol"] as? JsonPrimitive)?.content ?: continue
                if (scheme != "http" && scheme != "https") continue
                val port = service["port"] as? JsonPrimitive ?: continue
                val number = port.content.toIntOrNull() ?: continue
                if (port.isString || number !in 1..65535) continue
                return "$scheme://$ip:$number/"
            }
        }
        return null
    }
}
