package com.osratube.tv.ui.screens.parent

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvPrimaryButton
import com.osratube.tv.ui.components.TvScreenFrame
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvParentStubScreen(onExit: () -> Unit) {
    val buttonFocusRequester = remember { FocusRequester() }

    BackHandler { onExit() }

    LaunchedEffect(Unit) {
        buttonFocusRequester.requestFocus()
    }

    TvScreenFrame {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 720.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.parent_stub_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = TvTextPrimary,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(12.dp))

                Text(
                    text = stringResource(R.string.parent_stub_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TvTextSecondary,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(32.dp))

                TvPrimaryButton(
                    onClick = onExit,
                    modifier = Modifier
                        .width(320.dp)
                        .height(60.dp)
                        .focusRequester(buttonFocusRequester),
                ) {
                    Text(
                        text = stringResource(R.string.back_to_profiles),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }
        }
    }
}
