package com.saturne.cut.ui.components.battle

import com.saturne.cut.data.remote.TmdbImageSize
import com.saturne.cut.data.remote.TmdbNetworkClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TmdbImageUrlTest {
    @Test fun sized_urls() {
        assertEquals("https://image.tmdb.org/t/p/w185/a.jpg", TmdbNetworkClient.buildPosterUrl("/a.jpg", TmdbImageSize.W185))
        assertEquals("https://image.tmdb.org/t/p/w342/a.jpg", TmdbNetworkClient.buildPosterUrl("/a.jpg", TmdbImageSize.W342))
        assertEquals("https://image.tmdb.org/t/p/w500/a.jpg", TmdbNetworkClient.buildPosterUrl("/a.jpg", TmdbImageSize.W500))
    }

    @Test fun null_path_gives_null() = assertNull(TmdbNetworkClient.buildPosterUrl(null, TmdbImageSize.W185))

    @Test fun legacy_signature_still_w500() =
        assertEquals("https://image.tmdb.org/t/p/w500/a.jpg", TmdbNetworkClient.buildPosterUrl("/a.jpg"))
}
