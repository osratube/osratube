package com.osratube.tv.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border

object TvMotion {
    const val StandardMillis = 150
}

object TvFocus {
    const val Scale = 1.1f
    const val ContentCardScale = 1.04f
    const val AnimationMillis = TvMotion.StandardMillis
    val RingWidth = 3.dp

    fun ringBorder(shape: Shape = RoundedCornerShape(16.dp)): Border =
        Border(
            border = BorderStroke(RingWidth, TvFocusCoral),
            shape = shape,
        )
}

object TvSpacing {
    val Xs = 8.dp
    val Sm = 16.dp
    val Md = 24.dp
    val Lg = 40.dp
}

object TvRail {
    val Width = 220.dp
    val EdgePadding = 16.dp
    val IconSize = 24.dp
    val LabelSize = 22.sp
    val ItemHeight = 56.dp
    val ItemSpacing = 8.dp
    val ItemInset = 8.dp
    val PillRadius = 28.dp
    val RingWidth = 2.dp
    const val GradientOpaqueStop = 0.6f
    const val GradientAlpha = 0.95f
}
