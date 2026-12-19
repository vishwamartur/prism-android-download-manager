package site.prism.downloadmanager

import android.content.Context
import org.libtorrent4j.SessionManager
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.swig.torrent_flags_t
import java.io.File
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.ConcurrentHashMap

internal data class TorrentSnapshot(
    val id: String,
    val name: String,
    val progress: Float,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val downloadRate: Int,
    val uploadRate: Int,
    val peers: Int,
    val seeds: Int,
    val paused: Boolean,
    val finished: Boolean
)

/**
 * Process-wide libtorrent session. Native calls are made from Dispatchers.IO,
 * never from the UI thread. This beta engine currently keeps handles in memory.
 */
internal class TorrentEngine private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val session = SessionManager()
    private val handles = ConcurrentHashMap<String, TorrentHandle>()

    @Synchronized
    fun start() {
        if (!session.isRunning) {
            session.start()
            session.startDht()
        }
    }

    fun addMagnet(magnetUri: String): Result<Unit> = runCatching {
        require(parseTorrentInput(magnetUri) is TorrentInput.Magnet) {
            "Enter a valid magnet link containing a BitTorrent info hash."
        }
        val hash = magnetInfoHash(magnetUri)
        start()
        session.download(magnetUri, downloadDirectory(), torrent_flags_t())
        registerHandle(hash)
    }

    fun addTorrentFile(torrentFile: File): Result<Unit> = runCatching {
        require(torrentFile.isFile && torrentFile.canRead()) { "The selected .torrent file cannot be read." }
        start()
        val info = TorrentInfo(torrentFile)
        require(info.isValid) { "The selected file is not a valid torrent document." }
        session.download(info, downloadDirectory())
        registerHandle(info.infoHash().toHex())
    }

    fun snapshots(): List<TorrentSnapshot> = handles.entries.mapNotNull { (id, handle) ->
        runCatching {
            if (!handle.isValid) return@mapNotNull null
            val status = handle.status(true)
            val state = status.state().toString().uppercase()
            TorrentSnapshot(
                id = id,
                name = status.name().ifBlank { "Fetching torrent metadata…" },
                progress = status.progress().coerceIn(0f, 1f),
                downloadedBytes = status.totalDone(),
                totalBytes = status.total(),
                downloadRate = status.downloadRate(),
                uploadRate = status.uploadRate(),
                peers = status.numPeers(),
                seeds = status.numSeeds(),
                paused = state.contains("PAUSED"),
                finished = status.isFinished()
            )
        }.getOrNull()
    }.sortedBy { it.name.lowercase() }

    fun pause(id: String): Result<Unit> = changeTorrent(id) { it.pause() }
    fun resume(id: String): Result<Unit> = changeTorrent(id) { it.resume() }

    fun remove(id: String): Result<Unit> = runCatching {
        val handle = handles[id] ?: error("Torrent is no longer in this session.")
        if (handle.isValid) session.remove(handle)
        handles.remove(id)
    }

    private fun changeTorrent(id: String, action: (TorrentHandle) -> Unit): Result<Unit> = runCatching {
        val handle = handles[id] ?: error("Torrent is no longer in this session.")
        require(handle.isValid) { "Torrent is no longer active." }
        action(handle)
    }

    private fun registerHandle(hash: String) {
        val handle = session.find(Sha1Hash.parseHex(hash))
            ?: error("The torrent was submitted but its session handle was not available yet. Refresh and retry.")
        handles[hash] = handle
    }

    private fun downloadDirectory(): File {
        val base = appContext.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
            ?: appContext.filesDir
        val directory = File(base, "Torrents")
        check(directory.exists() || directory.mkdirs()) { "Could not create torrent download folder." }
        return directory
    }

    private fun magnetInfoHash(magnet: String): String {
        val query = magnet.substringAfter('?', "")
        val exactTopic = query.split('&').firstNotNullOfOrNull { parameter ->
            val key = parameter.substringBefore('=')
            val value = URLDecoder.decode(parameter.substringAfter('=', ""), StandardCharsets.UTF_8.name())
            if (key.equals("xt", true) && value.startsWith("urn:btih:", true)) value else null
        } ?: error("Magnet link is missing its BitTorrent info hash.")
        val hash = exactTopic.substringAfter("urn:btih:", "")
        if (hash.matches(Regex("[A-Fa-f0-9]{40}"))) return hash.lowercase()
        require(hash.matches(Regex("[A-Za-z2-7]{32}"))) { "Unsupported BitTorrent info hash." }
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        var buffer = 0
        var bits = 0
        val bytes = ArrayList<Byte>(20)
        hash.uppercase().forEach { char ->
            val value = alphabet.indexOf(char)
            require(value >= 0) { "Invalid base32 info hash." }
            buffer = (buffer shl 5) or value
            bits += 5
            if (bits >= 8) {
                bits -= 8
                bytes.add(((buffer shr bits) and 0xff).toByte())
            }
        }
        require(bytes.size == 20) { "Invalid base32 info hash length." }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun pauseAll() { session.pause() }
    fun resumeAll() { session.resume() }
    fun downloadRateBytesPerSecond(): Long = session.downloadRate()
    fun uploadRateBytesPerSecond(): Long = session.uploadRate()
    fun connectedDhtNodes(): Long = session.dhtNodes()

    companion object {
        @Volatile private var instance: TorrentEngine? = null
        fun get(context: Context): TorrentEngine =
            instance ?: synchronized(this) {
                instance ?: TorrentEngine(context).also { instance = it }
            }
    }
}
