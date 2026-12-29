package com.osratube.tv.ui.screens.onboarding

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import com.osratube.data.security.PinManager
import com.osratube.tv.R
import com.osratube.tv.ui.components.TvSecondaryButton
import com.osratube.tv.ui.screens.pin.TvPinMode
import com.osratube.tv.ui.screens.pin.TvUnifiedPinContent

@Composable
fun TvParentPinStep(
    pinManager: PinManager,
    onCompleted: () -> Unit,
    onSkip: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center,
        ) {
            TvUnifiedPinContent(
                mode = TvPinMode.Setup,
                title = stringResource(R.string.onboarding_parent_pin_title),
                subtitle = stringResource(R.string.onboarding_parent_pin_subtitle),
                onComplete = { pin ->
                    pinManager.setPin(pin)
                    onCompleted()
                },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            TvSecondaryButton(onClick = onSkip) {
                Text(stringResource(R.string.onboarding_pin_skip))
            }
        }
    }
}
