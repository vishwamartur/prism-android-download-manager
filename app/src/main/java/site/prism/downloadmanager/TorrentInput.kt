package site.prism.downloadmanager

import java.net.URI

/** Accepted torrent inputs are magnet URIs or local .torrent documents. */
internal sealed interface TorrentInput {
    data class Magnet(val uri: String) : TorrentInput
    data class TorrentFile(val uri: String) : TorrentInput
}

internal fun parseTorrentInput(raw: String): TorrentInput? {
    val value = raw.trim()
    if (value.isEmpty() || value.any { it.isWhitespace() || it.isISOControl() }) return null
    if (value.startsWith("magnet:", ignoreCase = true)) {
        val uri = runCatching { URI(value) }.getOrNull() ?: return null
        if (!uri.scheme.equals("magnet", ignoreCase = true)) return null
        val params = uri.rawQuery.orEmpty().split('&')
        if (params.none { it.substringBefore('=').equals("xt", true) && it.substringAfter('=', "").startsWith("urn:btih:", true) }) return null
        return TorrentInput.Magnet(value)
    }
    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (!uri.scheme.equals("content", true) && !uri.scheme.equals("file", true)) return null
    if (uri.path?.endsWith(".torrent", ignoreCase = true) != true) return null
    return TorrentInput.TorrentFile(value)
}
