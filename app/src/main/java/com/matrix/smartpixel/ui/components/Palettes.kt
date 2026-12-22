package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.data.Stop
import com.matrix.smartpixel.data.orderStops
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
import com.matrix.smartpixel.ui.theme.Tertiary

fun gradientBrush(stops: List<Stop>): Brush {
    val s = orderStops(stops)
    if (s.size < 2) return SolidColor(s.firstOrNull()?.color?.toColor() ?: Color.Gray)
    return Brush.horizontalGradient(*s.map { it.position / 255f to it.color.toColor() }.toTypedArray())
}

class PaletteTile(val id: Int, val name: String, val stops: List<Stop>?, val onEdit: (() -> Unit)? = null)

fun RowsScope.paletteGrid(tiles: List<PaletteTile>, selected: Int?, onSelect: (Int) -> Unit) = row {
    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        tiles.chunked(3).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                line.forEach { tile ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { onSelect(tile.id) },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val on = tile.id == selected
                        Box(
                            Modifier.fillMaxWidth().height(50.dp)
                                .border(2.5.dp, if (on) Accent else Color.Transparent, RoundedCornerShape(14.dp))
                                .padding(4.5.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .then(if (tile.stops != null) Modifier.background(gradientBrush(tile.stops)) else Modifier.background(Fill)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (tile.stops == null) Symbol(Sym.MAGIC_WAND, size = 20.dp, tint = Mist)
                            if (tile.onEdit != null) {
                                Box(
                                    Modifier.align(Alignment.CenterEnd).padding(end = 5.dp).size(28.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f))
                                        .clickable { tile.onEdit.invoke() }.semantics { contentDescription = "Edit ${tile.name}" },
                                    contentAlignment = Alignment.Center
                                ) { Symbol(Sym.PENCIL_SIMPLE, size = 15.dp, tint = Color.White) }
                            }
                        }
                        Text(
                            tile.name, color = if (on) Accent else Snow, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 1,
                            fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp)
                        )
                    }
                }
                repeat(3 - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

fun RowsScope.paletteRow(label: String, name: String, stops: List<Stop>?, onClick: () -> Unit) = row {
    RowBase(onClick) {
        Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
        Text(name, color = Mist, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(10.dp))
        if (stops != null) Box(Modifier.padding(end = 10.dp).size(width = 56.dp, height = 24.dp).clip(RoundedCornerShape(8.dp)).background(gradientBrush(stops)))
        Symbol(Sym.CARET_RIGHT, size = 14.dp, tint = Tertiary)
    }
}
