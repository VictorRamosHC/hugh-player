package com.hughdevelopment.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.hughdevelopment.player.data.model.Song
import com.hughdevelopment.player.ui.theme.LocalVaultTheme
import com.hughdevelopment.player.ui.theme.MutedStone
import com.hughdevelopment.player.ui.theme.WireframeBorder
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    currentSong: Song?,
    isPlaying: Boolean,
    queue: List<Song>,
    onDismiss: () -> Unit,
    onSongSelected: (Song) -> Unit,
    onMoveItem: (fromIdx: Int, toIdx: Int) -> Unit,
    onRemoveItem: (index: Int) -> Unit,
    onClearQueue: () -> Unit
) {
    val theme = LocalVaultTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val itemSpacingPx = with(density) { 6.dp.toPx() }
    var measuredItemHeightPx by remember { mutableFloatStateOf(with(density) { (56.dp + 6.dp).toPx() }) }
    val currentQueueSize by rememberUpdatedState(queue.size)
    val currentOnMoveItem by rememberUpdatedState(onMoveItem)

    var draggedItemIndex by remember { mutableStateOf<Int?>(null) }
    var pendingTargetIndex by remember { mutableStateOf<Int?>(null) }
    var draggingOffsetY by remember { mutableFloatStateOf(0f) }

    // Commit draggedItemIndex & offset adjustment atomically once the reordered queue emits
    LaunchedEffect(queue) {
        val target = pendingTargetIndex
        val prev = draggedItemIndex
        if (target != null && prev != null) {
            draggingOffsetY -= (target - prev) * measuredItemHeightPx
            draggedItemIndex = target
            pendingTargetIndex = null
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.background,
        scrimColor = theme.background.copy(alpha = 0.75f),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FILA DE REPRODUÇÃO",
                        color = theme.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = "A SEGUIR • ${queue.size} FAIXAS",
                        color = theme.primaryAccent,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                if (queue.isNotEmpty()) {
                    TextButton(onClick = onClearQueue) {
                        Icon(
                            imageVector = Icons.Default.DeleteSweep,
                            contentDescription = "Limpar Fila",
                            tint = theme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "LIMPAR",
                            color = theme.primary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Currently Playing Card
            if (currentSong != null) {
                Text(
                    text = "TOCANDO AGORA",
                    color = theme.primaryAccent,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.cardBackground)
                        .border(1.dp, theme.primary.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ArtworkImage(
                        artworkUri = currentSong.albumArtUri,
                        modifier = Modifier.size(40.dp),
                        cornerRadius = 10.dp,
                        accentColor = theme.primary
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentSong.title,
                            color = theme.primary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${currentSong.artist} • ${currentSong.formattedDuration}",
                            color = MutedStone,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isPlaying) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Tocando",
                            tint = theme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Up Next List Header
            Text(
                text = "PRÓXIMAS DA FILA",
                color = theme.primaryAccent,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            if (queue.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(theme.cardBackground)
                        .border(1.dp, WireframeBorder.copy(alpha = 0.3f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "FILA VAZIA\nAdicione faixas com 'Tocar a Seguir' ou 'Adicionar à Fila'",
                        color = MutedStone,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Monospace,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = queue,
                        key = { index, _ -> index }
                    ) { index, song ->
                        val isBeingDragged = draggedItemIndex == index
                        val currentIndex by rememberUpdatedState(index)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { size ->
                                    if (size.height > 0) {
                                        measuredItemHeightPx = size.height.toFloat() + itemSpacingPx
                                    }
                                }
                                .zIndex(if (isBeingDragged) 10f else 1f)
                                .graphicsLayer {
                                    translationY = if (isBeingDragged) draggingOffsetY else 0f
                                    scaleX = if (isBeingDragged) 1.025f else 1f
                                    scaleY = if (isBeingDragged) 1.025f else 1f
                                    shadowElevation = if (isBeingDragged) with(density) { 8.dp.toPx() } else 0f
                                }
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isBeingDragged) theme.primaryAccent.copy(alpha = 0.18f) else theme.cardBackground
                                )
                                .border(
                                    width = if (isBeingDragged) 1.5.dp else 0.8.dp,
                                    color = if (isBeingDragged) theme.primaryAccent else WireframeBorder.copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSongSelected(song) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Tactile Drag Handle for smooth vertical reordering with haptic feedback
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures(
                                            onDragStart = {
                                                draggedItemIndex = currentIndex
                                                pendingTargetIndex = null
                                                draggingOffsetY = 0f
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragEnd = {
                                                draggedItemIndex = null
                                                pendingTargetIndex = null
                                                draggingOffsetY = 0f
                                            },
                                            onDragCancel = {
                                                draggedItemIndex = null
                                                pendingTargetIndex = null
                                                draggingOffsetY = 0f
                                            },
                                            onVerticalDrag = { change, dragAmount ->
                                                change.consume()
                                                val maxIndex = (currentQueueSize - 1).coerceAtLeast(0)
                                                val currentDragged = draggedItemIndex ?: return@detectVerticalDragGestures
                                                val rowHeight = measuredItemHeightPx.coerceAtLeast(1f)
                                                val minOffset = if (currentDragged == 0) 0f else -rowHeight * 1.5f
                                                val maxOffset = if (currentDragged >= maxIndex) 0f else rowHeight * 1.5f
                                                draggingOffsetY = (draggingOffsetY + dragAmount).coerceIn(minOffset, maxOffset)

                                                if (pendingTargetIndex == null) {
                                                    val deltaIndex = (draggingOffsetY / rowHeight).roundToInt()
                                                    if (deltaIndex != 0) {
                                                        val targetIndex = (currentDragged + deltaIndex).coerceIn(0, maxIndex)
                                                        if (targetIndex != currentDragged) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            pendingTargetIndex = targetIndex
                                                            currentOnMoveItem(currentDragged, targetIndex)
                                                        }
                                                    }
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = "Arrastar para reordenar",
                                    tint = if (isBeingDragged) theme.primaryAccent else MutedStone.copy(alpha = 0.7f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            ArtworkImage(
                                artworkUri = song.albumArtUri,
                                modifier = Modifier.size(36.dp),
                                cornerRadius = 8.dp,
                                accentColor = theme.primaryAccent
                            )

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    color = if (isBeingDragged) theme.primaryAccent else theme.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${song.artist} • ${song.formattedDuration}",
                                    color = MutedStone,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Accessible Reorder Up
                            if (index > 0) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMoveItem(index, index - 1)
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Mover para cima",
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            // Accessible Reorder Down
                            if (index < queue.size - 1) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onMoveItem(index, index + 1)
                                    },
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Mover para baixo",
                                        tint = theme.primaryAccent,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            // Remove from queue
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onRemoveItem(index)
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Remover da Fila",
                                    tint = MutedStone,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
