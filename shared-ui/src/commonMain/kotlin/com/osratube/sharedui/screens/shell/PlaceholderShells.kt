package com.osratube.sharedui.screens.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.sharedui.resources.Res
import com.osratube.sharedui.resources.app_name
import com.osratube.sharedui.resources.back_to_profiles
import com.osratube.sharedui.resources.child_shell_body
import com.osratube.sharedui.resources.child_shell_subtitle
import com.osratube.sharedui.resources.child_shell_title
import com.osratube.sharedui.resources.exit_parent_mode
import com.osratube.sharedui.resources.ic_child
import com.osratube.sharedui.resources.ic_children
import com.osratube.sharedui.resources.ic_hourglass
import com.osratube.sharedui.resources.parent_shell_body
import com.osratube.sharedui.resources.parent_shell_subtitle
import com.osratube.sharedui.resources.parent_shell_title
import com.osratube.sharedui.resources.placeholder_under_construction
import com.osratube.sharedui.resources.switch_profile
import com.osratube.sharedui.resources.time_over_body
import com.osratube.sharedui.resources.time_over_title
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ChildShellPlaceholder(
    profileName: String,
    onSwitchProfile: () -> Unit
) {
    PlaceholderModeShell(
        icon = Res.drawable.ic_child,
        title = stringResource(Res.string.child_shell_title),
        subtitle = stringResource(Res.string.child_shell_subtitle, profileName),
        body = stringResource(Res.string.child_shell_body),
        actionLabel = stringResource(Res.string.switch_profile),
        onAction = onSwitchProfile
    )
}

@Composable
fun ParentShellPlaceholder(onExitParentMode: () -> Unit) {
    PlaceholderModeShell(
        icon = Res.drawable.ic_children,
        title = stringResource(Res.string.parent_shell_title),
        subtitle = stringResource(Res.string.parent_shell_subtitle),
        body = stringResource(Res.string.parent_shell_body),
        actionLabel = stringResource(Res.string.exit_parent_mode),
        onAction = onExitParentMode
    )
}

@Composable
fun TimeOverPlaceholder(onBackToProfiles: () -> Unit) {
    PlaceholderModeShell(
        icon = Res.drawable.ic_hourglass,
        title = stringResource(Res.string.time_over_title),
        subtitle = null,
        body = stringResource(Res.string.time_over_body),
        actionLabel = stringResource(Res.string.back_to_profiles),
        onAction = onBackToProfiles
    )
}

@Composable
private fun PlaceholderModeShell(
    icon: DrawableResource,
    title: String,
    subtitle: String?,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.app_name),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = TealPrimary
                )
                Spacer(modifier = Modifier.height(20.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(26.dp),
                    colors = CardDefaults.cardColors(containerColor = BgWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 34.dp, vertical = 30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(CircleShape)
                                .background(TealLight),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(icon),
                                contentDescription = null,
                                tint = TealPrimary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = title,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        if (subtitle != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = subtitle,
                                fontSize = 15.sp,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Surface(color = TealLight, shape = RoundedCornerShape(50)) {
                            Text(
                                text = stringResource(Res.string.placeholder_under_construction),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = TealPrimary
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = body,
                            fontSize = 14.sp,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(onClick = onAction) {
                            Text(text = actionLabel)
                        }
                    }
                }
            }
        }
    }
}
