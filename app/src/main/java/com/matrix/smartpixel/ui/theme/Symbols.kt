package com.matrix.smartpixel.ui.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.R
import com.matrix.smartpixel.ui.components.Loader

/** A font glyph, or a vector drawable when [drawable] is set. */
class Glyph(val outline: Int, val filled: Int, val drawable: Int = 0)

private val OutlineFont = FontFamily(Font(R.font.phosphor_regular))
private val FilledFont = FontFamily(Font(R.font.phosphor_fill))

object Sym {
    val LOADING = Glyph(0, 0)
    val CARET_UP_DOWN = Glyph(0xe140, 0xe140)
    val SLIDERS_HORIZONTAL = Glyph(0xe434, 0xe434)
    val PAINT_BRUSH = Glyph(0xe6f0, 0xe6f0)
    val TEXT_AA = Glyph(0xe6ee, 0xe6ee)
    val LIST_BULLETS = Glyph(0xe2f2, 0xe2f2)
    val GEAR_SIX = Glyph(0xe272, 0xe272)
    /** The iOS Settings gear, taken from the Prismal playground app. */
    val SETTINGS = Glyph(0, 0, R.drawable.ic_settings)
    val POWER = Glyph(0xe3da, 0xe3da)
    val DEVICES = Glyph(0xeba4, 0xeba4)
    val SKIP_BACK = Glyph(0xe5a4, 0xe5a4)
    val SKIP_FORWARD = Glyph(0xe5a6, 0xe5a6)
    val DICE_FIVE = Glyph(0xe1ee, 0xe1ee)
    val PLUS = Glyph(0xe3d4, 0xe3d4)
    val TRASH = Glyph(0xe4a6, 0xe4a6)
    val PAPER_PLANE_TILT = Glyph(0xe398, 0xe398)
    val CLOCK = Glyph(0xe19a, 0xe19a)
    val UPLOAD_SIMPLE = Glyph(0xe4c0, 0xe4c0)
    val PLAY = Glyph(0xe3d0, 0xe3d0)
    val ARROW_UP = Glyph(0xe08e, 0xe08e)
    val ARROW_DOWN = Glyph(0xe03e, 0xe03e)
    val ARROW_LEFT = Glyph(0xe058, 0xe058)
    val ARROW_RIGHT = Glyph(0xe06c, 0xe06c)
    val KEY = Glyph(0xe2d6, 0xe2d6)
    val FLOPPY_DISK = Glyph(0xe248, 0xe248)
    val WIFI_HIGH = Glyph(0xe4ea, 0xe4ea)
    val IMAGE = Glyph(0xe2ca, 0xe2ca)
    val PAINT_BUCKET = Glyph(0xe392, 0xe392)
    val FLIP_HORIZONTAL = Glyph(0xed6a, 0xed6a)
    val FLIP_VERTICAL = Glyph(0xed6c, 0xed6c)
    val CARET_RIGHT = Glyph(0xe13a, 0xe13a)
    val CARET_LEFT = Glyph(0xe138, 0xe138)
    val CHECK = Glyph(0xe182, 0xe182)
    val SUN = Glyph(0xe472, 0xe472)
    val SUN_DIM = Glyph(0xe474, 0xe474)
    val GRID_FOUR = Glyph(0xe296, 0xe296)
    val BROADCAST = Glyph(0xe0f2, 0xe0f2)
    val ARROWS_CLOCKWISE = Glyph(0xe094, 0xe094)
    val X = Glyph(0xe4f6, 0xe4f6)
    val PENCIL_SIMPLE = Glyph(0xe3b4, 0xe3b4)
    val WIFI_SLASH = Glyph(0xe4f2, 0xe4f2)
    val PLUG = Glyph(0xe946, 0xe946)
    val STOP = Glyph(0xe46c, 0xe46c)
    val SHUFFLE = Glyph(0xe422, 0xe422)
    val PALETTE = Glyph(0xe6c8, 0xe6c8)
    val INFO = Glyph(0xe2ce, 0xe2ce)
    val LOCK_KEY = Glyph(0xe2fe, 0xe2fe)
    val MAGIC_WAND = Glyph(0xe6b6, 0xe6b6)
    val MAGNIFYING_GLASS = Glyph(0xe30c, 0xe30c)
    val ERASER = Glyph(0xe21e, 0xe21e)
    val EYEDROPPER = Glyph(0xe568, 0xe568)
    val LINE_SEGMENT = Glyph(0xe6d2, 0xe6d2)
    val UNDO = Glyph(0xe08a, 0xe08a)
    val REDO = Glyph(0xe08c, 0xe08c)
    val BUTTERFLY = Glyph(0xea6e, 0xea6e)
    val SQUARE = Glyph(0xe45e, 0xe45e)
    val CIRCLE = Glyph(0xe18a, 0xe18a)
    val CONTRAST = Glyph(0xe18c, 0xe18c)
    val CALENDAR = Glyph(0xe10a, 0xe10a)
    val SWAP = Glyph(0xe0a0, 0xe0a0)
    val MORE = Glyph(0xe1fe, 0xe1fe)
    val LIGHTBULB = Glyph(0xe2dc, 0xe2dc)
    val WIFI_MEDIUM = Glyph(0xe4ee, 0xe4ee)
}

@Composable
fun Symbol(glyph: Glyph, modifier: Modifier = Modifier, size: Dp = 22.dp, tint: Color = Snow, filled: Boolean = false) {
    if (glyph === Sym.LOADING) return Loader(modifier, size, tint)
    if (glyph.drawable != 0) {
        // Drawn slightly smaller than the box so it carries the same margin as the font glyphs.
        Box(modifier.size(size), contentAlignment = Alignment.Center) {
            Image(painterResource(glyph.drawable), null, Modifier.size(size * 0.86f), colorFilter = ColorFilter.tint(tint))
        }
        return
    }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Text(
            text = String(Character.toChars(if (filled) glyph.filled else glyph.outline)),
            color = tint,
            style = TextStyle(
                fontFamily = if (filled) FilledFont else OutlineFont,
                fontSize = (size.value).sp,
                lineHeight = (size.value).sp,
                textAlign = TextAlign.Center,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
                lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}
