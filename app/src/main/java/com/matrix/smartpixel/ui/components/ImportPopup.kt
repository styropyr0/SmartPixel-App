package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.matrix.smartpixel.data.Clip
import com.matrix.smartpixel.data.ClipReader
import com.matrix.smartpixel.data.Fit
import com.matrix.smartpixel.data.Placement
import com.matrix.smartpixel.data.render
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Snow
import kotlinx.coroutines.delay

@Composable
fun ImportPopup(clip: Clip?, progress: Float, width: Int, height: Int, background: Int, onUse: (Placement) -> Unit, onCancel: () -> Unit) {
    var placement by remember(clip) { mutableStateOf(Placement()) }
    var frame by remember(clip) { mutableIntStateOf(0) }
    LaunchedEffect(clip) {
        while (clip != null && clip.animated) {
            delay(clip.delays[frame].toLong().coerceAtLeast(20))
            frame = (frame + 1) % clip.frames.size
        }
    }

    Dialog(onCancel, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Column(
            Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp).clip(RoundedCornerShape(14.dp)).background(Cell)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                if (clip == null) "Loading" else if (clip.animated) "Add animation" else "Add picture",
                color = Snow, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold
            )
            if (clip == null) {
                Loader(size = 36.dp)
                LinearProgressIndicator({ progress }, Modifier.fillMaxWidth().padding(vertical = 12.dp), color = Accent, trackColor = Fill)
                PopupButton("Cancel", false, Modifier.fillMaxWidth(), onCancel)
                return@Column
            }
            val pixels = remember(clip, frame, placement, background) { clip.render(frame, width, height, placement, background) }
            val turned = width == 1 && height > 1
            PixelPreview(
                width, height, pixels,
                Modifier.pointerInput(clip) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (placement.fit != Fit.FILL) return@detectTransformGestures
                        val dx = pan.x / size.width
                        val dy = pan.y / size.height
                        placement = placement.copy(zoom = (placement.zoom * zoom).coerceIn(1f, 8f))
                            .dragged(if (turned) dy else dx, if (turned) dx else dy, clip.width, clip.height, width, height)
                    }
                }
            )
            IosTabs(Fit.entries.map { it.label }, placement.fit.ordinal) { placement = placement.copy(fit = Fit.entries[it]) }
            Text(
                listOfNotNull(
                    when (placement.fit) {
                        Fit.FIT -> "Shows all of it. The rest gets the background color."
                        Fit.FILL -> "Covers the panel. Drag to move it, pinch to zoom."
                        Fit.STRETCH -> "Covers the panel and changes the proportions."
                    },
                    if (clip.animated) "It plays from the phone, so keep the app open." else null,
                    if (clip.shortened) "Only the first ${ClipReader.MAX_TIME / 1000} seconds are used." else null
                ).joinToString(" "),
                color = Mist, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PopupButton("Cancel", false, Modifier.weight(1f), onCancel)
                PopupButton(if (clip.animated) "Play" else "Add", true, Modifier.weight(1f)) { onUse(placement) }
            }
        }
    }
}

@Composable
private fun PopupButton(text: String, main: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.height(48.dp).clip(RoundedCornerShape(12.dp)).background(if (main) Accent else Fill).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (main) Color.White else Accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) }
}
