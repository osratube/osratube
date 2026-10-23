package com.osratube.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.osratube.R
import com.osratube.data.entity.ChildGender
import com.osratube.data.entity.ChildProfile
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.RingBlue
import com.osratube.ui.theme.RingPink
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextWhite
import java.io.File

@Composable
fun ChildAvatar(
    profile: ChildProfile?,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    showEditBadge: Boolean = false
) {
    ChildAvatarContent(
        avatarPath = profile?.avatarPath,
        gender = profile?.gender,
        seed = profile?.id.orEmpty(),
        name = profile?.name.orEmpty(),
        size = size,
        modifier = modifier,
        onClick = onClick,
        showEditBadge = showEditBadge
    )
}

@Composable
fun ChildAvatarPreview(
    avatarPath: String?,
    gender: ChildGender?,
    seed: String,
    size: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    ChildAvatarContent(
        avatarPath = avatarPath,
        gender = gender,
        seed = seed,
        name = "",
        size = size,
        modifier = modifier,
        onClick = null,
        showEditBadge = false
    )
}

@Composable
private fun ChildAvatarContent(
    avatarPath: String?,
    gender: ChildGender?,
    seed: String,
    name: String,
    size: Dp,
    modifier: Modifier,
    onClick: (() -> Unit)?,
    showEditBadge: Boolean
) {
    val ringColor = when (gender) {
        ChildGender.GIRL -> RingPink
        ChildGender.BOY -> RingBlue
        null -> RingBlue
    }
    val avatarRes = remember(gender, seed) { avatarResource(gender, seed) }
    val avatarFile = remember(avatarPath) {
        avatarPath?.takeIf { it.isNotBlank() }?.let(::File)?.takeIf { it.isFile }
    }
    val clickModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(3.dp, ringColor, CircleShape)
                .padding(3.dp)
                .clip(CircleShape)
                .background(BgWhite),
            contentAlignment = Alignment.Center
        ) {
            when {
                avatarFile != null -> {
                    AsyncImage(
                        model = avatarFile,
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        error = painterResource(id = avatarRes),
                        fallback = painterResource(id = avatarRes)
                    )
                }

                gender == null -> {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_child),
                        contentDescription = name,
                        tint = ringColor,
                        modifier = Modifier.fillMaxSize(0.6f)
                    )
                }

                else -> {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (showEditBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(22.dp)
                    .background(TealPrimary, CircleShape)
                    .padding(4.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_edit),
                    contentDescription = null,
                    tint = TextWhite,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

private fun avatarResource(gender: ChildGender?, seed: String): Int {
    val variant = (seed.hashCode() and Int.MAX_VALUE) % 2
    return when (gender) {
        ChildGender.BOY -> if (variant == 0) R.drawable.child_boy_1 else R.drawable.child_boy_2
        ChildGender.GIRL -> if (variant == 0) R.drawable.child_girl_1 else R.drawable.child_girl_2
        null -> R.drawable.ic_child
    }
}
