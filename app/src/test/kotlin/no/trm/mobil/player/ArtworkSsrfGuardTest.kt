package no.trm.mobil.player

import no.trm.mobil.lyrion.LyrionFormatters
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkSsrfGuardTest {

    @Test
    fun allowsOnlyLoopbackArtworkPathsAndPublicHttps() {
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/music/42/cover_800x800_o"))
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/imageproxy/https%3A%2F%2Fcdn.example%2Fa.jpg/image.png"))
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/plugins/TrmTouchBoard/html/logos/p2.png"))
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("local://tile/nrk"))
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("https://gfx.nrk.no/abc.jpg"))

        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/jsonrpc.js"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/plugins/TrmMobilServer/settings/basic.html"))
        assertFalse(
            ArtworkTokenRegistry.isAllowedArtworkSourceUrl(
                "http://127.0.0.1:9000/plugins/TrmHjemmeforbindelse/settings/basic.html?h_000420000001_tillat=1"
            )
        )
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/status.html?p0=playlist"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("http://127.0.0.1:9000/material/"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("https://127.0.0.1:9000/music/1/cover.jpg"))
        val lanIp = listOf("192", "168", "1", "1").joinToString(".")
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("https://$lanIp/a.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkSourceUrl("https://10.0.0.10/a.jpg"))
    }

    @Test
    fun blocksRedirectsToLoopbackPrivateAndHttp() {
        assertTrue(ArtworkTokenRegistry.isAllowedArtworkRedirect("https://cdn.example.com/art/cover.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkRedirect("http://127.0.0.1:9000/music/1/cover.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkRedirect("http://127.0.0.1:9000/plugins/TrmHjemmeforbindelse/settings/basic.html"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkRedirect("https://localhost/music/1/cover.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkRedirect("https://10.0.0.10/cover.jpg"))
        assertFalse(ArtworkTokenRegistry.isAllowedArtworkRedirect("http://cdn.example.com/art/cover.jpg"))
    }

    @Test
    fun normalizeArtworkUrlDropsWrappedPrivateOrLoopbackImageProxyTargets() {
        assertNull(
            LyrionFormatters.normalizeArtworkUrl(
                "/imageproxy/http%3A%2F%2F127.0.0.1%3A9000%2Fsettings%2Fbasic.html/image.png"
            )
        )
        assertNull(
            LyrionFormatters.normalizeArtworkUrl(
                "/imageproxy/https%3A%2F%2F10.0.0.10%2Fsecret.png/image.png"
            )
        )
    }
}
