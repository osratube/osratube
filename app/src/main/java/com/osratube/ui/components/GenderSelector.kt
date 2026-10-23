package com.osratube.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.R
import com.osratube.data.entity.ChildGender
import com.osratube.ui.theme.BgWhite
import com.osratube.ui.theme.BorderNeutral
import com.osratube.ui.theme.RingBlue
import com.osratube.ui.theme.RingPink
import com.osratube.ui.theme.TextPrimary

@Composable
fun GenderSelector(
    selected: ChildGender?,
    onSelect: (ChildGender) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GenderOption(
            gender = ChildGender.BOY,
            selected = selected == ChildGender.BOY,
            onClick = { onSelect(ChildGender.BOY) },
            modifier = Modifier.weight(1f)
        )
        GenderOption(
            gender = ChildGender.GIRL,
            selected = selected == ChildGender.GIRL,
            onClick = { onSelect(ChildGender.GIRL) },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun GenderOption(
    gender: ChildGender,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (gender == ChildGender.GIRL) RingPink else RingBlue
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else BgWhite,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else BorderNeutral)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChildAvatarPreview(
                avatarPath = null,
                gender = gender,
                seed = if (gender == ChildGender.BOY) "boy" else "girl",
                size = 38.dp
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(
                    id = if (gender == ChildGender.BOY) R.string.gender_boy else R.string.gender_girl
                ),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }
    }
}
