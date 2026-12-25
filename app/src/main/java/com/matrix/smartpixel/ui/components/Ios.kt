package com.matrix.smartpixel.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.ui.theme.Accent
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import com.matrix.smartpixel.ui.theme.Good
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Stable
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Fill
import com.matrix.smartpixel.ui.theme.Glyph
import com.matrix.smartpixel.ui.theme.Ink
import com.matrix.smartpixel.ui.theme.LocalDark
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Separator
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
import com.matrix.smartpixel.ui.theme.SystemFont
import com.matrix.smartpixel.ui.theme.Tertiary
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.components.PrismalGlassSlider
import com.styropyr0.prismal.components.PrismalGlassStepper
import com.styropyr0.prismal.components.PrismalGlassToggle
import com.styropyr0.prismal.components.PrismalHorizontalSelector
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.PrismalGlassLayer
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import kotlin.math.roundToInt

val LocalBackdrop = compositionLocalOf<PrismalBackdrop> { error("No backdrop") }

val LocalGlassLayer = compositionLocalOf<PrismalGlassLayer> { error("No glass layer") }

@Composable
fun GlassScene(content: @Composable () -> Unit) {
    val layer = rememberPrismalGlassLayer()
    Box(Modifier.fillMaxSize().background(Ink)) {
        CompositionLocalProvider(LocalBackdrop provides layer, LocalGlassLayer provides layer) { content() }
    }
}

private val SectionShape = RoundedCornerShape(22.dp)

class RowsScope {
    internal val rows = mutableListOf<Pair<Dp, @Composable () -> Unit>>()

    fun row(separatorStart: Dp = 16.dp, content: @Composable () -> Unit) {
        rows += separatorStart to content
    }
}

@Composable
fun Section(modifier: Modifier = Modifier, header: String? = null, footer: String? = null, build: RowsScope.() -> Unit) {
    val scope = RowsScope().apply(build)
    val layer = rememberPrismalGlassLayer()
    Column(modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.82f, stiffness = 380f))) {
        if (header != null) {
            Text(
                header.uppercase(), color = Mist, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(end = 16.dp, bottom = 9.dp)
            )
        }
        Box(Modifier.fillMaxWidth().clip(SectionShape)) {
            Box(Modifier.matchParentSize().prismalGlassLayer(layer).background(Cell))
            CompositionLocalProvider(LocalBackdrop provides layer) {
                Column(Modifier.fillMaxWidth()) {
                    scope.rows.forEachIndexed { i, (sepStart, content) ->
                        content()
                        if (i < scope.rows.lastIndex) {
                            Box(Modifier.padding(start = sepStart).fillMaxWidth().height(0.5.dp).background(Separator))
                        }
                    }
                }
            }
        }
        if (footer != null) {
            Text(
                footer, color = Mist, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(end = 16.dp, top = 9.dp)
            )
        }
    }
}

@Composable
fun IconTile(glyph: Glyph, color: Color, size: Dp = 29.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.225f)).background(color), contentAlignment = Alignment.Center) {
        Symbol(glyph, size = size * 0.62f, tint = Color.White, filled = true)
    }
}

@Composable
internal fun RowBase(onClick: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val click = if (onClick != null) Modifier.clickable(interactionSource = source, indication = null, onClick = onClick) else Modifier
    Row(
        modifier
            .fillMaxWidth()
            .background(if (pressed) Separator else Color.Transparent)
            .then(click)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

fun RowsScope.valueRow(
    label: String,
    value: String? = null,
    tile: Pair<Glyph, Color>? = null,
    subtitle: String? = null,
    chevron: Boolean = false,
    dim: Boolean = false,
    onClick: (() -> Unit)? = null
) = row(if (tile != null) 61.dp else 16.dp) {
    RowBase(onClick) {
        if (tile != null) {
            IconTile(tile.first, tile.second)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = if (dim) Mist else Snow, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, color = Mist, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2)
        }
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Text(value, color = Mist, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (chevron) {
            Spacer(Modifier.width(8.dp))
            Symbol(Sym.CARET_RIGHT, size = 14.dp, tint = Tertiary)
        }
    }
}

fun RowsScope.switchRow(
    label: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    tile: Pair<Glyph, Color>? = null,
    subtitle: String? = null
) = row(if (tile != null) 61.dp else 16.dp) {
    RowBase(null) {
        if (tile != null) {
            IconTile(tile.first, tile.second)
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp)
            if (subtitle != null) Text(subtitle, color = Mist, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(12.dp))
        val now by rememberUpdatedState(checked)
        val change by rememberUpdatedState(onChange)
        PrismalGlassToggle(selected = { now }, onSelect = { change(it) }, backdrop = LocalBackdrop.current)
    }
}

@Composable
fun SliderBlock(
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    valueText: ((Int) -> String)? = null,
    minGlyph: Glyph? = null,
    maxGlyph: Glyph? = null
) {
    Column(modifier.fillMaxWidth()) {
        if (label != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp)
                Text(valueText?.invoke(value) ?: value.toString(), color = Mist, fontSize = 17.sp, lineHeight = 22.sp)
            }
            Spacer(Modifier.height(8.dp))
        }
        val layer = rememberPrismalGlassLayer()
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.matchParentSize().prismalGlassLayer(layer).background(Cell), verticalAlignment = Alignment.CenterVertically) {
                if (minGlyph != null) {
                    Symbol(minGlyph, size = 20.dp, tint = Mist)
                    Spacer(Modifier.width(12.dp))
                }
                Spacer(Modifier.weight(1f))
                if (maxGlyph != null) {
                    Spacer(Modifier.width(12.dp))
                    Symbol(maxGlyph, size = 26.dp, tint = Mist)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (minGlyph != null) Spacer(Modifier.width(32.dp))
                PrismalGlassSlider(
                    value = { value.toFloat() },
                    onValueChange = { onChange(it.roundToInt().coerceIn(range)) },
                    valueRange = range.first.toFloat()..range.last.toFloat(),
                    visibilityThreshold = 0.5f,
                    backdrop = layer,
                    modifier = Modifier.weight(1f)
                )
                if (maxGlyph != null) Spacer(Modifier.width(38.dp))
            }
        }
    }
}

fun RowsScope.sliderRow(
    value: Int,
    range: IntRange,
    onChange: (Int) -> Unit,
    label: String? = null,
    valueText: ((Int) -> String)? = null,
    minGlyph: Glyph? = null,
    maxGlyph: Glyph? = null
) = row {
    SliderBlock(value, range, onChange, Modifier.padding(horizontal = 16.dp, vertical = 14.dp), label, valueText, minGlyph, maxGlyph)
}

fun RowsScope.selectorRow(labels: List<String>, selected: Int, onSelected: (Int) -> Unit) = row {
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        PrismalHorizontalSelector(
            labels = labels,
            selectedIndex = selected.coerceIn(0, (labels.size - 1).coerceAtLeast(0)),
            onSelected = onSelected,
            backdrop = LocalBackdrop.current,
            modifier = Modifier.fillMaxWidth(),
            textStyle = TextStyle(fontFamily = SystemFont, fontSize = 17.sp, letterSpacing = (-0.4).sp),
            textColor = Snow,
            chromaticAberration = 0.3f
        )
    }
}

@Composable
fun IosTabs(labels: List<String>, selected: Int, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val dark = LocalDark.current
    val place by animateFloatAsState(selected.toFloat(), spring(dampingRatio = 0.9f, stiffness = 600f), label = "tab")
    BoxWithConstraints(modifier.fillMaxWidth().height(36.dp).clip(RoundedCornerShape(10.dp)).background(Fill).padding(2.dp)) {
        val width = maxWidth / labels.size
        Box(
            Modifier
                .offset { IntOffset((width.toPx() * place).roundToInt(), 0) }
                .size(width, 32.dp)
                .shadow(3.dp, RoundedCornerShape(8.dp))
                .background(if (dark) Color(0xFF636366) else Color.White, RoundedCornerShape(8.dp))
        )
        Row(Modifier.selectableGroup()) {
            labels.forEachIndexed { i, label ->
                Box(
                    Modifier.width(width).height(32.dp)
                        .selectable(selected = i == selected, interactionSource = null, indication = null, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = Snow, fontSize = 14.sp, maxLines = 1, fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium)
                }
            }
        }
    }
}

fun RowsScope.tabsRow(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) = row {
    IosTabs(labels, selected, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), onSelect)
}

fun RowsScope.dropdownRow(label: String, options: List<String>, selected: Int, onSelected: (Int) -> Unit) = row {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        RowBase({ open = true }) {
            Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
            Text(options.getOrElse(selected) { "" }, color = Mist, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1)
            Spacer(Modifier.width(6.dp))
            Symbol(Sym.CARET_UP_DOWN, size = 16.dp, tint = Mist)
        }
        IosMenu(open, options, selected, { open = false; onSelected(it) }) { open = false }
    }
}

fun RowsScope.buttonRow(text: String, onClick: () -> Unit, glyph: Glyph? = null, destructive: Boolean = false, enabled: Boolean = true) = row {
    val color = (if (destructive) Bad else Accent).copy(alpha = if (enabled) 1f else 0.35f)
    RowBase(if (enabled) onClick else null) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (glyph != null) {
                Symbol(glyph, size = 20.dp, tint = color)
                Spacer(Modifier.width(8.dp))
            }
            Text(text, color = color, fontSize = 17.sp, lineHeight = 22.sp)
        }
    }
}

enum class Feedback { Idle, Working, Done, Failed }

/** Runs an action and walks a button through Working, then Applied or Failed for a short while. */
@Stable
class ActionFeedback(private val scope: CoroutineScope) {
    var state by mutableStateOf(Feedback.Idle)
        private set

    fun run(action: suspend () -> Boolean) {
        if (state != Feedback.Idle) return
        scope.launch {
            state = Feedback.Working
            val ok = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            state = if (ok) Feedback.Done else Feedback.Failed
            delay(1800)
            state = Feedback.Idle
        }
    }
}

@Composable
fun rememberActionFeedback(): ActionFeedback {
    val scope = rememberCoroutineScope()
    return remember(scope) { ActionFeedback(scope) }
}

@Composable
private fun feedbackTint(state: Feedback): Color {
    val target = when (state) {
        Feedback.Done -> Good.copy(alpha = 0.18f)
        Feedback.Failed -> Bad.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    val tint by animateColorAsState(target, tween(220), label = "feedbackTint")
    return tint
}

/** The label of a button: its own text, then a spinner, then a green tick or a red cross. */
@Composable
private fun FeedbackLabel(state: Feedback, text: String, glyph: Glyph?, doneText: String, color: Color) {
    AnimatedContent(
        targetState = state,
        transitionSpec = {
            (fadeIn(tween(200, delayMillis = 60)) + scaleIn(tween(240, delayMillis = 60), initialScale = 0.85f)) togetherWith
                fadeOut(tween(100)) using SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.7f, stiffness = 380f) }
        },
        contentAlignment = Alignment.Center,
        label = "feedbackLabel"
    ) { which ->
        val shown = when (which) {
            Feedback.Done -> Good
            Feedback.Failed -> Bad
            Feedback.Working -> color.copy(alpha = 0.6f)
            Feedback.Idle -> color
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (which) {
                Feedback.Working -> Loader(size = 20.dp, color = shown)
                Feedback.Done -> Symbol(Sym.CHECK, size = 20.dp, tint = shown)
                Feedback.Failed -> Symbol(Sym.X, size = 20.dp, tint = shown)
                Feedback.Idle -> if (glyph != null) Symbol(glyph, size = 20.dp, tint = shown)
            }
            val label = when (which) {
                Feedback.Done -> doneText
                Feedback.Failed -> "Failed"
                else -> text
            }
            if (which != Feedback.Idle || glyph != null) Spacer(Modifier.width(8.dp))
            Text(label, color = shown, fontSize = 17.sp, lineHeight = 22.sp, maxLines = 1, softWrap = false)
        }
    }
}

/** A centered action row that confirms itself: "Applied" with a green tint, or "Failed" in red. */
fun RowsScope.feedbackButtonRow(
    text: String,
    action: suspend () -> Boolean,
    glyph: Glyph? = null,
    doneText: String = "Applied",
    enabled: Boolean = true
) = row {
    val feedback = rememberActionFeedback()
    val tint = feedbackTint(feedback.state)
    val base = Accent.copy(alpha = if (enabled || feedback.state != Feedback.Idle) 1f else 0.35f)
    Box(Modifier.fillMaxWidth().background(tint)) {
        RowBase(if (enabled) ({ feedback.run(action) }) else null) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                FeedbackLabel(feedback.state, text, glyph, doneText, base)
            }
        }
    }
}

class FeedbackAction(val text: String, val glyph: Glyph?, val doneText: String = "Applied", val action: suspend () -> Boolean)

/** Side by side actions, each confirming itself like [feedbackButtonRow]. */
fun RowsScope.feedbackActionsRow(vararg actions: FeedbackAction, enabled: Boolean = true) = row {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 52.dp)) {
        actions.forEachIndexed { i, a ->
            val feedback = rememberActionFeedback()
            val tint = feedbackTint(feedback.state)
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            if (i > 0) Box(Modifier.width(0.5.dp).fillMaxHeight().background(Separator))
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(tint)
                    .background(if (pressed) Separator else Color.Transparent)
                    .clickable(interactionSource = source, indication = null, enabled = enabled) { feedback.run(a.action) }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                FeedbackLabel(feedback.state, a.text, a.glyph, a.doneText, Accent.copy(alpha = if (enabled || feedback.state != Feedback.Idle) 1f else 0.35f))
            }
        }
    }
}

fun RowsScope.actionsRow(vararg actions: Triple<String, Glyph?, () -> Unit>) = row {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 52.dp)) {
        actions.forEachIndexed { i, (text, glyph, onClick) ->
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            if (i > 0) Box(Modifier.width(0.5.dp).fillMaxHeight().background(Separator))
            Row(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(if (pressed) Separator else Color.Transparent)
                    .clickable(interactionSource = source, indication = null, onClick = onClick)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
            ) {
                if (glyph != null) {
                    Symbol(glyph, size = 20.dp, tint = Accent)
                    if (text.isNotEmpty()) Spacer(Modifier.width(6.dp))
                }
                if (text.isNotEmpty()) Text(text, color = Accent, fontSize = 17.sp, maxLines = 1)
            }
        }
    }
}

fun RowsScope.fieldRow(
    label: String?,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    password: Boolean = false,
    capitalize: Boolean = false,
    numeric: Boolean = false
) = row {
    RowBase(null) {
        if (label != null) {
            Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, modifier = Modifier.width(110.dp))
        }
        Box(Modifier.weight(1f), contentAlignment = if (label != null) Alignment.CenterEnd else Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, color = Tertiary, fontSize = 17.sp, textAlign = if (label != null) TextAlign.End else TextAlign.Start)
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(fontFamily = SystemFont, fontSize = 17.sp, color = if (label != null) Mist else Snow, textAlign = if (label != null) TextAlign.End else TextAlign.Start),
                cursorBrush = Brush.linearGradient(listOf(Accent, Accent)),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    capitalization = if (capitalize) KeyboardCapitalization.Characters else KeyboardCapitalization.None,
                    keyboardType = if (numeric) KeyboardType.NumberPassword else KeyboardType.Text
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

fun RowsScope.checkRow(label: String, checked: Boolean, onClick: () -> Unit) = row {
    RowBase(onClick) {
        Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp, modifier = Modifier.weight(1f))
        if (checked) Symbol(Sym.CHECK, size = 20.dp, tint = Accent)
    }
}

fun RowsScope.stepperRow(label: String, value: Int, range: IntRange, onChange: (Int) -> Unit) = row {
    RowBase(null) {
        Column(Modifier.weight(1f)) {
            Text(label, color = Snow, fontSize = 17.sp, lineHeight = 22.sp)
            Text(value.toString(), color = Mist, fontSize = 13.sp, lineHeight = 18.sp)
        }
        PrismalGlassStepper(value = value, onValueChange = onChange, backdrop = LocalBackdrop.current, valueRange = range)
    }
}

fun RowsScope.customRow(content: @Composable () -> Unit) = row {
    Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 18.dp)) { content() }
}

/** Translucent, so the tint reads as colored glass and the refraction and highlights stay visible. */
private const val GlassTintAlpha = 0.6f

@Composable
fun ProminentButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, glyph: Glyph? = null, enabled: Boolean = true, tint: Color = Accent) {
    PrismalGlassButton(
        onClick = { if (enabled) onClick() },
        backdrop = LocalBackdrop.current,
        modifier = modifier.fillMaxWidth(),
        isInteractive = enabled,
        tint = if (enabled) tint else Color.Unspecified,
        tintAlpha = GlassTintAlpha,
        height = 50.dp,
        refractionHeight = 16.dp,
        refractionAmount = 32.dp,
        pressLift = 6.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        val content = if (enabled) Color.White else Mist
        if (glyph != null) Symbol(glyph, size = 22.dp, tint = content)
        Text(text, color = content, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun NavGlassButton(glyph: Glyph, tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PrismalGlassButton(
        onClick = onClick,
        backdrop = LocalBackdrop.current,
        modifier = modifier.size(40.dp),
        height = 40.dp,
        depthEffect = true,
        blurRadius = 4.dp,
        refractionHeight = 14.dp,
        refractionAmount = 26.dp,
        pressLift = 6.dp,
        contentPadding = PaddingValues(0.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Symbol(glyph, size = 20.dp, tint = tint)
    }
}

@Composable
fun NavGlassTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    feedback: Feedback = Feedback.Idle,
    doneText: String = "Applied"
) {
    // A busy or answered button keeps its tint so it does not flash gray between its states.
    val active = enabled || loading || feedback != Feedback.Idle
    val shownText = when (feedback) {
        Feedback.Done -> doneText
        Feedback.Failed -> "Failed"
        else -> text
    }
    val busy = loading || feedback == Feedback.Working
    val symbol = when (feedback) {
        Feedback.Done -> Sym.CHECK
        Feedback.Failed -> Sym.X
        else -> null
    }
    val tint by animateColorAsState(
        when (feedback) {
            Feedback.Done -> Good
            Feedback.Failed -> Bad
            else -> Accent
        },
        tween(250), label = "navTint"
    )
    val tintAlpha by animateFloatAsState(if (active) GlassTintAlpha else 0f, tween(250), label = "navTintAlpha")
    PrismalGlassButton(
        onClick = { if (enabled && feedback == Feedback.Idle) onClick() },
        backdrop = LocalBackdrop.current,
        modifier = modifier,
        isInteractive = enabled,
        height = 38.dp,
        tint = tint,
        tintAlpha = tintAlpha,
        depthEffect = true,
        blurRadius = 4.dp,
        refractionHeight = 13.dp,
        refractionAmount = 24.dp,
        pressLift = 6.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        val content = if (active) Color.White else Mist
        // The label swap drives the size: the capsule stretches and settles with a spring, like liquid.
        AnimatedContent(
            targetState = Triple(shownText, busy, symbol),
            transitionSpec = {
                (fadeIn(tween(220, delayMillis = 70)) + scaleIn(tween(260, delayMillis = 70), initialScale = 0.8f)) togetherWith
                    (fadeOut(tween(110)) + scaleOut(tween(160), targetScale = 0.8f)) using
                    SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.62f, stiffness = 320f) }
            },
            contentAlignment = Alignment.Center,
            label = "glassText"
        ) { (label, working, mark) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (working) {
                    Loader(size = 20.dp, color = content)
                    Spacer(Modifier.width(6.dp))
                } else if (mark != null) {
                    Symbol(mark, size = 20.dp, tint = content)
                    Spacer(Modifier.width(6.dp))
                }
                Text(label, color = content, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}

private val BarHeight = 56.dp

/** Clear space between a pinned area and the edge of the blur under it. */
private val PinnedMargin = 20.dp

private fun fadeOutBelow(solid: Float): Brush {
    val stops = Array(17) { i ->
        val t = i / 16f
        (solid + (1f - solid) * t) to Color.Black.copy(alpha = 1f - t * t * (3f - 2f * t))
    }
    return Brush.verticalGradient(*stops)
}

@Composable
private fun TopBlur(backdrop: PrismalBackdrop, barHeight: Dp, extra: Dp, visible: () -> Float) {
    // With a pinned area ([extra] > 0) the blur covers bar and pinned area in full and is cut off exactly
    // at the area's edge, where its hairline sits. Without one it fades out slowly under the bar.
    val pinned = extra > 0.dp
    @Composable
    fun Layer(fade: Dp, solidShare: Float, blur: Dp, tintAlpha: Float) {
        val height = barHeight + extra + if (pinned) 0.dp else fade
        val solid = ((barHeight + fade).value * solidShare) / height.value
        val mask = if (pinned) null else remember(solid) { fadeOutBelow(solid) }
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .graphicsLayer {
                    alpha = visible().coerceIn(0f, 1f)
                    compositingStrategy = CompositingStrategy.Offscreen
                    clip = true
                }
                .drawWithContent {
                    drawContent()
                    if (mask != null) drawRect(mask, blendMode = BlendMode.DstIn)
                }
        ) {
            PrismalGlassSurface(
                backdrop = backdrop,
                modifier = Modifier.layout { measurable, constraints ->
                    val rim = 24.dp.roundToPx()
                    val p = measurable.measure(Constraints.fixed(constraints.maxWidth + 2 * rim, constraints.maxHeight + 2 * rim))
                    layout(constraints.maxWidth, constraints.maxHeight) { p.place(-rim, -rim) }
                },
                shape = { PrismalRoundedRectangle(0.dp) },
                blurRadius = blur,
                tint = Ink,
                tintAlpha = tintAlpha
            ) {}
        }
    }
    Layer(if (pinned) 14.dp else 32.dp, 0.3f, 5.dp, 0.3f)
    Layer(if (pinned) 8.dp else 12.dp, 0.45f, 18.dp, 0.5f)
}

@Composable
fun IosPage(
    title: String,
    modifier: Modifier = Modifier,
    back: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    subtitle: (@Composable () -> Unit)? = null,
    bottomPadding: Dp = 125.dp,
    headingGap: Dp = 12.dp,
    pinned: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val scroll = rememberScrollState()
    var pinnedH by remember { mutableIntStateOf(0) }
    val pageLayer = rememberPrismalGlassLayer()
    val barLayer = rememberPrismalGlassLayer()
    val density = LocalDensity.current
    val statusTop = WindowInsets.statusBars.getTop(density)
    val barPx = with(density) { BarHeight.toPx() }
    val startPx = with(density) { (if (onBack != null) 64.dp else 16.dp).toPx() }
    var titleW by remember { mutableIntStateOf(0) }
    var titleH by remember { mutableIntStateOf(0) }
    var subtitleW by remember { mutableIntStateOf(0) }
    var subtitleH by remember { mutableIntStateOf(0) }
    var pageW by remember { mutableIntStateOf(0) }
    var trailingW by remember { mutableIntStateOf(0) }
    val endScale = 0.8f
    val topBig = statusTop + (barPx - titleH) / 2f
    val topSmall = statusTop + (barPx - (titleH + subtitleH) * endScale) / 2f
    val subtitleBig = statusTop + barPx - with(density) { 11.dp.toPx() }
    val subtitleSmall = topSmall + titleH * endScale
    val titleRoom = with(density) { (pageW - startPx - trailingW - 24.dp.toPx()).coerceAtLeast(60f).toDp() }
    val collapseAt = with(density) { 14.dp.toPx() }
    val expandAt = with(density) { 5.dp.toPx() }
    var collapsed by remember { mutableStateOf(false) }
    LaunchedEffect(scroll, collapseAt, expandAt) {
        snapshotFlow { scroll.value }.collect { v ->
            if (!collapsed && v > collapseAt) collapsed = true else if (collapsed && v < expandAt) collapsed = false
        }
    }
    // A page with a pinned area has no room for the large title, and one opened from another page has a back button
    // beside it, so both start with the small title.
    val progress by animateFloatAsState(if (collapsed || pinned != null || onBack != null) 1f else 0f, spring(dampingRatio = 0.86f, stiffness = 320f), label = "title")

    val tips = remember { TipState() }
    var origin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    CompositionLocalProvider(LocalTips provides tips) {
    Box(
        modifier.fillMaxSize().background(Ink).onSizeChanged { pageW = it.width }
            .onGloballyPositioned { origin = it.positionInWindow() }
    ) {
        // The pinned area is part of the layer too, so glass over it (a tooltip) sees it.
        Box(Modifier.fillMaxSize().prismalGlassLayer(barLayer)) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().prismalGlassLayer(pageLayer).background(Ink).verticalScroll(scroll).padding(horizontal = 16.dp)
                    .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 380f)),
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                Column(
                    Modifier.layout { measurable, constraints ->
                        val p = measurable.measure(constraints)
                        layout(p.width, (p.height - (28.dp - headingGap).roundToPx()).coerceAtLeast(0)) { p.place(0, 0) }
                    }
                ) {
                    Spacer(Modifier.windowInsetsPadding(WindowInsets.statusBars).height(if (subtitle != null) BarHeight - 11.dp else BarHeight))
                    if (subtitle != null) Spacer(Modifier.height(with(density) { subtitleH.toDp() } + 10.dp))
                    if (pinned != null) Spacer(Modifier.height(with(density) { pinnedH.toDp() }))
                }
                content()
                Spacer(Modifier.height(bottomPadding))
            }

            TopBlur(pageLayer, with(density) { statusTop.toDp() } + BarHeight, with(density) { pinnedH.toDp() }) { progress }
        }

        // Fixed under the bar, on the same blur as the bar so the page fades out beneath both.
        if (pinned != null) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = with(density) { statusTop.toDp() } + BarHeight)
                    .onSizeChanged { pinnedH = it.height }
            ) {
                Box(Modifier.padding(horizontal = 16.dp).padding(bottom = PinnedMargin)) { pinned() }
                // The edge of the pinned area, shown once the page has scrolled beneath it.
                Box(
                    Modifier.fillMaxWidth().height(0.5.dp).background(Separator)
                        .graphicsLayer { alpha = (scroll.value / 40f).coerceIn(0f, 1f) }
                )
            }
        }
        }

        Text(
            title, color = Snow, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 0.3.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = titleRoom)
                .onSizeChanged { titleW = it.width; titleH = it.height }
                .graphicsLayer {
                    val s = 1f - (1f - endScale) * progress
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = s
                    scaleY = s
                    translationX = startPx + progress * ((pageW - titleW * endScale) / 2f - startPx)
                    translationY = topBig + (topSmall - topBig) * progress
                }
        )

        if (subtitle != null) {
            Box(
                Modifier
                    .onSizeChanged { subtitleW = it.width; subtitleH = it.height }
                    .graphicsLayer {
                        val s = 1f - (1f - endScale) * progress
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = s
                        scaleY = s
                        translationX = startPx + progress * ((pageW - subtitleW * endScale) / 2f - startPx)
                        translationY = subtitleBig + (subtitleSmall - subtitleBig) * progress
                    }
            ) { subtitle() }
        }

        CompositionLocalProvider(LocalBackdrop provides barLayer) {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).height(BarHeight).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f)) {
                    if (onBack != null) NavGlassButton(Sym.CARET_LEFT, Accent, onBack)
                }
                Row(
                    Modifier.onSizeChanged { trailingW = it.width },
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    trailing?.invoke(this)
                }
            }
        }
        // Last, so it floats over everything and can see the page through its glass.
        TipOverlay(tips, barLayer, origin)
    }
    }
}

class PageStack(private val state: androidx.compose.runtime.MutableState<String>) {
    val path: List<String> get() = state.value.split("/").filter { it.isNotEmpty() }

    fun push(page: String) {
        state.value = (path + page).joinToString("/")
    }

    fun pop() {
        state.value = path.dropLast(1).joinToString("/")
    }

    fun reset() {
        state.value = ""
    }
}

@Composable
fun rememberPageStack(): PageStack {
    val state = rememberSaveable { mutableStateOf("") }
    return remember(state) { PageStack(state) }
}

@Composable
fun PageHost(stack: PageStack, content: @Composable (path: List<String>) -> Unit) {
    BackHandler(enabled = stack.path.isNotEmpty()) { stack.pop() }
    val pages = rememberSaveableStateHolder()
    AnimatedContent(
        targetState = stack.path,
        transitionSpec = {
            val push = targetState.size > initialState.size
            if (push) {
                (slideInHorizontally(tween320()) { it } + fadeIn()) togetherWith (slideOutHorizontally(tween320()) { -it / 3 } + fadeOut())
            } else {
                (slideInHorizontally(tween320()) { -it / 3 } + fadeIn()) togetherWith (slideOutHorizontally(tween320()) { it } + fadeOut())
            }
        },
        label = "pages"
    ) { path ->
        val key = path.joinToString("/")
        pages.SaveableStateProvider(key) { content(path) }
        DisposableEffect(key) {
            onDispose { if (stack.path.take(path.size) != path) pages.removeState(key) }
        }
    }
}

private fun tween320() = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(320, easing = androidx.compose.animation.core.FastOutSlowInEasing)
