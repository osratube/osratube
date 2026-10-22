package com.osratube.ui.screens.parent.childdetails.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.ui.theme.ErrorRed
import com.osratube.ui.theme.TealLight
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextWhite

enum class PillButtonStyle { Filled, Outlined, OutlinedDanger, Soft }

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillButtonStyle = PillButtonStyle.Filled,
    enabled: Boolean = true
) {
    val backgroundColor: Color
    val contentColor: Color
    val borderColor: Color?

    when (style) {
        PillButtonStyle.Filled -> {
            backgroundColor = TealPrimary
            contentColor = TextWhite
            borderColor = null
        }
        PillButtonStyle.Outlined -> {
            backgroundColor = Color.Transparent
            contentColor = TealPrimary
            borderColor = TealPrimary
        }
        PillButtonStyle.OutlinedDanger -> {
            backgroundColor = Color.Transparent
            contentColor = ErrorRed
            borderColor = ErrorRed
        }
        PillButtonStyle.Soft -> {
            backgroundColor = TealLight
            contentColor = TealPrimary
            borderColor = null
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(if (enabled) backgroundColor else backgroundColor.copy(alpha = 0.5f))
            .then(
                if (borderColor != null) {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(50))
                } else {
                    Modifier
                }
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (enabled) contentColor else contentColor.copy(alpha = 0.55f),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}
