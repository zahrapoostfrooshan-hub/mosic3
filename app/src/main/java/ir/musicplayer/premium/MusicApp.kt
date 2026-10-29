package ir.musicplayer.premium

import android.app.Application
import ir.musicplayer.premium.audio.AudioEffectsHub
import ir.musicplayer.premium.data.AppDatabase
import ir.musicplayer.premium.data.MusicRepository
import ir.musicplayer.premium.data.Prefs
import ir.musicplayer.premium.playback.PlaybackConnection

class MusicApp : Application() {
    lateinit var prefs: Prefs
        private set
    lateinit var repository: MusicRepository
        private set
    lateinit var playback: PlaybackConnection
        private set
    lateinit var effects: AudioEffectsHub
        private set

    override fun onCreate() {
        super.onCreate()
        prefs = Prefs(this)
        repository = MusicRepository(this, AppDatabase.create(this).dao(), prefs)
        effects = AudioEffectsHub(this, prefs)
        playback = PlaybackConnection(this)
    }
}
