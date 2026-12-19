package site.prism.downloadmanager

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TorrentInputTest {
    @Test fun acceptsValidMagnetWithBtih() {
        val value = "magnet:?xt=urn:btih:0123456789012345678901234567890123456789&dn=test"
        assertEquals(TorrentInput.Magnet(value), parseTorrentInput(value))
    }

    @Test fun acceptsBase32Btih() {
        val value = "magnet:?xt=urn:btih:ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        assertEquals(TorrentInput.Magnet(value), parseTorrentInput(value))
    }

    @Test fun rejectsMagnetWithoutInfoHash() {
        assertNull(parseTorrentInput("magnet:?dn=missing-hash"))
    }

    @Test fun rejectsMalformedInfoHash() {
        assertNull(parseTorrentInput("magnet:?xt=urn:btih:abc"))
    }

    @Test fun acceptsContentTorrentDocument() {
        val value = "content://com.android.providers.downloads.documents/document/primary%3ADownload%2Fsample.torrent"
        assertEquals(TorrentInput.TorrentFile(value), parseTorrentInput(value))
    }

    @Test fun rejectsHttpAndTraversalLikeInputs() {
        assertNull(parseTorrentInput("https://example.com/file.torrent"))
        assertNull(parseTorrentInput("magnet:?xt=urn:btih:abc def"))
    }
}
