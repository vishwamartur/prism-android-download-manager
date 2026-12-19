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

        // Magnet URIs are opaque URIs in java.net.URI, so rawQuery is null.
        // Parse the query from the original string after validating the URI.
        val query = value.substringAfter('?', missingDelimiterValue = "")
        val hasInfoHash = query.split('&').any { parameter ->
            val key = parameter.substringBefore('=')
            val payload = parameter.substringAfter('=', missingDelimiterValue = "")
            if (!key.equals("xt", ignoreCase = true) || !payload.startsWith("urn:btih:", ignoreCase = true)) {
                false
            } else {
                val hash = payload.substringAfter("urn:btih:", missingDelimiterValue = "")
                hash.matches(Regex("[A-Fa-f0-9]{40}")) ||
                    hash.matches(Regex("[A-Z2-7a-z]{32}"))
            }
        }
        if (!hasInfoHash) return null
        return TorrentInput.Magnet(value)
    }

    val uri = runCatching { URI(value) }.getOrNull() ?: return null
    if (!uri.scheme.equals("content", true) && !uri.scheme.equals("file", true)) return null
    if (uri.path?.endsWith(".torrent", ignoreCase = true) != true) return null
    return TorrentInput.TorrentFile(value)
}
