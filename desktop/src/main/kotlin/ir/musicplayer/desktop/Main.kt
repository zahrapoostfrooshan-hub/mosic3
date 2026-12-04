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
import androidx.compose.ui.window.rememberWindowState
import kotlinx.coroutines.delay
import java.io.File
import java.util.prefs.Preferences
import javax.sound.sampled.*

private var bg by mutableStateOf(Color(0xFF090D18))
private var panel by mutableStateOf(Color(0xFF121A2B))
private var muted by mutableStateOf(Color(0xFF9AA8BD))
private var cyan by mutableStateOf(Color(0xFF62E6D5))
private var violet by mutableStateOf(Color(0xFF9B83FF))
private var surface2 by mutableStateOf(Color(0xFF1B2940))

private data class NovaPalette(val bg: Color, val panel: Color, val muted: Color, val accent: Color, val secondary: Color, val surface: Color)
private val palettes = linkedMapOf(
    "نئون اقیانوسی" to NovaPalette(Color(0xFF080D18), Color(0xFF111C2E), Color(0xFF91A2BA), Color(0xFF54E5D2), Color(0xFF8C7BFF), Color(0xFF1C2C43)),
    "بنفش کهکشانی" to NovaPalette(Color(0xFF100B1D), Color(0xFF211632), Color(0xFFB4A5C9), Color(0xFFC18AFF), Color(0xFF6D8DFF), Color(0xFF332247)),
    "مشکی مینیمال" to NovaPalette(Color(0xFF101010), Color(0xFF1B1B1B), Color(0xFFAAAAAA), Color(0xFFF1F1F1), Color(0xFF8D8D8D), Color(0xFF292929)),
    "سبز زمردی" to NovaPalette(Color(0xFF071510), Color(0xFF10251D), Color(0xFF9BB9AA), Color(0xFF62D69A), Color(0xFFB5D96C), Color(0xFF1B382B)),
    "روشن و برفی" to NovaPalette(Color(0xFFF1F4FA), Color(0xFFFFFFFF), Color(0xFF64748B), Color(0xFF246BCE), Color(0xFF7655C8), Color(0xFFE5ECF5))
)
private fun applyPalette(name: String) {
    val p = palettes[name] ?: palettes.values.first()
    bg = p.bg; panel = p.panel; muted = p.muted; cyan = p.accent; violet = p.secondary; surface2 = p.surface
}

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
    var finished by mutableStateOf(false)
        private set
    var volume by mutableFloatStateOf(0.78f)
        private set

    private fun applyVolume(audio: Clip) {
        try {
            if (audio.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                val control = audio.getControl(FloatControl.Type.MASTER_GAIN) as FloatControl
                val gain = if (volume <= 0.001f) control.minimum else
                    (20f * kotlin.math.log10(volume)).coerceIn(control.minimum, control.maximum)
                control.value = gain
            }
        } catch (_: Exception) { }
    }

    fun updateVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
        clip?.let(::applyVolume)
    }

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
            applyVolume(audio)
            finished = false
            duration = audio.microsecondLength
            position = 0L
            audio.addLineListener { event ->
                if (event.type == LineEvent.Type.STOP && audio.microsecondPosition >= audio.microsecondLength - 100_000) {
                    playing = false
                    position = duration
                    finished = true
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
        finished = false
        position = 0L
        duration = 0L
    }
}

fun fmt(micros: Long): String {
    val s = (micros / 1_000_000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

fun main() = application {
    Window(
        state = rememberWindowState(width = 1480.dp, height = 900.dp),
        onCloseRequest = ::exitApplication,
        title = "Nova Music",
        resizable = true
    ) {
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
    var folder by remember { mutableStateOf("پوشه‌ای انتخاب نشده") }
    var themeName by remember { mutableStateOf("بنفش کهکشانی") }
    var showThemes by remember { mutableStateOf(false) }
    var shuffle by remember { mutableStateOf(false) }
    var repeat by remember { mutableStateOf(false) }

    fun playAt(index: Int) {
        if (tracks.isEmpty()) return
        val safeIndex = index.coerceIn(0, tracks.lastIndex)
        selected = safeIndex
        player.play(tracks[safeIndex].file)
    }
    fun nextTrack() {
        if (tracks.isEmpty()) return
        val target = when {
            shuffle && tracks.size > 1 -> tracks.indices.filter { it != selected }.random()
            selected < 0 -> 0
            else -> (selected + 1) % tracks.size
        }
        playAt(target)
    }
    fun previousTrack() {
        if (tracks.isEmpty()) return
        if (player.position > 3_000_000L) player.seek(0L)
        else playAt(if (selected <= 0) tracks.lastIndex else selected - 1)
    }

    LaunchedEffect(player.finished) {
        if (player.finished && tracks.isNotEmpty()) {
            if (repeat && selected in tracks.indices) playAt(selected) else nextTrack()
        }
    }

    LaunchedEffect(Unit) {
        favorites.addAll(prefs.get("favorites", "").split("|").filter { it.isNotBlank() })
        themeName = prefs.get("theme", "بنفش کهکشانی")
        applyPalette(themeName)
        val savedFolder = prefs.get("folder", "")
        if (savedFolder.isNotBlank()) {
            val savedDir = File(savedFolder)
            if (savedDir.isDirectory) {
                val restored = savedDir.walkTopDown()
                    .filter { it.isFile && it.canRead() && it.extension.lowercase() in setOf("mp3", "wav", "aiff", "aif") }
                    .map { Track(it) }.sortedBy { it.title.lowercase() }.toList()
                tracks.addAll(restored)
                folder = savedFolder
            }
        }
    }
    LaunchedEffect(player) { while (true) { player.tick(); delay(300) } }
    fun chooseFolder() {
        val chooser = javax.swing.JFileChooser().apply {
            fileSelectionMode = javax.swing.JFileChooser.DIRECTORIES_ONLY
            dialogTitle = "انتخاب پوشه موسیقی"
        }
        if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) {
            val dir = chooser.selectedFile
            val found = dir.walkTopDown()
                .filter { it.isFile && it.canRead() && it.extension.lowercase() in setOf("mp3", "wav", "aiff", "aif") }
                .map { Track(it) }.sortedBy { it.title.lowercase() }.toList()
            tracks.clear(); tracks.addAll(found)
            folder = dir.absolutePath
            prefs.put("folder", dir.absolutePath)
            selected = -1
            player.stop()
        }
    }
    val visible = tracks.withIndex().filter { (_, t) ->
        (tab != "علاقه‌مندی‌ها" || t.file.absolutePath in favorites) &&
        (t.title.contains(query, true) || t.artist.contains(query, true))
    }
    val current = tracks.getOrNull(selected)
    val bright = bg.red > 0.7f
    val mainText = if (bright) Color(0xFF182033) else Color.White

    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(bg, surface2, bg)))) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.width(218.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(panel, bg))).border(1.dp, violet.copy(alpha=.65f), RoundedCornerShape(24.dp))
                    .padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(132.dp).clip(RoundedCornerShape(32.dp))
                        .background(Brush.radialGradient(listOf(violet, Color(0xFF3711A0), bg))), Alignment.Center) {
                        Text("♫", color=Color.White, fontSize=76.sp, fontWeight=FontWeight.Black)
                        Text("♛", color=Color(0xFFFFD16A), fontSize=34.sp, modifier=Modifier.align(Alignment.TopCenter).padding(top=2.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Nova Music", color=mainText, fontSize=25.sp, fontWeight=FontWeight.Black)
                    Text("FEEL THE MUSIC", color=muted, fontSize=10.sp, letterSpacing=2.sp)
                    Spacer(Modifier.height(26.dp))
                    listOf("خانه" to "⌂", "لیست پخش" to "▤", "علاقه‌مندی‌ها" to "♡", "دانلودشده‌ها" to "⇩").forEachIndexed { i, pair ->
                        val active = (i == 0 && tab == "همه آهنگ‌ها") || (i == 2 && tab == "علاقه‌مندی‌ها")
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(if (active) Brush.horizontalGradient(listOf(violet, Color(0xFF4A43E8))) else Brush.horizontalGradient(listOf(panel, panel)))
                            .clickable { tab = if (i == 2) "علاقه‌مندی‌ها" else "همه آهنگ‌ها" }
                            .padding(horizontal=14.dp, vertical=13.dp), verticalAlignment=Alignment.CenterVertically) {
                            Text(pair.second, color=Color.White, fontSize=23.sp)
                            Spacer(Modifier.width(14.dp))
                            Text(pair.first, color=if(active) Color.White else muted, fontWeight=if(active) FontWeight.Bold else FontWeight.Medium)
                        }
                        Spacer(Modifier.height(7.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(16.dp))
                        .background(Brush.verticalGradient(listOf(surface2, bg))), Alignment.Center) {
                        Row(horizontalArrangement=Arrangement.spacedBy(5.dp), verticalAlignment=Alignment.Bottom) {
                            intArrayOf(9,18,27,15,34,22,42,19,30,12,24,38,17,28,10).forEach { h ->
                                Box(Modifier.width(7.dp).height(h.dp).clip(RoundedCornerShape(4.dp)).background(violet))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Nova Music • Desktop", color=muted, fontSize=10.sp)
                    Text("پوشه: " + folder.substringAfterLast(File.separator).take(22), color=muted, fontSize=9.sp, maxLines=1)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick=::chooseFolder, modifier=Modifier.fillMaxWidth(),
                        colors=ButtonDefaults.buttonColors(backgroundColor=violet, contentColor=Color.White),
                        shape=RoundedCornerShape(13.dp)) { Text("＋ افزودن موسیقی", fontWeight=FontWeight.Bold) }
                }

                Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                    .background(Brush.verticalGradient(listOf(panel.copy(alpha=.92f), bg)))
                    .border(1.dp, violet.copy(alpha=.45f), RoundedCornerShape(24.dp)).padding(22.dp),
                    horizontalAlignment=Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("اکنون در حال پخش", color=muted, fontSize=12.sp)
                            Text(current?.title ?: "موسیقی را کشف کن", color=mainText, fontSize=25.sp, fontWeight=FontWeight.ExtraBold, maxLines=1)
                        }
                        Box {
                            OutlinedButton(onClick={showThemes=true}, shape=RoundedCornerShape(12.dp), border=BorderStroke(1.dp, violet)) { Text("⚙ تم‌ها", color=violet) }
                            DropdownMenu(expanded=showThemes, onDismissRequest={showThemes=false}) {
                                palettes.keys.forEach { name ->
                                    DropdownMenuItem(onClick={themeName=name;applyPalette(name);prefs.put("theme",name);showThemes=false}) { Text(name) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.Center) {
                        Column(Modifier.weight(1f), horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth(.92f).aspectRatio(1f).clip(RoundedCornerShape(28.dp))
                                .background(Brush.radialGradient(listOf(Color(0xFF9D67FF), Color(0xFF35106F), bg)))
                                .border(1.dp, violet.copy(alpha=.7f), RoundedCornerShape(28.dp)), Alignment.Center) {
                                Column(horizontalAlignment=Alignment.CenterHorizontally) {
                                    Text("♫", color=Color.White, fontSize=100.sp, fontWeight=FontWeight.Black)
                                    Text("N O V A", color=Color.White.copy(alpha=.8f), fontSize=13.sp, letterSpacing=5.sp)
                                }
                            }
                        }
                        Spacer(Modifier.width(18.dp))
                        Column(Modifier.weight(1f)) {
                            Text(current?.title ?: "Dream Bigger", color=mainText, fontSize=30.sp, fontWeight=FontWeight.ExtraBold, maxLines=2)
                            Spacer(Modifier.height(8.dp))
                            Text(current?.artist ?: "هنرمند ناشناس", color=muted, fontSize=17.sp)
                            Spacer(Modifier.height(20.dp))
                            Surface(color=surface2, shape=RoundedCornerShape(30.dp)) {
                                Text("♫   " + (current?.file?.extension?.uppercase() ?: "YOUR MUSIC"), color=violet, modifier=Modifier.padding(horizontal=16.dp, vertical=9.dp), fontSize=12.sp)
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(if(current==null) "برای شروع، پوشه موسیقی را اضافه کن" else "در حال پخش از کتابخانه محلی", color=muted, fontSize=11.sp)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        Text(fmt(player.position), color=mainText, fontSize=12.sp)
                        Slider(value=if(player.duration>0) player.position.toFloat().coerceIn(0f,player.duration.toFloat())/player.duration else 0f,
                            onValueChange={player.seek((it*player.duration).toLong())}, modifier=Modifier.weight(1f).padding(horizontal=10.dp),
                            colors=SliderDefaults.colors(thumbColor=Color.White, activeTrackColor=violet, inactiveTrackColor=surface2))
                        Text(fmt(player.duration), color=mainText, fontSize=12.sp)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.Center, verticalAlignment=Alignment.CenterVertically) {
                        IconButton(onClick={shuffle=!shuffle}) { Text("⤨", color=if(shuffle) violet else muted, fontSize=25.sp) }
                        IconButton(onClick={previousTrack()}) { Text("◀|", color=mainText, fontSize=25.sp) }
                        Box(Modifier.padding(horizontal=14.dp).size(76.dp).clip(CircleShape)
                            .background(Brush.linearGradient(listOf(violet, Color(0xFF4C20C7))))
                            .border(3.dp, Color.White.copy(alpha=.75f), CircleShape).clickable {
                                if (current == null && tracks.isNotEmpty()) playAt(0) else player.toggle()
                            }, Alignment.Center) {
                            Text(if(player.playing) "Ⅱ" else "▶", color=Color.White, fontSize=34.sp, fontWeight=FontWeight.Bold)
                        }
                        IconButton(onClick={nextTrack()}) { Text("|▶", color=mainText, fontSize=25.sp) }
                        IconButton(onClick={repeat=!repeat}) { Text("⟳", color=if(repeat) violet else muted, fontSize=25.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        Text("🔈", color=muted, fontSize=15.sp)
                        Slider(value=player.volume, onValueChange={player.updateVolume(it)},
                            modifier=Modifier.width(130.dp).padding(horizontal=8.dp),
                            colors=SliderDefaults.colors(thumbColor=Color.White, activeTrackColor=violet, inactiveTrackColor=surface2))
                        Text("🔊", color=muted, fontSize=15.sp)
                        Spacer(Modifier.width(12.dp))
                        IconButton(onClick={current?.let { val p=it.file.absolutePath; if(p in favorites) favorites.remove(p) else favorites.add(p); prefs.put("favorites",favorites.joinToString("|")) }}) {
                            Text(if(current?.file?.absolutePath?.let { it in favorites } == true) "♥" else "♡", color=violet, fontSize=30.sp)
                        }
                        Text("کنترل پخش", color=muted, fontSize=11.sp)
                        Spacer(Modifier.weight(1f))
                        Text("تم فعال: " + themeName, color=muted, fontSize=10.sp)
                    }
                    player.error?.let { Text(it, color=Color(0xFFFF7777), fontSize=11.sp) }
                }

                Column(Modifier.width(350.dp).fillMaxHeight().clip(RoundedCornerShape(24.dp))
                    .background(panel.copy(alpha=.94f)).border(1.dp, violet.copy(alpha=.5f), RoundedCornerShape(24.dp))
                    .padding(16.dp)) {
                    OutlinedTextField(value=query, onValueChange={query=it}, placeholder={Text("جستجو در آهنگ‌ها...")},
                        singleLine=true, modifier=Modifier.fillMaxWidth(),
                        colors=TextFieldDefaults.outlinedTextFieldColors(textColor=mainText, cursorColor=violet,
                            focusedBorderColor=violet, unfocusedBorderColor=surface2, placeholderColor=muted))
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
                        Text("همه آهنگ‌ها", color=if(tab=="همه آهنگ‌ها") violet else muted, modifier=Modifier.clickable{tab="همه آهنگ‌ها"}, fontWeight=FontWeight.Bold, fontSize=12.sp)
                        Text("علاقه‌مندی‌ها ♡", color=if(tab=="علاقه‌مندی‌ها") violet else muted, modifier=Modifier.clickable{tab="علاقه‌مندی‌ها"}, fontSize=12.sp)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                        Text("لیست پخش", color=mainText, fontSize=19.sp, fontWeight=FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(visible.size.toString() + " آهنگ", color=muted, fontSize=11.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(5.dp)) {
                        itemsIndexed(visible) { _, indexed ->
                            val index=indexed.index
                            val track=indexed.value
                            val active=selected==index
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp))
                                .background(if(active) Brush.horizontalGradient(listOf(violet.copy(alpha=.45f),surface2)) else Brush.horizontalGradient(listOf(panel,panel)))
                                .clickable{playAt(index)}
                                .padding(horizontal=9.dp, vertical=10.dp), verticalAlignment=Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(violet,Color(0xFF211044)))), Alignment.Center) {
                                    Text("♫", color=Color.White, fontSize=25.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(track.title, color=if(bright) Color(0xFF182033) else Color.White, fontWeight=FontWeight.SemiBold, maxLines=1, fontSize=13.sp)
                                    Text(track.artist, color=muted, maxLines=1, fontSize=10.sp)
                                }
                                Text(if(active) "▮▮" else "•••", color=violet, fontSize=13.sp)
                            }
                        }
                        if(visible.isEmpty()) item {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment=Alignment.CenterHorizontally) {
                                Text("♫", color=violet, fontSize=40.sp)
                                Text("هنوز آهنگی اینجا نیست", color=mainText, fontSize=13.sp)
                                Text("از دکمه افزودن موسیقی استفاده کن", color=muted, fontSize=10.sp)
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(22.dp))
                .background(panel).border(1.dp, violet.copy(alpha=.6f), RoundedCornerShape(22.dp))
                .padding(horizontal=18.dp), verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(violet,Color(0xFF27104E)))), Alignment.Center) {
                    Text("♫", color=Color.White, fontSize=28.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.width(190.dp)) {
                    Text(current?.title ?: "Nova Music", color=mainText, fontWeight=FontWeight.Bold, maxLines=1)
                    Text(current?.artist ?: "آماده پخش", color=muted, fontSize=11.sp, maxLines=1)
                }
                Text("〰〰〰〰〰〰〰〰〰", color=violet, fontSize=20.sp, modifier=Modifier.weight(1f), maxLines=1)
                Text(fmt(player.position) + " / " + fmt(player.duration), color=muted, fontSize=11.sp)
                Spacer(Modifier.width(18.dp))
                IconButton(onClick={player.toggle()}) { Text(if(player.playing) "Ⅱ" else "▶", color=violet, fontSize=22.sp) }
                IconButton(onClick={ nextTrack() }) { Text("|▶", color=mainText, fontSize=19.sp) }
            }
        }
    }
}

private class NovaAppMarker

@Composable
private fun StatCard(label: String, value: String, symbol: String, modifier: Modifier = Modifier) {
    Row(modifier.clip(RoundedCornerShape(18.dp)).background(panel).padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(surface2), Alignment.Center) {
            Text(symbol, color = cyan, fontSize = 22.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(value, color = if (bg.red > 0.7f) Color(0xFF172033) else Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
                Text(title, color = if (bg.red > 0.7f) Color(0xFF172033) else Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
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