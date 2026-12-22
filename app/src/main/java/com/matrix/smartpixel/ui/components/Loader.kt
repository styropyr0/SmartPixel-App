package com.matrix.smartpixel.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import com.airbnb.lottie.compose.rememberLottieDynamicProperties
import com.airbnb.lottie.compose.rememberLottieDynamicProperty
import com.matrix.smartpixel.R
import com.matrix.smartpixel.ui.theme.Mist

@Composable
fun Loader(modifier: Modifier = Modifier, size: Dp = 22.dp, color: Color = Mist) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.loading))
    val progress by animateLottieCompositionAsState(composition, speed = 1.4f, iterations = LottieConstants.IterateForever)
    val tint = rememberLottieDynamicProperties(rememberLottieDynamicProperty(LottieProperty.COLOR, color.toArgb(), "**"))
    LottieAnimation(composition, { progress }, modifier.size(size), dynamicProperties = tint)
}
