package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.UserPreferences
import com.example.ui.components.AppAppearanceModeSelectorSection
import com.example.ui.components.AppLanguageSelectorSection
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.localizedDisplayName
import com.example.ui.components.localizedSubtitle
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.appThemeSpecFor

@Composable
private fun SettingsCardHeader(
    icon: ImageVector,
    accent: Color,
    title: String,
    subtitle: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(accent.copy(alpha = 0.18f))
                .border(1.dp, accent.copy(alpha = 0.42f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun WelcomeAtmosphereSettingsCard(
    preferences: UserPreferences,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectAppearanceMode: (AppAppearanceMode) -> Unit,
    onSelectThemePalette: (AppThemePalette) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isDark = LocalIsDarkTheme.current

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.card(accentBorderTint = themeSpec.primary.copy(alpha = 0.45f)),
        useLocalHaze = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("welcome_card_atmosphere")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsCardHeader(
                icon = Icons.Rounded.Palette,
                accent = themeSpec.primary,
                title = stringResource(R.string.welcome_section_atmosphere_title),
                subtitle = stringResource(R.string.welcome_section_atmosphere_sub)
            )

            AppLanguageSelectorSection(
                currentLanguage = preferences.appLanguage,
                onSelectLanguage = onSelectLanguage
            )

            AppAppearanceModeSelectorSection(
                currentMode = preferences.appAppearanceMode,
                onSelectMode = onSelectAppearanceMode
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.theme_picker_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = preferences.appThemePalette.localizedDisplayName(),
                        style = MaterialTheme.typography.labelMedium,
                        color = themeSpec.secondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AppThemePalette.entries.forEach { palette ->
                        val spec = appThemeSpecFor(palette, isDark = isDark)
                        val isSelected = preferences.appThemePalette == palette
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(spec.meshOrb2, spec.meshOrb1, spec.meshOrb3)
                                    )
                                )
                                .border(
                                    width = if (isSelected) 2.5.dp else 1.dp,
                                    color = if (isSelected) themeSpec.textPrimary else themeSpec.innerBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectThemePalette(palette) }
                                .testTag("welcome_palette_${palette.storageKey}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = palette.localizedDisplayName(),
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = preferences.appThemePalette.localizedSubtitle(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
