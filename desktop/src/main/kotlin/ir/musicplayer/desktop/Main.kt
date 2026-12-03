package ir.musicplayer.desktop

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import kotlinx.coroutines.delay
import java.io.File
import java.util.prefs.Preferences
import javax.sound.sampled.*

private val bg = Color(0xFF090D18)
private val panel = Color(0xFF121A2B)
private val muted = Color(0xFF8793AA)
private val cyan = Color(0xFF36E0D0)
private val violet = Color(0xFF9274FF)

data class Track(val file: File) {
    val title: String get() = file.nameWithoutExtension
    val artist: String get() = file.parentFile?.name ?: "Local files"
}

class Player {
    private var clip: Clip? = null
    var playing by mutableStateOf(false)
        private set
    var position by mutableStateOf(0L)
        private set
    var duration by mutableStateOf(0L)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun play(file: File) {
        stop()
        try {
            val source = AudioSystem.getAudioInputStream(file)
            val decoded = AudioFormat(AudioFormat.Encoding.PCM_SIGNED, source.format.sampleRate, 16,
                source.format.channels, source.format.channels * 2, source.format.sampleRate, false)
            val pcm = AudioSystem.getAudioInputStream(decoded, source)
            val audio = AudioSystem.getClip()
            audio.open(pcm)
            source.close()
            pcm.close()
            clip = audio
            duration = audio.microsecondLength
            position = 0L
            audio.addLineListener { event ->
                if (event.type == LineEvent.Type.STOP && audio.microsecondPosition >= audio.microsecondLength - 100_000) {
                    playing = false
                    position = duration
                }
            }
            audio.start()
            playing = true
            error = null
        } catch (e: Exception) {
            error = "پخش این فایل ممکن نشد: ${e.message ?: "فرمت پشتیبانی نمی‌شود"}"
            playing = false
        }
    }

    fun toggle() {
        val c = clip ?: return
        if (c.isRunning) { c.stop(); playing = false } else { c.start(); playing = true }
    }
    fun seek(value: Long) {
        clip?.let { it.microsecondPosition = value.coerceIn(0L, it.microsecondLength); position = it.microsecondPosition }
    }
    fun tick() { clip?.let { if (it.isOpen) { position = it.microsecondPosition; duration = it.microsecondLength } } }
    fun stop() {
        clip?.let { it.stop(); it.close() }
        clip = null
        playing = false
        position = 0L
        duration = 0L
    }
}

fun fmt(micros: Long): String {
    val s = (micros / 1_000_000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Nova Music", resizable = true) {
        MaterialTheme {
            NovaApp()
        }
    }
}

@Composable
private fun NovaApp() {
    val player = remember { Player() }
    val tracks = remember { mutableStateListOf<Track>() }
    val favorites = remember { mutableStateListOf<String>() }
    val prefs = remember { Preferences.userNodeForPackage(NovaAppMarker::class.java) }
    var selected by remember { mutableIntStateOf(-1) }
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("همه آهنگ‌ها") }
    var folder by remember { mutableStateOf("هنوز پوشه‌ای انتخاب نشده") }

    LaunchedEffect(Unit) {
        favorites.addAll(prefs.get("favorites", "").split("|").filter { it.isNotBlank() })
    }
    LaunchedEffect(player) {
        while (true) { player.tick(); delay(350) }
    }
    fun chooseFolder() {
        val chooser = javax.swing.JFileChooser().apply {
            fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
            dialogTitle = "انتخاب پوشه موسیقی"
        }
        if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
            val dir = chooser.selectedFile
            val found = dir.walkTopDown().filter { it.isFile && it.extension.lowercase() in setOf("mp3", "wav", "aiff", "aif") }
                .map { Track(it) }.toList()
            tracks.clear()
            tracks.addAll(found)
            folder = dir.absolutePath
            selected = -1
        }
    }
    val visible = tracks.withIndex().filter { (_, t) ->
        (tab != "علاقه‌مندی‌ها" || t.file.absolutePath in favorites) &&
        (t.title.contains(query, true) || t.artist.contains(query, true))
    }

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(bg, Color(0xFF11152A), bg)))) {
        Row(Modifier.fillMaxSize().padding(22.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(Modifier.width(220.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp)).background(panel).padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(cyan, violet))), Alignment.Center) {
                        Text("N", color = bg, fontSize = 25.sp, fontWeight = FontWeight.Black)
                    }
                    Column {
                        Text("NOVA", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                        Text("MUSIC PLAYER", color = muted, fontSize = 9.sp, letterSpacing = 2.sp)
                    }
                }
                Spacer(Modifier.height(38.dp))
                Text("کتابخانه", color = muted, fontSize = 12.sp)
                Spacer(Modifier.height(12.dp))
                listOf("همه آهنگ‌ها", "علاقه‌مندی‌ها").forEach { item ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(if (tab == item) Color(0xFF243247) else Color.Transparent)
                        .clickable { tab = item }.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (item == "همه آهنگ‌ها") "♫" else "♡", color = cyan, fontSize = 19.sp)
                        Spacer(Modifier.width(12.dp))
                        Text(item, color = if (tab == item) Color.White else muted, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("پوشه موسیقی", color = muted, fontSize = 11.sp)
                Text(folder, color = Color.White, fontSize = 10.sp, maxLines = 3)
                Spacer(Modifier.height(12.dp))
                Button(onClick = ::chooseFolder, colors = ButtonDefaults.buttonColors(backgroundColor = cyan, contentColor = bg),
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) { Text("＋ افزودن پوشه", fontWeight = FontWeight.Bold) }
            }

            Column(Modifier.weight(1f).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("کتابخانه موسیقی", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                        Text("موسیقی‌هایت را در یک فضای تازه تجربه کن", color = muted, fontSize = 12.sp)
                    }
                    OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("جست‌وجوی آهنگ...") },
                        singleLine = true, modifier = Modifier.width(250.dp),
                        colors = TextFieldDefaults.outlinedTextFieldColors(textColor = Color.White, cursorColor = cyan,
                            focusedBorderColor = cyan, unfocusedBorderColor = Color(0xFF34415A), placeholderColor = muted))
                }
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("تعداد آهنگ‌ها", tracks.size.toString(), "♫", Modifier.weight(1f))
                    StatCard("علاقه‌مندی‌ها", favorites.size.toString(), "♡", Modifier.weight(1f))
                    StatCard("وضعیت پخش", if (player.playing) "در حال پخش" else "آماده", "◉", Modifier.weight(1f))
                }
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("فهرست پخش", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text("${visible.size} آهنگ", color = muted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text("عنوان", Modifier.weight(1f), color = muted, fontSize = 11.sp)
                    Text("پوشه", Modifier.width(170.dp), color = muted, fontSize = 11.sp)
                    Text("فرمت", Modifier.width(65.dp), color = muted, fontSize = 11.sp)
                }
                LazyColumn(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(Color(0x66121A2B)).padding(8.dp)) {
                    itemsIndexed(visible) { _, indexed ->
                        val index = indexed.index
                        val track = indexed.value
                        val active = selected == index
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(if (active) Color(0xFF23334A) else Color.Transparent)
                            .clickable { selected = index; player.play(track.file) }
                            .padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                                .background(Brush.linearGradient(listOf(violet, cyan))), Alignment.Center) {
                                Text("♫", color = bg, fontSize = 18.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(track.title, color = if (active) cyan else Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(track.artist, color = muted, fontSize = 11.sp)
                            }
                            Text(track.artist.take(20), Modifier.width(170.dp), color = muted, fontSize = 11.sp, maxLines = 1)
                            Text(track.file.extension.uppercase(), Modifier.width(65.dp), color = muted, fontSize = 10.sp)
                            Text(if (track.file.absolutePath in favorites) "♥" else "♡",
                                Modifier.clickable {
                                    val path = track.file.absolutePath
                                    if (path in favorites) favorites.remove(path) else favorites.add(path)
                                    prefs.put("favorites", favorites.joinToString("|"))
                                }.padding(8.dp), color = if (track.file.absolutePath in favorites) cyan else muted, fontSize = 18.sp)
                        }
                    }
                    if (visible.isEmpty()) item {
                        Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("♫", color = violet, fontSize = 38.sp)
                            Text(if (tracks.isEmpty()) "برای شروع، یک پوشه موسیقی انتخاب کن" else "آهنگی پیدا نشد", color = Color.White)
                            Text("MP3 ،WAV و AIFF پشتیبانی می‌شوند", color = muted, fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                PlayerBar(
                    title = tracks.getOrNull(selected)?.title ?: "هنوز آهنگی انتخاب نشده",
                    artist = tracks.getOrNull(selected)?.artist ?: "Nova Music",
                    playing = player.playing, position = player.position, duration = player.duration,
                    onToggle = { player.toggle() },
                    onSeek = { player.seek(it) },
                    onPrevious = { if (tracks.isNotEmpty()) { selected = if (selected <= 0) tracks.lastIndex else selected - 1; player.play(tracks[selected].file) } },
                    onNext = { if (tracks.isNotEmpty()) { selected = if (selected >= tracks.lastIndex) 0 else selected + 1; player.play(tracks[selected].file) } }
                )
                player.error?.let { Text(it, color = Color(0xFFFF8B8B), fontSize = 11.sp, modifier = Modifier.padding(8.dp)) }
            }
        }
    }
}

private class NovaAppMarker

@Composable
private fun StatCard(label: String, value: String, symbol: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(panel).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF26334B)), Alignment.Center) {
            Text(symbol, color = cyan, fontSize = 22.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(value, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun PlayerBar(title: String, artist: String, playing: Boolean, position: Long, duration: Long,
                      onToggle: () -> Unit, onSeek: (Long) -> Unit, onPrevious: () -> Unit, onNext: () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(panel).padding(horizontal = 18.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(violet, cyan))), Alignment.Center) {
                Text("♫", color = bg, fontSize = 22.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(artist, color = muted, fontSize = 11.sp)
            }
            IconButton(onClick = onPrevious) { Text("|◀", color = Color.White, fontSize = 18.sp) }
            IconButton(onClick = onToggle, modifier = Modifier.size(46.dp).clip(CircleShape).background(cyan)) {
                Text(if (playing) "Ⅱ" else "▶", color = bg, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onNext) { Text("▶|", color = Color.White, fontSize = 18.sp) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fmt(position), color = muted, fontSize = 10.sp)
            Slider(value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) / duration else 0f,
                onValueChange = { onSeek((it * duration).toLong()) }, modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                colors = SliderDefaults.colors(thumbColor = cyan, activeTrackColor = cyan, inactiveTrackColor = Color(0xFF34415A)))
            Text(fmt(duration), color = muted, fontSize = 10.sp)
        }
    }
}
