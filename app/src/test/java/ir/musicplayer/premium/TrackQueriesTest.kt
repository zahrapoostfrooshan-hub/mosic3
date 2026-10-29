package ir.musicplayer.premium

import ir.musicplayer.premium.data.SortOrder
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.data.TrackQueries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackQueriesTest {

    private fun t(id: Long, title: String, artist: String = "", album: String = "", added: Long = id) =
        Track(id, title, artist, album, 180_000L, added)

    private val library = listOf(
        t(1, "Believer", "Imagine Dragons", "Evolve", added = 10),
        t(2, "Thunder", "Imagine Dragons", "Evolve", added = 30),
        t(3, "Havana", "Camila Cabello", "Camila", added = 20),
        t(4, "بی‌نام", "", "", added = 5),
        t(5, "سلام", "محسن چاوشی", "آلبوم", added = 1)
    )

    @Test fun sortByRecentPutsNewestFirst() {
        assertEquals(listOf(2L, 3L, 1L, 4L, 5L), TrackQueries.sort(library, SortOrder.RECENT).map { it.id })
    }

    @Test fun sortByTitleIsCaseInsensitive() {
        val sorted = TrackQueries.sort(listOf(t(1, "banana"), t(2, "Apple"), t(3, "cherry")), SortOrder.TITLE)
        assertEquals(listOf(2L, 1L, 3L), sorted.map { it.id })
    }

    @Test fun sortByArtistPutsUnknownArtistLast() {
        val sorted = TrackQueries.sort(library, SortOrder.ARTIST)
        assertEquals(4L, sorted.last { it.artist.isBlank() }.id)
        assertTrue(sorted.indexOfFirst { it.artist.isBlank() } > sorted.indexOfFirst { it.id == 3L })
    }

    @Test fun searchMatchesTitleArtistAndAlbum() {
        assertEquals(listOf(1L), TrackQueries.search(library, "believ").tracks.map { it.id })
        assertEquals(setOf(1L, 2L), TrackQueries.search(library, "dragons").tracks.map { it.id }.toSet())
        assertEquals(setOf(3L), TrackQueries.search(library, "camila").tracks.map { it.id }.toSet())
    }

    @Test fun searchBuildsArtistAndAlbumGroups() {
        val r = TrackQueries.search(library, "imagine")
        assertEquals(1, r.artists.size)
        assertEquals(2, r.artists.first().tracks.size)
        val a = TrackQueries.search(library, "evolve")
        assertEquals(1, a.albums.size)
    }

    @Test fun searchTreatsArabicAndPersianLettersAlike() {
        // Arabic yeh / kaf typed on an Arabic keyboard should still find the Persian text.
        assertEquals(listOf(5L), TrackQueries.search(library, "محسن چاوشي").tracks.map { it.id })
        assertEquals(listOf(5L), TrackQueries.search(library, "سلام").tracks.map { it.id })
    }

    @Test fun blankQueryReturnsEmptyBlankResult() {
        val r = TrackQueries.search(library, "   ")
        assertTrue(r.isBlankQuery)
        assertTrue(r.isEmpty)
    }

    @Test fun noMatchGivesEmptyResultNotBlank() {
        val r = TrackQueries.search(library, "zzzz")
        assertTrue(r.isEmpty)
        assertEquals(false, r.isBlankQuery)
    }

    @Test fun resolveKeepsStoredOrderAndSkipsMissingTracks() {
        val resolved = TrackQueries.resolve(listOf(3L, 99L, 1L), library)
        assertEquals(listOf(3L, 1L), resolved.map { it.id })
    }
}
