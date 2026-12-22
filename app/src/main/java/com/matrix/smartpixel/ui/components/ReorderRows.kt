package com.matrix.smartpixel.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Separator
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
import com.matrix.smartpixel.ui.theme.Tertiary
import kotlin.math.roundToInt

class ReorderItem(val id: Long, val title: String, val subtitle: String, val active: Boolean = false)

private val ItemHeight = 64.dp

fun RowsScope.reorderRows(items: List<ReorderItem>, onOpen: (Long) -> Unit, onMove: (from: Int, to: Int) -> Unit) = row {
    val rowPx = with(LocalDensity.current) { ItemHeight.toPx() }
    val haptics = LocalHapticFeedback.current
    var dragged by remember { mutableStateOf<Long?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    val from = items.indexOfFirst { it.id == dragged }
    val to = if (from < 0) -1 else (dragY / rowPx).roundToInt().coerceIn(0, items.lastIndex)
    val move by rememberUpdatedState(onMove)

    Box(Modifier.fillMaxWidth().height(ItemHeight * items.size)) {
        items.forEachIndexed { i, item ->
            key(item.id) {
                val index by rememberUpdatedState(i)
                val last by rememberUpdatedState(items.lastIndex)
                val held = i == from
                val place = when {
                    from < 0 || held -> i
                    i in (from + 1)..to -> i - 1
                    i in to until from -> i + 1
                    else -> i
                }
                val y by animateFloatAsState(
                    if (held) dragY else place * rowPx,
                    if (held) snap() else spring(dampingRatio = 0.85f, stiffness = 500f),
                    label = "row"
                )
                val tint by animateColorAsState(if (item.active) Accent.copy(alpha = 0.12f) else Accent.copy(alpha = 0f), label = "active")
                Row(
                    Modifier
                        .zIndex(if (held) 1f else 0f)
                        .offset { IntOffset(0, y.roundToInt()) }
                        .fillMaxWidth()
                        .height(ItemHeight)
                        .then(if (held) Modifier.shadow(10.dp, RoundedCornerShape(14.dp)).background(Cell) else Modifier)
                        .background(tint)
                        .clickable { onOpen(item.id) }
                        .padding(start = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = if (item.active) Accent else Snow, fontWeight = if (item.active) FontWeight.SemiBold else null, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(item.subtitle, color = Mist, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Symbol(Sym.CARET_RIGHT, size = 14.dp, tint = Tertiary)
                    Column(
                        Modifier
                            .width(56.dp)
                            .fillMaxHeight()
                            .semantics {
                                contentDescription = "Move ${item.title}"
                                customActions = listOfNotNull(
                                    if (i > 0) CustomAccessibilityAction("Move up") { move(i, i - 1); true } else null,
                                    if (i < items.lastIndex) CustomAccessibilityAction("Move down") { move(i, i + 1); true } else null
                                )
                            }
                            .pointerInput(item.id) {
                                fun drop(commit: Boolean) {
                                    val target = (dragY / rowPx).roundToInt().coerceIn(0, last)
                                    if (commit && target != index) move(index, target)
                                    dragged = null
                                }
                                detectDragGestures(
                                    onDragStart = {
                                        dragY = index * rowPx
                                        dragged = item.id
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragEnd = { drop(true) },
                                    onDragCancel = { drop(false) }
                                ) { change, amount ->
                                    change.consume()
                                    dragY = (dragY + amount.y).coerceIn(0f, last * rowPx)
                                }
                            },
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        repeat(3) { Box(Modifier.width(20.dp).height(2.dp).background(Tertiary, RoundedCornerShape(1.dp))) }
                    }
                }
                if (place < items.lastIndex && !held) {
                    Box(
                        Modifier.offset { IntOffset(0, (y + rowPx).roundToInt() - 1) }
                            .padding(start = 16.dp).fillMaxWidth().height(0.5.dp).background(Separator)
                    )
                }
            }
        }
    }
}
