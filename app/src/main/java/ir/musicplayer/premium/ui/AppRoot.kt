package ir.musicplayer.premium.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.musicplayer.premium.MusicApp
import ir.musicplayer.premium.R
import ir.musicplayer.premium.data.FAVORITES_ID
import ir.musicplayer.premium.data.PlaylistSummary
import ir.musicplayer.premium.data.Prefs
import ir.musicplayer.premium.data.Track
import ir.musicplayer.premium.ui.components.*
import ir.musicplayer.premium.ui.screens.*
import ir.musicplayer.premium.ui.theme.Brand
import ir.musicplayer.premium.ui.theme.MusicTheme
import kotlinx.coroutines.launch

enum class Tab(val icon: ImageVector, @StringRes val labelRes: Int) {
    HOME(Icons.Rounded.Home, R.string.nav_home),
    LIBRARY(Icons.Rounded.LibraryMusic, R.string.nav_library),
    PLAYLISTS(Icons.Rounded.QueueMusic, R.string.nav_playlists),
    SEARCH(Icons.Rounded.Search, R.string.nav_search)
}

private data class MenuTarget(val track: Track, val fromPlaylistId: Long?)
private data class CreateRequest(val addTrackId: Long?)

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val app = context.applicationContext as MusicApp
    val library: LibraryViewModel = viewModel()
    val player: PlayerViewModel = viewModel()
    val theme by app.prefs.theme.collectAsStateWithLifecycle()
    MusicTheme(theme) { AppContent(library, player, app.prefs) }
}

@Composable
private fun <T : Any> rememberLast(value: T?, default: T): T {
    var last by remember { mutableStateOf(default) }
    if (value != null) last = value
    return last
}

@Composable
private fun AppContent(library: LibraryViewModel, player: PlayerViewModel, prefs: Prefs) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ps by player.state.collectAsStateWithLifecycle()
    val favoriteIds by library.favoriteIds.collectAsStateWithLifecycle()
    val favorites by library.favorites.collectAsStateWithLifecycle()
    val playlists by library.playlists.collectAsStateWithLifecycle()
    val scanState by library.scanState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var openList by rememberSaveable { mutableStateOf<Long?>(null) }
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    var picker by remember { mutableStateOf<Track?>(null) }
    var createRequest by remember { mutableStateOf<CreateRequest?>(null) }
    var deleteRequest by remember { mutableStateOf<PlaylistSummary?>(null) }
    var renameRequest by remember { mutableStateOf<PlaylistSummary?>(null) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showEqualizer by rememberSaveable { mutableStateOf(false) }

    val app = context.applicationContext as MusicApp
    val fx by prefs.effects.collectAsStateWithLifecycle()
    val allTracks by library.tracks.collectAsStateWithLifecycle()
    val playlistDurations by library.playlistDurations.collectAsStateWithLifecycle()
    val favoritesDuration by library.favoritesDuration.collectAsStateWithLifecycle()

    // Visualizer permission (RECORD_AUDIO is only needed by the platform Visualizer API; no microphone capture).
    var hasRecord by remember { mutableStateOf(app.effects.hasVisualizerPermission()) }
    val recordLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasRecord = granted
    }

    // ---- permissions (audio files + notifications for the playback controls) -------------
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasPermission = result[audioPermission] == true
    }
    val requestPermissions: () -> Unit = {
        val list = mutableListOf(audioPermission)
        if (Build.VERSION.SDK_INT >= 33) list.add(Manifest.permission.POST_NOTIFICATIONS)
        launcher.launch(list.toTypedArray())
    }
    LaunchedEffect(hasPermission) { if (hasPermission) library.scan() }

    // ---- messages -------------------------------------------------------------------------
    val errorText = stringResource(R.string.playback_error)
    val addedPlaylistText = stringResource(R.string.added_to_playlist)
    val addedQueueText = stringResource(R.string.added_to_queue)
    LaunchedEffect(Unit) { player.errors.collect { snackbar.showSnackbar(errorText) } }
    fun toast(message: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(message)
        }
    }

    val onPlay: (List<Track>, Int) -> Unit = { list, index -> player.play(list, index) }
    val onShuffle: (List<Track>) -> Unit = { list -> player.shufflePlay(list) }
    val onMore: (Track) -> Unit = { menu = MenuTarget(it, null) }

    // One handler closes the top-most overlay first, so back never skips a screen.
    val anyOverlay = showQueue || showEqualizer || showPlayer || showSettings || openList != null
    BackHandler(enabled = anyOverlay || tab != Tab.HOME) {
        when {
            showQueue -> showQueue = false
            showEqualizer -> showEqualizer = false
            showPlayer -> showPlayer = false
            showSettings -> showSettings = false
            openList != null -> openList = null
            else -> tab = Tab.HOME
        }
    }

    Box(Modifier.fillMaxSize()) {
        AppBackground(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    Crossfade(targetState = tab, animationSpec = tween(220), label = "tabs") { current ->
                    when (current) {
                        Tab.HOME -> HomeScreen(
                            library, hasPermission, requestPermissions, onPlay, onShuffle,
                            onOpenSettings = { showSettings = true },
                            onOpenPlaylist = { openList = it }
                        )
                        Tab.LIBRARY -> LibraryScreen(library, hasPermission, requestPermissions, ps.currentId, onPlay, onMore)
                        Tab.PLAYLISTS -> PlaylistsScreen(
                            playlists = playlists,
                            durations = playlistDurations,
                            favoritesCount = favorites.size,
                            favoritesDurationMs = favoritesDuration,
                            onOpen = { openList = it },
                            onCreate = { createRequest = CreateRequest(null) },
                            onRename = { renameRequest = it },
                            onDelete = { deleteRequest = it },
                            favoritesId = FAVORITES_ID
                        )
                        Tab.SEARCH -> SearchScreen(library, ps.currentId, onPlay, onMore)
                    }
                    }
                }
                AnimatedVisibility(
                    visible = ps.currentId != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    MiniPlayer(
                        state = ps,
                        position = player.position,
                        onOpen = { showPlayer = true },
                        onToggle = player::togglePlayPause,
                        onNext = player::next,
                        onPrevious = player::previous
                    )
                }
                Box(Modifier.navigationBarsPadding()) {
                    AppBottomBar(tab) { tab = it }
                }
            }
        }

        // ---- playlist / favorites detail ---------------------------------------------------
        val listId = rememberLast(openList, FAVORITES_ID)
        AnimatedVisibility(
            visible = openList != null && !showSettings,
            enter = slideInHorizontally { it / 4 } + fadeIn(),
            exit = slideOutHorizontally { it / 4 } + fadeOut()
        ) {
            val listTracks by remember(listId) { library.playlistTracks(listId) }
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val title = if (listId == FAVORITES_ID) stringResource(R.string.favorites_playlist)
            else playlists.firstOrNull { it.id == listId }?.name.orEmpty()
            AppBackground(Modifier.fillMaxSize().consumeTouches()) {
                TrackListScreen(
                    title = title,
                    tracks = listTracks,
                    currentId = ps.currentId,
                    onBack = { openList = null },
                    onPlay = onPlay,
                    onShufflePlay = onShuffle,
                    onMore = { menu = MenuTarget(it, if (listId == FAVORITES_ID) null else listId) },
                    onRename = if (listId == FAVORITES_ID) null else {
                        { playlists.firstOrNull { it.id == listId }?.let { renameRequest = it } }
                    },
                    onDelete = if (listId == FAVORITES_ID) null else {
                        { playlists.firstOrNull { it.id == listId }?.let { deleteRequest = it } }
                    }
                )
            }
        }

        // ---- settings ---------------------------------------------------------------------
        AnimatedVisibility(
            visible = showSettings,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut()
        ) {
            SettingsScreen(
                prefs = prefs,
                scanState = scanState,
                hasPermission = hasPermission,
                onBack = { showSettings = false },
                onScan = library::scan,
                onOpenEqualizer = { showEqualizer = true },
                onLanguageChanged = { (context as? Activity)?.recreate() }
            )
        }

        // ---- now playing ------------------------------------------------------------------
        AnimatedVisibility(
            visible = showPlayer && ps.currentId != null,
            enter = slideInVertically { it },
            exit = slideOutVertically { it }
        ) {
            val currentId = ps.currentId
            NowPlayingScreen(
                state = ps,
                position = player.position,
                isFavorite = currentId != null && currentId in favoriteIds,
                canAddToPlaylist = currentId != null && allTracks.any { it.id == currentId },
                animationsEnabled = fx.animationsEnabled,
                visualizerStyle = fx.visualizerStyle,
                hub = app.effects,
                hasVisualizerPermission = hasRecord,
                onRequestVisualizerPermission = { recordLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                onClose = { showPlayer = false },
                onToggleFavorite = { currentId?.let(library::toggleFavorite) },
                onToggle = player::togglePlayPause,
                onNext = player::next,
                onPrevious = player::previous,
                onSeek = player::seekTo,
                onShuffle = player::toggleShuffle,
                onRepeat = player::cycleRepeat,
                onOpenQueue = { showQueue = true },
                onOpenEqualizer = { showEqualizer = true },
                onAddToPlaylist = { picker = allTracks.firstOrNull { it.id == currentId } }
            )
        }

        // ---- equalizer & queue (above everything else) ---------------------------------------
        AnimatedVisibility(
            visible = showEqualizer,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut()
        ) {
            EqualizerScreen(hub = app.effects, prefs = prefs, onBack = { showEqualizer = false })
        }
        AnimatedVisibility(
            visible = showQueue,
            enter = slideInVertically { it / 6 } + fadeIn(),
            exit = slideOutVertically { it / 6 } + fadeOut()
        ) {
            QueueScreen(
                state = ps,
                onBack = { showQueue = false },
                onSkipTo = player::skipTo,
                onMove = player::moveQueueItem,
                onRemove = player::removeFromQueue,
                onClear = player::clearQueue
            )
        }

        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 140.dp)
        )
    }

    // ---- sheets & dialogs -----------------------------------------------------------------
    menu?.let { target ->
        val track = target.track
        TrackMenuSheet(
            track = track,
            isFavorite = track.id in favoriteIds,
            canRemoveFromPlaylist = target.fromPlaylistId != null,
            onDismiss = { menu = null },
            onPlayNext = { player.playNext(track); toast(addedQueueText); menu = null },
            onEnqueue = { player.enqueue(track); toast(addedQueueText); menu = null },
            onToggleFavorite = { library.toggleFavorite(track.id); menu = null },
            onAddToPlaylist = { picker = track; menu = null },
            onRemoveFromPlaylist = {
                target.fromPlaylistId?.let { library.removeFromPlaylist(it, track.id) }
                menu = null
            }
        )
    }
    picker?.let { track ->
        PlaylistPickerSheet(
            playlists = playlists,
            onDismiss = { picker = null },
            onPick = { p ->
                library.addToPlaylist(p.id, track.id)
                toast(addedPlaylistText)
                picker = null
            },
            onCreateNew = { createRequest = CreateRequest(track.id); picker = null }
        )
    }
    createRequest?.let { request ->
        CreatePlaylistDialog(
            onDismiss = { createRequest = null },
            onCreate = { name ->
                library.createPlaylist(name, request.addTrackId)
                if (request.addTrackId != null) toast(addedPlaylistText)
                createRequest = null
            }
        )
    }
    renameRequest?.let { playlist ->
        CreatePlaylistDialog(
            initialName = playlist.name,
            titleRes = R.string.playlist_rename,
            confirmRes = R.string.playlist_save,
            onDismiss = { renameRequest = null },
            onCreate = { name ->
                library.renamePlaylist(playlist.id, name)
                renameRequest = null
            }
        )
    }
    deleteRequest?.let { playlist ->
        DeletePlaylistDialog(
            playlist = playlist,
            onDismiss = { deleteRequest = null },
            onConfirm = {
                library.deletePlaylist(playlist.id)
                if (openList == playlist.id) openList = null
                deleteRequest = null
            }
        )
    }
}

@Composable
private fun AppBottomBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
        shape = RoundedCornerShape(28.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outline.copy(alpha = 0.5f))
    ) {
        Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Tab.values().forEach { tab ->
                val isSelected = tab == selected
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(22.dp))
                        .then(if (isSelected) Modifier.background(Brand.accent) else Modifier)
                        .selectable(selected = isSelected, onClick = { onSelect(tab) }, role = Role.Tab)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val tint = if (isSelected) Color.White else cs.onSurfaceVariant
                    Icon(tab.icon, null, tint = tint)
                    Text(stringResource(tab.labelRes), style = MaterialTheme.typography.labelSmall, color = tint, maxLines = 1)
                }
            }
        }
    }
}
