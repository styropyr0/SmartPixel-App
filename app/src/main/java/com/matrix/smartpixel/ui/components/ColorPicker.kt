package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.matrix.smartpixel.data.COLOR_GRID
import com.matrix.smartpixel.data.bluePart
import com.matrix.smartpixel.data.greenPart
import com.matrix.smartpixel.data.parseHex
import com.matrix.smartpixel.data.redPart
import com.matrix.smartpixel.data.rgb
import com.matrix.smartpixel.data.spectrumColor
import com.matrix.smartpixel.data.spectrumPosition
import com.matrix.smartpixel.data.toHex
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Separator
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
import com.matrix.smartpixel.ui.theme.SystemFont
import kotlin.math.roundToInt

fun Int.toColor() = Color(0xFF000000.toInt() or this)

interface SavedColors {
    val colors: List<Int>
    fun add(color: Int)
    fun remove(color: Int)
}

private val RAINBOW = listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)

@Composable
fun ColorWell(color: Int?, size: Dp = 30.dp) {
    Canvas(Modifier.size(size)) {
        val ring = size.toPx() * 0.1f
        drawCircle(Brush.sweepGradient(RAINBOW), radius = (this.size.minDimension - ring) / 2, style = Stroke(ring))
        if (color != null) drawCircle(color.toColor(), radius = this.size.minDimension / 2 - ring * 2f)
    }
}

fun RowsScope.colorRow(
    label: String,
    color: Int?,
    saved: SavedColors,
    onColor: (Int) -> Unit,
    offLabel: String? = null,
    emptyText: String = "",
    startWith: Int = 0xFF3B30
) = row {
    var open by rememberSaveable { mutableStateOf(false) }
    RowBase({ open = true }) {
        Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
        Text(
            when {
                color == null -> emptyText
                color == 0 && offLabel != null -> offLabel
                else -> "#" + color.toHex()
            },
            color = Mist, fontSize = 17.sp, lineHeight = 22.sp
        )
        Spacer(Modifier.width(12.dp))
        ColorWell(color)
    }
    if (open) ColorPopup(label, color ?: startWith, saved, onColor, offLabel) { open = false }
}

@Composable
fun ColorPopup(title: String, start: Int, saved: SavedColors, onColor: (Int) -> Unit, offLabel: String? = null, onDismiss: () -> Unit) {
    var color by remember { mutableIntStateOf(start) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val pick = { c: Int ->
        if (c != color) {
            color = c
            onColor(c)
        }
    }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp).clip(RoundedCornerShape(14.dp))
                .background(Cell)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(34.dp)) {
                if (offLabel != null) {
                    Text(
                        offLabel, color = if (color == 0) Mist else Accent, fontSize = 17.sp,
                        modifier = Modifier.align(Alignment.CenterStart).clickable { pick(0) }.padding(vertical = 6.dp, horizontal = 4.dp)
                    )
                }
                Text(title, color = Snow, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
                Box(
                    Modifier.align(Alignment.CenterEnd).size(32.dp).clip(CircleShape).background(Fill).clickable(onClick = onDismiss)
                        .semantics { contentDescription = "Close" },
                    contentAlignment = Alignment.Center
                ) { Symbol(Sym.X, size = 15.dp, tint = Mist) }
            }
            IosTabs(listOf("Grid", "Spectrum", "Sliders"), tab) { tab = it }
            when (tab) {
                0 -> GridPicker(color, pick)
                1 -> SpectrumPicker(color, pick)
                else -> SliderPicker(color, pick)
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Separator))
            SavedRow(color, saved, pick)
        }
    }
}

@Composable
private fun Modifier.track(onMove: (Float, Float) -> Unit): Modifier {
    val move by rememberUpdatedState(onMove)
    return pointerInput(Unit) {
        fun at(p: Offset) = move((p.x / size.width).coerceIn(0f, 1f), (p.y / size.height).coerceIn(0f, 1f))
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            at(down.position)
            drag(down.id) {
                it.consume()
                at(it.position)
            }
        }
    }
}

@Composable
private fun GridPicker(color: Int, onColor: (Int) -> Unit) {
    val columns = COLOR_GRID[0].size
    val rows = COLOR_GRID.size
    Canvas(
        Modifier.fillMaxWidth().height(290.dp).clip(RoundedCornerShape(8.dp)).border(0.5.dp, Separator, RoundedCornerShape(8.dp))
            .semantics { contentDescription = "Color grid" }
            .track { x, y -> onColor(COLOR_GRID[(y * rows).toInt().coerceAtMost(rows - 1)][(x * columns).toInt().coerceAtMost(columns - 1)]) }
    ) {
        val w = size.width / columns
        val h = size.height / rows
        for (r in 0 until rows) for (c in 0 until columns) {
            drawRect(COLOR_GRID[r][c].toColor(), Offset(c * w, r * h), Size(w + 1f, h + 1f))
        }
        for (r in 0 until rows) for (c in 0 until columns) {
            if (COLOR_GRID[r][c] == color) {
                val line = 3.dp.toPx()
                val edge = if (r == 0 && c < 4) Color.Black else Color.White
                drawRoundRect(edge, Offset(c * w + line / 2, r * h + line / 2), Size(w - line, h - line), CornerRadius(4.dp.toPx()), Stroke(line))
                return@Canvas
            }
        }
    }
}

@Composable
private fun SpectrumPicker(color: Int, onColor: (Int) -> Unit) {
    var place by remember { mutableStateOf(spectrumPosition(color)) }
    if (spectrumColor(place.first, place.second) != color) place = spectrumPosition(color)
    Canvas(
        Modifier.fillMaxWidth().height(290.dp).clip(RoundedCornerShape(8.dp)).border(0.5.dp, Separator, RoundedCornerShape(8.dp))
            .semantics { contentDescription = "Color spectrum" }
            .track { x, y ->
                place = x to y
                onColor(spectrumColor(x, y))
            }
    ) {
        drawRect(Brush.horizontalGradient(RAINBOW))
        drawRect(Brush.verticalGradient(0f to Color.White, 0.5f to Color.White.copy(alpha = 0f)))
        drawRect(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black))
        val r = 15.dp.toPx()
        val at = Offset((place.first * size.width).coerceIn(r, size.width - r), (place.second * size.height).coerceIn(r, size.height - r))
        drawCircle(Color.Black.copy(alpha = 0.25f), r + 1.dp.toPx(), at)
        drawCircle(Color.White, r, at)
        drawCircle(color.toColor(), r - 3.dp.toPx(), at)
    }
}

@Composable
private fun SliderPicker(color: Int, onColor: (Int) -> Unit) {
    val r = color.redPart
    val g = color.greenPart
    val b = color.bluePart
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChannelSlider("Red", r, rgb(0, g, b), rgb(255, g, b)) { onColor(rgb(it, g, b)) }
        ChannelSlider("Green", g, rgb(r, 0, b), rgb(r, 255, b)) { onColor(rgb(r, it, b)) }
        ChannelSlider("Blue", b, rgb(r, g, 0), rgb(r, g, 255)) { onColor(rgb(r, g, it)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Hex color #", color = Accent, fontSize = 15.sp, modifier = Modifier.weight(1f).padding(end = 10.dp), textAlign = TextAlign.End)
            var text by remember(color) { mutableStateOf(color.toHex()) }
            ValueField(text, 92.dp, KeyboardType.Ascii) { typed ->
                text = typed.filter { it.isDigit() || it.uppercaseChar() in 'A'..'F' }.take(6).uppercase()
                if (text.length == 6) parseHex(text)?.let(onColor)
            }
        }
    }
}

@Composable
private fun ChannelSlider(label: String, value: Int, from: Int, to: Int, onValue: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label.uppercase(), color = Mist, fontSize = 13.sp, lineHeight = 16.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Canvas(
                Modifier.weight(1f).height(36.dp).semantics { contentDescription = "$label $value" }
                    .track { x, _ -> onValue((x * 255).roundToInt()) }
            ) {
                val radius = size.height / 2
                drawRoundRect(Brush.horizontalGradient(listOf(from.toColor(), to.toColor())), cornerRadius = CornerRadius(radius))
                val x = radius + (size.width - 2 * radius) * value / 255f
                drawCircle(Color.Black.copy(alpha = 0.2f), radius - 1.dp.toPx(), Offset(x, radius))
                drawCircle(Color.White, radius - 2.dp.toPx(), Offset(x, radius))
                drawCircle(rgbBetween(from, to, value).toColor(), radius - 5.dp.toPx(), Offset(x, radius))
            }
            Spacer(Modifier.width(12.dp))
            var text by remember(value) { mutableStateOf(value.toString()) }
            ValueField(text, 64.dp, KeyboardType.Number) { typed ->
                text = typed.filter { it.isDigit() }.take(3)
                text.toIntOrNull()?.let { onValue(it.coerceAtMost(255)) }
            }
        }
    }
}

private fun rgbBetween(from: Int, to: Int, value: Int) = com.matrix.smartpixel.data.mix(from, to, value / 255f)

@Composable
private fun ValueField(text: String, width: Dp, keyboard: KeyboardType, onChange: (String) -> Unit) {
    Box(Modifier.width(width).height(36.dp).clip(RoundedCornerShape(9.dp)).background(Fill), contentAlignment = Alignment.Center) {
        BasicTextField(
            text, onChange, singleLine = true,
            textStyle = TextStyle(fontFamily = SystemFont, fontSize = 17.sp, color = Snow, textAlign = TextAlign.Center),
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = keyboard, autoCorrectEnabled = false),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun SavedRow(color: Int, saved: SavedColors, onColor: (Int) -> Unit) {
    val focus = LocalFocusManager.current
    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            Modifier.size(78.dp).clip(RoundedCornerShape(10.dp)).background(color.toColor())
                .border(0.5.dp, Separator, RoundedCornerShape(10.dp))
        )
        FlowRow(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            saved.colors.forEach { c ->
                Box(
                    Modifier.size(32.dp).clip(CircleShape)
                        .combinedClickable(onClick = { focus.clearFocus(); onColor(c) }, onLongClick = { saved.remove(c) })
                        .semantics { contentDescription = "Saved color " + c.toHex() },
                    contentAlignment = Alignment.Center
                ) {
                    val on = c == color
                    if (on) Box(Modifier.size(32.dp).border(2.5.dp, c.toColor(), CircleShape))
                    Box(Modifier.size(if (on) 22.dp else 32.dp).clip(CircleShape).background(c.toColor()).border(0.5.dp, Separator, CircleShape))
                }
            }
            Box(
                Modifier.size(32.dp).clip(CircleShape).background(Fill).clickable { saved.add(color) }.semantics { contentDescription = "Save this color" },
                contentAlignment = Alignment.Center
            ) { Symbol(Sym.PLUS, size = 17.dp, tint = Mist) }
        }
    }
}
