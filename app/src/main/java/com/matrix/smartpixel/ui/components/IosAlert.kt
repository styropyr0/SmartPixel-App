package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.matrix.smartpixel.ui.theme.Accent
import com.matrix.smartpixel.ui.theme.Bad
import com.matrix.smartpixel.ui.theme.Cell
import com.matrix.smartpixel.ui.theme.Separator
import com.matrix.smartpixel.ui.theme.Snow

@Composable
fun IosAlert(title: String, message: String, action: String, onAction: () -> Unit, onCancel: () -> Unit) {
    Dialog(onCancel, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.width(300.dp).clip(RoundedCornerShape(14.dp)).background(Cell), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(title, color = Snow, fontSize = 19.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text(message, color = Snow, fontSize = 15.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            }
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(Separator))
            Row(Modifier.fillMaxWidth().height(50.dp)) {
                AlertButton("Cancel", Accent, FontWeight.SemiBold, onCancel)
                Box(Modifier.width(0.5.dp).fillMaxHeight().background(Separator))
                AlertButton(action, Bad, FontWeight.Normal, onAction)
            }
        }
    }
}

@Composable
private fun RowScope.AlertButton(text: String, color: Color, weight: FontWeight, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        Modifier.weight(1f).fillMaxHeight().background(if (pressed) Separator else Color.Transparent)
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = color, fontSize = 18.sp, lineHeight = 23.sp, fontWeight = weight, maxLines = 1) }
}
