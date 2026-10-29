package ir.musicplayer.premium.data

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import java.util.Locale

const val FAVORITES_ID = -1L

data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val dateAddedSec: Long
) {
    val uri: Uri
        get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
}

enum class SortOrder { RECENT, TITLE, ARTIST, ALBUM }

/** Sorting for playlist / favorites lists. ADDED keeps the order in which tracks were added. */
enum class ListSort { ADDED, TITLE, ARTIST, ALBUM, DURATION }

data class TrackGroup(val name: String, val tracks: List<Track>)

data class SearchResults(
    val tracks: List<Track>,
    val artists: List<TrackGroup>,
    val albums: List<TrackGroup>,
    val isBlankQuery: Boolean
) {
    val isEmpty: Boolean get() = tracks.isEmpty() && artists.isEmpty() && albums.isEmpty()

    companion object {
        val EMPTY = SearchResults(emptyList(), emptyList(), emptyList(), true)
    }
}

object TrackQueries {

    /** Lower-cases and unifies Arabic/Persian letter variants so searches match both. */
    fun normalize(s: String): String =
        s.lowercase(Locale.ROOT)
            .replace('ي', 'ی')
            .replace('ك', 'ک')
            .replace('\u200c', ' ')
            .trim()

    fun sort(tracks: List<Track>, order: SortOrder): List<Track> = when (order) {
        SortOrder.RECENT -> tracks.sortedByDescending { it.dateAddedSec }
        SortOrder.TITLE -> tracks.sortedBy { normalize(it.title) }
        SortOrder.ARTIST -> tracks.sortedWith(
            compareBy<Track>({ it.artist.isBlank() }, { normalize(it.artist) }, { normalize(it.title) })
        )
        SortOrder.ALBUM -> tracks.sortedWith(
            compareBy<Track>({ it.album.isBlank() }, { normalize(it.album) }, { normalize(it.title) })
        )
    }

    fun sortList(tracks: List<Track>, sort: ListSort): List<Track> = when (sort) {
        ListSort.ADDED -> tracks
        ListSort.TITLE -> sort(tracks, SortOrder.TITLE)
        ListSort.ARTIST -> sort(tracks, SortOrder.ARTIST)
        ListSort.ALBUM -> sort(tracks, SortOrder.ALBUM)
        ListSort.DURATION -> tracks.sortedByDescending { it.durationMs }
    }

    fun search(all: List<Track>, query: String): SearchResults {
        val q = normalize(query)
        if (q.isEmpty()) return SearchResults.EMPTY
        val matched = all.filter {
            normalize(it.title).contains(q) ||
                normalize(it.artist).contains(q) ||
                normalize(it.album).contains(q)
        }
        val artists = all
            .filter { it.artist.isNotBlank() && normalize(it.artist).contains(q) }
            .groupBy { it.artist }
            .map { TrackGroup(it.key, it.value) }
            .sortedBy { normalize(it.name) }
        val albums = all
            .filter { it.album.isNotBlank() && normalize(it.album).contains(q) }
            .groupBy { it.album }
            .map { TrackGroup(it.key, it.value) }
            .sortedBy { normalize(it.name) }
        return SearchResults(matched, artists, albums, false)
    }

    /** Maps stored ids to tracks that still exist, keeping the stored order. */
    fun resolve(ids: List<Long>, tracks: List<Track>): List<Track> {
        val byId = tracks.associateBy { it.id }
        return ids.mapNotNull { byId[it] }
    }
}
