package com.malena.app.data

import android.content.Context
import android.util.Xml
import com.malena.app.R
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.random.Random

class SubsonicException(val code: Int, message: String) : Exception(message)

/** 轻量 XML 节点树 */
class XmlNode(
    val name: String,
    val attrs: Map<String, String> = emptyMap(),
    val children: MutableList<XmlNode> = mutableListOf(),
    var text: String = "",
) {
    fun all(name: String): List<XmlNode> = children.filter { it.name == name }
    fun first(name: String): XmlNode? = children.firstOrNull { it.name == name }
}

private fun parseNode(p: XmlPullParser): XmlNode {
    val attrs = mutableMapOf<String, String>()
    for (i in 0 until p.attributeCount) {
        attrs[p.getAttributeName(i)] = p.getAttributeValue(i) ?: ""
    }
    val node = XmlNode(p.name, attrs)
    while (p.next() != XmlPullParser.END_TAG) {
        if (p.eventType == XmlPullParser.START_TAG) {
            node.children.add(parseNode(p))
        } else if (p.eventType == XmlPullParser.TEXT) {
            node.text += p.text ?: ""
        }
    }
    return node
}

private fun parse(stream: InputStream): XmlNode {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
    parser.setInput(stream, null)
    parser.nextTag()
    // 定位到 subsonic-response 根节点
    while (parser.eventType != XmlPullParser.START_TAG) parser.next()
    return parseNode(parser)
}

/** Subsonic API 客户端：鉴权（token = md5(password + salt)）+ XML 请求 */
class SubsonicClient(private val context: Context? = null) {

    private fun str(id: Int, vararg args: Any?): String =
        context?.getString(id, *args) ?: id.toString()


    var config: ServerConfig? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun salt(): String {
        val chars = ('!'..'~').toList()
        return buildString { repeat(4) { append(chars[Random.nextInt(chars.size)]) } }
    }

    private fun md5(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun authParams(): MutableMap<String, String> {
        val c = config ?: throw SubsonicException(-1, str(R.string.error_no_server))
        val p = mutableMapOf(
            "u" to c.username,
            "v" to "1.13.0",
            "c" to "malena-kotlin",
            "f" to "xml",
        )
        if (c.useTokenAuth) {
            val s = salt()
            p["s"] = s
            p["t"] = md5(c.password + s)
        } else {
            p["p"] = c.password
        }
        return p
    }

    fun uri(method: String, extra: Map<String, String?> = emptyMap(), extraList: List<Pair<String, String?>> = emptyList()): okhttp3.HttpUrl {
        val c = config ?: throw SubsonicException(-1, str(R.string.error_no_server))
        val base = c.address.toHttpUrlOrNull() ?: throw SubsonicException(-1, str(R.string.error_bad_address, c.address))
        val path = base.encodedPath.trimEnd('/') + "/rest/" + method + ".view"
        val b = base.newBuilder().encodedPath(path)
        authParams().forEach { (k, v) -> b.addQueryParameter(k, v) }
        extra.forEach { (k, v) -> if (v != null) b.addQueryParameter(k, v) }
        extraList.forEach { (k, v) -> if (v != null) b.addQueryParameter(k, v) }
        return b.build()
    }

    // 首选流媒体格式/最大比特率（设置页网络区，对齐 Flutter 版，默认 mp3）
    var streamFormat: String = "mp3"
    var maxBitRate: Int = 0

    fun streamUri(songId: String): String =
        uri("stream", mapOf(
            "id" to songId,
            "format" to streamFormat.ifEmpty { null },
            "maxBitRate" to if (maxBitRate > 0) maxBitRate.toString() else null,
        )).toString()

    /** 原始文本请求（LRCLIB 歌词用） */
    suspend fun getText(url: String): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        try {
            http.newCall(Request.Builder().url(url).header("User-Agent", "Malena/1.0").build()).execute().use { r ->
                if (r.isSuccessful) r.body?.string() else null
            }
        } catch (_: Exception) { null }
    }

    fun coverUri(coverArt: String?, size: Int = 500): String? =
        coverArt?.let { uri("getCoverArt", mapOf("id" to it, "size" to size.toString())).toString() }

    suspend fun get(method: String, extra: Map<String, String?> = emptyMap(), extraList: List<Pair<String, String?>> = emptyList()): XmlNode {
        val url = uri(method, extra, extraList)
        val req = Request.Builder().url(url).build()
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw SubsonicException(-1, "HTTP ${resp.code}")
                val root = parse(resp.body!!.byteStream())
                if (root.attrs["status"] == "failed") {
                    val err = root.first("error")
                    throw SubsonicException(
                        err?.attrs?.get("code")?.toIntOrNull() ?: -1,
                        err?.attrs?.get("message") ?: str(R.string.error_unknown),
                    )
                }
                root
            }
        }
    }

    suspend fun ping(): XmlNode = get("ping")

    /** 上报播放记录（Scrobbling，失败静默不影响播放） */
    suspend fun scrobble(songId: String, submission: Boolean = true) {
        try {
            get("scrobble", mapOf("id" to songId, "submission" to submission.toString()))
        } catch (_: Exception) {
        }
    }

    /** 流式下载歌曲到本地文件（先写临时文件再改名，避免半截文件） */
    suspend fun downloadToFile(songId: String, target: java.io.File) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val url = uri("stream", mapOf("id" to songId))
            val req = Request.Builder().url(url).build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw SubsonicException(-1, "HTTP ${resp.code}")
                val tmp = java.io.File(target.absolutePath + ".tmp")
                resp.body!!.byteStream().use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    throw SubsonicException(-1, str(R.string.error_download_save))
                }
            }
        }
    }
}
