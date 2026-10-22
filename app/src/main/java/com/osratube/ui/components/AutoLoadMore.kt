package com.osratube.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

@Composable
fun AutoLoadMoreEffect(
    enabled: Boolean,
    itemCount: Int,
    isNearEnd: () -> Boolean,
    onLoadMore: () -> Unit
) {
    val currentIsNearEnd by rememberUpdatedState(isNearEnd)
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    val nearEnd by remember { derivedStateOf { currentIsNearEnd() } }

    LaunchedEffect(enabled, itemCount, nearEnd) {
        if (enabled && itemCount > 0 && nearEnd) {
            currentOnLoadMore()
        }
    }
}
