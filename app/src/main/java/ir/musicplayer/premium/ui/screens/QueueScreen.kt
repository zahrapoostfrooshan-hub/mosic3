package ir.musicplayer.premium.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.musicplayer.premium.R
import ir.musicplayer.premium.playback.PlayerUiState
import ir.musicplayer.premium.ui.components.*

/** The queue shown here is read from Media3 on every change; every edit is sent straight to the player. */
@Composable
fun QueueScreen(
    state: PlayerUiState,
    onBack: () -> Unit,
    onSkipTo: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
    onClear: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val listState = rememberLazyListState()
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (state.currentIndex > 0) listState.scrollToItem(state.currentIndex)
    }

    AppBackground(Modifier.fillMaxSize().consumeTouches()) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            ScreenHeader(
                title = stringResource(R.string.queue_title),
                subtitle = stringResource(R.string.tracks_count, state.queue.size),
                onBack = onBack,
                actions = {
                    TextButton(onClick = { confirmClear = true }, enabled = state.queue.isNotEmpty()) {
                        Text(stringResource(R.string.queue_clear))
                    }
                }
            )
            if (state.queue.isEmpty()) {
                EmptyState(
                    Icons.Rounded.QueueMusic,
                    stringResource(R.string.queue_empty_title),
                    stringResource(R.string.queue_empty_msg)
                )
            } else {
                if (state.shuffle) {
                    Text(
                        stringResource(R.string.queue_shuffle_note),
                        Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
                LazyColumn(Modifier.fillMaxSize(), state = listState, contentPadding = PaddingValues(bottom = 16.dp)) {
                    itemsIndexed(state.queue, key = { i, q -> "$i-${q.id}" }) { index, q ->
                        val current = index == state.currentIndex
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .background(if (current) cs.primary.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { onSkipTo(index) }
                                .padding(start = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Artwork(q.id, Modifier.size(46.dp), shape = RoundedCornerShape(10.dp), sizePx = 128)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    q.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold, color = if (current) cs.primary else cs.onSurface
                                )
                                Text(
                                    q.artist.ifBlank { stringResource(R.string.unknown_artist) },
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onMove(index, index - 1) }, enabled = index > 0) {
                                Icon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.queue_move_up))
                            }
                            IconButton(onClick = { onMove(index, index + 1) }, enabled = index < state.queue.lastIndex) {
                                Icon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.queue_move_down))
                            }
                            IconButton(onClick = { onRemove(index) }) {
                                Icon(Icons.Rounded.Close, stringResource(R.string.remove_from_queue), tint = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.queue_clear_title),
            message = stringResource(R.string.queue_clear_msg),
            confirmLabel = stringResource(R.string.queue_clear),
            onDismiss = { confirmClear = false },
            onConfirm = {
                confirmClear = false
                onClear()
            }
        )
    }
}
