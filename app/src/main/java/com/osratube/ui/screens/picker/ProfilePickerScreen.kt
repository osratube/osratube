package com.osratube.ui.screens.picker

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.ChildProfile
import com.osratube.data.local.ChannelDao
import com.osratube.data.security.ProfilePinManager
import com.osratube.data.storage.SharedPreferencesKeyValueStore
import com.osratube.ui.screens.pin.CustomPinKeypadScreen
import com.osratube.ui.theme.BgCream
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BorderNeutral
import com.osratube.ui.theme.TextPrimary
import com.osratube.ui.theme.TextSecondary

@Composable
fun ProfilePickerScreen(
    profiles: List<ChildProfile>,
    channelDao: ChannelDao,
    onSelectProfile: (ChildProfile) -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val profilePinManager = remember(context) {
        ProfilePinManager(
            SharedPreferencesKeyValueStore(context.applicationContext, "osratube_profile_security")
        )
    }
    var profileToUnlock by remember { mutableStateOf<ChildProfile?>(null) }

    val lockedProfile = profileToUnlock
    if (lockedProfile != null) {
        CustomPinKeypadScreen(
            title = lockedProfile.name,
            onCancel = { profileToUnlock = null },
            onSuccess = {
                profileToUnlock = null
                onSelectProfile(lockedProfile)
            },
            onVerifyPin = { pin ->
                profilePinManager.verify(lockedProfile, pin)
            },
            isLockedOut = {
                profilePinManager.isLockedOut(lockedProfile.id)
            }
        )
        return
    }

    Scaffold(containerColor = BgCream) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(BgWhite)
                        .border(1.dp, BorderNeutral, CircleShape)
                        .clickable { onOpenSettings() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_settings),
                        contentDescription = stringResource(id = R.string.settings_icon_desc),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(id = R.string.welcome_title),
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(id = R.string.welcome_subtitle),
                fontSize = 16.sp,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(32.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                items(profiles) { profile ->
                    val channelsCount by channelDao.getChannelsForProfile(profile.id).collectAsState(initial = emptyList())

                    ChildProfileCard(
                        profile = profile,
                        channelsCount = channelsCount.size,
                        onClick = {
                            if (profile.passwordEnabled) {
                                profileToUnlock = profile
                            } else {
                                onSelectProfile(profile)
                            }
                        }
                    )
                }
            }
        }
    }
}
