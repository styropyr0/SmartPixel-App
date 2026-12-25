package com.matrix.smartpixel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.style.TextAlign
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Symbol
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.data.TextFont
import com.matrix.smartpixel.data.TextForm
import com.matrix.smartpixel.data.hsvToRgb
import com.matrix.smartpixel.net.Mode
import com.matrix.smartpixel.net.Param
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.ActionsBlock
import com.matrix.smartpixel.ui.components.ColorPopup
import com.matrix.smartpixel.ui.components.StripAction
import com.matrix.smartpixel.ui.components.StripColor
import com.matrix.smartpixel.ui.components.StripItem
import com.matrix.smartpixel.ui.components.StripStepper
import com.matrix.smartpixel.ui.components.IosPage
import com.matrix.smartpixel.ui.components.PixelPreview
import com.matrix.smartpixel.ui.components.Section
import com.matrix.smartpixel.ui.components.customRow
import com.matrix.smartpixel.ui.components.dropdownRow
import com.matrix.smartpixel.ui.components.fieldRow
import com.matrix.smartpixel.ui.components.sliderRow
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import kotlinx.coroutines.launch
import kotlin.random.Random
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK = listOf("HELLO", "WELCOME", "OPEN", "SALE", "LOVE YOU", "GAME ON", "HAPPY BIRTHDAY")
private const val MAX_TEXT = 63
private val StripHeight = 264.dp
/** Letter sizes 1 to 4: what the button shows and what it is called. */
private val SIZES = listOf("S" to "small", "M" to "medium", "L" to "large", "XL" to "huge")

@Composable
fun TextScreen(c: Controller) {
    val form = c.textForm
    val room = c.info?.textImage ?: 0
    val w = c.paint.width
    val h = c.paint.height
    val canPreview = minOf(w, h) >= 5
    // A single line of LEDs has no room for letters, so text only makes sense on a grid.
    val isStrip = minOf(w, h) == 1

    var pickingText by remember { mutableStateOf(false) }
    var pickingBackground by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun send(done: String, prepare: () -> TextForm?, show: (TextForm) -> Unit) {
        scope.launch {
            val ready = prepare() ?: return@launch
            if (c.attempt { show(ready) }) c.toast(done)
        }
    }

    if (pickingText) ColorPopup("Text color", form.color, c.savedColors, { c.editText(c.textForm.copy(color = it)) }) { pickingText = false }
    if (pickingBackground) ColorPopup("Background", form.background, c.savedColors, { c.editText(c.textForm.copy(background = it)) }, offLabel = "Off") { pickingBackground = false }

    fun recased(): String {
        val t = form.text
        return when {
            t == t.uppercase() -> t.lowercase()
            t == t.lowercase() -> t.lowercase().split(" ").joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
            else -> t.uppercase()
        }
    }
    val casing = when { form.text == form.text.uppercase() -> "AA"; form.text == form.text.lowercase() -> "aa"; else -> "Aa" }

    val strip = listOf<List<StripItem>>(
        listOf(
            StripColor("Text color", form.color) { pickingText = true },
            StripColor("Background color", form.background.takeIf { it != 0 }) { pickingBackground = true },
            StripAction("Swap text and background colors", Sym.SWAP, enabled = form.background != 0) {
                c.editText(form.copy(color = form.background, background = form.color))
            },
            StripAction("Random text color", Sym.DICE_FIVE) { c.editText(form.copy(color = hsvToRgb(Random.nextFloat() * 360f, 1f, 1f))) }
        ),
        listOf(
            StripAction("Letter size: ${SIZES[form.size - 1].second}", Sym.TEXT_AA, badge = SIZES[form.size - 1].first, active = form.size > 1) {
                c.editText(form.copy(size = form.size % SIZES.size + 1))
            },
            StripAction(if (form.loop) "Repeat: on" else "Repeat: off", Sym.ARROWS_CLOCKWISE, active = form.loop) { c.editText(form.copy(loop = !form.loop)) },
            StripStepper(
                fraction = form.speed / 100f, color = 0,
                lessLabel = "Slower, speed ${form.speed}", moreLabel = "Faster, speed ${form.speed}",
                lessGlyph = Sym.SKIP_BACK, moreGlyph = Sym.SKIP_FORWARD,
                onLess = { c.editText(form.copy(speed = (form.speed - 10).coerceAtLeast(1))) },
                onMore = { c.editText(form.copy(speed = (form.speed + 10).coerceAtMost(100))) },
                ramp = false
            )
        ),
        listOf(
            StripAction("Change case", Sym.TEXT_AA, badge = casing, enabled = form.text.isNotBlank()) { c.editText(form.copy(text = recased())) },
            StripAction("Clear the message", Sym.TRASH, tint = Bad, enabled = form.text.isNotEmpty()) { c.editText(form.copy(text = "")) }
        ),
        listOf(
            StripAction("Show text", Sym.PAPER_PLANE_TILT) {
                send("Showing on the panel.", { form.takeIf { it.text.isNotBlank() } ?: run { c.toast("Type a message first."); null } }) { c.showText(it) }
            },
            StripAction("Show the time", Sym.CLOCK) {
                send("Showing the time.", { form.copy(text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())) }) {
                    c.editText(it)
                    c.showText(it.copy(loop = false))
                }
            },
            StripAction("Show today's date", Sym.CALENDAR) {
                send("Showing the date.", { form.copy(text = SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date())) }) {
                    c.editText(it)
                    c.showText(it.copy(loop = false))
                }
            },
            StripAction("Back to effects", Sym.STOP, tint = Bad) {
                send("Back to the effects.", { form }) { c.set(Param.MODE, Mode.EFFECT) }
            }
        )
    )

    IosPage(
        title = "Text",
        // The panel and its controls stay in view, so every change shows as you make it.
        pinned = if (isStrip) null else ({
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (canPreview) {
                        val pixels = remember(form, w, h, room) {
                            val shown = if (room == 0) form.copy(font = TextFont.CLASSIC) else form
                            shown.draw(room).picture(w, h, form.color, form.background)
                        }
                        PixelPreview(w, h, pixels, fixedHeight = StripHeight)
                    }
                }
                ActionsBlock(StripHeight, strip)
            }
        })
    ) {
        if (isStrip) StripNotice(w * h) else {
        Section(
            header = "Message",
            footer = "${form.text.length} of $MAX_TEXT characters"
        ) {
            fieldRow(null, form.text, { c.editText(form.copy(text = it.take(MAX_TEXT))) }, placeholder = "Text to scroll")
            customRow { Phrases(form.text) { c.editText(form.copy(text = it)) } }
        }

        Section(
            header = "Style",
            footer = if (c.isOnline && room == 0) "To choose a font, upload the newest RemoteControl sketch to the device." else null
        ) {
            if (room > 0) dropdownRow("Font", TextFont.entries.map { it.label }, form.font.ordinal) { c.editText(form.copy(font = TextFont.entries[it])) }
            sliderRow(form.speed, 1..100, { c.editText(form.copy(speed = it)) }, label = "Speed")
        }
        }
    }
}

/** Ready-made messages as a row of pills that scrolls sideways. The one in use is filled. */
@Composable
private fun Phrases(current: String, onPick: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (phrase in QUICK) {
            val on = phrase == current
            Box(
                Modifier.clip(RoundedCornerShape(8.dp)).background(if (on) Accent else Fill)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onPick(phrase) }
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
                Text(
                    phrase, color = if (on) androidx.compose.ui.graphics.Color.White else Snow,
                    fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 1
                )
            }
        }
    }
}

/** What a strip sees instead of the text tools. */
@Composable
private fun StripNotice(leds: Int) {
    Column(Modifier.fillMaxWidth().padding(top = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(88.dp).clip(CircleShape).background(Cell), contentAlignment = Alignment.Center) {
            Symbol(Sym.TEXT_AA, size = 40.dp, tint = Mist)
        }
        Spacer(Modifier.height(20.dp))
        Text("Text needs a grid", color = Snow, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(
            "Scrolling text can only be shown on a grid of LEDs. This device is set up as a strip of $leds LEDs. " +
                "If it is really a grid, change it in Settings under Panel wiring.",
            color = Mist, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        )
    }
}
