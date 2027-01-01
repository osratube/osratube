package com.osratube.tv.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.osratube.data.entity.ChildGender
import com.osratube.tv.R
import com.osratube.tv.ui.components.bringIntoViewOnFocus
import com.osratube.tv.ui.screens.parent.ChildGenderOption
import com.osratube.tv.ui.theme.TvFocusCoral
import com.osratube.tv.ui.theme.TvSurfaceRaised
import com.osratube.tv.ui.theme.TvTextPrimary
import com.osratube.tv.ui.theme.TvTextSecondary

@Composable
fun TvChildStep(
    name: String,
    gender: ChildGender,
    onNameChange: (String) -> Unit,
    onGenderChange: (ChildGender) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nameFocusRequester = remember { FocusRequester() }
    val boyGenderFocusRequester = remember { FocusRequester() }
    val girlGenderFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        nameFocusRequester.requestFocus()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 40.dp)
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.onboarding_child_title),
                style = MaterialTheme.typography.displaySmall,
                color = TvTextPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.child_name_label),
                style = MaterialTheme.typography.titleMedium,
                color = TvTextPrimary,
            )

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 24) onNameChange(it) },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(nameFocusRequester)
                    .bringIntoViewOnFocus(),
                placeholder = {
                    Text(
                        text = stringResource(R.string.child_name_hint),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvTextSecondary,
                    )
                },
                textStyle = MaterialTheme.typography.titleLarge.copy(color = TvTextPrimary),
                shape = RoundedCornerShape(16.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(
                    onNext = { boyGenderFocusRequester.requestFocus() },
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TvTextPrimary,
                    unfocusedTextColor = TvTextPrimary,
                    focusedContainerColor = TvSurfaceRaised,
                    unfocusedContainerColor = TvSurfaceRaised,
                    focusedBorderColor = TvFocusCoral,
                    unfocusedBorderColor = TvTextSecondary,
                    cursorColor = TvFocusCoral,
                ),
            )

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.child_gender_label),
                style = MaterialTheme.typography.titleMedium,
                color = TvTextPrimary,
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ChildGenderOption(
                    label = stringResource(R.string.child_boy),
                    selected = gender == ChildGender.BOY,
                    onClick = {
                        onGenderChange(ChildGender.BOY)
                        if (name.isNotBlank()) onContinue()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(boyGenderFocusRequester)
                        .bringIntoViewOnFocus(),
                )
                ChildGenderOption(
                    label = stringResource(R.string.child_girl),
                    selected = gender == ChildGender.GIRL,
                    onClick = {
                        onGenderChange(ChildGender.GIRL)
                        if (name.isNotBlank()) onContinue()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(girlGenderFocusRequester)
                        .bringIntoViewOnFocus(),
                )
            }

            if (name.isBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.onboarding_child_gender_continue_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
