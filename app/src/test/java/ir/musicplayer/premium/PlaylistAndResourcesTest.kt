package ir.musicplayer.premium

import ir.musicplayer.premium.data.ListSort
import ir.musicplayer.premium.data.PlaylistRules
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.data.TrackQueries
import ir.musicplayer.premium.util.Formatters
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistAndResourcesTest {

    private fun t(id: Long, title: String, ms: Long) = Track(id, title, "", "", ms, id)

    @Test fun renameNormalizesNames() {
        assertEquals("Road trip", PlaylistRules.normalizeName("  Road trip  "))
        assertNull(PlaylistRules.normalizeName("   "))
        assertNull(PlaylistRules.normalizeName(""))
        val long = PlaylistRules.normalizeName("x".repeat(100))!!
        assertEquals(PlaylistRules.MAX_NAME_LENGTH, long.length)
        assertEquals("پلی‌لیست من", PlaylistRules.normalizeName(" پلی‌لیست من "))
    }

    @Test fun playlistSorting() {
        val list = listOf(t(1, "Zed", 100), t(2, "Alpha", 300), t(3, "Mid", 200))
        assertEquals(listOf(1L, 2L, 3L), TrackQueries.sortList(list, ListSort.ADDED).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), TrackQueries.sortList(list, ListSort.TITLE).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), TrackQueries.sortList(list, ListSort.DURATION).map { it.id })
    }

    @Test fun totalDurationSplit() {
        assertEquals(Pair(0, 0), Formatters.hoursMinutes(0))
        assertEquals(Pair(0, 1), Formatters.hoursMinutes(30_000))
        assertEquals(Pair(0, 59), Formatters.hoursMinutes(59 * 60_000L))
        assertEquals(Pair(2, 5), Formatters.hoursMinutes(125 * 60_000L))
    }

    // ---- translations (reads the real resource files; needs no device) ------------------------

    private fun readStrings(vararg candidates: String): Map<String, String> {
        val file = candidates.map { File(it) }.first { it.exists() }
        val regex = Regex("<string name=\"([a-z_0-9]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
        return regex.findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }
    }

    private val fa get() = readStrings("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml")
    private val en get() = readStrings("src/main/res/values-en/strings.xml", "app/src/main/res/values-en/strings.xml")
    private val persian = Regex("[\\u0600-\\u06FF]")
    private val placeholder = Regex("%\\d\\$[sd]")

    @Test fun persianAndEnglishHaveTheSameKeys() {
        assertEquals(fa.keys, en.keys)
        assertTrue(fa.size > 100)
    }

    @Test fun placeholdersMatchBetweenLanguages() {
        for (key in fa.keys) {
            val a = placeholder.findAll(fa.getValue(key)).map { it.value }.toSet()
            val b = placeholder.findAll(en.getValue(key)).map { it.value }.toSet()
            assertEquals("placeholders differ for $key", a, b)
        }
    }

    @Test fun persianStringsArePersianAndEnglishStringsAreNot() {
        val noLetters = setOf("language_en", "count_and_duration")
        for ((key, value) in fa) {
            if (key !in noLetters) assertTrue("fa/$key has no Persian text", persian.containsMatchIn(value))
        }
        for ((key, value) in en) {
            if (key != "language_fa") assertTrue("en/$key contains Persian text", !persian.containsMatchIn(value))
        }
    }
}
