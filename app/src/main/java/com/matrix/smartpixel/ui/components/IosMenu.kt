package com.matrix.smartpixel.ui.components

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.matrix.smartpixel.ui.theme.Menu
import com.matrix.smartpixel.ui.theme.Separator
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol

private val MenuShape = RoundedCornerShape(13.dp)
private val ShadowRoom = 24.dp
private val MenuGap = 8.dp

@Composable
fun IosMenu(open: Boolean, options: List<String>, selected: Int, onSelected: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = remember { MutableTransitionState(false) }
    state.targetState = open
    if (!state.currentState && !state.targetState) return
    val room = with(LocalDensity.current) { ShadowRoom.roundToPx() }
    val gap = with(LocalDensity.current) { MenuGap.roundToPx() }
    val place = remember(room, gap) { MenuPlace(room, gap) }
    val shown by rememberTransition(state, label = "menu").animateFloat({ spring(dampingRatio = 0.8f, stiffness = 500f) }, label = "shown") { if (it) 1f else 0f }

    Popup(place, onDismiss, PopupProperties(focusable = true)) {
        Column(
            Modifier
                .graphicsLayer {
                    alpha = shown.coerceIn(0f, 1f)
                    scaleX = 0.6f + 0.4f * shown
                    scaleY = 0.6f + 0.4f * shown
                    transformOrigin = TransformOrigin(1f, if (place.above) 1f else 0f)
                }
                .padding(ShadowRoom)
                .shadow(10.dp, MenuShape, ambientColor = Color.Black.copy(alpha = 0.3f), spotColor = Color.Black.copy(alpha = 0.3f))
                .clip(MenuShape)
                .background(Menu)
                .width(IntrinsicSize.Max)
                .widthIn(min = 190.dp, max = 280.dp)
                .heightIn(max = 378.dp)
                .verticalScroll(rememberScrollState())
        ) {
            options.forEachIndexed { i, name ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(0.5.dp).background(Separator))
                MenuRow(name, i == selected) { onSelected(i) }
            }
        }
    }
}

@Composable
private fun MenuRow(name: String, checked: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).background(if (pressed) Separator else Color.Transparent)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick)
            .padding(start = 10.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(24.dp)) { if (checked) Symbol(Sym.CHECK, size = 16.dp, tint = Snow) }
        Text(name, color = Snow, fontSize = 15.sp, lineHeight = 20.sp, maxLines = 1)
    }
}

private class MenuPlace(private val room: Int, private val gap: Int) : PopupPositionProvider {
    var above = false
        private set

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val below = anchorBounds.bottom + gap - room
        val over = anchorBounds.top - gap + room - popupContentSize.height
        above = below + popupContentSize.height - room > windowSize.height && over + room >= 0
        return IntOffset(
            anchorBounds.right - popupContentSize.width + room,
            if (above) over else below
        )
    }
}
