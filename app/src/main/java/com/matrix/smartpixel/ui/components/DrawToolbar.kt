package com.matrix.smartpixel.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.data.hsvToRgb
import com.matrix.smartpixel.data.rgbToHsv
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Glyph
import com.matrix.smartpixel.ui.theme.LocalDark
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Symbol
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Tertiary
import kotlin.math.roundToInt

class DrawTool(val label: String, val glyph: Glyph)

/** Width of the whole strip: the tool column, a gap and the actions block. */
val DrawStripWidth = 118.dp

/** The strip never gets shorter than this, so all seven tools stay easy to hit, even beside a thin strip of LEDs. */
val DrawStripMinHeight = 224.dp

private val ToolWidth = 40.dp
private val ActionsWidth = 72.dp
private val BlockShape = RoundedCornerShape(12.dp)
private val GroupGap = 4.dp
private val GroupPad = 2.dp

/** Something that can sit in the actions block. */
sealed interface StripItem

/** A darker / lighter pair that takes a whole row. A level bar under it shows where [fraction] (0 to 1) of [color] sits. */
class StripStepper(
    val fraction: Float,
    val color: Int,
    val lessLabel: String,
    val moreLabel: String,
    val lessGlyph: Glyph,
    val moreGlyph: Glyph,
    val onLess: () -> Unit,
    val onMore: () -> Unit,
    /** True for a brightness-like bar (black to color to white); false for a plain filled level such as a speed. */
    val ramp: Boolean = true
) : StripItem

/** A color well that opens a picker. A null [color] means off. */
class StripColor(val label: String, val color: Int?, val onClick: () -> Unit) : StripItem

/** A button in the actions block. A [badge] replaces the icon with text, and [active] marks a mode that is on. */
class StripAction(
    val label: String,
    val glyph: Glyph,
    val badge: String? = null,
    val active: Boolean = false,
    val enabled: Boolean = true,
    val tint: Color? = null,
    val onClick: () -> Unit
) : StripItem

/**
 * Everything needed while drawing, as two slim blocks that sit beside the grid so the grid can stay high
 * up the screen. Left: the tools, one column. Right: the color, then [actions] two across.
 */
@Composable
fun DrawToolStrip(
    height: Dp,
    tools: List<DrawTool>,
    selected: Int,
    onSelect: (Int) -> Unit,
    color: Int,
    onColor: () -> Unit,
    groups: List<List<StripItem>>
) {
    Row(Modifier.width(DrawStripWidth).height(height), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ToolColumn(height, tools, selected, onSelect)
        ActionsBlock(height, groups.mapIndexed { i, g -> if (i == 0) listOf<StripItem>(StripColor("Color", color, onColor)) + g else g })
    }
}

/** Buttons go two across; a stepper, or a lone last button, takes a whole row. */
private fun rowsOf(items: List<StripItem>): List<List<StripItem>> = buildList {
    var current = mutableListOf<StripItem>()
    for (item in items) {
        if (item is StripStepper) {
            if (current.isNotEmpty()) add(current).also { current = mutableListOf() }
            add(listOf(item))
        } else {
            current += item
            if (current.size == 2) add(current).also { current = mutableListOf() }
        }
    }
    if (current.isNotEmpty()) add(current)
}

/** The actions, in separate rounded groups that each hold things that belong together. */
/** Just the grouped buttons, for screens that have no tool column. */
@Composable
fun ActionsBlock(height: Dp, groups: List<List<StripItem>>) {
    val laid = groups.map(::rowsOf)
    val rowCount = laid.sumOf { it.size }
    val spare = GroupGap * (laid.size - 1) + GroupPad * 2 * laid.size
    val rowHeight = ((height - spare) / rowCount).coerceAtMost(40.dp)
    Column(Modifier.width(ActionsWidth).height(height), verticalArrangement = Arrangement.spacedBy(GroupGap, Alignment.CenterVertically)) {
        for (rows in laid) {
            Column(Modifier.fillMaxWidth().clip(BlockShape).background(Fill).padding(GroupPad)) {
                for (row in rows) {
                    Row {
                        for (item in row) {
                            // A lone button in its row stretches across it.
                            val wide = row.size == 1
                            when (item) {
                                is StripColor -> Cell(rowHeight, item.label, item.onClick, wide = wide) { ColorWell(item.color, 26.dp) }
                                is StripAction -> Cell(rowHeight, item.label, item.onClick, item.enabled, item.active, wide) {
                                    val tint = if (!item.enabled) Tertiary else item.tint ?: Accent
                                    if (item.badge != null) Text(item.badge, color = tint, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    else Symbol(item.glyph, size = 22.dp, tint = tint)
                                }
                                is StripStepper -> Stepper(item, rowHeight)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stepper(item: StripStepper, height: Dp) {
    val pure = remember(item.color) {
        val (h, s, _) = rgbToHsv(item.color)
        if (s < 0.01f) null else hsvToRgb(h, 1f, 1f)
    }
    Box(Modifier.size(ActionsWidth - 4.dp, height).padding(1.dp)) {
        Row(Modifier.fillMaxSize().padding(bottom = 9.dp)) {
            TipBox(item.lessLabel, item.onLess, Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp))) {
                Symbol(item.lessGlyph, size = 20.dp, tint = Accent)
            }
            TipBox(item.moreLabel, item.onMore, Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(9.dp))) {
                Symbol(item.moreGlyph, size = 20.dp, tint = Accent)
            }
        }
        // Black, the color itself, then white: the same line the Lighter and Darker steps walk along.
        val accent = Accent
        val at by animateFloatAsState(item.fraction.coerceIn(0f, 1f), spring(dampingRatio = 0.7f, stiffness = 500f), label = "level")
        Canvas(Modifier.align(Alignment.BottomCenter).padding(horizontal = 5.dp).fillMaxWidth().height(10.dp)) {
            val track = 4.dp.toPx()
            val knob = 4.5.dp.toPx()
            val y = size.height / 2
            val stops = if (pure == null) listOf(Color.Black, Color.White) else listOf(Color.Black, pure.toColor(), Color.White)
            if (item.ramp) drawRoundRect(Brush.horizontalGradient(stops), Offset(0f, y - track / 2), Size(size.width, track), CornerRadius(track / 2))
            else {
                drawRoundRect(Color.White.copy(alpha = 0.22f), Offset(0f, y - track / 2), Size(size.width, track), CornerRadius(track / 2))
                drawRoundRect(accent, Offset(0f, y - track / 2), Size(knob + (size.width - 2 * knob) * at, track), CornerRadius(track / 2))
            }
            drawRoundRect(Color.White.copy(alpha = 0.18f), Offset(0f, y - track / 2), Size(size.width, track), CornerRadius(track / 2), style = Stroke(0.5.dp.toPx()))
            // The knob stays inside the track ends and wears the color you are about to draw with.
            val x = knob + (size.width - 2 * knob) * at
            drawCircle(Color.Black.copy(alpha = 0.35f), knob + 1.dp.toPx(), Offset(x, y + 0.75.dp.toPx()))
            drawCircle(Color.White, knob, Offset(x, y))
            drawCircle(if (item.ramp) item.color.toColor() else accent, knob - 1.75.dp.toPx(), Offset(x, y))
        }
    }
}

@Composable
private fun Cell(height: Dp, label: String, onClick: () -> Unit, enabled: Boolean = true, active: Boolean = false, wide: Boolean = false, content: @Composable () -> Unit) {
    val dark = LocalDark.current
    TipBox(
        label, onClick,
        Modifier.size(if (wide) ActionsWidth - 4.dp else ActionsWidth / 2 - 2.dp, height).padding(1.dp).clip(RoundedCornerShape(9.dp))
            .then(if (active) Modifier.background(if (dark) Color(0xFF636366) else Color.White) else Modifier),
        enabled
    ) { content() }
}

/** The iOS segmented control turned on its side, with an icon in each segment. */
@Composable
private fun ToolColumn(height: Dp, tools: List<DrawTool>, selected: Int, onSelect: (Int) -> Unit) {
    val dark = LocalDark.current
    val place by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.9f, stiffness = 600f), label = "tool")
    val inner = height - 4.dp
    val segment = inner / tools.size
    Box(Modifier.width(ToolWidth).height(height).clip(BlockShape).background(Fill).padding(2.dp)) {
        Box(
            Modifier
                .offset { IntOffset(0, (segment.toPx() * place).roundToInt()) }
                .size(ToolWidth - 4.dp, segment)
                .shadow(3.dp, RoundedCornerShape(9.dp))
                .background(if (dark) Color(0xFF636366) else Color.White, RoundedCornerShape(9.dp))
        )
        Column(Modifier.selectableGroup()) {
            tools.forEachIndexed { i, tool ->
                TipBox(tool.label, { onSelect(i) }, Modifier.width(ToolWidth - 4.dp).height(segment)) {
                    Symbol(tool.glyph, size = 20.dp, tint = if (i == selected) Accent else Mist, filled = i == selected)
                }
            }
        }
    }
}
