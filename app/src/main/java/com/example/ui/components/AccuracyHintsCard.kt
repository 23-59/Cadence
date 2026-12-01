package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.TranscriptionLanguageHint
import com.example.ui.theme.LocalAppThemeSpec

@Composable
fun AccuracyHintsCard(
    selectedLanguage: TranscriptionLanguageHint,
    customGlossary: String,
    enabled: Boolean = true,
    initiallyExpanded: Boolean = false,
    onSelectLanguage: (TranscriptionLanguageHint) -> Unit,
    onGlossaryChanged: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    var expanded by rememberSaveable {
        mutableStateOf(initiallyExpanded || selectedLanguage != TranscriptionLanguageHint.AUTO || customGlossary.isNotBlank())
    }
    val hasActiveHints = selectedLanguage != TranscriptionLanguageHint.AUTO || customGlossary.isNotBlank()

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        style = FrostedGlassDefaults.card(
            accentBorderTint = if (hasActiveHints) themeSpec.secondary.copy(alpha = 0.45f) else null
        ),
        useLocalHaze = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("accuracy_hints_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(enabled = enabled) { expanded = !expanded }
                    .padding(vertical = 2.dp)
                    .testTag("accuracy_hints_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(themeSpec.secondary.copy(alpha = 0.16f))
                        .border(1.dp, themeSpec.secondary.copy(alpha = 0.36f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = themeSpec.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.accuracy_hints_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.accuracy_hints_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (hasActiveHints && !expanded) {
                    Surface(
                        shape = CircleShape,
                        color = themeSpec.secondary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, themeSpec.secondary.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = stringResource(selectedLanguage.labelRes()),
                            style = MaterialTheme.typography.labelSmall,
                            color = themeSpec.secondary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = stringResource(R.string.accuracy_hints_title),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = themeSpec.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = stringResource(R.string.accuracy_hints_language_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TranscriptionLanguageHint.entries.forEach { option ->
                            val selected = option == selectedLanguage
                            FilterChip(
                                selected = selected,
                                onClick = { if (enabled) onSelectLanguage(option) },
                                enabled = enabled,
                                shape = CircleShape,
                                label = {
                                    Text(
                                        text = stringResource(option.labelRes()),
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = themeSpec.primary.copy(alpha = 0.22f),
                                    selectedLabelColor = themeSpec.primary,
                                    containerColor = themeSpec.innerSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = enabled,
                                    selected = selected,
                                    selectedBorderColor = themeSpec.primary.copy(alpha = 0.65f),
                                    borderColor = themeSpec.innerBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("accuracy_lang_${option.storageKey}")
                            )
                        }
                    }

                    OutlinedTextField(
                        value = customGlossary,
                        onValueChange = onGlossaryChanged,
                        enabled = enabled,
                        label = { Text(stringResource(R.string.accuracy_hints_glossary_label)) },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.accuracy_hints_glossary_placeholder),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        supportingText = {
                            Text(
                                text = stringResource(R.string.accuracy_hints_glossary_helper),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeSpec.primary,
                            unfocusedBorderColor = themeSpec.innerBorder,
                            focusedContainerColor = themeSpec.innerSurface,
                            unfocusedContainerColor = themeSpec.innerSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("accuracy_glossary_input")
                    )
                }
            }
        }
    }
}

private fun TranscriptionLanguageHint.labelRes(): Int = when (this) {
    TranscriptionLanguageHint.AUTO -> R.string.accuracy_lang_auto
    TranscriptionLanguageHint.ENGLISH -> R.string.accuracy_lang_english
    TranscriptionLanguageHint.PERSIAN -> R.string.accuracy_lang_persian
    TranscriptionLanguageHint.BILINGUAL_EN_FA -> R.string.accuracy_lang_bilingual
}
