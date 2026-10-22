package com.osratube.ui.screens.child

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BlueButton
import com.osratube.ui.theme.PastelBlue
import com.osratube.ui.theme.TextMuted

enum class ChildTab(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    HOME(R.string.nav_home, R.drawable.ic_home),
    SEARCH(R.string.nav_search, R.drawable.ic_search),
    FAVORITES(R.string.nav_favorites, R.drawable.ic_favorite),
    PROFILE(R.string.nav_profile, R.drawable.ic_child)
}

@Composable
fun ChildBottomBar(
    selectedTab: ChildTab,
    onTabSelected: (ChildTab) -> Unit
) {
    NavigationBar(containerColor = BgWhite, tonalElevation = 6.dp) {
        ChildTab.entries.forEach { tab ->
            val selected = tab == selectedTab
            NavigationBarItem(
                selected = selected,
                onClick = { onTabSelected(tab) },
                icon = {
                    Icon(
                        painter = painterResource(id = tab.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(22.dp)
                    )
                },
                label = {
                    Text(
                        text = stringResource(id = tab.labelRes),
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1
                    )
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = BlueButton,
                    selectedTextColor = BlueButton,
                    indicatorColor = PastelBlue,
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                )
            )
        }
    }
}
