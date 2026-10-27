package com.osratube.tv.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border

object TvMotion {
    const val StandardMillis = 150
}

object TvFocus {
    const val Scale = 1.1f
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
