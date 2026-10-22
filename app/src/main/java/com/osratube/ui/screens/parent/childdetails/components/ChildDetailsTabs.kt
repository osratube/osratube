package com.osratube.ui.screens.parent.childdetails.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.ui.theme.DividerNeutral
import com.osratube.ui.theme.TealPrimary
import com.osratube.ui.theme.TextPrimary
import androidx.compose.ui.graphics.Color

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildDetailsTabs(
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val tabs = listOf(
        R.string.tab_approved,
        R.string.tab_search_add,
        R.string.tab_blocked,
        R.string.tab_controls
    )

    PrimaryScrollableTabRow(
        selectedTabIndex = selectedIndex,
        containerColor = Color.Transparent,
        contentColor = TealPrimary,
        edgePadding = 12.dp,
        divider = { HorizontalDivider(color = DividerNeutral.copy(alpha = 0.6f)) }
    ) {
        tabs.forEachIndexed { index, titleRes ->
            Tab(
                selected = selectedIndex == index,
                onClick = { onSelect(index) },
                selectedContentColor = TealPrimary,
                unselectedContentColor = TextPrimary,
                text = {
                    Text(
                        text = stringResource(id = titleRes),
                        fontSize = 14.sp,
                        fontWeight = if (selectedIndex == index) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                }
            )
        }
    }
}
