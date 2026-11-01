package com.osratube.sharedui.gallery

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.osratube.sharedui.resources.Res
import com.osratube.sharedui.resources.ic_audio_track
import com.osratube.sharedui.resources.ic_block
import com.osratube.sharedui.resources.ic_captions
import com.osratube.sharedui.resources.ic_check
import com.osratube.sharedui.resources.ic_child
import com.osratube.sharedui.resources.ic_children
import com.osratube.sharedui.resources.ic_favorite
import com.osratube.sharedui.resources.ic_home
import com.osratube.sharedui.resources.ic_language
import com.osratube.sharedui.resources.ic_lock
import com.osratube.sharedui.resources.ic_logout
import com.osratube.sharedui.resources.ic_play
import com.osratube.sharedui.resources.ic_search
import com.osratube.sharedui.resources.ic_settings
import com.osratube.sharedui.resources.nav_favorites
import com.osratube.sharedui.resources.nav_home
import com.osratube.sharedui.resources.nav_profile
import com.osratube.sharedui.resources.nav_search
import com.osratube.sharedui.resources.app_name
import com.osratube.sharedui.resources.desktop_label
import com.osratube.sharedui.resources.gallery_title
import com.osratube.sharedui.resources.gallery_subtitle
import com.osratube.sharedui.resources.phase_badge
import com.osratube.sharedui.resources.card_cmp_title
import com.osratube.sharedui.resources.card_cmp_detail
import com.osratube.sharedui.resources.card_rtl_title
import com.osratube.sharedui.resources.card_rtl_detail
import com.osratube.sharedui.resources.card_android_title
import com.osratube.sharedui.resources.card_android_detail
import com.osratube.sharedui.resources.prepared_title
import com.osratube.sharedui.resources.checklist_window
import com.osratube.sharedui.resources.checklist_colors
import com.osratube.sharedui.resources.checklist_rtl
import com.osratube.sharedui.resources.checklist_cli
import com.osratube.sharedui.resources.next_phase_note
import com.osratube.sharedui.resources.note_title
import com.osratube.sharedui.resources.note_body
import com.osratube.sharedui.resources.language_arabic
import com.osratube.sharedui.resources.language_english
import com.osratube.sharedui.resources.typography_title
import com.osratube.sharedui.resources.typography_body
import com.osratube.sharedui.resources.buttons_title
import com.osratube.sharedui.resources.primary_action
import com.osratube.sharedui.resources.secondary_action
import com.osratube.sharedui.resources.chips_title
import com.osratube.sharedui.resources.chip_approved
import com.osratube.sharedui.resources.chip_pending
import com.osratube.sharedui.resources.icons_title
import com.osratube.sharedui.theme.AppLanguage
import com.osratube.sharedui.theme.BgCream
import com.osratube.sharedui.theme.BgWhite
import com.osratube.sharedui.theme.BorderNeutral
import com.osratube.sharedui.theme.PastelBlue
import com.osratube.sharedui.theme.PastelLavender
import com.osratube.sharedui.theme.PastelMint
import com.osratube.sharedui.theme.PastelYellow
import com.osratube.sharedui.theme.TealLight
import com.osratube.sharedui.theme.TealPrimary
import com.osratube.sharedui.theme.TealSubtle
import com.osratube.sharedui.theme.TextMuted
import com.osratube.sharedui.theme.TextPrimary
import com.osratube.sharedui.theme.TextSecondary
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private data class GalleryNavItem(
    val label: StringResource,
    val icon: DrawableResource
)

private val galleryNavItems = listOf(
    GalleryNavItem(Res.string.nav_home, Res.drawable.ic_home),
    GalleryNavItem(Res.string.nav_search, Res.drawable.ic_search),
    GalleryNavItem(Res.string.nav_favorites, Res.drawable.ic_favorite),
    GalleryNavItem(Res.string.nav_profile, Res.drawable.ic_child)
)

private data class GalleryInfoCard(
    val title: StringResource,
    val detail: StringResource,
    val color: Color
)

@Composable
fun DesignGallery(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit
) {
    Surface(modifier = Modifier.fillMaxSize(), color = BgCream) {
        Row(modifier = Modifier.fillMaxSize()) {
            GallerySidebar(
                selectedIndex = selectedIndex,
                onSelect = onSelect,
                language = language,
                onLanguageChange = onLanguageChange
            )
            GalleryContent(
                selectedIndex = selectedIndex,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GallerySidebar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit
) {
    Column(
        modifier = Modifier
            .width(290.dp)
            .fillMaxHeight()
            .background(BgWhite)
            .padding(horizontal = 18.dp, vertical = 24.dp)
    ) {
        Text(
            text = stringResource(Res.string.app_name),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = TealPrimary
        )
        Text(
            text = stringResource(Res.string.desktop_label),
            fontSize = 13.sp,
            color = TextMuted
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(Res.string.phase_badge),
            fontSize = 12.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(22.dp))
        HorizontalDivider(color = BorderNeutral.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(14.dp))

        galleryNavItems.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (selected) TealSubtle else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    painter = painterResource(item.icon),
                    contentDescription = null,
                    tint = if (selected) TealPrimary else TextMuted,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = stringResource(item.label),
                    fontSize = 16.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    color = if (selected) TealPrimary else TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        Spacer(modifier = Modifier.weight(1f))

        HorizontalDivider(color = BorderNeutral.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = language == AppLanguage.Arabic,
                onClick = { onLanguageChange(AppLanguage.Arabic) },
                label = { Text(stringResource(Res.string.language_arabic)) },
                modifier = Modifier.weight(1f)
            )
            FilterChip(
                selected = language == AppLanguage.English,
                onClick = { onLanguageChange(AppLanguage.English) },
                label = { Text(stringResource(Res.string.language_english)) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GalleryContent(
    selectedIndex: Int,
    modifier: Modifier = Modifier
) {
    val infoCards = listOf(
        GalleryInfoCard(Res.string.card_cmp_title, Res.string.card_cmp_detail, PastelBlue),
        GalleryInfoCard(Res.string.card_rtl_title, Res.string.card_rtl_detail, PastelMint),
        GalleryInfoCard(Res.string.card_android_title, Res.string.card_android_detail, PastelLavender)
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 44.dp, vertical = 36.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(Res.string.gallery_title),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.gallery_subtitle),
                    fontSize = 14.sp,
                    color = TextSecondary
                )
                Text(
                    text = stringResource(galleryNavItems[selectedIndex].label),
                    fontSize = 12.sp,
                    color = TextMuted
                )
            }

            Surface(color = TealLight, shape = RoundedCornerShape(50)) {
                Text(
                    text = stringResource(Res.string.phase_badge),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    color = TealPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            infoCards.forEach { card ->
                InfoCard(card = card, modifier = Modifier.weight(1f))
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        SectionCard {
            Text(
                text = stringResource(Res.string.prepared_title),
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            ChecklistRow(stringResource(Res.string.checklist_window))
            ChecklistRow(stringResource(Res.string.checklist_colors))
            ChecklistRow(stringResource(Res.string.checklist_rtl))
            ChecklistRow(stringResource(Res.string.checklist_cli))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(Res.string.next_phase_note),
                fontSize = 13.sp,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.typography_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.gallery_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = stringResource(Res.string.typography_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
            }

            SectionCard(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.buttons_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = {}) {
                        Text(stringResource(Res.string.primary_action))
                    }
                    OutlinedButton(onClick = {}) {
                        Text(stringResource(Res.string.secondary_action))
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = stringResource(Res.string.chips_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = { Text(stringResource(Res.string.chip_approved)) }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {},
                        label = { Text(stringResource(Res.string.chip_pending)) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        SectionCard {
            Text(
                text = stringResource(Res.string.icons_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconPreview(Res.drawable.ic_home)
                IconPreview(Res.drawable.ic_search)
                IconPreview(Res.drawable.ic_favorite)
                IconPreview(Res.drawable.ic_child)
                IconPreview(Res.drawable.ic_children)
                IconPreview(Res.drawable.ic_settings)
                IconPreview(Res.drawable.ic_lock)
                IconPreview(Res.drawable.ic_language)
                IconPreview(Res.drawable.ic_play)
                IconPreview(Res.drawable.ic_captions)
                IconPreview(Res.drawable.ic_audio_track)
                IconPreview(Res.drawable.ic_block)
                IconPreview(Res.drawable.ic_logout)
                IconPreview(Res.drawable.ic_check)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PastelYellow.copy(alpha = 0.55f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(22.dp)) {
                Text(
                    text = stringResource(Res.string.note_title),
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(Res.string.note_body),
                    fontSize = 13.sp,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun SectionCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = BgWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(24.dp), content = content)
    }
}

@Composable
private fun InfoCard(
    card: GalleryInfoCard,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = card.color),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(TealPrimary.copy(alpha = 0.65f))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(card.title),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(card.detail),
                fontSize = 12.sp,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun ChecklistRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(50))
                .background(TealPrimary)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun IconPreview(icon: DrawableResource) {
    Icon(
        painter = painterResource(icon),
        contentDescription = null,
        tint = TealPrimary,
        modifier = Modifier.size(24.dp)
    )
}
