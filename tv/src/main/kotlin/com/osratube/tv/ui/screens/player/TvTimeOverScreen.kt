package com.osratube.tv.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.theme.TvBackground
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvTimeOverScreen(
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exitFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        exitFocusRequester.requestFocus()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(TvBackground),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 48.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.tv_nav_parents),
                contentDescription = null,
                tint = TvFocusCoral,
                modifier = Modifier.size(72.dp),
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.time_limit_reached_title),
                style = MaterialTheme.typography.headlineMedium,
                color = TvTextPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.time_limit_reached_message),
                style = MaterialTheme.typography.bodyLarge,
                color = TvTextSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(520.dp),
            )

            Spacer(Modifier.height(32.dp))

            TvPrimaryButton(
                onClick = onExit,
                modifier = Modifier
                    .width(220.dp)
                    .height(56.dp)
                    .focusRequester(exitFocusRequester),
            ) {
                Text(
                    text = stringResource(R.string.exit_player),
                    style = MaterialTheme.typography.titleLarge,
                )
            }
        }
    }
}
