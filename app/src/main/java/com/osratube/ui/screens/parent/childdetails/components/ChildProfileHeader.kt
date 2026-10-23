package com.osratube.ui.screens.parent.childdetails.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.ChildProfile
import com.osratube.ui.components.ChildAvatar
import com.osratube.ui.theme.TextMuted
import com.osratube.ui.theme.TextPrimary

@Composable
fun ChildProfileHeader(
    profile: ChildProfile,
    approvedChannelsCount: Int,
    modifier: Modifier = Modifier,
    onAvatarClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ChildAvatar(
            profile = profile,
            size = 68.dp,
            onClick = onAvatarClick,
            showEditBadge = onAvatarClick != null
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column {
            Text(
                text = profile.name,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = stringResource(id = R.string.approved_channels_count, approvedChannelsCount),
                fontSize = 13.sp,
                color = TextMuted
            )
        }
    }
}
