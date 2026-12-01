package com.example.ui.components

import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.network.TranscriptionHints
import com.example.network.TranscriptionLanguageHint
import com.example.network.TranscriptionStage
import com.example.service.TranscriptionEtaEstimator
import com.example.service.TranscriptionNotificationHelper
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.util.asString
import com.example.viewmodel.AttachAudioState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioSyncActionSheet(
    audioDurationMs: Long,
    wordCount: Int,
    hasAudio: Boolean = audioDurationMs > 0L,
    syncOffsetMs: Long = 0L,
    attachState: AttachAudioState,
    pendingNewAudioUri: Uri?,
    onPickNewAudio: () -> Unit,
    onClearPendingNewAudio: () -> Unit,
    onAdjustSyncOffsetMs: (Long) -> Unit = {},
    onResetSyncOffsetMs: () -> Unit = {},
    onResyncText: (Uri?) -> Unit,
    onRetranscribeAudio: (Uri?, TranscriptionHints) -> Unit,
    onCancelSync: () -> Unit = {},
    onDismissError: () -> Unit,
    onOpenAiSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isRunning = attachState is AttachAudioState.Running

    var confirmRetranscribe by remember(pendingNewAudioUri) { mutableStateOf(false) }
    var languageHint by remember { mutableStateOf(TranscriptionLanguageHint.AUTO) }
    var customGlossary by remember { mutableStateOf("") }

    val pendingFileName = remember(pendingNewAudioUri) {
        pendingNewAudioUri?.let { uri ->
            runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (idx >= 0) cursor.getString(idx) else null
                        } else null
                    }
            }.getOrNull() ?: uri.lastPathSegment
        }
    }

    CadenceModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = activeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp, vertical = 6.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(activeSpec.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = activeSpec.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.audio_sync_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.audio_sync_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Current / Selected Audio Track Summary + Pick New File
            FrostedGlassSurface(
                shape = RoundedCornerShape(18.dp),
                style = FrostedGlassDefaults.card(
                    accentBorderTint = if (pendingNewAudioUri != null) {
                        activeSpec.secondary.copy(alpha = 0.55f)
                    } else {
                        null
                    }
                ),
                useLocalHaze = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AudioFile,
                            contentDescription = null,
                            tint = if (pendingNewAudioUri != null) activeSpec.secondary else activeSpec.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = if (pendingFileName != null) {
                                    stringResource(R.string.audio_sync_new_file_selected, pendingFileName)
                                } else {
                                    stringResource(R.string.audio_sync_current_source_title)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    R.string.audio_sync_current_source_meta,
                                    formatDurationMs(audioDurationMs, activeLocale),
                                    formatLocalizedNumber(wordCount, activeLocale)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickNewAudio,
                            enabled = !isRunning,
                            shape = CircleShape,
                            border = BorderStroke(1.dp, activeSpec.innerBorder),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("audio_sync_pick_file_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AudioFile,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.audio_sync_pick_new_file),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (pendingNewAudioUri != null) {
                            TextButton(
                                onClick = onClearPendingNewAudio,
                                enabled = !isRunning,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("audio_sync_use_current_button")
                            ) {
                                Text(stringResource(R.string.audio_sync_use_current))
                            }
                        }
                    }
                }
            }

            if (hasAudio) {
                val offsetBadgeText = formatSyncOffsetSeconds(syncOffsetMs, activeLocale)
                val decreaseCd = stringResource(R.string.sync_offset_decrease_cd)
                val increaseCd = stringResource(R.string.sync_offset_increase_cd)
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    style = FrostedGlassDefaults.card(
                        accentBorderTint = if (syncOffsetMs != 0L) activeSpec.primary.copy(alpha = 0.55f) else null
                    ),
                    useLocalHaze = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("audio_sync_offset_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = activeSpec.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.audio_sync_offset_card_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = offsetBadgeText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (syncOffsetMs != 0L) activeSpec.primary else activeSpec.secondary
                                )
                            }
                            if (syncOffsetMs != 0L) {
                                TextButton(
                                    onClick = onResetSyncOffsetMs,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("audio_sync_sheet_offset_reset")
                                ) {
                                    Text(stringResource(R.string.sync_offset_reset))
                                }
                            }
                        }

                        Text(
                            text = stringResource(R.string.audio_sync_offset_card_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val steps = listOf(
                                Triple(-500L, R.string.sync_offset_step_minus_half, "minus_500"),
                                Triple(-100L, R.string.sync_offset_step_minus_tenth, "minus_100"),
                                Triple(100L, R.string.sync_offset_step_plus_tenth, "plus_100"),
                                Triple(500L, R.string.sync_offset_step_plus_half, "plus_500")
                            )
                            steps.forEach { (delta, labelRes, tagSuffix) ->
                                OutlinedButton(
                                    onClick = { onAdjustSyncOffsetMs(delta) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (delta > 0L) activeSpec.primary.copy(alpha = 0.45f)
                                        else activeSpec.innerBorder
                                    ),
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("audio_sync_sheet_offset_$tagSuffix")
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Clip
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Live Progress State
            AnimatedVisibility(visible = attachState is AttachAudioState.Running) {
                val running = attachState as? AttachAudioState.Running
                if (running != null) {
                    val showChunkProgress =
                        (running.stage == TranscriptionStage.TRANSCRIBING ||
                            running.stage == TranscriptionStage.AUDITING) &&
                            running.totalChunks > 1
                    val stageText = when {
                        running.stage == TranscriptionStage.AUDITING && running.totalChunks > 1 -> stringResource(
                            R.string.import_status_auditing_progress,
                            formatLocalizedNumber(
                                (running.completedChunks + 1).coerceAtMost(running.totalChunks),
                                activeLocale
                            ),
                            formatLocalizedNumber(running.totalChunks, activeLocale)
                        )
                        running.stage == TranscriptionStage.AUDITING -> stringResource(R.string.import_status_auditing)
                        showChunkProgress -> stringResource(
                            R.string.import_status_transcribing_progress,
                            formatLocalizedNumber(
                                (running.completedChunks + 1).coerceAtMost(running.totalChunks),
                                activeLocale
                            ),
                            formatLocalizedNumber(running.totalChunks, activeLocale)
                        )
                        running.stage == TranscriptionStage.PREPARING -> stringResource(R.string.import_status_preparing)
                        running.stage == TranscriptionStage.UPLOADING -> stringResource(R.string.import_status_uploading)
                        running.stage == TranscriptionStage.TRANSCRIBING -> stringResource(R.string.import_status_transcribing)
                        else -> stringResource(R.string.import_status_saving)
                    }
                    val etaText = remember(
                        running.estimatedRemainingMs,
                        running.estimatedFinishTimeMs,
                        activeLocale
                    ) {
                        TranscriptionNotificationHelper.formatEstimatedFinishText(
                            localizedContext = context,
                            locale = activeLocale,
                            estimatedRemainingMs = running.estimatedRemainingMs,
                            estimatedFinishTimeMs = running.estimatedFinishTimeMs
                        )
                    }
                    val progressFraction = TranscriptionEtaEstimator.computeProgressFraction(
                        stage = running.stage,
                        completedChunks = running.completedChunks,
                        totalChunks = running.totalChunks,
                        isRetranscribeMode = running.isRetranscribeMode
                    )
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        style = FrostedGlassDefaults.card(accentBorderTint = activeSpec.primary.copy(alpha = 0.5f)),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_sync_progress_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = activeSpec.primary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = stageText,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (!etaText.isNullOrBlank()) {
                                        Text(
                                            text = etaText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = activeSpec.primary
                                        )
                                    }
                                }
                                if (running.stage != TranscriptionStage.SAVING) {
                                    TextButton(
                                        onClick = onCancelSync,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("audio_sync_cancel_button")
                                    ) {
                                        Text(
                                            text = stringResource(R.string.import_cancel_transcription),
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                            if (progressFraction != null) {
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = activeSpec.primary,
                                    trackColor = activeSpec.innerSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(
                                    color = activeSpec.primary,
                                    trackColor = activeSpec.innerSurface,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            Text(
                                text = stringResource(R.string.import_background_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Error State
            AnimatedVisibility(visible = attachState is AttachAudioState.Error) {
                val err = attachState as? AttachAudioState.Error
                if (err != null) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        style = FrostedGlassDefaults.errorCard(),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("audio_sync_error_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = err.message.asString(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissError,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.close)
                                    )
                                }
                            }
                            if (err.isMissingApiKey) {
                                TextButton(
                                    onClick = onOpenAiSettings,
                                    modifier = Modifier.testTag("audio_sync_configure_key_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(stringResource(R.string.ai_api_key_configure_cta))
                                }
                            }
                        }
                    }
                }
            }

            // Action 1: Re-sync Existing Text with Audio
            FrostedGlassSurface(
                shape = RoundedCornerShape(20.dp),
                style = FrostedGlassDefaults.card(accentBorderTint = activeSpec.primary.copy(alpha = 0.45f)),
                useLocalHaze = false,
                onClick = if (!isRunning) {
                    {
                        confirmRetranscribe = false
                        onResyncText(pendingNewAudioUri)
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("audio_sync_resync_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = activeSpec.primary.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = null,
                                tint = activeSpec.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = if (pendingNewAudioUri != null) {
                                stringResource(R.string.audio_sync_resync_new_title)
                            } else {
                                stringResource(R.string.audio_sync_resync_title)
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.audio_sync_resync_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Optional Language & Glossary Hints for Re-transcription
            AccuracyHintsCard(
                selectedLanguage = languageHint,
                customGlossary = customGlossary,
                enabled = !isRunning,
                onSelectLanguage = { languageHint = it },
                onGlossaryChanged = { customGlossary = it }
            )

            // Action 2: Re-transcribe from Audio (with inline confirmation)
            FrostedGlassSurface(
                shape = RoundedCornerShape(20.dp),
                style = FrostedGlassDefaults.card(accentBorderTint = activeSpec.secondary.copy(alpha = 0.42f)),
                useLocalHaze = false,
                onClick = if (!isRunning && !confirmRetranscribe) {
                    { confirmRetranscribe = true }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("audio_sync_retranscribe_button")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = activeSpec.secondary.copy(alpha = 0.16f),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = activeSpec.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = if (pendingNewAudioUri != null) {
                                    stringResource(R.string.audio_sync_retranscribe_new_title)
                                } else {
                                    stringResource(R.string.audio_sync_retranscribe_title)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.audio_sync_retranscribe_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    AnimatedVisibility(visible = confirmRetranscribe && !isRunning) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(activeSpec.innerSurface)
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.audio_sync_retranscribe_confirm_prompt),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = { confirmRetranscribe = false },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(stringResource(R.string.cancel))
                                }
                                Spacer(Modifier.width(6.dp))
                                FilledTonalButton(
                                    onClick = {
                                        confirmRetranscribe = false
                                        onRetranscribeAudio(
                                            pendingNewAudioUri,
                                            TranscriptionHints(
                                                languageHint = languageHint,
                                                customGlossary = customGlossary
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = activeSpec.secondary.copy(alpha = 0.22f),
                                        contentColor = activeSpec.secondary
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("audio_sync_confirm_retranscribe_button")
                                ) {
                                    Text(
                                        text = stringResource(R.string.audio_sync_retranscribe_confirm_cta),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
