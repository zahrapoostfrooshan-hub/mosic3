package ir.musicplayer.premium

import ir.musicplayer.premium.data.EffectSettings
import ir.musicplayer.premium.data.EffectSettingsStore
import ir.musicplayer.premium.data.EqPreset
import ir.musicplayer.premium.data.KeyValueStore
import ir.musicplayer.premium.data.VisualizerStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class MapStore(val map: MutableMap<String, String> = mutableMapOf()) : KeyValueStore {
    override fun get(key: String): String? = map[key]
    override fun putAll(values: Map<String, String>) { map.putAll(values) }
}

class EffectSettingsTest {

    @Test fun defaultsAreSensible() {
        val d = EffectSettings()
        assertFalse(d.eqEnabled)
        assertEquals(EqPreset.NORMAL, d.preset)
        assertTrue(d.bandLevels.isEmpty())
        assertFalse(d.bassEnabled)
        assertEquals(500, d.bassStrength)
        assertEquals(VisualizerStyle.BARS, d.visualizerStyle)
        assertTrue(d.animationsEnabled)
    }

    @Test fun emptyStoreLoadsDefaults() {
        assertEquals(EffectSettings(), EffectSettingsStore(MapStore()).load())
    }

    @Test fun settingsSurviveSaveAndLoad() {
        val kv = MapStore()
        val saved = EffectSettings(
            eqEnabled = true, preset = EqPreset.ROCK, bandLevels = listOf(100, -200, 0, 300, 450),
            bassEnabled = true, bassStrength = 800, visualizerStyle = VisualizerStyle.CIRCLE, animationsEnabled = false
        )
        EffectSettingsStore(kv).save(saved)
        // A fresh store over the same data simulates an app restart.
        assertEquals(saved, EffectSettingsStore(kv).load())
    }

    @Test fun invalidStoredValuesFallBackToDefaults() {
        val kv = MapStore(
            mutableMapOf(
                "fx_eq_enabled" to "maybe",
                "fx_eq_preset" to "does_not_exist",
                "fx_eq_levels" to "1,x,3",
                "fx_bass_strength" to "abc",
                "fx_visualizer" to "weird",
                "fx_animations" to "2"
            )
        )
        assertEquals(EffectSettings(), EffectSettingsStore(kv).load())
    }

    @Test fun bassStrengthIsClampedToDeviceRange() {
        assertEquals(1000, EffectSettingsStore(MapStore(mutableMapOf("fx_bass_strength" to "5000"))).load().bassStrength)
        assertEquals(0, EffectSettingsStore(MapStore(mutableMapOf("fx_bass_strength" to "-4"))).load().bassStrength)
    }

    @Test fun savingDoesNotTouchUnrelatedKeys() {
        val kv = MapStore(mutableMapOf("language" to "en", "theme" to "LIGHT"))
        EffectSettingsStore(kv).save(EffectSettings())
        assertEquals("en", kv.get("language"))
        assertEquals("LIGHT", kv.get("theme"))
    }

    @Test fun levelCodecRoundTrip() {
        assertEquals(listOf(-100, 0, 250), EffectSettingsStore.decodeLevels(EffectSettingsStore.encodeLevels(listOf(-100, 0, 250))))
        assertNull(EffectSettingsStore.decodeLevels(""))
        assertNull(EffectSettingsStore.decodeLevels(null))
        assertNull(EffectSettingsStore.decodeLevels("1,,2"))
    }
}
