package com.matrix.smartpixel.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.matrix.smartpixel.data.TextFont
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.PixelPreview
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.actionsRow
import com.matrix.smartpixel.ui.components.colorRow
import com.matrix.smartpixel.ui.components.customRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.components.selectorRow
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.components.switchRow
import com.matrix.smartpixel.ui.theme.Sym
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK = listOf("HELLO", "WELCOME", "OPEN", "SALE", "LOVE YOU", "GAME ON", "HAPPY BIRTHDAY")

@Composable
fun TextScreen(c: Controller) {
    val form = c.textForm
    val room = c.info?.textImage ?: 0
    val w = c.paint.width
    val h = c.paint.height

    IosPage(title = "Text") {
        Section(header = "Message") {
            fieldRow(null, form.text, { c.editText(form.copy(text = it.take(63))) }, placeholder = "Text to scroll")
            selectorRow(QUICK, QUICK.indexOf(form.text).coerceAtLeast(0)) { c.editText(form.copy(text = QUICK[it])) }
            actionsRow(
                Triple("Show text", Sym.PAPER_PLANE_TILT) { if (c.isOnline && form.text.isNotBlank()) c.showText() },
                Triple("Time", Sym.CLOCK) {
                    if (c.isOnline) {
                        val now = form.copy(text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()))
                        c.editText(now)
                        c.showText(now.copy(loop = false))
                    }
                }
            )
        }

        Section(
            header = "Style",
            footer = if (c.isOnline && room == 0) "To choose a font, upload the newest RemoteControl sketch to the device." else null
        ) {
            if (minOf(w, h) >= 5) customRow {
                val pixels = remember(form, w, h, room) {
                    val shown = if (room == 0) form.copy(font = TextFont.CLASSIC) else form
                    shown.draw(room).picture(w, h, form.color, form.background)
                }
                PixelPreview(w, h, pixels, tight = true)
            }
            if (room > 0) dropdownRow("Font", TextFont.entries.map { it.label }, form.font.ordinal) { c.editText(form.copy(font = TextFont.entries[it])) }
            dropdownRow("Letter size", listOf("Small", "Medium", "Large", "Huge"), form.size - 1) { c.editText(form.copy(size = it + 1)) }
            sliderRow(form.speed, 1..100, { c.editText(form.copy(speed = it)) }, label = "Speed")
            switchRow("Repeat", form.loop, { c.editText(form.copy(loop = it)) })
        }

        Section(header = "Colors") {
            colorRow("Text", form.color, c.savedColors, { c.editText(c.textForm.copy(color = it)) })
            colorRow("Background", form.background, c.savedColors, { c.editText(c.textForm.copy(background = it)) }, offLabel = "Off")
        }
    }
}
