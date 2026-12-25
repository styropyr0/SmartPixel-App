package com.matrix.smartpixel.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalGlassSurface
import com.matrix.smartpixel.ui.theme.LocalDark
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import kotlin.math.roundToInt

/** Which tooltip is showing and the control it belongs to, kept by the page so the glass can float above everything on it. */
@Stable
class TipState {
    var text by mutableStateOf<String?>(null)
        private set
    var anchor by mutableStateOf(Rect.Zero)
        private set

    fun show(label: String, bounds: Rect) {
        text = label
        anchor = bounds
    }

    fun hide(label: String) {
        if (text == label) text = null
    }
}

val LocalTips = staticCompositionLocalOf<TipState?> { null }

private val TipCorner = 10.dp
private val TipTintDark = Color(0xFF1C1C1E)
private val TipTintLight = Color(0xFFFFFFFF)
private val TipGap = 10.dp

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
    val tips = LocalTips.current
    var bounds by remember { mutableStateOf(Rect.Zero) }
    val haptics = LocalHapticFeedback.current
    val click by rememberUpdatedState(onClick)
    DisposableEffect(label) { onDispose { tips?.hide(label) } }
    Box(
        modifier
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .semantics {
                role = Role.Button
                contentDescription = label
            }
            .pointerInput(enabled, label) {
                detectTapGestures(
                    onPress = {
                        tryAwaitRelease()
                        tips?.hide(label)
                    },
                    onLongPress = {
                        tips?.show(label, bounds)
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    onTap = { if (enabled) click() }
                )
            },
        contentAlignment = contentAlignment
    ) { content() }
}

/**
 * The tooltip itself: a small piece of tinted liquid glass with little blur, so the page shows through and bends at its edge.
 * It sits above the control, or below it when there is no room, and stays on the page.
 */
@Composable
fun TipOverlay(state: TipState, backdrop: PrismalBackdrop, origin: Offset) {
    val text = state.text ?: return
    val density = LocalDensity.current
    val gap = with(density) { TipGap.roundToPx() }
    val edge = with(density) { 12.dp.roundToPx() }
    // The glass follows the theme: dark glass with light text, or light glass with dark text.
    val dark = LocalDark.current
    val appear by animateFloatAsState(1f, spring(dampingRatio = 0.75f, stiffness = 600f), label = "tip")
    Box(Modifier.fillMaxSize()) {
        var above = true
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val p = measurable.measure(Constraints(maxWidth = constraints.maxWidth))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        val a = state.anchor.translate(-origin.x, -origin.y)
                        val x = (a.center.x - p.width / 2f).roundToInt().coerceIn(edge, (constraints.maxWidth - p.width - edge).coerceAtLeast(edge))
                        val over = (a.top - p.height - gap).roundToInt()
                        above = over >= 0
                        p.place(x, if (above) over else (a.bottom + gap).roundToInt())
                    }
                }
                .graphicsLayer {
                    alpha = appear.coerceIn(0f, 1f)
                    scaleX = 0.7f + 0.3f * appear
                    scaleY = 0.7f + 0.3f * appear
                    transformOrigin = TransformOrigin(0.5f, if (above) 1f else 0f)
                }
        ) {
            PrismalGlassButton(
                onClick = {},
                backdrop = backdrop,
                isInteractive = false,
                height = 32.dp,
                shape = { PrismalRoundedRectangle(TipCorner) },
                blurRadius = 2.dp,
                tint = if (dark) TipTintDark else TipTintLight,
                tintAlpha = if (dark) 0.4f else 0.55f,
                refractionHeight = 2.dp,
                refractionAmount = 4.dp,
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text, color = if (dark) Color.White else Color.Black, fontSize = 13.sp, lineHeight = 18.sp,
                    fontWeight = FontWeight.Medium, maxLines = 1
                )
            }
        }
    }
}
