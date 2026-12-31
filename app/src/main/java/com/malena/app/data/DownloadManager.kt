package com.malena.app.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** 单首已下载歌曲的记录 */
data class DownloadEntry(
    val song: Song,
    val filePath: String,
    val sizeBytes: Long,
    val downloadedAt: Long,
)

enum class DownloadStatus { QUEUED, DOWNLOADING, FAILED }

/** 下载队列中的任务（排队 / 下载中带进度 / 失败可重试） */
data class DownloadTask(
    val song: Song,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    /** 0f..1f，未知总大小时为 -1f */
    val progress: Float = -1f,
    val error: String? = null,
)

/**
 * 歌曲下载管理：下载到应用私有目录，元数据存 JSON。
 * 队列串行下载（整张专辑/歌单入队不打爆服务器），支持取消、删除、失败重试。
 * 播放时优先使用本地文件（见 PlayerConnection），流式边下边播缓存由 PlaybackService 的 SimpleCache 负责。
 */
class DownloadManager private constructor(private val context: Context) {

    companion object {
        @Volatile
        private var instance: DownloadManager? = null

        fun get(context: Context): DownloadManager =
            instance ?: synchronized(this) {
                instance ?: DownloadManager(context.applicationContext).also { instance = it }
            }

        /** 已初始化时返回实例（供播放内核等无 Context 场景使用） */
        fun instanceOrNull(): DownloadManager? = instance
    }

    private val dir: File
        get() = File(context.filesDir, "downloads").apply { mkdirs() }

    private val metaFile: File
        get() = File(context.filesDir, "downloads.json")

    private val _entries = MutableStateFlow<List<DownloadEntry>>(emptyList())
    val entries: StateFlow<List<DownloadEntry>> = _entries.asStateFlow()

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    /** 兼容旧调用方：正在排队/下载的歌曲 id 集合 */
    private val _downloading = MutableStateFlow<Set<String>>(emptySet())
    val downloading: StateFlow<Set<String>> = _downloading.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var worker: Job? = null
    private var workerGen = 0
    private var client: SubsonicClient? = null
    private val lock = Any()

    init {
        loadMeta()
    }

    private fun loadMeta() {
        _entries.value = try {
            val arr = JSONArray(metaFile.takeIf { it.exists() }?.readText() ?: "[]")
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DownloadEntry(
                    song = Song(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        artist = o.optString("artist", "").ifEmpty { null },
                        artistId = o.optString("artistId", "").ifEmpty { null },
                        albumId = o.optString("albumId", "").ifEmpty { null },
                        album = o.optString("album", "").ifEmpty { null },
                        duration = o.optInt("duration"),
                        track = o.optInt("track"),
                        coverArt = o.optString("coverArt", "").ifEmpty { null },
                        genre = o.optString("genre", "").ifEmpty { null },
                        suffix = o.optString("suffix", "").ifEmpty { null },
                        bitRate = if (o.has("bitRate")) o.optInt("bitRate") else null,
                    ),
                    filePath = o.getString("filePath"),
                    sizeBytes = o.getLong("size"),
                    downloadedAt = o.getLong("at"),
                )
            }.filter { File(it.filePath).exists() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveMeta() {
        try {
            val arr = JSONArray()
            _entries.value.forEach { e ->
                arr.put(JSONObject().apply {
                    put("id", e.song.id)
                    put("title", e.song.title)
                    e.song.artist?.let { put("artist", it) }
                    e.song.artistId?.let { put("artistId", it) }
                    e.song.albumId?.let { put("albumId", it) }
                    e.song.album?.let { put("album", it) }
                    put("duration", e.song.duration)
                    put("track", e.song.track)
                    e.song.coverArt?.let { put("coverArt", it) }
                    e.song.genre?.let { put("genre", it) }
                    e.song.suffix?.let { put("suffix", it) }
                    e.song.bitRate?.let { put("bitRate", it) }
                    put("filePath", e.filePath)
                    put("size", e.sizeBytes)
                    put("at", e.downloadedAt)
                })
            }
            metaFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }

    private fun fileFor(id: String): File =
        File(dir, id.replace(Regex("[^A-Za-z0-9_-]"), "_"))

    fun isDownloaded(id: String): Boolean =
        _entries.value.any { it.song.id == id } && localFile(id) != null

    fun localFile(id: String): File? =
        _entries.value.firstOrNull { it.song.id == id }
            ?.let { File(it.filePath).takeIf { f -> f.exists() } }

    fun totalSizeBytes(): Long = _entries.value.sumOf { it.sizeBytes }

    fun taskFor(id: String): DownloadTask? = _tasks.value.firstOrNull { it.song.id == id }

    private fun setTasks(tasks: List<DownloadTask>) {
        _tasks.value = tasks
        _downloading.value = tasks
            .filter { it.status != DownloadStatus.FAILED }
            .map { it.song.id }
            .toSet()
    }

    private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask) {
        synchronized(lock) {
            setTasks(_tasks.value.map { if (it.song.id == id) transform(it) else it })
        }
    }

    /** 入队一首歌（已下载/已在队列则忽略），返回是否新入队 */
    fun enqueue(song: Song, client: SubsonicClient): Boolean {
        if (isDownloaded(song.id)) return false
        synchronized(lock) {
            if (_tasks.value.any { it.song.id == song.id && it.status != DownloadStatus.FAILED }) {
                return false
            }
            this.client = client
            setTasks(
                _tasks.value.filterNot { it.song.id == song.id } + DownloadTask(song),
            )
        }
        startWorker()
        return true
    }

    /** 整张专辑/歌单入队，返回新入队数量 */
    fun enqueueAll(songs: List<Song>, client: SubsonicClient): Int =
        songs.count { enqueue(it, client) }

    /** 兼容旧调用：入队并立即返回（进度/结果看 tasks/entries 流） */
    suspend fun download(song: Song, client: SubsonicClient): Result<File> {
        localFile(song.id)?.let { return Result.success(it) }
        enqueue(song, client)
        return Result.success(fileFor(song.id))
    }

    /** 取消一首：排队中直接移除，下载中中断传输并删临时文件 */
    fun cancel(songId: String) {
        val task = taskFor(songId) ?: return
        if (task.status == DownloadStatus.DOWNLOADING) {
            // 中断 worker 当前传输；worker 捕获 CancellationException 后继续下一首
            workerGen++
            worker?.cancel()
            worker = null
            synchronized(lock) { setTasks(_tasks.value.filterNot { it.song.id == songId }) }
            fileFor(songId).let { File(it.absolutePath + ".tmp").delete() }
            startWorker()
        } else {
            synchronized(lock) { setTasks(_tasks.value.filterNot { it.song.id == songId }) }
        }
    }

    /** 取消一组（整张专辑/歌单的未完成下载） */
    fun cancelAll(songIds: Collection<String>) {
        val ids = songIds.toSet()
        val downloadingId = _tasks.value
            .firstOrNull { it.status == DownloadStatus.DOWNLOADING && it.song.id in ids }
            ?.song?.id
        synchronized(lock) { setTasks(_tasks.value.filterNot { it.song.id in ids }) }
        if (downloadingId != null) {
            workerGen++
            worker?.cancel()
            worker = null
            File(fileFor(downloadingId).absolutePath + ".tmp").delete()
            startWorker()
        }
    }

    /** 失败重试 */
    fun retry(songId: String, client: SubsonicClient) {
        val task = taskFor(songId) ?: return
        synchronized(lock) { setTasks(_tasks.value.filterNot { it.song.id == songId }) }
        enqueue(task.song, client)
    }

    private fun startWorker() {
        synchronized(lock) {
            if (worker?.isActive == true) return
            val gen = workerGen
            worker = scope.launch { runQueue(gen) }
        }
    }

    private suspend fun runQueue(gen: Int) {
        while (true) {
            if (gen != workerGen) return
            val next = synchronized(lock) {
                val n = _tasks.value.firstOrNull { it.status == DownloadStatus.QUEUED }
                if (n == null && gen == workerGen) worker = null
                n
            } ?: return
            val c = client ?: return
            updateTask(next.song.id) { it.copy(status = DownloadStatus.DOWNLOADING, progress = -1f) }
            try {
                val target = fileFor(next.song.id)
                var lastPercent = -1
                c.downloadToFile(next.song.id, target) { done, total ->
                    if (total > 0) {
                        val percent = (done * 100 / total).toInt()
                        if (percent != lastPercent) {
                            lastPercent = percent
                            updateTask(next.song.id) { it.copy(progress = percent / 100f) }
                        }
                    }
                }
                if (gen != workerGen || taskFor(next.song.id) == null) {
                    // 下载期间被取消：不入账，删掉文件
                    target.delete()
                    return
                }
                synchronized(lock) {
                    _entries.value = _entries.value.filterNot { it.song.id == next.song.id } +
                        DownloadEntry(
                            song = next.song,
                            filePath = target.absolutePath,
                            sizeBytes = target.length(),
                            downloadedAt = System.currentTimeMillis(),
                        )
                    setTasks(_tasks.value.filterNot { it.song.id == next.song.id })
                }
                saveMeta()
            } catch (e: CancellationException) {
                // 被 cancel()/cancelAll() 中断：任务已从队列移除，新 worker 会接手
                throw e
            } catch (e: Exception) {
                fileFor(next.song.id).delete()
                updateTask(next.song.id) {
                    it.copy(status = DownloadStatus.FAILED, progress = -1f, error = e.message)
                }
            }
        }
    }

    /** 删除一首已下载的歌（下载中的先取消） */
    fun delete(songId: String) {
        if (taskFor(songId) != null) cancel(songId)
        val entry = _entries.value.firstOrNull { it.song.id == songId } ?: return
        File(entry.filePath).delete()
        synchronized(lock) {
            _entries.value = _entries.value.filterNot { it.song.id == songId }
        }
        saveMeta()
    }

    /** 删除一组已下载的歌（整张专辑/歌单） */
    fun deleteAll(songIds: Collection<String>) {
        cancelAll(songIds)
        val ids = songIds.toSet()
        _entries.value.filter { it.song.id in ids }.forEach { File(it.filePath).delete() }
        synchronized(lock) {
            _entries.value = _entries.value.filterNot { it.song.id in ids }
        }
        saveMeta()
    }

    /** 清空全部下载（含取消队列） */
    fun clearAll() {
        synchronized(lock) { setTasks(emptyList()) }
        workerGen++
        worker?.cancel()
        worker = null
        _entries.value.forEach { File(it.filePath).delete() }
        dir.listFiles()?.forEach { it.delete() }
        synchronized(lock) { _entries.value = emptyList() }
        saveMeta()
    }
}
