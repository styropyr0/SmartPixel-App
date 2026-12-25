package com.matrix.smartpixel

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.GlassScene
import com.matrix.smartpixel.ui.components.GlassTab
import com.matrix.smartpixel.ui.components.rememberIsHighPerformanceDevice
import com.matrix.smartpixel.ui.components.GlassTabBar
import com.matrix.smartpixel.ui.components.LocalGlassLayer
import com.matrix.smartpixel.ui.screens.ControlScreen
import com.matrix.smartpixel.ui.screens.DevicesScreen
import com.matrix.smartpixel.ui.screens.DrawScreen
import com.matrix.smartpixel.ui.screens.OfflineScreen
import com.matrix.smartpixel.ui.screens.PlaylistScreen
import com.matrix.smartpixel.ui.screens.SettingsScreen
import com.matrix.smartpixel.ui.screens.TextScreen
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Glyph
import com.matrix.smartpixel.ui.theme.LocalDark
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.SmartPixelControllerTheme
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
import com.matrix.smartpixel.ui.theme.Toast
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import kotlinx.coroutines.launch

private class TabInfo(val title: String, val glyph: Glyph)

private val TABS = listOf(
    TabInfo("Control", Sym.SLIDERS_HORIZONTAL),
    TabInfo("Draw", Sym.PAINT_BRUSH),
    TabInfo("Text", Sym.TEXT_AA),
    TabInfo("Playlist", Sym.LIST_BULLETS),
    TabInfo("Settings", Sym.SETTINGS)
)

class MainActivity : ComponentActivity() {
    private val askLocalNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 36) askLocalNetwork.launch("android.permission.ACCESS_LOCAL_NETWORK")
        setContent {
            val controller: Controller = viewModel()
            SmartPixelControllerTheme(controller.theme) {
                val dark = LocalDark.current
                LaunchedEffect(dark) {
                    val bars = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
                    enableEdgeToEdge(bars, bars)
                }
                App(controller)
            }
        }
    }
}

@Composable
private fun App(c: Controller) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showDevices by rememberSaveable { mutableStateOf(true) }
    val view = LocalView.current
    DisposableEffect(c.playing) {
        view.keepScreenOn = c.playing
        onDispose { view.keepScreenOn = false }
    }
    val devicesScreen = showDevices || c.current == null
    BackHandler(enabled = !devicesScreen) { showDevices = true }

    GlassScene {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().prismalGlassLayer(LocalGlassLayer.current)) {
                AnimatedContent(
                    targetState = if (devicesScreen) 0 else if (c.isOnline) 2 else 1,
                    transitionSpec = {
                        val spec = tween<IntOffset>(350, easing = FastOutSlowInEasing)
                        if (targetState != 0 && initialState != 0) {
                            fadeIn(tween(300)) togetherWith fadeOut(tween(300))
                        } else if (targetState == 0) {
                            (slideInHorizontally(spec) { it } + fadeIn(tween(350))) togetherWith (slideOutHorizontally(spec) { -it / 3 } + fadeOut(tween(350)))
                        } else {
                            (slideInHorizontally(spec) { -it / 3 } + fadeIn(tween(350))) togetherWith (slideOutHorizontally(spec) { it } + fadeOut(tween(350)))
                        }
                    },
                    label = "screens"
                ) { screen ->
                    if (screen == 0) {
                        DevicesScreen(c) { showDevices = false }
                    } else if (screen == 1) {
                        OfflineScreen(c) { showDevices = true }
                    } else {
                        Crossfade(targetState = tab, animationSpec = tween(220), label = "tabs") { which ->
                            when (which) {
                                0 -> ControlScreen(c) { showDevices = true }
                                1 -> DrawScreen(c)
                                2 -> TextScreen(c)
                                3 -> PlaylistScreen(c)
                                else -> SettingsScreen(c)
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = !devicesScreen && c.isOnline,
                enter = slideInVertically(tween(300)) { it } + fadeIn(),
                exit = slideOutVertically(tween(300)) { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                val highPerformance = rememberIsHighPerformanceDevice()
                val dark = LocalDark.current
                Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(start = 30.dp, end = 30.dp, top = 15.dp, bottom = 12.dp)) {
                    GlassTabBar(
                        selectedTabIndex = { tab },
                        onTabSelected = { tab = it },
                        backdrop = LocalGlassLayer.current,
                        tabsCount = TABS.size,
                        pressGlow = if (dark) 0.25f else 0.7f,
                        renderWithLowOverhead = !highPerformance,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TABS.forEachIndexed { i, t ->
                            GlassTab(onClick = { tab = i }) {
                                Symbol(t.glyph, size = 27.dp, tint = Snow, filled = i == tab)
                                Text(t.title, color = Snow, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }

            FluidToast(
                message = c.message,
                bottom = if (devicesScreen || !c.isOnline) 24.dp else 119.dp,
                modifier = Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            )
        }
    }
}

@Composable
private fun FluidToast(message: String?, bottom: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf("") }
    if (message != null) shown = message
    val width = remember { Animatable(0f) }
    val height = remember { Animatable(0f) }
    val rise = remember { Animatable(0f) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(message != null) {
        if (message != null) {
            width.snapTo(0.18f)
            height.snapTo(0.06f)
            rise.snapTo(1f)
            launch { width.animateTo(1f, spring(dampingRatio = 0.46f, stiffness = 230f)) }
            launch { height.animateTo(1f, spring(dampingRatio = 0.36f, stiffness = 190f)) }
            launch { rise.animateTo(0f, spring(dampingRatio = 0.5f, stiffness = 260f)) }
            reveal.snapTo(0f)
            launch { kotlinx.coroutines.delay(140); reveal.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) }
        } else {
            launch { reveal.animateTo(0f, tween(200, easing = FastOutSlowInEasing)) }
            launch { width.animateTo(0.2f, tween(220, easing = FastOutSlowInEasing)) }
            launch { rise.animateTo(1f, tween(220, easing = FastOutSlowInEasing)) }
            height.animateTo(0f, tween(220, easing = FastOutSlowInEasing))
        }
    }
    if (message == null && height.value < 0.02f) return

    Box(
        modifier
            .padding(start = 24.dp, end = 24.dp, bottom = bottom)
            .graphicsLayer {
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                scaleX = width.value
                scaleY = height.value
                translationY = rise.value * 36.dp.toPx()
                alpha = (height.value * 1.6f).coerceIn(0f, 1f)
            }
    ) {
        PrismalGlassSurface(
            backdrop = LocalGlassLayer.current,
            shape = { PrismalRoundedRectangle(26.dp) },
            blurRadius = 10.dp,
            tint = Toast,
            tintAlpha = 0.7f
        ) {
            Text(
                shown, color = Snow, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 22.dp, vertical = 16.dp)
                    .blur(((1f - reveal.value) * 14f).dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                    .graphicsLayer { alpha = reveal.value }
            )
        }
    }
}
