package com.malena.app.data

import android.content.Context
import android.util.Xml
import com.malena.app.R
import kotlinx.coroutines.ensureActive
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
    /** 当前生效地址（混合模式无缝切换时更新，播放/封面新请求自动走新地址） */
    @Volatile var activeAddress: String? = null
        set(v) { field = v }
    fun applyConfig(cfg: ServerConfig?) { config = cfg; activeAddress = cfg?.candidates()?.firstOrNull() ?: cfg?.address; sessionSalt = null }
    // 会话内固定 salt：coverUri 每次调用若换 salt，URL 就变，Coil 缓存全失效、
    // 封面反复重载闪默认图（轮播交替闪烁的根因）；固定后 URL 稳定可命中缓存
    private var sessionSalt: String? = null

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
            val s = sessionSalt ?: salt().also { sessionSalt = it }
            p["s"] = s
            p["t"] = md5(c.password + s)
        } else {
            p["p"] = c.password
        }
        return p
    }

    fun uri(method: String, extra: Map<String, String?> = emptyMap(), extraList: List<Pair<String, String?>> = emptyList()): okhttp3.HttpUrl {
        val c = config ?: throw SubsonicException(-1, str(R.string.error_no_server))
        val addr = activeAddress ?: c.address
        val base = addr.toHttpUrlOrNull() ?: throw SubsonicException(-1, str(R.string.error_bad_address, addr))
        val path = base.encodedPath.trimEnd('/') + "/rest/" + method + ".view"
        val b = base.newBuilder().encodedPath(path)
        authParams().forEach { (k, v) -> b.addQueryParameter(k, v) }
        extra.forEach { (k, v) -> if (v != null) b.addQueryParameter(k, v) }
        extraList.forEach { (k, v) -> if (v != null) b.addQueryParameter(k, v) }
        return b.build()
    }

    // 首选流媒体格式/最大比特率（设置页网络区，对齐 Flutter 版，默认 mp3）
    var streamFormat: String = "mp3"
    /** 最大比特率分 Wi-Fi / 移动网络两档，按当前网络类型自动选用（对齐 Flutter） */
    @Volatile var maxBitRateWifi: Int = 0
    @Volatile var maxBitRateMobile: Int = 0

    /** 当前生效的最大比特率：Wi-Fi/以太网走 Wi-Fi 档，其余（含无网络）走移动网络档 */
    fun effectiveMaxBitRate(): Int {
        val cm = context?.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? android.net.ConnectivityManager
        val caps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val wifi = caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_ETHERNET) == true
        return if (wifi) maxBitRateWifi else maxBitRateMobile
    }

    fun streamUri(songId: String): String {
        val bitRate = effectiveMaxBitRate()
        return uri("stream", mapOf(
            "id" to songId,
            "format" to streamFormat.ifEmpty { null },
            "maxBitRate" to if (bitRate > 0) bitRate.toString() else null,
        )).toString()
    }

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
        try {
            return getOnce(method, extra, extraList)
        } catch (e: java.io.IOException) {
            // 混合模式无缝切换：当前地址连不上，切另一个候选地址重试一次
            val cands = config?.candidates().orEmpty()
            val other = cands.firstOrNull { it != activeAddress }
            if (config?.mode == ServerMode.HYBRID && other != null) {
                activeAddress = other
                return getOnce(method, extra, extraList)
            }
            throw e
        }
    }

    /** 探测某地址是否可达（混合模式选路用，短超时） */
    suspend fun probe(address: String): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val prev = activeAddress
        activeAddress = address
        try { getOnce("ping"); true } catch (_: Exception) { false } finally { activeAddress = prev }
    }

    private suspend fun getOnce(method: String, extra: Map<String, String?> = emptyMap(), extraList: List<Pair<String, String?>> = emptyList()): XmlNode {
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

    /** 流式下载歌曲到本地文件（先写临时文件再改名，避免半截文件；可取消，带进度回调） */
    suspend fun downloadToFile(
        songId: String,
        target: java.io.File,
        onProgress: (downloaded: Long, total: Long) -> Unit = { _, _ -> },
    ) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val url = uri("stream", mapOf("id" to songId))
            val req = Request.Builder().url(url).build()
            val tmp = java.io.File(target.absolutePath + ".tmp")
            try {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw SubsonicException(-1, "HTTP ${resp.code}")
                    val body = resp.body!!
                    val total = body.contentLength()
                    var done = 0L
                    body.byteStream().use { input ->
                        tmp.outputStream().use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                ensureActive()
                                val n = input.read(buf)
                                if (n < 0) break
                                output.write(buf, 0, n)
                                done += n
                                onProgress(done, total)
                            }
                        }
                    }
                }
                if (!tmp.renameTo(target)) {
                    tmp.delete()
                    throw SubsonicException(-1, str(R.string.error_download_save))
                }
            } catch (e: Exception) {
                tmp.delete()
                throw e
            }
        }
    }
}
