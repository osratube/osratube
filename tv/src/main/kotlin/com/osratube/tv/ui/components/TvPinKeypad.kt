package com.osratube.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvTextPrimary

@Composable
fun TvPinDots(
    filled: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        repeat(4) { index ->
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (index < filled) TvFocusCoral else TvSurfaceRaised),
            )
        }
    }
}

@Composable
fun TvPinKeypad(
    enabled: Boolean,
    onDigit: (String) -> Unit,
    onClear: () -> Unit,
    onBackspace: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val firstFocusRequester = remember { FocusRequester() }

    LaunchedEffect(enabled) {
        if (enabled) {
            withFrameNanos { }
            runCatching { firstFocusRequester.requestFocus() }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            modifier = modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("C", "0", "⌫"),
            )

            rows.forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEachIndexed { columnIndex, key ->
                        val isFirst = rowIndex == 0 && columnIndex == 0
                        Button(
                            onClick = {
                                when (key) {
                                    "C" -> onClear()
                                    "⌫" -> onBackspace()
                                    else -> onDigit(key)
                                }
                            },
                            enabled = enabled,
                            modifier = Modifier
                                .size(width = 88.dp, height = 60.dp)
                                .then(
                                    if (isFirst) {
                                        Modifier.focusRequester(firstFocusRequester)
                                    } else {
                                        Modifier
                                    },
                                ),
                            colors = ButtonDefaults.colors(
                                containerColor = TvSurfaceRaised,
                                contentColor = TvTextPrimary,
                                focusedContainerColor = TvFocusCoral,
                                focusedContentColor = TvTextPrimary,
                                pressedContainerColor = TvSurfaceFocused,
                                pressedContentColor = TvTextPrimary,
                            ),
                            shape = ButtonDefaults.shape(
                                shape = RoundedCornerShape(16.dp),
                            ),
                        ) {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.headlineMedium,
                                fontSize = if (key == "C" || key == "⌫") 22.sp else 30.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
