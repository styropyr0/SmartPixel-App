package com.matrix.smartpixel.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import com.matrix.smartpixel.ui.theme.Menu
import com.matrix.smartpixel.ui.theme.Snow

private val TipShape = RoundedCornerShape(6.dp)
private val TipRoom = 20.dp

/**
 * A tappable area that names itself while it is held, like an iOS tooltip: press and hold to see the label,
 * let go and it disappears. A plain tap still just clicks.
 */
@Composable
fun TipBox(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    var showing by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val click by rememberUpdatedState(onClick)
    Box(
        modifier
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .pointerInput(enabled) {
                detectTapGestures(
                    onPress = {
                        tryAwaitRelease()
                        showing = false
                    },
                    onLongPress = {
                        showing = true
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onTap = { if (enabled) click() }
                )
            },
        contentAlignment = contentAlignment
    ) {
        content()
        if (showing) Tooltip(label)
    }
}

@Composable
private fun Tooltip(text: String) {
    val room = with(LocalDensity.current) { TipRoom.roundToPx() }
    val place = remember(room) { TipPlace(room) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.75f, stiffness = 600f), label = "tip")
    // No focus, so the finger that is still down keeps its press on the button underneath.
    Popup(place) {
        Text(
            text, color = Snow, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1,
            modifier = Modifier
                .graphicsLayer {
                    alpha = appear.coerceIn(0f, 1f)
                    scaleX = 0.7f + 0.3f * appear
                    scaleY = 0.7f + 0.3f * appear
                    transformOrigin = TransformOrigin(0.5f, if (place.above) 1f else 0f)
                }
                .padding(TipRoom)
                .shadow(8.dp, TipShape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(TipShape)
                .background(Menu)
                .padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

/** Above the control when there is room, below it otherwise, kept inside the window. */
private class TipPlace(private val room: Int) : PopupPositionProvider {
    var above = true
        private set

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val width = popupContentSize.width
        val x = (anchorBounds.center.x - width / 2).coerceIn(0, (windowSize.width - width).coerceAtLeast(0))
        val over = anchorBounds.top - popupContentSize.height + room
        above = over + room >= 0
        val y = if (above) over else anchorBounds.bottom - room
        return IntOffset(x, y)
    }
}
