package ir.musicplayer.premium.data

object PlaylistRules {
    const val MAX_NAME_LENGTH = 40

    /** Trims and limits a playlist name; returns null when nothing usable is left. */
    fun normalizeName(raw: String): String? {
        val name = raw.trim().take(MAX_NAME_LENGTH).trim()
        return name.ifEmpty { null }
    }
}
