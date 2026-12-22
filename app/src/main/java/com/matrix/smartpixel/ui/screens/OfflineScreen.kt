package com.matrix.smartpixel.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.net.LinkState
import com.matrix.smartpixel.ui.Controller
import com.matrix.smartpixel.ui.components.Loader
import com.matrix.smartpixel.ui.components.LocalBackdrop
import com.matrix.smartpixel.ui.components.ProminentButton
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Amber
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Ink
import com.matrix.smartpixel.ui.theme.Mist
import com.matrix.smartpixel.ui.theme.Snow
import com.matrix.smartpixel.ui.theme.Sym
import com.matrix.smartpixel.ui.theme.Symbol
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer

@Composable
fun OfflineScreen(c: Controller, onDevices: () -> Unit) {
    val waiting = c.linkState == LinkState.CONNECTING || c.linkState == LinkState.RECONNECTING
    val (glyph, color, title, message) = when (c.linkState) {
        LinkState.WRONG_CODE -> Quad(
            Sym.KEY, Bad, "Not paired any more",
            "The device answered, but it does not accept this phone. This happens after a reset or a new key. Pair again with the PIN the device shows."
        )
        LinkState.UNREACHABLE -> Quad(
            Sym.WIFI_SLASH, Bad, "Cannot reach the device",
            (c.linkError ?: "No answer").trimEnd('.', '?', '!') + ". Make sure the phone is on the same Wi-Fi. If the device moved to another network, find it again."
        )
        LinkState.IDLE -> Quad(Sym.PLUG, Mist, "Not connected", "Pick a device to start.")
        else -> Quad(Sym.WIFI_MEDIUM, Amber, if (c.linkState == LinkState.RECONNECTING) "Reconnecting" else "Connecting", "Talking to ${c.current?.name ?: "the device"}...")
    }

    val layer = rememberPrismalGlassLayer()
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().prismalGlassLayer(layer).background(Ink))
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 36.dp).windowInsetsPadding(WindowInsets.navigationBars),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(Cell), contentAlignment = Alignment.Center) {
                if (waiting) Loader(size = 52.dp)
                else Symbol(glyph, size = 44.dp, tint = color)
            }
            Spacer(Modifier.height(24.dp))
            Text(title, color = Snow, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(message, color = Mist, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            CompositionLocalProvider(LocalBackdrop provides layer) {
                ProminentButton(if (c.linkState == LinkState.WRONG_CODE) "Pair again" else "Find devices", onDevices)
            }
            if (c.linkState == LinkState.UNREACHABLE) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Try again", color = Accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(CircleShape).clickable { c.current?.let { c.connect(it) } }.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        }
    }
}

private data class Quad<A, B, C, D>(val glyph: A, val color: B, val title: C, val message: D)
