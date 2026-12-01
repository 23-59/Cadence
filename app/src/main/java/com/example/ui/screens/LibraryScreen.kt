package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BookEntity
import com.example.data.local.BookSourceType
import com.example.data.preferences.AppAppearanceMode
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppThemePalette
import com.example.data.preferences.GeminiModelOption
import com.example.network.GeminiConnectionTestState
import com.example.network.TranscriptionStage
import com.example.service.TranscriptionEtaEstimator
import com.example.service.TranscriptionJobState
import com.example.service.TranscriptionNotificationHelper
import com.example.ui.components.BookCoverArt
import com.example.ui.components.CadenceAlertDialog
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GeminiAiSettingsSheet
import com.example.ui.components.GeminiConnectionTestButton
import com.example.ui.components.GeminiConnectionTestStatusBanner
import com.example.ui.components.LiquidGradientButtonBox
import com.example.ui.components.ThemePaletteSheet
import com.example.ui.components.WeeklyReadingLineChart
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.formatMaskedGeminiKey
import com.example.ui.components.formatWordCount
import com.example.ui.components.localizedDisplayName
import com.example.ui.components.localizedShortName
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.DailyReadingStat
import com.example.viewmodel.ImportMode
import com.example.viewmodel.InsightsAvailabilityState
import com.example.viewmodel.LibraryFilter
import com.example.viewmodel.LibraryUiState
import com.example.viewmodel.ReadingInsightsSummary

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    hasMiniPlayer: Boolean,
    onOpenBook: (Long) -> Unit,
    onOpenInsights: () -> Unit,
    onSelectFilter: (LibraryFilter) -> Unit,
    onSelectThemePalette: (AppThemePalette) -> Unit,
    onToggleAppearanceMode: () -> Unit,
    onSelectAppearanceMode: (AppAppearanceMode) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSetGeminiApiKey: (String) -> Unit,
    onSetGeminiModel: (GeminiModelOption) -> Unit,
    onTestGeminiConnection: (String, GeminiModelOption) -> Unit,
    onResetGeminiConnectionTest: () -> Unit,
    onStartImport: (ImportMode) -> Unit,
    onOpenDemoGuide: () -> Unit,
    onDeleteBook: (BookEntity) -> Unit,
    onOpenActiveTranscription: () -> Unit = {},
    onCancelActiveTranscription: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isDark = LocalIsDarkTheme.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    var pendingDeleteBook by remember { mutableStateOf<BookEntity?>(null) }
    var showThemePickerSheet by remember { mutableStateOf(false) }
    var showAiSettingsSheet by remember { mutableStateOf(false) }

    val bottomClearance by animateDpAsState(
        targetValue = if (hasMiniPlayer) 264.dp else 184.dp,
        label = "shelf_bottom_clearance"
    )

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = bottomClearance
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item(key = "header") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    ShelfTopHeader(
                        bookCount = uiState.allBooks.size,
                        activePalette = uiState.preferences.appThemePalette,
                        isDark = isDark,
                        isPersian = isPersian,
                        onToggleAppearanceMode = onToggleAppearanceMode,
                        onToggleLanguage = {
                            onSelectLanguage(
                                if (isPersian) AppLanguage.ENGLISH else AppLanguage.PERSIAN
                            )
                        },
                        onOpenThemePicker = { showThemePickerSheet = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    )
                }
            }

            item(key = "gemini_setup") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    ShelfGeminiSetupCard(
                        apiKey = uiState.preferences.geminiApiKey,
                        currentModel = uiState.preferences.geminiModel,
                        connectionTestState = uiState.geminiConnectionTestState,
                        isDark = isDark,
                        onSaveApiKey = onSetGeminiApiKey,
                        onSelectModel = onSetGeminiModel,
                        onTestConnection = onTestGeminiConnection,
                        onResetConnectionTest = onResetGeminiConnectionTest,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    )
                }
            }

            val activeJob = uiState.activeTranscriptionJob
            if (activeJob is TranscriptionJobState.Running) {
                item(key = "active_background_transcription") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ActiveTranscriptionBannerCard(
                            job = activeJob,
                            onOpen = onOpenActiveTranscription,
                            onCancel = onCancelActiveTranscription,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                        )
                    }
                }
            }

            if (uiState.allBooks.isNotEmpty() || uiState.insightsSummary.sessionCount > 0) {
                item(key = "insights_summary") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ReadingInsightsSummaryCard(
                            availability = uiState.insightsAvailability,
                            summary = uiState.insightsSummary,
                            weeklyActivity = uiState.weeklyActivity,
                            onClick = onOpenInsights,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                        )
                    }
                }
            }

            if (uiState.allBooks.isEmpty()) {
                item(key = "empty_shelf") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyShelfShowcase(
                            onStartImport = onStartImport,
                            onOpenDemoGuide = onOpenDemoGuide,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                        )
                    }
                }
            } else {
                if (uiState.recentBooks.isEmpty()) {
                    uiState.featuredBook?.let { featured ->
                        item(key = "featured_session") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                FeaturedGlassSpotlightCard(
                                    book = featured,
                                    onOpen = { onOpenBook(featured.id) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 680.dp)
                                )
                            }
                        }
                    }
                } else {
                    item(key = "recent_reads") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            RecentReadsSection(
                                recentBooks = uiState.recentBooks,
                                onOpenBook = onOpenBook,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                            )
                        }
                    }
                }

                item(key = "filter_strip") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.library_shelf_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(
                                        if (uiState.filteredBooks.size == 1) {
                                            R.string.library_volumes_one
                                        } else {
                                            R.string.library_volumes_many
                                        },
                                        formatLocalizedNumber(uiState.filteredBooks.size, activeLocale)
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            LibraryFilterRow(
                                selected = uiState.selectedFilter,
                                onSelect = onSelectFilter
                            )
                        }
                    }
                }

                if (uiState.filteredBooks.isEmpty()) {
                    item(key = "empty_filter") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                style = FrostedGlassDefaults.card(),
                                useLocalHaze = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.library_empty_filter),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    }
                } else {
                    val rows = uiState.filteredBooks.chunked(2)
                    items(rows, key = { row -> row.joinToString("_") { it.id.toString() } }) { pair ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                pair.forEach { book ->
                                    FolioGlassGridCard(
                                        book = book,
                                        onOpen = { onOpenBook(book.id) },
                                        onRequestDelete = { pendingDeleteBook = book },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showThemePickerSheet) {
        ThemePaletteSheet(
            currentPalette = uiState.preferences.appThemePalette,
            currentAppearanceMode = uiState.preferences.appAppearanceMode,
            currentLanguage = uiState.preferences.appLanguage,
            onSelectPalette = onSelectThemePalette,
            onSelectAppearanceMode = onSelectAppearanceMode,
            onSelectLanguage = onSelectLanguage,
            onDismiss = { showThemePickerSheet = false }
        )
    }

    if (showAiSettingsSheet) {
        GeminiAiSettingsSheet(
            currentApiKey = uiState.preferences.geminiApiKey,
            currentModel = uiState.preferences.geminiModel,
            connectionTestState = uiState.geminiConnectionTestState,
            onSaveApiKey = onSetGeminiApiKey,
            onSelectModel = onSetGeminiModel,
            onTestConnection = onTestGeminiConnection,
            onResetConnectionTest = onResetGeminiConnectionTest,
            onDismiss = { showAiSettingsSheet = false }
        )
    }

    pendingDeleteBook?.let { book ->
        CadenceAlertDialog(
            onDismissRequest = { pendingDeleteBook = null },
            containerColor = themeSpec.dialogBg,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.library_delete_confirm_title, book.title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.library_delete_confirm_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteBook = null
                        onDeleteBook(book)
                    },
                    modifier = Modifier.testTag("confirm_delete_book_button")
                ) {
                    Text(
                        text = stringResource(R.string.library_delete_book),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteBook = null }) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )
    }
}

@Composable
private fun ShelfTopHeader(
    bookCount: Int,
    activePalette: AppThemePalette,
    isDark: Boolean,
    isPersian: Boolean,
    onToggleAppearanceMode: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenThemePicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val languageToggleCd = stringResource(R.string.language_toggle_cd)
    val appearanceToggleCd = stringResource(
        if (isDark) R.string.appearance_toggle_to_light_cd else R.string.appearance_toggle_to_dark_cd
    )
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.library_brand_overline),
                style = MaterialTheme.typography.labelSmall,
                color = themeSpec.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Instant 1-Tap Dark <-> Light Mode Toggle Pill
                FrostedGlassSurface(
                    shape = CircleShape,
                    style = FrostedGlassDefaults.pill(accentBorderTint = themeSpec.secondary),
                    onClick = onToggleAppearanceMode,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = appearanceToggleCd }
                        .testTag("library_theme_mode_toggle")
                ) {
                    Icon(
                        imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = appearanceToggleCd,
                        tint = themeSpec.secondary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(18.dp)
                    )
                }

                // Instant 1-Tap EN <-> فارسی Switch Pill
                FrostedGlassSurface(
                    shape = CircleShape,
                    style = FrostedGlassDefaults.pill(accentBorderTint = themeSpec.tertiary),
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = languageToggleCd }
                        .testTag("library_language_button")
                ) {
                    Text(
                        text = if (isPersian) "EN" else "فا",
                        fontFamily = if (!isPersian) VazirmatnFontFamily else MaterialTheme.typography.labelLarge.fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 0.sp,
                        color = themeSpec.tertiary,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // Instant 1-Tap Circular Theme Palette Button
                val themePickerCd = activePalette.localizedDisplayName()
                FrostedGlassSurface(
                    shape = CircleShape,
                    style = FrostedGlassDefaults.pill(accentBorderTint = themeSpec.primary),
                    onClick = onOpenThemePicker,
                    modifier = Modifier
                        .size(40.dp)
                        .minimumInteractiveComponentSize()
                        .semantics { contentDescription = themePickerCd }
                        .testTag("library_theme_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = themePickerCd,
                        tint = themeSpec.primary,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(18.dp)
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.library_greeting),
            style = MaterialTheme.typography.displayMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth()
        )
        if (bookCount > 0) {
            Text(
                text = stringResource(
                    if (bookCount == 1) R.string.library_editions_one else R.string.library_editions_many,
                    formatLocalizedNumber(bookCount, activeLocale)
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ShelfGeminiSetupCard(
    apiKey: String,
    currentModel: GeminiModelOption,
    connectionTestState: GeminiConnectionTestState,
    isDark: Boolean,
    onSaveApiKey: (String) -> Unit,
    onSelectModel: (GeminiModelOption) -> Unit,
    onTestConnection: (String, GeminiModelOption) -> Unit,
    onResetConnectionTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val clipboardManager = LocalClipboardManager.current
    val isKeySaved = apiKey.isNotBlank()
    val maskedKey = remember(apiKey) { formatMaskedGeminiKey(apiKey) }
    var isExpanded by rememberSaveable { mutableStateOf(!isKeySaved) }
    var keyInput by remember(apiKey) { mutableStateOf(apiKey) }
    var showKey by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    val savedToast = stringResource(R.string.ai_api_key_saved_toast)
    val clearedToast = stringResource(R.string.ai_api_key_cleared_toast)
    val showEditor = !isKeySaved || isExpanded
    val canSave = keyInput.isNotBlank()

    if (!showEditor) {
        FrostedGlassSurface(
            shape = RoundedCornerShape(18.dp),
            style = FrostedGlassDefaults.card(accentBorderTint = themeSpec.secondary),
            useLocalHaze = false,
            onClick = { isExpanded = true },
            modifier = modifier.testTag("library_gemini_setup_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeSpec.secondary.copy(alpha = 0.16f))
                        .border(1.dp, themeSpec.secondary.copy(alpha = 0.42f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = stringResource(R.string.ai_settings_button_cd),
                        tint = themeSpec.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_gemini_connected_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.library_gemini_ready_meta,
                            currentModel.localizedShortName(),
                            maskedKey
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = themeSpec.secondary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, themeSpec.secondary.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = stringResource(R.string.library_gemini_status_ready),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = themeSpec.secondary,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }

                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.ai_settings_button_cd),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    } else {
        FrostedGlassSurface(
            shape = RoundedCornerShape(22.dp),
            style = FrostedGlassDefaults.elevatedCard(
                isDark = isDark,
                accentBorderTint = if (isKeySaved) themeSpec.secondary else themeSpec.tertiary
            ),
            useLocalHaze = false,
            modifier = modifier.testTag("library_gemini_setup_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Compact Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(themeSpec.meshOrb2, themeSpec.primary, themeSpec.tertiary)
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = stringResource(
                                if (isKeySaved) R.string.library_gemini_connected_title
                                else R.string.library_gemini_connect_title
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.library_gemini_connect_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val statusTint = if (isKeySaved) themeSpec.secondary else themeSpec.tertiary
                    Surface(
                        shape = CircleShape,
                        color = statusTint.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, statusTint.copy(alpha = 0.42f))
                    ) {
                        Text(
                            text = stringResource(
                                if (isKeySaved) R.string.library_gemini_status_ready
                                else R.string.library_gemini_status_not_set
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusTint,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    if (isKeySaved) {
                        IconButton(
                            onClick = {
                                keyInput = ""
                                onSaveApiKey("")
                                statusFeedback = clearedToast
                                onResetConnectionTest()
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("library_gemini_remove_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.ai_api_key_clear_cd),
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = {
                                isExpanded = false
                                onResetConnectionTest()
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("library_gemini_collapse_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = stringResource(R.string.close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                // Single Clean LTR Key Field with Inline Paste / Visibility / Clear
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = {
                            keyInput = it
                            statusFeedback = null
                            onResetConnectionTest()
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.library_gemini_key_placeholder),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = FontFamily.Monospace,
                            textDirection = TextDirection.Ltr
                        ),
                        visualTransformation = if (showKey) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            if (keyInput.isEmpty()) {
                                Surface(
                                    shape = CircleShape,
                                    color = themeSpec.secondary.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, themeSpec.secondary.copy(alpha = 0.40f)),
                                    modifier = Modifier
                                        .padding(end = 6.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                                            if (pasted.isNotEmpty()) {
                                                keyInput = pasted
                                                statusFeedback = null
                                                onResetConnectionTest()
                                            }
                                        }
                                        .testTag("library_gemini_paste_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentPaste,
                                            contentDescription = stringResource(R.string.ai_api_key_paste_cd),
                                            tint = themeSpec.secondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.ai_api_key_paste),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = themeSpec.secondary
                                        )
                                    }
                                }
                            } else {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { showKey = !showKey },
                                        modifier = Modifier.testTag("library_gemini_visibility_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = stringResource(
                                                if (showKey) R.string.ai_api_key_hide_cd
                                                else R.string.ai_api_key_show_cd
                                            ),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            keyInput = ""
                                            statusFeedback = null
                                            onResetConnectionTest()
                                        },
                                        modifier = Modifier.testTag("library_gemini_clear_input_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = stringResource(R.string.ai_api_key_clear_cd),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeSpec.primary,
                            unfocusedBorderColor = themeSpec.innerBorder,
                            focusedContainerColor = themeSpec.innerSurface,
                            unfocusedContainerColor = themeSpec.innerSurface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("library_gemini_api_key_input")
                    )
                }

                // Compact Horizontal Model Selector Row
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_gemini_model_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(
                            items = GeminiModelOption.entries,
                            key = { it.storageKey }
                        ) { model ->
                            val selected = model == currentModel
                            val accent = when (model) {
                                GeminiModelOption.GEMINI_2_5_FLASH -> themeSpec.primary
                                GeminiModelOption.GEMINI_2_5_FLASH_LITE -> themeSpec.secondary
                                GeminiModelOption.GEMINI_2_5_PRO -> themeSpec.tertiary
                                GeminiModelOption.GEMINI_2_0_FLASH -> themeSpec.secondary
                                GeminiModelOption.HYDROGEN -> themeSpec.meshOrb2
                                GeminiModelOption.FLASH_LITE -> themeSpec.primary
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (selected) accent.copy(alpha = 0.22f) else themeSpec.innerSurface,
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accent.copy(alpha = 0.65f) else themeSpec.innerBorder
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        onSelectModel(model)
                                        onResetConnectionTest()
                                    }
                                    .testTag("library_gemini_model_${model.storageKey}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Text(
                                        text = model.localizedShortName(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact Action Row: Test Connection + Save
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GeminiConnectionTestButton(
                        isTesting = connectionTestState is GeminiConnectionTestState.Testing,
                        enabled = canSave && connectionTestState !is GeminiConnectionTestState.Testing,
                        onClick = {
                            statusFeedback = null
                            onTestConnection(keyInput.trim(), currentModel)
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(44.dp)
                            .testTag("library_gemini_test_connection_button")
                    )

                    LiquidGradientButtonBox(
                        enabled = canSave,
                        onClick = {
                            val trimmed = keyInput.trim()
                            if (trimmed.isNotEmpty()) {
                                onSaveApiKey(trimmed)
                                keyInput = trimmed
                                statusFeedback = savedToast
                                isExpanded = false
                            }
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(44.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("library_gemini_save_key_button")
                    ) {
                        val saveContentColor = if (canSave) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.60f)
                        }
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = saveContentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.library_gemini_save_short),
                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = saveContentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                GeminiConnectionTestStatusBanner(
                    state = connectionTestState,
                    modifier = Modifier.fillMaxWidth()
                )

                AnimatedVisibility(
                    visible = statusFeedback != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    statusFeedback?.let { msg ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(themeSpec.secondary.copy(alpha = 0.14f))
                                .border(1.dp, themeSpec.secondary.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = themeSpec.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelMedium,
                                color = themeSpec.secondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingInsightsSummaryCard(
    availability: InsightsAvailabilityState,
    summary: ReadingInsightsSummary,
    weeklyActivity: List<DailyReadingStat>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.card(accentBorderTint = themeSpec.secondary),
        useLocalHaze = false,
        onClick = onClick,
        modifier = modifier.testTag("library_insights_summary_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = if (availability.isAvailable) Icons.Rounded.Insights else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = themeSpec.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = stringResource(R.string.insights_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (availability.isAvailable) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.insights_summary_action),
                            style = MaterialTheme.typography.labelSmall,
                            color = themeSpec.secondary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = themeSpec.secondary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, themeSpec.secondary.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = stringResource(R.string.insights_locked_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = themeSpec.secondary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (!availability.isAvailable) {
                val countdown = formatInsightDuration(
                    ms = availability.remainingMs.coerceAtLeast(1_000L),
                    isPersian = isPersian,
                    locale = activeLocale
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(themeSpec.innerSurface)
                        .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("library_insights_locked_state"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.insights_unlocks_in, countdown),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = themeSpec.textPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = themeSpec.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    LinearProgressIndicator(
                        progress = { availability.progressFraction },
                        color = themeSpec.secondary,
                        trackColor = themeSpec.innerBorder,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                    )
                    Text(
                        text = stringResource(R.string.insights_locked_library_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    InsightMiniStatColumn(
                        icon = Icons.Rounded.Schedule,
                        value = formatInsightDuration(summary.totalTimeMs, isPersian, activeLocale),
                        label = stringResource(R.string.insights_metric_time),
                        accent = themeSpec.primary,
                        modifier = Modifier.weight(1f)
                    )
                    InsightMiniStatColumn(
                        icon = Icons.Rounded.AutoStories,
                        value = formatWordCount(summary.totalWordsProcessed, activeLocale),
                        label = stringResource(R.string.insights_metric_words),
                        accent = themeSpec.secondary,
                        modifier = Modifier.weight(1f)
                    )
                    InsightMiniStatColumn(
                        icon = Icons.Rounded.Speed,
                        value = if (summary.averageWpm > 0) {
                            stringResource(
                                R.string.insights_wpm_badge,
                                formatLocalizedNumber(summary.averageWpm, activeLocale)
                            )
                        } else {
                            stringResource(R.string.insights_dash_wpm)
                        },
                        label = stringResource(R.string.insights_metric_speed),
                        accent = themeSpec.tertiary,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (weeklyActivity.isNotEmpty()) {
                    val peakMs = weeklyActivity.maxOfOrNull { it.durationMs } ?: 0L
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = themeSpec.dividerColor
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.library_weekly_habits_title),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (peakMs > 0L) {
                                    stringResource(
                                        R.string.insights_peak_prefix,
                                        formatInsightDuration(peakMs, isPersian, activeLocale)
                                    )
                                } else {
                                    stringResource(R.string.library_weekly_habits_sub)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = themeSpec.secondary
                            )
                        }
                        WeeklyReadingLineChart(
                            dailyActivity = weeklyActivity,
                            chartHeight = 148.dp,
                            modifier = Modifier.testTag("library_weekly_line_chart")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightMiniStatColumn(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = themeSpec.innerSurface,
        border = BorderStroke(1.dp, themeSpec.innerBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun EmptyShelfShowcase(
    onStartImport: (ImportMode) -> Unit,
    onOpenDemoGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isDark = LocalIsDarkTheme.current
    AnimatedVisibility(visible = true, enter = fadeIn()) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            FrostedGlassSurface(
                shape = RoundedCornerShape(30.dp),
                style = FrostedGlassDefaults.elevatedCard(),
                useLocalHaze = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("library_empty_card")
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_shelf_art),
                            contentDescription = stringResource(R.string.library_empty_art_cd),
                            contentScale = ContentScale.Crop,
                            colorFilter = if (isDark) {
                                ColorFilter.tint(
                                    themeSpec.meshOrb2.copy(alpha = 0.28f),
                                    BlendMode.Screen
                                )
                            } else null,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            themeSpec.meshOrb1.copy(alpha = if (isDark) 0.14f else 0.08f),
                                            themeSpec.baseDark.copy(alpha = 0.42f),
                                            themeSpec.glassElevatedTint.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 22.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.library_empty_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.library_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            QuickGlassActionCard(
                title = stringResource(R.string.library_quick_demo_title),
                subtitle = stringResource(R.string.library_quick_demo_desc),
                icon = Icons.Rounded.AutoStories,
                accentColor = themeSpec.meshOrb2,
                onClick = onOpenDemoGuide,
                testTag = "empty_action_demo_guide"
            )
            QuickGlassActionCard(
                title = stringResource(R.string.library_quick_pdf_title),
                subtitle = stringResource(R.string.library_quick_pdf_desc),
                icon = Icons.Rounded.Description,
                accentColor = themeSpec.secondary,
                onClick = { onStartImport(ImportMode.PDF_TEXT) },
                testTag = "empty_action_pdf_text"
            )
            QuickGlassActionCard(
                title = stringResource(R.string.library_quick_auto_title),
                subtitle = stringResource(R.string.library_quick_auto_desc),
                icon = Icons.Rounded.GraphicEq,
                accentColor = themeSpec.primary,
                onClick = { onStartImport(ImportMode.AUTO_TRANSCRIBE) },
                testTag = "empty_action_transcribe"
            )
            QuickGlassActionCard(
                title = stringResource(R.string.library_quick_sync_title),
                subtitle = stringResource(R.string.library_quick_sync_desc),
                icon = Icons.Rounded.SyncAlt,
                accentColor = themeSpec.tertiary,
                onClick = { onStartImport(ImportMode.SYNC_PROVIDED_TEXT) },
                testTag = "empty_action_sync_text_audio"
            )
        }
    }
}

@Composable
private fun QuickGlassActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accentColor.copy(alpha = 0.22f))
                    .border(1.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FeaturedGlassSpotlightCard(
    book: BookEntity,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val progress = book.progressFraction.coerceIn(0f, 1f)
    val percent = (progress * 100).toInt()
    val coverAccent = parseHexColor(book.accentColorHex, themeSpec.primary)

    FrostedGlassSurface(
        shape = RoundedCornerShape(30.dp),
        style = FrostedGlassDefaults.elevatedCard(
            accentBorderTint = coverAccent
        ),
        useLocalHaze = false,
        onClick = onOpen,
        modifier = modifier.testTag("featured_book_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCoverArt(
                title = book.title,
                author = book.author,
                coverDrawableName = book.coverDrawableName,
                customCoverPath = book.customCoverPath,
                accentColorHex = book.accentColorHex,
                secondaryColorHex = book.secondaryColorHex,
                showTextOverlay = true,
                modifier = Modifier
                    .width(102.dp)
                    .height(142.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (book.hasAudio) themeSpec.primary else themeSpec.secondary)
                    )
                    Text(
                        text = stringResource(R.string.library_continue_reading),
                        style = MaterialTheme.typography.labelSmall,
                        color = themeSpec.secondary
                    )
                }

                Text(
                    text = book.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = book.author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (book.hasAudio || book.lastWordIndex > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (book.hasAudio) themeSpec.primary else themeSpec.secondary,
                            trackColor = themeSpec.innerSurface,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    if (book.hasAudio) R.string.library_synced_percent else R.string.library_read_percent,
                                    formatLocalizedNumber(percent, activeLocale)
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = themeSpec.secondary
                            )
                            Text(
                                text = if (book.hasAudio) {
                                    formatDurationMs(book.durationMs, activeLocale)
                                } else {
                                    stringResource(
                                        R.string.library_words_count,
                                        formatWordCount(book.wordCount, activeLocale)
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(
                            R.string.library_words_silent_folio,
                            formatWordCount(book.wordCount, activeLocale)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                LiquidGradientButtonBox(
                    onClick = onOpen,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("featured_resume_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (book.hasAudio) Icons.Rounded.PlayArrow else Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (book.lastWordIndex > 0) {
                                stringResource(R.string.library_resume_action)
                            } else {
                                stringResource(R.string.library_start_reading)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentReadsSection(
    recentBooks: List<BookEntity>,
    onOpenBook: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current

    Column(
        modifier = modifier.testTag("recent_reads_section"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = themeSpec.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = stringResource(R.string.library_recent_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (recentBooks.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.library_recent_badge,
                        formatLocalizedNumber(recentBooks.size, activeLocale)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = themeSpec.secondary
                )
            }
        }

        if (recentBooks.isEmpty()) {
            FrostedGlassSurface(
                shape = RoundedCornerShape(22.dp),
                style = FrostedGlassDefaults.card(),
                useLocalHaze = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("recent_empty_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(themeSpec.secondary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = stringResource(R.string.library_recent_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recentBooks.forEach { book ->
                    RecentBookProgressCard(
                        book = book,
                        onOpen = { onOpenBook(book.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentBookProgressCard(
    book: BookEntity,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val progress = book.progressFraction.coerceIn(0f, 1f)
    val percent = (progress * 100).toInt()
    val coverAccent = parseHexColor(book.accentColorHex, themeSpec.primary)
    val progressColor = if (book.hasAudio) themeSpec.primary else themeSpec.secondary

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        style = FrostedGlassDefaults.card(
            accentBorderTint = coverAccent.copy(alpha = 0.45f)
        ),
        useLocalHaze = false,
        onClick = onOpen,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("recent_book_card_${book.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BookCoverArt(
                title = book.title,
                author = book.author,
                coverDrawableName = book.coverDrawableName,
                customCoverPath = book.customCoverPath,
                accentColorHex = book.accentColorHex,
                secondaryColorHex = book.secondaryColorHex,
                showTextOverlay = false,
                modifier = Modifier
                    .width(46.dp)
                    .height(62.dp)
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(
                            if (book.hasAudio) R.string.library_synced_percent else R.string.library_read_percent,
                            formatLocalizedNumber(percent, activeLocale)
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = progressColor
                    )
                }

                Text(
                    text = if (book.hasAudio) {
                        "${book.author} • ${formatDurationMs(book.durationMs, activeLocale)}"
                    } else {
                        "${book.author} • ${
                            stringResource(
                                R.string.library_words_count,
                                formatWordCount(book.wordCount, activeLocale)
                            )
                        }"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                LinearProgressIndicator(
                    progress = { progress },
                    color = progressColor,
                    trackColor = themeSpec.innerSurface,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .testTag("recent_book_progress_${book.id}")
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = stringResource(R.string.library_resume_action),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun LibraryFilterRow(
    selected: LibraryFilter,
    onSelect: (LibraryFilter) -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val chips = listOf(
        LibraryFilter.ALL to R.string.library_filter_all,
        LibraryFilter.AUDIO_SYNCED to R.string.library_filter_audio,
        LibraryFilter.TEXT_ONLY to R.string.library_filter_text,
        LibraryFilter.IN_PROGRESS to R.string.library_filter_in_progress
    )

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips) { (filter, labelRes) ->
            val isSelected = selected == filter
            FilterChip(
                selected = isSelected,
                onClick = { onSelect(filter) },
                shape = CircleShape,
                label = {
                    Text(
                        text = stringResource(labelRes),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = themeSpec.primary.copy(alpha = 0.90f),
                    selectedLabelColor = Color.White,
                    containerColor = themeSpec.innerSurface,
                    labelColor = MaterialTheme.colorScheme.onSurface
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = themeSpec.innerBorder,
                    selectedBorderColor = themeSpec.primary
                ),
                modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun FolioGlassGridCard(
    book: BookEntity,
    onOpen: () -> Unit,
    onRequestDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        onClick = onOpen,
        modifier = modifier.testTag("book_card_${book.id}")
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.76f)
            ) {
                BookCoverArt(
                    title = book.title,
                    author = book.author,
                    coverDrawableName = book.coverDrawableName,
                    customCoverPath = book.customCoverPath,
                    accentColorHex = book.accentColorHex,
                    secondaryColorHex = book.secondaryColorHex,
                    showTextOverlay = true,
                    modifier = Modifier.fillMaxSize()
                )

                Surface(
                    shape = CircleShape,
                    color = Color(0xB8100A16),
                    border = BorderStroke(
                        1.dp,
                        if (book.hasAudio) themeSpec.secondary.copy(alpha = 0.6f)
                        else Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (book.hasAudio) Icons.Rounded.Headphones else Icons.Rounded.MenuBook,
                            contentDescription = null,
                            tint = if (book.hasAudio) themeSpec.secondary else Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = when {
                                book.hasAudio -> formatDurationMs(book.durationMs, activeLocale)
                                book.sourceType == BookSourceType.DEMO_GUIDE -> stringResource(R.string.library_badge_demo)
                                else -> stringResource(R.string.library_badge_text)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onRequestDelete,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("delete_book_${book.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.library_delete_book),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                val cardProgress = book.progressFraction.coerceIn(0f, 1f)
                val cardPercent = (cardProgress * 100).toInt()
                Text(
                    text = if (book.lastWordIndex > 0) {
                        stringResource(
                            R.string.library_card_progress_words,
                            formatLocalizedNumber(cardPercent, activeLocale),
                            formatWordCount(book.wordCount, activeLocale)
                        )
                    } else {
                        stringResource(
                            R.string.library_words_count,
                            formatWordCount(book.wordCount, activeLocale)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (book.lastWordIndex > 0) themeSpec.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (book.lastWordIndex > 0) {
                    LinearProgressIndicator(
                        progress = { cardProgress },
                        color = if (book.hasAudio) themeSpec.primary else themeSpec.secondary,
                        trackColor = themeSpec.innerSurface,
                        strokeCap = StrokeCap.Round,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .height(3.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveTranscriptionBannerCard(
    job: TranscriptionJobState.Running,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val context = LocalContext.current
    val showChunkProgress =
        (job.stage == TranscriptionStage.TRANSCRIBING || job.stage == TranscriptionStage.AUDITING) &&
            job.totalChunks > 1
    val stageLabel = when {
        job.stage == TranscriptionStage.AUDITING && job.totalChunks > 1 -> stringResource(
            R.string.import_status_auditing_progress,
            formatLocalizedNumber((job.completedChunks + 1).coerceAtMost(job.totalChunks), activeLocale),
            formatLocalizedNumber(job.totalChunks, activeLocale)
        )
        job.stage == TranscriptionStage.AUDITING -> stringResource(R.string.import_status_auditing)
        showChunkProgress -> stringResource(
            R.string.import_status_transcribing_progress,
            formatLocalizedNumber((job.completedChunks + 1).coerceAtMost(job.totalChunks), activeLocale),
            formatLocalizedNumber(job.totalChunks, activeLocale)
        )
        job.stage == TranscriptionStage.PREPARING -> stringResource(R.string.import_status_preparing)
        job.stage == TranscriptionStage.UPLOADING -> stringResource(R.string.import_status_uploading)
        job.stage == TranscriptionStage.TRANSCRIBING -> stringResource(R.string.import_status_transcribing)
        else -> stringResource(R.string.import_status_saving)
    }
    val etaText = remember(job.estimatedRemainingMs, job.estimatedFinishTimeMs, activeLocale) {
        TranscriptionNotificationHelper.formatEstimatedFinishText(
            localizedContext = context,
            locale = activeLocale,
            estimatedRemainingMs = job.estimatedRemainingMs,
            estimatedFinishTimeMs = job.estimatedFinishTimeMs
        )
    }
    val progressFraction = TranscriptionEtaEstimator.computeProgressFraction(
        stage = job.stage,
        completedChunks = job.completedChunks,
        totalChunks = job.totalChunks,
        isRetranscribeMode = job.isRetranscribeMode
    )
    val resolvedTitle = job.displayTitle.ifBlank {
        stringResource(
            if (job.isImportJob) R.string.notification_transcription_default_title
            else R.string.notification_sync_default_title
        )
    }

    FrostedGlassSurface(
        shape = RoundedCornerShape(20.dp),
        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.primary),
        useLocalHaze = false,
        onClick = onOpen,
        modifier = modifier.testTag("library_active_transcription_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(themeSpec.primary.copy(alpha = 0.18f))
                        .border(1.dp, themeSpec.primary.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = themeSpec.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_active_transcription_title),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = themeSpec.secondary
                    )
                    Text(
                        text = resolvedTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (!etaText.isNullOrBlank()) "$stageLabel • $etaText" else stageLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (job.stage != TranscriptionStage.SAVING) {
                    TextButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("library_cancel_transcription_button")
                    ) {
                        Text(
                            text = stringResource(R.string.import_cancel_transcription),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (progressFraction != null) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    color = themeSpec.primary,
                    trackColor = themeSpec.innerSurface,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            } else {
                LinearProgressIndicator(
                    color = themeSpec.primary,
                    trackColor = themeSpec.innerSurface,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }
        }
    }
}
