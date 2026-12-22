package com.matrix.smartpixel.ui.theme

import android.content.res.Configuration
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.platform.LocalConfiguration

enum class ThemeChoice(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

@Composable
fun SmartPixelControllerTheme(choice: ThemeChoice = ThemeChoice.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (choice) {
        ThemeChoice.SYSTEM -> isSystemInDarkTheme()
        ThemeChoice.LIGHT -> false
        ThemeChoice.DARK -> true
    }
    val system = LocalConfiguration.current
    val configuration = remember(system, dark) {
        Configuration(system).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO)
        }
    }
    CompositionLocalProvider(LocalDark provides dark, LocalConfiguration provides configuration) { ThemedContent(dark, content) }
}

private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = object : Modifier.Node() {}
    override fun hashCode() = -1
    override fun equals(other: Any?) = other === this
}

@Composable
private fun ThemedContent(dark: Boolean, content: @Composable () -> Unit) {
    val scheme = if (dark) {
        darkColorScheme(primary = Accent, background = Ink, surface = Cell, onBackground = Snow, onSurface = Snow)
    } else {
        lightColorScheme(primary = Accent, background = Ink, surface = Cell, onBackground = Snow, onSurface = Snow)
    }
    MaterialTheme(colorScheme = scheme, typography = Typography) {
        CompositionLocalProvider(LocalIndication provides NoIndication, LocalRippleConfiguration provides null) {
            ProvideTextStyle(Typography.bodyLarge, content)
        }
    }
}
