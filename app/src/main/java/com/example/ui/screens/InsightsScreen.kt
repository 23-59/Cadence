package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.ReadingSessionEntity
import com.example.ui.components.CadenceAlertDialog
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.WeeklyReadingLineChart
import com.example.ui.components.formatInsightDuration
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.formatWordCount
import com.example.ui.theme.FrauncesFontFamily
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsPersianLocale
import com.example.ui.theme.VazirmatnFontFamily
import com.example.ui.theme.parseHexColor
import com.example.viewmodel.BookInsightSummary
import com.example.viewmodel.DailyReadingStat
import com.example.viewmodel.InsightsAvailabilityState
import com.example.viewmodel.InsightsUiState
import com.example.viewmodel.ReadingInsightsSummary
import com.example.viewmodel.computeAverageWpm
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InsightsScreen(
    uiState: InsightsUiState,
    onBack: () -> Unit,
    onOpenBook: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    var showClearDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 16.dp,
                bottom = 36.dp
            ),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "header") {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    InsightsTopHeader(
                        hasSessions = uiState.availability.isAvailable && uiState.summary.sessionCount > 0,
                        onBack = onBack,
                        onRequestClear = { showClearDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 680.dp)
                    )
                }
            }

            if (!uiState.availability.isAvailable) {
                item(key = "locked_insights") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        InsightsLockedCard(
                            availability = uiState.availability,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                        )
                    }
                }
            } else {
                item(key = "hero_summary") {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        InsightsHeroBentoCard(
                            summary = uiState.summary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 680.dp)
                        )
                    }
                }

                if (uiState.summary.sessionCount == 0) {
                    item(key = "empty_insights") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            FrostedGlassSurface(
                                shape = RoundedCornerShape(28.dp),
                                style = FrostedGlassDefaults.card(),
                                useLocalHaze = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                                    .testTag("insights_empty_card")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(15.dp))
                                            .background(themeSpec.primary.copy(alpha = 0.22f))
                                            .border(1.dp, themeSpec.primary.copy(alpha = 0.45f), RoundedCornerShape(15.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Insights,
                                            contentDescription = null,
                                            tint = themeSpec.secondary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Text(
                                        text = stringResource(R.string.insights_empty_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = stringResource(R.string.insights_empty_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item(key = "mode_split") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            ReadingModeSplitCard(
                                summary = uiState.summary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                            )
                        }
                    }

                    item(key = "weekly_rhythm") {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            WeeklyReadingRhythmCard(
                                dailyActivity = uiState.dailyActivity,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 680.dp)
                            )
                        }
                    }

                    if (uiState.bookBreakdowns.isNotEmpty()) {
                        item(key = "volumes_heading") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.insights_by_volume_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 680.dp)
                                        .padding(top = 4.dp)
                                )
                            }
                        }

                        items(uiState.bookBreakdowns, key = { "book_${it.bookId}" }) { item ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                BookBreakdownCard(
                                    item = item,
                                    onOpenBook = { onOpenBook(item.bookId) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 680.dp)
                                )
                            }
                        }
                    }

                    if (uiState.recentSessions.isNotEmpty()) {
                        item(key = "recent_heading") {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.insights_recent_sessions_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 680.dp)
                                        .padding(top = 4.dp)
                                )
                            }
                        }

                        items(uiState.recentSessions, key = { "session_${it.id}" }) { session ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                RecentSessionCard(
                                    session = session,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .widthIn(max = 680.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        CadenceAlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = themeSpec.dialogBg,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.insights_clear_confirm_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.insights_clear_confirm_body),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAll()
                        showClearDialog = false
                    },
                    modifier = Modifier.testTag("insights_confirm_clear_button")
                ) {
                    Text(
                        text = stringResource(R.string.insights_clear_action),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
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
private fun InsightsTopHeader(
    hasSessions: Boolean,
    onBack: () -> Unit,
    onRequestClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FrostedGlassSurface(
            shape = CircleShape,
            style = FrostedGlassDefaults.pill(),
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .minimumInteractiveComponentSize()
                .testTag("insights_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.reader_back),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(22.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = stringResource(R.string.insights_overline),
                style = MaterialTheme.typography.labelSmall,
                color = themeSpec.secondary
            )
            Text(
                text = stringResource(R.string.insights_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (hasSessions) {
            FrostedGlassSurface(
                shape = CircleShape,
                style = FrostedGlassDefaults.pill(),
                onClick = onRequestClear,
                modifier = Modifier
                    .size(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("insights_clear_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.insights_clear_action),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun InsightsLockedCard(
    availability: InsightsAvailabilityState,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    val countdown = formatInsightDuration(
        ms = availability.remainingMs.coerceAtLeast(1_000L),
        isPersian = isPersian,
        locale = activeLocale
    )
    val percent = (availability.progressFraction * 100f).toInt().coerceIn(0, 99)

    FrostedGlassSurface(
        shape = RoundedCornerShape(30.dp),
        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.secondary),
        useLocalHaze = false,
        modifier = modifier.testTag("insights_locked_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    themeSpec.primary.copy(alpha = 0.28f),
                                    themeSpec.secondary.copy(alpha = 0.24f)
                                )
                            )
                        )
                        .border(1.dp, themeSpec.secondary.copy(alpha = 0.5f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = themeSpec.secondary,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = themeSpec.secondary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, themeSpec.secondary.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = stringResource(R.string.insights_locked_badge),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = themeSpec.secondary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.insights_locked_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.insights_locked_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(themeSpec.innerSurface)
                    .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.insights_unlocks_in, countdown),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = themeSpec.secondary
                    )
                    Text(
                        text = "${formatLocalizedNumber(percent, activeLocale)}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = themeSpec.textSecondary
                    )
                }
                LinearProgressIndicator(
                    progress = { availability.progressFraction },
                    color = themeSpec.secondary,
                    trackColor = themeSpec.innerBorder,
                    strokeCap = StrokeCap.Round,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                )
            }
        }
    }
}

@Composable
private fun InsightsHeroBentoCard(
    summary: ReadingInsightsSummary,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    val targetSweep = (summary.averageWpm.toFloat() / 360f).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "wpm_gauge_sweep"
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(30.dp),
        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.primary),
        useLocalHaze = false,
        modifier = modifier.testTag("insights_hero_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Radial Reading Speed Gauge
                Box(
                    modifier = Modifier.size(134.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokePx = 11.dp.toPx()
                        val inset = strokePx / 2f + 4.dp.toPx()
                        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                        val topLeft = Offset(inset, inset)

                        drawArc(
                            color = themeSpec.innerBorder,
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )

                        if (animatedSweep > 0.005f) {
                            drawArc(
                                brush = Brush.sweepGradient(
                                    colors = listOf(
                                        themeSpec.meshOrb2,
                                        themeSpec.primary,
                                        themeSpec.secondary,
                                        themeSpec.tertiary
                                    )
                                ),
                                startAngle = 135f,
                                sweepAngle = 270f * animatedSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round)
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (summary.averageWpm > 0) {
                                formatLocalizedNumber(summary.averageWpm, activeLocale)
                            } else {
                                "—"
                            },
                            fontFamily = if (isPersian) VazirmatnFontFamily else FrauncesFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 30.sp,
                            letterSpacing = 0.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("insights_avg_wpm_value")
                        )
                        Text(
                            text = stringResource(R.string.insights_wpm_unit),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Time Read + Words Processed Tiles
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricMiniTile(
                        icon = Icons.Rounded.Schedule,
                        label = stringResource(R.string.insights_metric_time),
                        value = formatInsightDuration(summary.totalTimeMs, isPersian, activeLocale),
                        accent = themeSpec.primary,
                        valueTag = "insights_total_time_value"
                    )
                    HeroMetricMiniTile(
                        icon = Icons.Rounded.AutoStories,
                        label = stringResource(R.string.insights_metric_words),
                        value = formatWordCount(summary.totalWordsProcessed, activeLocale),
                        accent = themeSpec.secondary,
                        valueTag = "insights_total_words_value"
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(themeSpec.innerSurface)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.insights_metric_speed),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        R.string.insights_sessions_volumes,
                        formatLocalizedNumber(summary.sessionCount, activeLocale),
                        formatLocalizedNumber(summary.activeBookCount, activeLocale)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = themeSpec.secondary
                )
            }
        }
    }
}

@Composable
private fun HeroMetricMiniTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    valueTag: String
) {
    val themeSpec = LocalAppThemeSpec.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = themeSpec.innerSurface,
        border = BorderStroke(1.dp, themeSpec.innerBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.20f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(valueTag)
                )
            }
        }
    }
}

@Composable
private fun ReadingModeSplitCard(
    summary: ReadingInsightsSummary,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    val totalMs = summary.totalTimeMs.coerceAtLeast(1L)
    val audioRatio = (summary.audioTimeMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val silentRatio = (1f - audioRatio).coerceIn(0f, 1f)

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        modifier = modifier.testTag("insights_mode_split_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.insights_mode_split_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Dual proportional capsule bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(themeSpec.innerSurface),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (audioRatio > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(audioRatio)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(themeSpec.primary)
                    )
                }
                if (silentRatio > 0.01f) {
                    Box(
                        modifier = Modifier
                            .weight(silentRatio)
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(themeSpec.tertiary)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ModeSplitColumn(
                    icon = Icons.Rounded.Headphones,
                    title = stringResource(R.string.insights_mode_voice),
                    durationText = formatInsightDuration(summary.audioTimeMs, isPersian, activeLocale),
                    wordsText = stringResource(
                        R.string.library_words_count,
                        formatWordCount(summary.audioWordsProcessed, activeLocale)
                    ),
                    accent = themeSpec.primary,
                    modifier = Modifier.weight(1f)
                )
                ModeSplitColumn(
                    icon = Icons.Rounded.MenuBook,
                    title = stringResource(R.string.insights_mode_silent),
                    durationText = formatInsightDuration(summary.silentTimeMs, isPersian, activeLocale),
                    wordsText = stringResource(
                        R.string.library_words_count,
                        formatWordCount(summary.silentWordsProcessed, activeLocale)
                    ),
                    accent = themeSpec.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ModeSplitColumn(
    icon: ImageVector,
    title: String,
    durationText: String,
    wordsText: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = themeSpec.innerSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.25f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = durationText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = wordsText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WeeklyReadingRhythmCard(
    dailyActivity: List<DailyReadingStat>,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current

    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        modifier = modifier.testTag("insights_weekly_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.insights_weekly_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val peakMs = dailyActivity.maxOfOrNull { it.durationMs } ?: 0L
                Text(
                    text = if (peakMs > 0L) {
                        stringResource(
                            R.string.insights_peak_prefix,
                            formatInsightDuration(peakMs, isPersian, activeLocale)
                        )
                    } else {
                        stringResource(R.string.insights_last_7_days)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = themeSpec.secondary
                )
            }

            if (dailyActivity.isNotEmpty()) {
                WeeklyReadingLineChart(
                    dailyActivity = dailyActivity,
                    chartHeight = 168.dp,
                    modifier = Modifier.testTag("insights_weekly_line_chart")
                )
            }
        }
    }
}

@Composable
private fun BookBreakdownCard(
    item: BookInsightSummary,
    onOpenBook: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    val bookAccent = parseHexColor(item.accentColorHex, themeSpec.primary)

    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        style = FrostedGlassDefaults.card(accentBorderTint = bookAccent),
        useLocalHaze = false,
        onClick = onOpenBook,
        modifier = modifier.testTag("insights_book_card_${item.bookId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(bookAccent)
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = bookAccent.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, bookAccent.copy(alpha = 0.42f))
                ) {
                    Text(
                        text = if (item.averageWpm > 0) {
                            stringResource(
                                R.string.insights_wpm_badge,
                                formatLocalizedNumber(item.averageWpm, activeLocale)
                            )
                        } else {
                            formatInsightDuration(item.totalTimeMs, isPersian, activeLocale)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val timeStr = formatInsightDuration(item.totalTimeMs, isPersian, activeLocale)
                val wordsStr = stringResource(
                    R.string.library_words_count,
                    formatWordCount(item.wordsProcessed, activeLocale)
                )
                Text(
                    text = "$timeStr • $wordsStr",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val readPercent = (item.progressFraction.coerceIn(0f, 1f) * 100).toInt()
                Text(
                    text = stringResource(
                        R.string.library_read_percent,
                        formatLocalizedNumber(readPercent, activeLocale)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = themeSpec.secondary
                )
            }

            LinearProgressIndicator(
                progress = { item.progressFraction.coerceIn(0f, 1f) },
                color = bookAccent,
                trackColor = themeSpec.innerSurface,
                strokeCap = StrokeCap.Round,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
            )
        }
    }
}

@Composable
private fun RecentSessionCard(
    session: ReadingSessionEntity,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    val dateFormat = remember(activeLocale) { SimpleDateFormat("MMM d • h:mm a", activeLocale) }
    val wpm = computeAverageWpm(session.durationMs, session.wordsProcessed)
    val accent = if (session.isAudioSession) themeSpec.primary else themeSpec.tertiary

    FrostedGlassSurface(
        shape = RoundedCornerShape(20.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        modifier = modifier.testTag("insights_session_card_${session.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 13.dp),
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
                    imageVector = if (session.isAudioSession) Icons.Rounded.Headphones else Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = session.bookTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = dateFormat.format(Date(session.endedAt)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = formatInsightDuration(session.durationMs, isPersian, activeLocale),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (wpm > 0) {
                        stringResource(
                            R.string.insights_session_words_wpm,
                            formatWordCount(session.wordsProcessed, activeLocale),
                            formatLocalizedNumber(wpm, activeLocale)
                        )
                    } else {
                        stringResource(
                            R.string.library_words_count,
                            formatWordCount(session.wordsProcessed, activeLocale)
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = themeSpec.secondary
                )
            }
        }
    }
}
