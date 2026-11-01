package com.osratube.tv.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvBorder
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvSurfaceFocused
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

/**
 * TV-aware confirmation dialog overlay.
 *
 * Renders as a full-screen scrim with a centred card. Default focus lands on
 * [cancelLabel] so an accidental Back press cannot trigger a destructive action.
 * Back key closes the dialog (same as [onDismiss]).
 *
 * @param title       Bold headline inside the card.
 * @param message     Secondary body text.
 * @param confirmLabel Label for the destructive / confirm button.
 * @param cancelLabel  Label for the safe dismiss button (receives initial focus).
 * @param onConfirm   Called when the user chooses to proceed.
 * @param onDismiss   Called when the user cancels or presses Back.
 * @param confirmColor Colour of the confirm button text (default coral / error).
 */
@Composable
fun TvConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmColor: Color = TvFocusCoral,
) {
    val cancelFocusRequester = remember { FocusRequester() }

    // Give focus to Cancel as soon as the dialog is rendered.
    LaunchedEffect(Unit) {
        for (i in 0..5) {
            withFrameNanos { }
            val ok = runCatching {
                cancelFocusRequester.requestFocus()
                true
            }.getOrDefault(false)
            if (ok) break
        }
    }

    // Back key = dismiss (same as Cancel).
    BackHandler(onBack = onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TvBackground.copy(alpha = 0.85f)),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(TvSurfaceFocused)
                .border(1.dp, TvBorder, RoundedCornerShape(20.dp))
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = TvTextPrimary,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
            )

            Spacer(Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            ) {
                // Cancel — receives default focus
                TvSecondaryButton(
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(cancelFocusRequester),
                ) {
                    Text(cancelLabel)
                }

                // Confirm (destructive)
                TvSecondaryButton(onClick = onConfirm) {
                    Text(text = confirmLabel, color = confirmColor)
                }
            }
        }
    }
}
