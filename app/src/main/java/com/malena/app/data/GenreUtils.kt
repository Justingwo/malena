package com.malena.app.data

/** 流派白名单（对齐 Flutter genre_utils）：只显示 12 类，按此顺序，匹配不论大小写/分隔符 */
object GenreUtils {
    // 显示名 -> 别名集合（归一化后比较）
    val whitelist: List<Pair<String, List<String>>> = listOf(
        "摇滚" to listOf("rock", "摇滚", "rockmusic", "摇滚乐", "classicrock"),
        "古典" to listOf("classical", "classicalmusic", "classic", "古典", "古典音乐", "古典乐"),
        "流行" to listOf("pop", "流行", "popmusic", "流行音乐", "流行乐", "cpop", "华语流行", "jpop", "日本流行", "kpop", "韩国流行"),
        "新世纪" to listOf("newage", "newagemusic", "新世纪", "新世纪音乐"),
        "民谣" to listOf("folk", "folkmusic", "民谣", "民间音乐"),
        "歌剧" to listOf("opera", "operatic", "歌剧"),
        "迪斯科" to listOf("disco", "迪斯科", "的士高"),
        "舞曲" to listOf("dance", "dancemusic", "舞曲"),
        "蓝调" to listOf("blues", "bluesmusic", "蓝调", "布鲁斯"),
        "原声带" to listOf("soundtrack", "soundtracks", "bgm", "ost", "score", "原声带", "原声", "原声音乐", "配乐", "背景音乐", "soundtrackbgm"),
        "动漫" to listOf("anime", "animemusic", "动漫", "动画", "acg", "二次元"),
        "电影" to listOf("film", "filmmusic", "movie", "moviemusic", "cinema", "电影", "电影音乐", "影视"),
    )

    private fun normalize(raw: String): String =
        raw.trim().lowercase().replace(Regex("[\\s\\-_/·.()（）\\[\\]]+"), "")

    /** 原始流派名 -> 白名单显示名；不匹配返回 null。精确别名优先，其次包含式（R&B 排除在蓝调外） */
    fun canonical(raw: String): String? {
        val n = normalize(raw)
        if (n.isEmpty()) return null
        for ((display, aliases) in whitelist) {
            if (aliases.any { normalize(it) == n }) return display
        }
        if (n == "r&b" || n == "rnb" || n.contains("节奏布鲁斯")) return null
        // 包含式：Classic Rock 归摇滚（先于古典）、popular 不误归流行
        val ordered = listOf("摇滚", "蓝调", "古典", "原声带", "动漫", "电影", "歌剧", "迪斯科", "新世纪", "民谣", "舞曲", "流行")
        for (display in ordered) {
            val aliases = whitelist.first { it.first == display }.second
            if (aliases.any { a ->
                    val na = normalize(a)
                    na.length >= 3 && n.contains(na) && !(display == "流行" && n.contains("popular"))
                }
            ) return display
        }
        return null
    }

    data class GenreGroup(
        val display: String,
        val rawNames: List<String>,
        val songCount: Int,
        val albumCount: Int,
    )

    /** 把服务器流派列表按白名单合并（同义合并、歌曲数相加），按白名单顺序输出 */
    fun group(genres: List<Genre>): List<GenreGroup> {
        val byDisplay = mutableMapOf<String, MutableList<Genre>>()
        for (g in genres) {
            val display = canonical(g.name) ?: continue
            byDisplay.getOrPut(display) { mutableListOf() }.add(g)
        }
        return whitelist.mapNotNull { (display, _) ->
            val list = byDisplay[display] ?: return@mapNotNull null
            GenreGroup(
                display = display,
                rawNames = list.map { it.name },
                songCount = list.sumOf { it.songCount },
                albumCount = list.sumOf { it.albumCount },
            )
        }
    }
}
