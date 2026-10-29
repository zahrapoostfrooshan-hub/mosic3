package ir.musicplayer.premium.data

import android.content.Context
import android.provider.MediaStore

object MediaStoreScanner {

    /** Reads audio files from MediaStore. Runs on the caller's thread; call from a background dispatcher. */
    fun scan(context: Context, minDurationMs: Long): List<Track> {
        val out = ArrayList<Track>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            arrayOf(minDurationMs.toString()),
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val addedCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            while (c.moveToNext()) {
                val rawTitle = c.getString(titleCol)
                val title = if (rawTitle.isNullOrBlank()) {
                    (c.getString(nameCol) ?: "").substringBeforeLast('.')
                } else rawTitle
                out.add(
                    Track(
                        id = c.getLong(idCol),
                        title = title.ifBlank { "—" },
                        artist = cleanUnknown(c.getString(artistCol)),
                        album = cleanUnknown(c.getString(albumCol)),
                        durationMs = c.getLong(durCol),
                        dateAddedSec = c.getLong(addedCol)
                    )
                )
            }
        }
        return out
    }

    private fun cleanUnknown(value: String?): String =
        if (value.isNullOrBlank() || value == "<unknown>") "" else value
}
