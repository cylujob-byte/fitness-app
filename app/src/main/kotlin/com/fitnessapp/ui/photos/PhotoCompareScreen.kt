package com.fitnessapp.ui.photos

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.fitnessapp.core.domain.model.BodyPhoto
import com.fitnessapp.ui.common.formatShortDate

private enum class Slot { BEFORE, AFTER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCompareScreen(
    onBack: () -> Unit,
    viewModel: PhotoCompareViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val before = state.before
    val after = state.after
    var sideBySide by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(Slot.AFTER) }
    var pendingDelete by remember { mutableStateOf<BodyPhoto?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("比較") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回") }
                },
                actions = {
                    val selected = if (editing == Slot.BEFORE) before else after
                    if (selected != null) {
                        IconButton(onClick = { pendingDelete = selected }) {
                            Icon(Icons.Filled.Delete, contentDescription = "刪除選取的照片")
                        }
                    }
                },
            )
        },
    ) { padding ->
        if (before == null || after == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("還沒有照片", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Scaffold
        }
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !sideBySide, onClick = { sideBySide = false }, label = { Text("滑桿") })
                FilterChip(selected = sideBySide, onClick = { sideBySide = true }, label = { Text("並排") })
            }

            if (sideBySide) {
                Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LabeledPhoto(before, "之前", Modifier.weight(1f))
                    LabeledPhoto(after, "之後", Modifier.weight(1f))
                }
            } else {
                WipeCompare(before, after)
            }

            // Pick which photo goes on each side: choose a slot, then a photo below.
            Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = editing == Slot.BEFORE,
                    onClick = { editing = Slot.BEFORE },
                    label = { Text("之前：${formatShortDate(before.takenAt)}") },
                )
                FilterChip(
                    selected = editing == Slot.AFTER,
                    onClick = { editing = Slot.AFTER },
                    label = { Text("之後：${formatShortDate(after.takenAt)}") },
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(state.photos, key = { it.id }) { photo ->
                    val chosen = photo.id == (if (editing == Slot.BEFORE) before.id else after.id)
                    Column(
                        Modifier.width(64.dp).clickable {
                            if (editing == Slot.BEFORE) viewModel.setBefore(photo) else viewModel.setAfter(photo)
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        AsyncImage(
                            model = photo.uri,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .then(
                                    if (chosen) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraSmall)
                                    else Modifier
                                ),
                        )
                        Text(formatShortDate(photo.takenAt), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    pendingDelete?.let { photo ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("刪除 ${formatShortDate(photo.takenAt)} 的照片？") },
            text = { Text("照片也會從手機相簿刪除。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(photo)
                    pendingDelete = null
                }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }
}

/** [after] underneath, [before] revealed from the left up to a draggable divider. */
@Composable
private fun WipeCompare(before: BodyPhoto, after: BodyPhoto) {
    var fraction by rememberSaveable { mutableFloatStateOf(0.5f) }
    Column {
        Box(
            Modifier.fillMaxWidth().aspectRatio(3f / 4f)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { fraction = (it.x / size.width).coerceIn(0f, 1f) }
                },
        ) {
            AsyncImage(after.uri, contentDescription = "之後", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            AsyncImage(
                before.uri,
                contentDescription = "之前",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().drawWithContent {
                    clipRect(right = size.width * fraction) { this@drawWithContent.drawContent() }
                },
            )
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    val x = size.width * fraction
                    drawLine(Color.White, start = Offset(x, 0f), end = Offset(x, size.height), strokeWidth = 3.dp.toPx())
                },
            )
            DateBadge("之前 ${formatShortDate(before.takenAt)}", Modifier.align(Alignment.TopStart))
            DateBadge("之後 ${formatShortDate(after.takenAt)}", Modifier.align(Alignment.TopEnd))
        }
        Slider(value = fraction, onValueChange = { fraction = it }, modifier = Modifier.padding(horizontal = 16.dp))
    }
}

@Composable
private fun LabeledPhoto(photo: BodyPhoto, label: String, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(3f / 4f)) {
        AsyncImage(photo.uri, contentDescription = label, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        DateBadge("$label ${formatShortDate(photo.takenAt)}", Modifier.align(Alignment.TopStart))
    }
}

@Composable
private fun DateBadge(text: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        contentColor = Color.White,
        shape = MaterialTheme.shapes.extraSmall,
        modifier = modifier.padding(8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
    }
}
