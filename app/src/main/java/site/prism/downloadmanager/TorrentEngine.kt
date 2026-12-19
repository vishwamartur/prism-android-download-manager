package site.prism.downloadmanager

import android.content.Context
import org.libtorrent4j.SessionManager
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.swig.torrent_flags_t
import java.io.File

/**
 * Process-wide libtorrent session. The caller must invoke these methods off the
 * main thread: starting/stopping the native session can block.
 *
 * This first engine milestone supports magnet downloads. Torrent document
 * parsing, durable resume data and per-torrent controls are added separately.
 */
internal class TorrentEngine private constructor(context: Context) {
    private val appContext = context.applicationContext
    private val session = SessionManager()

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
        start()
        val directory = File(
            appContext.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
            "Torrents"
        )
        check(directory.exists() || directory.mkdirs()) { "Could not create torrent download folder." }
        session.download(magnetUri, directory, torrent_flags_t())
    }

    fun addTorrentFile(torrentFile: File): Result<Unit> = runCatching {
        require(torrentFile.isFile && torrentFile.canRead()) { "The selected .torrent file cannot be read." }
        start()
        val info = TorrentInfo(torrentFile)
        require(info.isValid) { "The selected file is not a valid torrent document." }
        val directory = File(appContext.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS), "Torrents")
        check(directory.exists() || directory.mkdirs()) { "Could not create torrent download folder." }
        session.download(info, directory)
    }
    fun pauseAll() {
        session.pause()
    }

    fun resumeAll() {
        session.resume()
    }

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
