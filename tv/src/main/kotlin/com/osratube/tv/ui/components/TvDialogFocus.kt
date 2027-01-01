package com.osratube.tv.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester

suspend fun requestTvFocusWhenAvailable(requester: FocusRequester?) {
    if (requester == null) return
    for (i in 0..5) {
        withFrameNanos { }
        val ok = runCatching {
            requester.requestFocus()
            true
        }.getOrDefault(false)
        if (ok) break
    }
}

@Composable
fun rememberTvDialogFocusRequester(): FocusRequester {
    val requester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        requestTvFocusWhenAvailable(requester)
    }
    return requester
}

@Composable
fun RestoreTvDialogOpenerFocus(
    enabled: Boolean,
    requester: FocusRequester?,
    onRestored: () -> Unit,
) {
    LaunchedEffect(enabled) {
        if (enabled) {
            requestTvFocusWhenAvailable(requester)
            onRestored()
        }
    }
}
