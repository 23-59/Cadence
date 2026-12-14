package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.SyncAlt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.preferences.GeminiPipelineModels
import com.example.network.TranscriptionStage
import com.example.service.TranscriptionEtaEstimator
import com.example.service.TranscriptionNotificationHelper
import com.example.ui.components.AccuracyHintsCard
import com.example.ui.components.BookCoverArt
import com.example.ui.components.FrostedGlassDefaults
import com.example.ui.components.FrostedGlassSurface
import com.example.ui.components.GeminiAiSettingsSheet
import com.example.ui.components.LiquidGradientButtonBox
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatLocalizedNumber
import com.example.ui.components.frostedGlass
import com.example.ui.theme.AtelierCoverPalettes
import com.example.ui.theme.CoverPalette
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.ui.theme.LocalIsPersianLocale
import com.example.util.asString
import com.example.viewmodel.ImportFormState
import com.example.viewmodel.ImportMode
import com.example.viewmodel.ImportProcessState
import com.example.viewmodel.ImportUiState
import com.example.viewmodel.ImportViewModel
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ImportScreen(
    uiState: ImportUiState,
    hasMiniPlayer: Boolean,
    viewModel: ImportViewModel,
    onBookCreated: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val form = uiState.form
    val prefs = uiState.preferences
    val isBusy = form.processState is ImportProcessState.Running ||
        form.isCopyingAudio ||
        form.isExtractingPdf
    var showAiSettingsSheet by remember { mutableStateOf(false) }

    val bottomClearance by animateDpAsState(
        targetValue = if (hasMiniPlayer) 196.dp else 118.dp,
        label = "studio_bottom_clearance"
    )

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::onPdfFilePicked) }

    val txtPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::onTextFilePicked) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(viewModel::onAudioFilePicked) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(viewModel::onCustomCoverPicked) }

    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.submitPrimaryAction()
    }
    val onPrimarySubmitClick: () -> Unit = {
        val shouldCheckNotificationPermission = form.mode != ImportMode.PDF_TEXT &&
            form.pickedAudio != null &&
            (form.mode == ImportMode.AUTO_TRANSCRIBE || form.providedText.isNotBlank()) &&
            prefs.geminiApiKey.isNotBlank()
        if (shouldCheckNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.submitPrimaryAction()
        }
    }

    LaunchedEffect(form.processState) {
        val state = form.processState
        if (state is ImportProcessState.Success) {
            viewModel.consumeSuccess()
            onBookCreated(state.createdBookId)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = bottomClearance),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Completely Redesigned Create a Volume Studio Hero Card
            CreateVolumeHeroCard(
                form = form,
                enabled = !isBusy,
                onSelectMode = viewModel::selectMode
            )

            StudioAiEngineCard(
                geminiApiKeySet = prefs.geminiApiKey.isNotBlank(),
                mode = form.mode,
                enabled = !isBusy,
                onClick = { showAiSettingsSheet = true }
            )

            AnimatedVisibility(visible = form.mode != ImportMode.PDF_TEXT) {
                AudioGlassDropzoneCard(
                    form = form,
                    enabled = !isBusy,
                    onPickAudio = { audioPicker.launch(arrayOf("audio/*")) }
                )
            }

            AnimatedVisibility(visible = form.mode == ImportMode.AUTO_TRANSCRIBE) {
                AccuracyHintsCard(
                    selectedLanguage = form.languageHint,
                    customGlossary = form.customGlossary,
                    enabled = !isBusy,
                    onSelectLanguage = viewModel::updateLanguageHint,
                    onGlossaryChanged = viewModel::updateCustomGlossary
                )
            }

            AnimatedVisibility(visible = form.mode != ImportMode.AUTO_TRANSCRIBE) {
                ManuscriptGlassCard(
                    form = form,
                    enabled = !isBusy,
                    onPickPdf = { pdfPicker.launch(arrayOf("application/pdf")) },
                    onPickTxt = { txtPicker.launch(arrayOf("text/plain")) },
                    onTextChanged = viewModel::updateProvidedText,
                    onExtractScannedWithGemini = viewModel::extractScannedPdfWithGemini
                )
            }

            EditionGlassMetadataCard(
                form = form,
                enabled = !isBusy,
                onTitleChanged = viewModel::updateTitle,
                onAuthorChanged = viewModel::updateAuthor,
                onSelectPalette = viewModel::selectCoverPalette,
                onPickCoverPhoto = {
                    coverPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )

            val processState = form.processState
            if (processState is ImportProcessState.Running) {
                LiquidWaveProcessingCard(
                    stage = processState.stage,
                    completedChunks = processState.completedChunks,
                    totalChunks = processState.totalChunks,
                    isRetranscribeMode = processState.isRetranscribeMode,
                    estimatedRemainingMs = processState.estimatedRemainingMs,
                    estimatedFinishTimeMs = processState.estimatedFinishTimeMs,
                    onCancel = viewModel::cancelActiveTranscription
                )
            }

            if (processState is ImportProcessState.Error) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    style = FrostedGlassDefaults.errorCard(),
                    useLocalHaze = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_error_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = processState.message.asString(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (processState.isMissingApiKey) {
                            TextButton(
                                onClick = { showAiSettingsSheet = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("import_configure_api_key_button")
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

            val primaryLabel = when (form.mode) {
                ImportMode.PDF_TEXT -> stringResource(R.string.import_save_text_book)
                ImportMode.AUTO_TRANSCRIBE -> stringResource(R.string.import_start_transcribe)
                ImportMode.SYNC_PROVIDED_TEXT -> stringResource(R.string.import_start_align)
            }
            val primaryIcon = when (form.mode) {
                ImportMode.PDF_TEXT -> Icons.Rounded.Check
                ImportMode.AUTO_TRANSCRIBE -> Icons.Rounded.AutoAwesome
                ImportMode.SYNC_PROVIDED_TEXT -> Icons.Rounded.SyncAlt
            }

            LiquidGradientButtonBox(
                enabled = !isBusy,
                onClick = onPrimarySubmitClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("import_submit_button")
            ) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.import_working),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    } else {
                        Icon(
                            imageVector = primaryIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = primaryLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }

    if (showAiSettingsSheet) {
        val connectionTestState by viewModel.geminiConnectionTestState.collectAsStateWithLifecycle()
        GeminiAiSettingsSheet(
            currentApiKey = prefs.geminiApiKey,
            connectionTestState = connectionTestState,
            onSaveApiKey = viewModel::setGeminiApiKey,
            onTestConnection = viewModel::testGeminiConnection,
            onResetConnectionTest = viewModel::resetGeminiConnectionTest,
            onDismiss = { showAiSettingsSheet = false }
        )
    }
}

@Composable
private fun StudioAiEngineCard(
    geminiApiKeySet: Boolean,
    mode: ImportMode,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(22.dp),
        style = FrostedGlassDefaults.card(
            accentBorderTint = if (geminiApiKeySet) themeSpec.secondary else themeSpec.tertiary
        ),
        useLocalHaze = false,
        onClick = if (enabled) onClick else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("import_ai_settings_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(themeSpec.tertiary.copy(alpha = 0.20f))
                    .border(1.dp, themeSpec.tertiary.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = stringResource(R.string.ai_settings_button_cd),
                    tint = themeSpec.tertiary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.ai_settings_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val activePipelineEngine = when (mode) {
                    ImportMode.AUTO_TRANSCRIBE -> GeminiPipelineModels.TRANSCRIBE_PRIMARY
                    ImportMode.PDF_TEXT, ImportMode.SYNC_PROVIDED_TEXT -> GeminiPipelineModels.LATEST_FLASH_LITE
                }
                Text(
                    text = "$activePipelineEngine • ${stringResource(R.string.import_gemini_badge_auto)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Surface(
                shape = CircleShape,
                color = if (geminiApiKeySet) themeSpec.secondary.copy(alpha = 0.16f) else MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(
                    1.dp,
                    if (geminiApiKeySet) themeSpec.secondary.copy(alpha = 0.50f) else MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                )
            ) {
                Text(
                    text = stringResource(
                        if (geminiApiKeySet) R.string.ai_api_key_saved_badge
                        else R.string.ai_api_key_missing_badge
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (geminiApiKeySet) themeSpec.secondary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

private data class StudioWorkflowTile(
    val mode: ImportMode,
    val titleRes: Int,
    val tagRes: Int,
    val icon: ImageVector,
    val accent: Color
)

/**
 * Completely redesigned flagship "Create a Volume" frosted glass hero card.
 * Features:
 * - High-blur Haze frosted glass shell with mode-reactive glowing rim
 * - Animated generative harmonic light ribbons in the background canvas
 * - Asymmetric editorial header paired with a live 3D-tilted mini book-cover preview
 * - Sculpted 3-workflow glass bento mode tiles (Document, Transcribe, Align Audio)
 * - Live 3-step studio readiness pipeline tracker
 */
@Composable
private fun CreateVolumeHeroCard(
    form: ImportFormState,
    enabled: Boolean,
    onSelectMode: (ImportMode) -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val isPersian = LocalIsPersianLocale.current
    val activeLocale = LocalActiveLocale.current
    val activeAccentTarget = when (form.mode) {
        ImportMode.PDF_TEXT -> themeSpec.secondary
        ImportMode.AUTO_TRANSCRIBE -> themeSpec.primary
        ImportMode.SYNC_PROVIDED_TEXT -> themeSpec.tertiary
    }
    val activeAccent by animateColorAsState(
        targetValue = activeAccentTarget,
        animationSpec = tween(420),
        label = "studio_mode_accent"
    )

    val modeDescription = when (form.mode) {
        ImportMode.PDF_TEXT -> stringResource(R.string.import_desc_pdf)
        ImportMode.AUTO_TRANSCRIBE -> stringResource(R.string.import_desc_auto)
        ImportMode.SYNC_PROVIDED_TEXT -> stringResource(R.string.import_desc_sync)
    }

    val workflows = listOf(
        StudioWorkflowTile(
            mode = ImportMode.PDF_TEXT,
            titleRes = R.string.import_mode_pdf_text,
            tagRes = R.string.import_tag_pdf,
            icon = Icons.Rounded.Description,
            accent = themeSpec.secondary
        ),
        StudioWorkflowTile(
            mode = ImportMode.AUTO_TRANSCRIBE,
            titleRes = R.string.import_mode_auto,
            tagRes = R.string.import_tag_auto,
            icon = Icons.Rounded.GraphicEq,
            accent = themeSpec.primary
        ),
        StudioWorkflowTile(
            mode = ImportMode.SYNC_PROVIDED_TEXT,
            titleRes = R.string.import_mode_align,
            tagRes = R.string.import_tag_sync,
            icon = Icons.Rounded.SyncAlt,
            accent = themeSpec.tertiary
        )
    )

    val hasSourceReady = when (form.mode) {
        ImportMode.PDF_TEXT -> form.providedText.isNotBlank() || form.pickedPdf != null
        ImportMode.AUTO_TRANSCRIBE -> form.pickedAudio != null
        ImportMode.SYNC_PROVIDED_TEXT -> form.pickedAudio != null && form.providedText.isNotBlank()
    }
    val hasEditionReady = form.title.isNotBlank() || form.customCoverPath != null
    val isReadyToBind = hasSourceReady

    val targetWaveOffset = when (form.mode) {
        ImportMode.PDF_TEXT -> 0.4f
        ImportMode.AUTO_TRANSCRIBE -> 1.8f
        ImportMode.SYNC_PROVIDED_TEXT -> 3.2f
    }
    val wavePhase by animateFloatAsState(
        targetValue = targetWaveOffset,
        animationSpec = tween(durationMillis = 480),
        label = "create_volume_wave_phase"
    )
    val pulseAlpha = 0.90f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .frostedGlass(
                shape = RoundedCornerShape(32.dp),
                style = FrostedGlassDefaults.elevatedCard(accentBorderTint = activeAccent),
                useLocalHaze = false
            )
            .testTag("create_volume_hero_card")
    ) {
        // Living Harmonic Light Ribbon Backdrop inside the glass stage
        Canvas(
            modifier = Modifier
                .matchParentSize()
        ) {
            val w = size.width
            val h = size.height

            // Top-right warm halo behind the live 3D book preview
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        activeAccent.copy(alpha = 0.30f),
                        themeSpec.meshOrb2.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.84f, h * 0.24f),
                    radius = w * 0.56f
                ),
                radius = w * 0.56f,
                center = Offset(w * 0.84f, h * 0.24f)
            )

            // Twin gentle luminous wave ribbons sweeping behind the editorial header
            val path1 = Path()
            val path2 = Path()
            val steps = 36
            val baseY1 = h * 0.42f
            val baseY2 = h * 0.49f
            for (i in 0..steps) {
                val frac = i.toFloat() / steps.toFloat()
                val x = w * frac
                val y1 = baseY1 + sin(frac * 5.2f + wavePhase) * 14.dp.toPx()
                val y2 = baseY2 + sin(frac * 4.4f - wavePhase * 0.8f + 1.2f) * 11.dp.toPx()
                if (i == 0) {
                    path1.moveTo(x, y1)
                    path2.moveTo(x, y2)
                } else {
                    path1.lineTo(x, y1)
                    path2.lineTo(x, y2)
                }
            }
            drawPath(
                path = path1,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        activeAccent.copy(alpha = 0.28f),
                        themeSpec.meshOrb3.copy(alpha = 0.22f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = path2,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        themeSpec.meshOrb4.copy(alpha = 0.22f),
                        activeAccent.copy(alpha = 0.18f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Top Asymmetric Editorial Stage + Live Mini 3D Book Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Pulsing Gemini Live Studio Pill
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(themeSpec.innerSurface)
                            .border(1.dp, activeAccent.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(activeAccent.copy(alpha = pulseAlpha))
                        )
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = activeAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.import_studio_badge),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = if (isPersian) 0.sp else 1.1.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = stringResource(R.string.import_title),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Text(
                        text = modeDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Live 3D-Tilted Edition Cover Preview
                Box(
                    modifier = Modifier
                        .padding(top = 6.dp, end = 2.dp),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    Box(
                        modifier = Modifier
                            .graphicsLayer {
                                rotationZ = 4.5f
                                shadowElevation = 16f
                            }
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = 1.2.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        Color.White.copy(alpha = 0.58f),
                                        activeAccent.copy(alpha = 0.30f)
                                    )
                                ),
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        BookCoverArt(
                            title = form.title.ifBlank { stringResource(R.string.import_default_new_volume) },
                            author = form.author.ifBlank { stringResource(R.string.import_default_author) },
                            coverDrawableName = null,
                            customCoverPath = form.customCoverPath,
                            accentColorHex = form.selectedPalette.primaryHex,
                            secondaryColorHex = form.selectedPalette.secondaryHex,
                            showTextOverlay = true,
                            modifier = Modifier
                                .width(76.dp)
                                .height(104.dp)
                        )
                    }

                    // Live Attachment Status Micro-Badge
                    val badgeIcon = when {
                        form.pickedAudio != null -> Icons.Rounded.Headphones
                        form.pickedPdf != null -> Icons.Rounded.PictureAsPdf
                        else -> Icons.Rounded.AutoAwesome
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(listOf(themeSpec.meshOrb2, activeAccent))
                            )
                            .border(1.5.dp, themeSpec.baseDark, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = badgeIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Sculpted 3-Workflow Bento Selector Tiles inside the Hero Card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                workflows.forEach { tile ->
                    val selected = form.mode == tile.mode
                    val tileScale by animateFloatAsState(
                        targetValue = if (selected) 1.02f else 0.98f,
                        animationSpec = spring(
                            dampingRatio = 0.68f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "workflow_tile_scale"
                    )
                    val tileFill = if (selected) {
                        Brush.verticalGradient(
                            colors = listOf(
                                tile.accent.copy(alpha = 0.24f),
                                tile.accent.copy(alpha = 0.10f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                themeSpec.innerSurface,
                                themeSpec.innerSurface.copy(alpha = themeSpec.innerSurface.alpha * 0.6f)
                            )
                        )
                    }
                    val tileBorder = if (selected) {
                        Brush.verticalGradient(
                            colors = listOf(
                                tile.accent.copy(alpha = 0.88f),
                                tile.accent.copy(alpha = 0.28f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                themeSpec.innerBorder,
                                themeSpec.dividerColor
                            )
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .scale(tileScale)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .background(tileFill, RoundedCornerShape(20.dp))
                            .border(
                                width = if (selected) 1.4.dp else 1.dp,
                                brush = tileBorder,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .clickable(enabled = enabled, role = Role.Tab) {
                                onSelectMode(tile.mode)
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                            .testTag("import_mode_${tile.mode.name.lowercase()}"),
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (selected) tile.accent.copy(alpha = 0.28f)
                                        else themeSpec.innerSurface
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) tile.accent.copy(alpha = 0.65f)
                                        else themeSpec.innerBorder,
                                        RoundedCornerShape(10.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = tile.icon,
                                    contentDescription = null,
                                    tint = if (selected) MaterialTheme.colorScheme.onSurface else tile.accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }

                            if (selected) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(tile.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(tile.titleRes),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(tile.tagRes),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = if (selected) tile.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Live 3-Step Studio Readiness Pipeline Rail
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(themeSpec.innerSurface)
                    .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                PipelineStepPill(
                    stepNumber = formatLocalizedNumber(1, activeLocale),
                    label = stringResource(R.string.import_step_source),
                    completed = hasSourceReady,
                    accent = activeAccent
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .height(1.dp)
                        .background(
                            if (hasSourceReady) activeAccent.copy(alpha = 0.55f)
                            else themeSpec.dividerColor
                        )
                )
                PipelineStepPill(
                    stepNumber = formatLocalizedNumber(2, activeLocale),
                    label = stringResource(R.string.import_step_edition),
                    completed = hasEditionReady,
                    accent = activeAccent
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp)
                        .height(1.dp)
                        .background(
                            if (isReadyToBind) activeAccent.copy(alpha = 0.55f)
                            else themeSpec.dividerColor
                        )
                )
                PipelineStepPill(
                    stepNumber = formatLocalizedNumber(3, activeLocale),
                    label = stringResource(R.string.import_step_bind),
                    completed = isReadyToBind,
                    accent = activeAccent
                )
            }
        }
    }
}

@Composable
private fun PipelineStepPill(
    stepNumber: String,
    label: String,
    completed: Boolean,
    accent: Color
) {
    val themeSpec = LocalAppThemeSpec.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(CircleShape)
                .background(
                    if (completed) accent else themeSpec.innerSurface
                )
                .border(
                    1.dp,
                    if (completed) accent else themeSpec.innerBorder,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (completed) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp)
                )
            } else {
                Text(
                    text = stepNumber,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (completed) FontWeight.SemiBold else FontWeight.Normal,
            color = if (completed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AudioGlassDropzoneCard(
    form: ImportFormState,
    enabled: Boolean,
    onPickAudio: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val audio = form.pickedAudio
    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.card(
            accentBorderTint = if (audio != null) themeSpec.primary else null
        ),
        useLocalHaze = false,
        onClick = if (enabled) onPickAudio else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("import_pick_audio_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(themeSpec.primary.copy(alpha = 0.22f))
                    .border(1.dp, themeSpec.primary.copy(alpha = 0.48f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (form.isCopyingAudio) {
                    CircularProgressIndicator(
                        color = themeSpec.primary,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(24.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = stringResource(R.string.import_pick_audio),
                        tint = themeSpec.primary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (audio != null) {
                    Text(
                        text = audio.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val activeLocale = LocalActiveLocale.current
                    val isPersianLocale = LocalIsPersianLocale.current
                    Text(
                        text = "${formatDurationMs(audio.durationMs, activeLocale)} • ${formatFileSize(audio.sizeBytes, isPersianLocale, activeLocale)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = themeSpec.secondary
                    )
                } else {
                    Text(
                        text = stringResource(R.string.import_pick_audio),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.import_audio_formats),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (audio != null) {
                Surface(
                    shape = CircleShape,
                    color = themeSpec.innerSurface
                ) {
                    Text(
                        text = stringResource(R.string.import_change_audio),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ManuscriptGlassCard(
    form: ImportFormState,
    enabled: Boolean,
    onPickPdf: () -> Unit,
    onPickTxt: () -> Unit,
    onTextChanged: (String) -> Unit,
    onExtractScannedWithGemini: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        modifier = Modifier.fillMaxWidth()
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
                    text = stringResource(R.string.import_text_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (form.wordCountEstimate > 0) {
                    Surface(
                        shape = CircleShape,
                        color = themeSpec.secondary.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.library_words_count,
                                formatLocalizedNumber(form.wordCountEstimate, activeLocale)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = themeSpec.secondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPickPdf,
                    enabled = enabled,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, themeSpec.secondary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_pick_pdf_button")
                ) {
                    if (form.isExtractingPdf) {
                        CircularProgressIndicator(
                            color = themeSpec.secondary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.import_pick_pdf),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                OutlinedButton(
                    onClick = onPickTxt,
                    enabled = enabled,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, themeSpec.innerBorder),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("import_pick_txt_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = themeSpec.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.import_pick_txt),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            form.pickedPdf?.let { pdf ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = themeSpec.innerSurface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = themeSpec.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.import_pdf_pages,
                                pdf.displayName,
                                formatLocalizedNumber(pdf.pageCount, activeLocale)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (form.scannedPdfNeedsOcr) {
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.tertiary),
                    useLocalHaze = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scanned_pdf_banner")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = themeSpec.tertiary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.import_scanned_pdf_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = stringResource(R.string.import_scanned_pdf_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LiquidGradientButtonBox(
                            enabled = enabled,
                            onClick = onExtractScannedWithGemini,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("extract_scanned_pdf_gemini_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = stringResource(R.string.import_scanned_pdf_action),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = form.providedText,
                onValueChange = onTextChanged,
                enabled = enabled,
                textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                placeholder = {
                    Text(
                        text = stringResource(R.string.import_text_placeholder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                minLines = 5,
                maxLines = 10,
                shape = RoundedCornerShape(18.dp),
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
                    .testTag("import_text_input")
            )
        }
    }
}

@Composable
private fun EditionGlassMetadataCard(
    form: ImportFormState,
    enabled: Boolean,
    onTitleChanged: (String) -> Unit,
    onAuthorChanged: (String) -> Unit,
    onSelectPalette: (CoverPalette) -> Unit,
    onPickCoverPhoto: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(26.dp),
        style = FrostedGlassDefaults.card(),
        useLocalHaze = false,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookCoverArt(
                    title = form.title.ifBlank { stringResource(R.string.import_default_untitled) },
                    author = form.author.ifBlank { stringResource(R.string.import_default_edition) },
                    coverDrawableName = null,
                    customCoverPath = form.customCoverPath,
                    accentColorHex = form.selectedPalette.primaryHex,
                    secondaryColorHex = form.selectedPalette.secondaryHex,
                    showTextOverlay = true,
                    modifier = Modifier
                        .width(72.dp)
                        .height(100.dp)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = form.title,
                        onValueChange = onTitleChanged,
                        enabled = enabled,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                        label = { Text(stringResource(R.string.import_book_title_label)) },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeSpec.primary,
                            unfocusedBorderColor = themeSpec.innerBorder,
                            focusedContainerColor = themeSpec.innerSurface,
                            unfocusedContainerColor = themeSpec.innerSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_title_input")
                    )

                    OutlinedTextField(
                        value = form.author,
                        onValueChange = onAuthorChanged,
                        enabled = enabled,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                        label = { Text(stringResource(R.string.import_author_label)) },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = themeSpec.primary,
                            unfocusedBorderColor = themeSpec.innerBorder,
                            focusedContainerColor = themeSpec.innerSurface,
                            unfocusedContainerColor = themeSpec.innerSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("import_author_input")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.import_cover_style),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = onPickCoverPhoto,
                    enabled = enabled,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, themeSpec.innerBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("import_pick_cover_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        tint = themeSpec.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.import_pick_cover),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AtelierCoverPalettes) { palette ->
                    val selected = form.customCoverPath == null &&
                        form.selectedPalette.name == palette.name
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(palette.primaryColor, palette.secondaryColor)
                                )
                            )
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) themeSpec.textPrimary else themeSpec.innerBorder,
                                shape = CircleShape
                            )
                            .clickable(enabled = enabled) { onSelectPalette(palette) }
                            .testTag("cover_palette_${palette.name.lowercase().replace(' ', '_')}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = stringResource(palette.nameRes),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidWaveProcessingCard(
    stage: TranscriptionStage,
    completedChunks: Int = 0,
    totalChunks: Int = 0,
    isRetranscribeMode: Boolean = true,
    estimatedRemainingMs: Long? = null,
    estimatedFinishTimeMs: Long? = null,
    onCancel: () -> Unit = {}
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val context = LocalContext.current
    val showChunkProgress = (stage == TranscriptionStage.TRANSCRIBING || stage == TranscriptionStage.AUDITING) && totalChunks > 1
    val label = when {
        stage == TranscriptionStage.AUDITING && totalChunks > 1 -> stringResource(
            R.string.import_status_auditing_progress,
            formatLocalizedNumber((completedChunks + 1).coerceAtMost(totalChunks), activeLocale),
            formatLocalizedNumber(totalChunks, activeLocale)
        )
        stage == TranscriptionStage.AUDITING -> stringResource(R.string.import_status_auditing)
        showChunkProgress -> stringResource(
            R.string.import_status_transcribing_progress,
            formatLocalizedNumber((completedChunks + 1).coerceAtMost(totalChunks), activeLocale),
            formatLocalizedNumber(totalChunks, activeLocale)
        )
        stage == TranscriptionStage.PREPARING -> stringResource(R.string.import_status_preparing)
        stage == TranscriptionStage.UPLOADING -> stringResource(R.string.import_status_uploading)
        stage == TranscriptionStage.TRANSCRIBING -> stringResource(R.string.import_status_transcribing)
        else -> stringResource(R.string.import_status_saving)
    }
    val etaText = remember(estimatedRemainingMs, estimatedFinishTimeMs, activeLocale) {
        TranscriptionNotificationHelper.formatEstimatedFinishText(
            localizedContext = context,
            locale = activeLocale,
            estimatedRemainingMs = estimatedRemainingMs,
            estimatedFinishTimeMs = estimatedFinishTimeMs
        )
    }
    val progressFraction = TranscriptionEtaEstimator.computeProgressFraction(
        stage = stage,
        completedChunks = completedChunks,
        totalChunks = totalChunks,
        isRetranscribeMode = isRetranscribeMode
    )

    val infiniteTransition = rememberInfiniteTransition(label = "liquid_studio_wave")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    FrostedGlassSurface(
        shape = RoundedCornerShape(24.dp),
        style = FrostedGlassDefaults.elevatedCard(accentBorderTint = themeSpec.tertiary),
        useLocalHaze = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("import_progress_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .width(56.dp)
                        .height(34.dp)
                ) {
                    val barCount = 7
                    val gap = 4.dp.toPx()
                    val barWidth = (size.width - gap * (barCount - 1)) / barCount
                    val brush = Brush.verticalGradient(
                        listOf(themeSpec.secondary, themeSpec.primary, themeSpec.meshOrb2)
                    )
                    for (i in 0 until barCount) {
                        val norm = (sin(phase + i * 0.72f) + 1f) / 2f
                        val h = size.height * (0.25f + 0.75f * norm)
                        val top = (size.height - h) / 2f
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(i * (barWidth + gap), top),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!etaText.isNullOrBlank()) {
                        Text(
                            text = etaText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = themeSpec.primary
                        )
                    }
                    val pipelineModelId = if (isRetranscribeMode) {
                        GeminiPipelineModels.TRANSCRIBE_PRIMARY
                    } else {
                        GeminiPipelineModels.LATEST_FLASH_LITE
                    }
                    Text(
                        text = stringResource(R.string.import_gemini_engine_footer, pipelineModelId),
                        style = MaterialTheme.typography.labelSmall,
                        color = themeSpec.secondary
                    )
                }

                if (stage != TranscriptionStage.SAVING) {
                    TextButton(
                        onClick = onCancel,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("import_cancel_transcription_button")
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                )
            } else {
                LinearProgressIndicator(
                    color = themeSpec.primary,
                    trackColor = themeSpec.innerSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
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
