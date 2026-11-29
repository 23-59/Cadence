package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.SavedPassageEntity
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.LiquidGradientButtonBox
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.LiterataFontFamily
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.containsPersianOrArabic
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.SavedFilter
import com.example.viewmodel.SavedUiState

@Composable
fun SavedScreen(
    uiState: SavedUiState,
    hasMiniPlayer: Boolean,
    onSelectFilter: (SavedFilter) -> Unit,
    onOpenInReader: (bookId: Long, wordIndex: Int) -> Unit,
    onDeletePassage: (Long) -> Unit,
    onGoToLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val bottomClearance by animateDpAsState(
        targetValue = if (hasMiniPlayer) 196.dp else 118.dp,
        label = "vault_bottom_clearance"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = bottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "vault_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.saved_overline),
                        style = MaterialTheme.typography.labelSmall,
                        color = themeSpec.secondary
                    )
                    Text(
                        text = stringResource(R.string.saved_title),
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (uiState.totalCount > 0) {
                item(key = "vault_filters") {
                    val filters = listOf(
                        SavedFilter.ALL to R.string.saved_filter_all,
                        SavedFilter.PASSAGES to R.string.saved_filter_passages,
                        SavedFilter.BOOKMARKS to R.string.saved_filter_bookmarks
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filters) { (filter, labelRes) ->
                            val selected = uiState.selectedFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(filter) },
                                shape = CircleShape,
                                label = { Text(stringResource(labelRes)) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = themeSpec.primary.copy(alpha = 0.90f),
                                    selectedLabelColor = Color.White,
                                    containerColor = themeSpec.innerSurface,
                                    labelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = themeSpec.innerBorder,
                                    selectedBorderColor = themeSpec.primary
                                ),
                                modifier = Modifier.testTag("saved_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (uiState.items.isEmpty()) {
                item(key = "vault_empty") {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(28.dp),
                        style = FrostedGlassDefaults.elevatedCard(),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .testTag("saved_empty_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(themeSpec.primary.copy(alpha = 0.20f))
                                    .border(1.dp, themeSpec.primary.copy(alpha = 0.45f), RoundedCornerShape(20.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bookmarks,
                                    contentDescription = null,
                                    tint = themeSpec.secondary,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.saved_empty_title),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.saved_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            LiquidGradientButtonBox(
                                onClick = onGoToLibrary,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("saved_go_to_library_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.saved_open_shelf),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                items(uiState.items, key = { it.id }) { passage ->
                    VaultGlassQuoteCard(
                        passage = passage,
                        onOpen = { onOpenInReader(passage.bookId, passage.wordIndex) },
                        onDelete = { onDeletePassage(passage.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultGlassQuoteCard(
    passage: SavedPassageEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val accent = parseHexColor(passage.bookAccentHex, themeSpec.primary)

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.card(
            accentBorderTint = accent
        ),
        useLocalHaze = false,
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_passage_card_${passage.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(84.dp)
                    .clip(CircleShape)
                    .background(accent)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (passage.isBookmarkOnly) Icons.Rounded.Bookmark else Icons.Rounded.FormatQuote,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = passage.bookTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (passage.timestampMs > 0L) {
                        Surface(
                            shape = CircleShape,
                            color = themeSpec.secondary.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = formatDurationMs(passage.timestampMs, LocalActiveLocale.current),
                                style = MaterialTheme.typography.labelSmall,
                                color = themeSpec.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                val isPersianExcerpt = LocalIsPersianLocale.current ||
                    containsPersianOrArabic(passage.excerptText)
                val baseExcerptStyle = MaterialTheme.typography.bodyLarge
                Text(
                    text = "“${passage.excerptText}”",
                    fontFamily = if (isPersianExcerpt) VazirmatnFontFamily else LiterataFontFamily,
                    style = baseExcerptStyle.copy(
                        textDirection = TextDirection.Content,
                        letterSpacing = if (isPersianExcerpt) 0.sp else baseExcerptStyle.letterSpacing
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )

                if (passage.note.isNotBlank()) {
                    Text(
                        text = passage.note,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = themeSpec.secondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable(onClick = onOpen)
                    ) {
                        Text(
                            text = stringResource(R.string.saved_open_in_reader),
                            style = MaterialTheme.typography.labelMedium,
                            color = themeSpec.secondary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("delete_saved_${passage.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.saved_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
