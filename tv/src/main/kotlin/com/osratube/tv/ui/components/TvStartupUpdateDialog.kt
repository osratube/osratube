package com.osratube.tv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvPrimary
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvStartupUpdateDialog(
    title: String,
    notes: String,
    isUrgent: Boolean,
    isDownloading: Boolean,
    downloadPercent: Int,
    notice: String?,
    isCached: Boolean,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    onCancelDownload: () -> Unit,
) {
    val laterFocusRequester = remember { FocusRequester() }
    val cancelDownloadFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (!isDownloading) {
            for (i in 0..9) {
                withFrameNanos { }
                val ok = runCatching {
                    laterFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) break
            }
        }
    }

    LaunchedEffect(isDownloading) {
        if (isDownloading) {
            for (i in 0..9) {
                withFrameNanos { }
                val ok = runCatching {
                    cancelDownloadFocusRequester.requestFocus()
                    true
                }.getOrDefault(false)
                if (ok) break
            }
        }
    }

    Dialog(
        onDismissRequest = {
            if (isDownloading) onCancelDownload() else onLater()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TvBackground.copy(alpha = 0.88f)),
            contentAlignment = Alignment.Center,
        ) {
        Column(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxWidth(0.8f)
                .clip(RoundedCornerShape(22.dp))
                .background(TvSurfaceRaised)
                .border(1.dp, TvBorder, RoundedCornerShape(22.dp))
                .padding(28.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = if (isUrgent) TvFocusCoral else TvPrimary,
                fontWeight = FontWeight.Bold,
            )

            if (notes.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvTextSecondary,
                    )
                }
            }

            if (notice != null) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = notice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvFocusCoral,
                )
            }

            Spacer(Modifier.height(22.dp))

            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { downloadPercent / 100f },
                    modifier = Modifier.fillMaxWidth(),
                    color = TvPrimary,
                    trackColor = TvSurfaceFocused,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.update_downloading_pct, downloadPercent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextPrimary,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TvSecondaryButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.focusRequester(cancelDownloadFocusRequester),
                    ) {
                        Text(
                            text = stringResource(R.string.update_cancel_download_btn),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvSecondaryButton(
                        onClick = onLater,
                        modifier = Modifier.focusRequester(laterFocusRequester),
                    ) {
                        Text(
                            text = stringResource(R.string.update_later_btn),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    TvPrimaryButton(onClick = onUpdate) {
                        Text(
                            text = stringResource(
                                if (isCached) R.string.update_install_ready_btn else R.string.update_now_btn
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                    }
                }
            }
        }
    }
    }
}
