package com.osratube.tv.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.data.TvAvatarPreset
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvTextPrimary

@Composable
fun TvAvatar(
    preset: TvAvatarPreset?,
    fallbackText: String,
    modifier: Modifier = Modifier,
    fallbackBackground: Color = TvSurfaceFocused,
    fallbackContentColor: Color = TvTextPrimary,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(preset?.background ?: fallbackBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (preset != null) {
            Image(
                painter = painterResource(preset.drawableRes),
                contentDescription = preset.label,
                modifier = Modifier.fillMaxSize(0.86f),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(
                text = fallbackText.trim().take(1).uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = fallbackContentColor,
            )
        }
    }
}
