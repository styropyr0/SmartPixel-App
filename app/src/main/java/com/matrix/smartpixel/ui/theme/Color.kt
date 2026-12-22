package com.matrix.smartpixel.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalDark = staticCompositionLocalOf { false }

val Snow: Color
    @Composable get() = if (LocalDark.current) Color.White else Color.Black

val Mist: Color
    @Composable get() = if (LocalDark.current) Color(0x99EBEBF5) else Color(0x993C3C43)

val Ink: Color
    @Composable get() = if (LocalDark.current) Color.Black else Color(0xFFF2F2F7)

val Cell: Color
    @Composable get() = if (LocalDark.current) Color(0xFF1C1C1E) else Color.White

val Toast: Color
    @Composable get() = if (LocalDark.current) Color(0xFF3A3A3C) else Color(0xFFDCDCE1)

val Menu: Color
    @Composable get() = if (LocalDark.current) Color(0xFF2C2C2E) else Color.White

val Fill: Color
    @Composable get() = if (LocalDark.current) Color(0x5C787880) else Color(0x1F787880)

val Accent: Color
    @Composable get() = if (LocalDark.current) Color(0xFF0A84FF) else Color(0xFF007AFF)

val Good: Color
    @Composable get() = if (LocalDark.current) Color(0xFF30D158) else Color(0xFF34C759)

val Bad: Color
    @Composable get() = if (LocalDark.current) Color(0xFFFF453A) else Color(0xFFFF3B30)

val Amber: Color
    @Composable get() = if (LocalDark.current) Color(0xFFFF9F0A) else Color(0xFFFF9500)

val Separator: Color
    @Composable get() = if (LocalDark.current) Color(0x99545458) else Color(0x4A3C3C43)

val Tertiary: Color
    @Composable get() = if (LocalDark.current) Color(0x4DEBEBF5) else Color(0x4D3C3C43)

val Orange = Color(0xFFFF9500)
val Indigo = Color(0xFF5856D6)
val Gray = Color(0xFF8E8E93)

val TileBlue = Color(0xFF007AFF)
val TileGreen = Color(0xFF34C759)
