package com.osratube.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import com.osratube.tv.ui.components.TvNavRail
import com.osratube.tv.ui.screens.TvPlaceholderScreen
import com.osratube.tv.ui.theme.TvBackground

internal enum class TvDestination(val labelRes: Int) {
    Home(R.string.nav_home),
    Search(R.string.nav_search),
    Favorites(R.string.nav_favorites),
    Parents(R.string.nav_parents),
}

@Composable
fun TvApp() {
    var selectedIndex by rememberSaveable { mutableIntStateOf(0) }
    val selected = TvDestination.entries[selectedIndex]

    BackHandler(enabled = selectedIndex != 0) {
        selectedIndex = 0
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        colors = SurfaceDefaults.colors(containerColor = TvBackground),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 48.dp, vertical = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            TvNavRail(
                selected = selected,
                onSelect = { selectedIndex = it.ordinal },
            )
            TvPlaceholderScreen(
                destination = selected,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
            )
        }
    }
}
