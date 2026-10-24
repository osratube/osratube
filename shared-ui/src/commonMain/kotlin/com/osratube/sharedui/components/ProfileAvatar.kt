package com.osratube.sharedui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.data.entity.ChildProfile
import com.osratube.sharedui.theme.RingBlue
import com.osratube.sharedui.theme.RingGreen
import com.osratube.sharedui.theme.RingOrange
import com.osratube.sharedui.theme.RingPink
import com.osratube.sharedui.theme.TextPrimary

private val avatarRings = listOf(RingPink, RingBlue, RingGreen, RingOrange)

@Composable
fun ProfileAvatar(
    profile: ChildProfile,
    size: Dp = 64.dp
) {
    val ring = avatarRings[(profile.id.hashCode() and Int.MAX_VALUE) % avatarRings.size]
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(ring.copy(alpha = 0.22f))
            .border(2.dp, ring, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = profile.name.firstOrNull()?.toString().orEmpty(),
            fontSize = (size.value * 0.4f).sp,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )
    }
}
