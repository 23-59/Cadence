package com.example.ui.components

import android.speech.tts.Voice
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.SystemVoiceInfo
import com.example.audio.TtsCatalogState
import com.example.data.preferences.CustomVoiceProfile
import com.example.data.preferences.GeminiFlashTtsVoices
import com.example.data.preferences.GeminiTtsStyleOption
import com.example.data.preferences.GeminiTtsVoicePreset
import com.example.data.preferences.UserPreferences
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.util.asString
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpeechVoiceSheet(
    bookHasAudio: Boolean,
    isSpeechMode: Boolean,
    isPlaying: Boolean,
    isPersianText: Boolean,
    preferences: UserPreferences,
    catalogState: TtsCatalogState,
    isSpeakingPreview: Boolean,
    onRefreshCatalog: () -> Unit,
    onSetUseSpeechSynthesis: (Boolean) -> Unit,
    onToggleSpeechPlayback: () -> Unit,
    onSelectEngine: (String) -> Unit,
    onSelectSystemVoice: (String) -> Unit,
    onSetPitch: (Float) -> Unit,
    onSelectCustomVoice: (String) -> Unit,
    onSaveCustomVoice: (CustomVoiceProfile) -> Unit,
    onDeleteCustomVoice: (String) -> Unit,
    onPreviewVoice: (sampleText: String, enginePackage: String, voiceName: String, pitch: Float, speedMultiplier: Float) -> Unit,
    onStopPreview: () -> Unit,
    onDismiss: () -> Unit,
    showPlaybackControls: Boolean = true,
    isBuffering: Boolean = false,
    geminiPreviewingVoiceName: String? = null,
    onSelectUseGeminiTts: (Boolean) -> Unit = {},
    onSelectGeminiVoice: (String) -> Unit = {},
    onSelectGeminiStyle: (GeminiTtsStyleOption) -> Unit = {},
    onPreviewGeminiVoice: (sampleText: String, voiceName: String, style: GeminiTtsStyleOption) -> Unit = { _, _, _ -> },
    onOpenAiSettings: () -> Unit = {}
) {
    val activeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val samplePreviewText = stringResource(R.string.speech_preview_sample)

    var showCustomEditor by remember { mutableStateOf(false) }
    var editingProfileId by remember { mutableStateOf<String?>(null) }
    var draftName by remember { mutableStateOf("") }
    var draftBaseVoice by remember { mutableStateOf("") }
    var draftPitch by remember { mutableFloatStateOf(1.0f) }
    var draftSpeedMult by remember { mutableFloatStateOf(1.0f) }
    var voiceSearchQuery by remember { mutableStateOf("") }
    var activePreviewKey by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        onRefreshCatalog()
    }

    LaunchedEffect(isSpeakingPreview) {
        if (!isSpeakingPreview) {
            activePreviewKey = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            onStopPreview()
        }
    }

    fun openNewCustomVoiceEditor() {
        editingProfileId = null
        draftName = ""
        draftBaseVoice = preferences.activeCustomVoice?.baseVoiceName ?: preferences.ttsVoiceName
        draftPitch = preferences.ttsPitch
        draftSpeedMult = 1.0f
        showCustomEditor = true
    }

    fun openEditCustomVoiceEditor(profile: CustomVoiceProfile) {
        editingProfileId = profile.id
        draftName = profile.name
        draftBaseVoice = profile.baseVoiceName
        draftPitch = profile.pitch
        draftSpeedMult = profile.speedMultiplier
        showCustomEditor = true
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(activeSpec.primary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = null,
                        tint = activeSpec.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.speech_menu_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.speech_menu_sub),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefreshCatalog,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("speech_refresh_catalog")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.speech_refresh_cd),
                        tint = activeSpec.secondary
                    )
                }
            }

            // Voice Engine Switcher: Gemini 3.8 Flash TTS vs Device Voices
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.speech_mode_section_title),
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(activeSpec.innerSurface)
                        .border(1.dp, activeSpec.innerBorder, CircleShape)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SourceSegmentPill(
                        label = stringResource(R.string.speech_mode_gemini_ai),
                        selected = preferences.useGeminiTts,
                        accentColor = activeSpec.primary,
                        onClick = { onSelectUseGeminiTts(true) },
                        testTag = "speech_mode_gemini_ai",
                        modifier = Modifier.weight(1f)
                    )
                    SourceSegmentPill(
                        label = stringResource(R.string.speech_mode_system),
                        selected = !preferences.useGeminiTts,
                        accentColor = activeSpec.secondary,
                        onClick = { onSelectUseGeminiTts(false) },
                        testTag = "speech_mode_system",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!preferences.useGeminiTts && isPersianText && catalogState.isReady && !catalogState.isPersianSupported) {
                val warnColor = Color(0xFFF59E0B)
                FrostedGlassSurface(
                    shape = RoundedCornerShape(18.dp),
                    style = FrostedGlassDefaults.card(accentBorderTint = warnColor),
                    useLocalHaze = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("speech_persian_unavailable_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = warnColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.speech_persian_unavailable_default_msg),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            if (!preferences.useGeminiTts) {
                catalogState.errorMessage?.let { catalogErr ->
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        style = FrostedGlassDefaults.errorCard(),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("speech_catalog_error_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = catalogErr.asString(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Playback Source Switcher OR Direct Read-Aloud Trigger
            if (showPlaybackControls) {
            if (bookHasAudio) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.speech_source_section_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(activeSpec.innerSurface)
                            .border(1.dp, activeSpec.innerBorder, CircleShape)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SourceSegmentPill(
                            label = stringResource(R.string.speech_source_recorded),
                            selected = !isSpeechMode,
                            accentColor = activeSpec.primary,
                            onClick = { onSetUseSpeechSynthesis(false) },
                            testTag = "speech_source_audio_track",
                            modifier = Modifier.weight(1f)
                        )
                        SourceSegmentPill(
                            label = stringResource(R.string.speech_source_synthesis),
                            selected = isSpeechMode,
                            accentColor = activeSpec.secondary,
                            onClick = { onSetUseSpeechSynthesis(true) },
                            testTag = "speech_source_tts",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                LiquidGradientButtonBox(
                    onClick = onToggleSpeechPlayback,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("speech_sheet_play_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSpeechMode && isBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isSpeechMode && isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                when {
                                    isSpeechMode && isBuffering -> R.string.speech_gemini_buffering
                                    isSpeechMode && isPlaying -> R.string.speech_pause_action
                                    else -> R.string.speech_listen_action
                                }
                            ),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
            }

            if (preferences.useGeminiTts) {
                if (preferences.geminiApiKey.isBlank()) {
                    val warnColor = Color(0xFFF59E0B)
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(18.dp),
                        style = FrostedGlassDefaults.card(accentBorderTint = warnColor),
                        useLocalHaze = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("speech_gemini_key_missing_banner")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = warnColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.speech_gemini_key_required_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = stringResource(R.string.speech_gemini_key_required_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = CircleShape,
                                color = activeSpec.primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, activeSpec.primary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable(onClick = onOpenAiSettings)
                                    .testTag("speech_gemini_open_ai_settings")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = activeSpec.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.speech_gemini_open_ai_settings),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = activeSpec.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Gemini 3.8 Flash TTS Narration Style Chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.speech_gemini_style_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GeminiTtsStyleOption.entries.forEach { style ->
                            EngineChip(
                                label = style.localizedLabel(),
                                selected = preferences.geminiTtsStyle == style,
                                accentColor = activeSpec.secondary,
                                onClick = { onSelectGeminiStyle(style) },
                                testTag = "speech_gemini_style_${style.storageKey}"
                            )
                        }
                    }
                }

                // Gemini Studio Voice Cards
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.speech_gemini_voices_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    GeminiFlashTtsVoices.forEach { preset ->
                        val isSelected = preferences.geminiTtsVoiceName == preset.voiceName
                        val isPreviewing = isSpeakingPreview &&
                            (activePreviewKey == "gemini_${preset.voiceName}" ||
                                geminiPreviewingVoiceName == preset.voiceName)
                        SystemVoiceRowCard(
                            title = preset.voiceName,
                            subtitle = stringResource(
                                if (preset.isWarmTone) R.string.speech_gemini_voice_warm
                                else R.string.speech_gemini_voice_crisp
                            ),
                            badge = stringResource(R.string.speech_mode_gemini_ai),
                            selected = isSelected,
                            isPreviewing = isPreviewing,
                            onSelect = { onSelectGeminiVoice(preset.voiceName) },
                            onTogglePreview = {
                                if (isPreviewing) {
                                    onStopPreview()
                                    activePreviewKey = null
                                } else {
                                    activePreviewKey = "gemini_${preset.voiceName}"
                                    onPreviewGeminiVoice(
                                        samplePreviewText,
                                        preset.voiceName,
                                        preferences.geminiTtsStyle
                                    )
                                }
                            },
                            testTag = "speech_gemini_voice_${preset.voiceName}"
                        )
                    }
                }
            } else {
            // Speech Synthesis Engine Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.speech_engines_title),
                    style = MaterialTheme.typography.labelLarge
                )
                if (catalogState.engines.isEmpty() && !catalogState.isReady) {
                    Text(
                        text = stringResource(R.string.speech_no_engines),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        EngineChip(
                            label = stringResource(R.string.speech_engine_system_default),
                            selected = preferences.ttsEnginePackage.isBlank() && preferences.activeCustomVoice == null,
                            accentColor = activeSpec.primary,
                            onClick = { onSelectEngine("") },
                            testTag = "speech_engine_default"
                        )
                        catalogState.engines.forEach { engineInfo ->
                            val isSelected = preferences.ttsEnginePackage == engineInfo.packageName ||
                                (preferences.ttsEnginePackage.isBlank() && engineInfo.isDefault && catalogState.engines.size == 1)
                            EngineChip(
                                label = engineInfo.label,
                                selected = isSelected,
                                accentColor = activeSpec.primary,
                                onClick = { onSelectEngine(engineInfo.packageName) },
                                testTag = "speech_engine_${engineInfo.packageName}"
                            )
                        }
                    }
                }
            }

            // Custom User Voices Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.speech_custom_voices_title),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = CircleShape,
                        color = activeSpec.primary.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, activeSpec.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                if (showCustomEditor) {
                                    showCustomEditor = false
                                } else {
                                    openNewCustomVoiceEditor()
                                }
                            }
                            .testTag("speech_add_custom_voice")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (showCustomEditor) Icons.Rounded.Close else Icons.Rounded.Add,
                                contentDescription = null,
                                tint = activeSpec.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(
                                    if (showCustomEditor) R.string.cancel else R.string.speech_add_custom_voice
                                ),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = activeSpec.primary
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showCustomEditor) {
                    CustomVoiceEditorCard(
                        isEditing = editingProfileId != null,
                        draftName = draftName,
                        onNameChange = { draftName = it },
                        draftBaseVoice = draftBaseVoice,
                        onBaseVoiceChange = { draftBaseVoice = it },
                        draftPitch = draftPitch,
                        onPitchChange = { draftPitch = it },
                        draftSpeedMult = draftSpeedMult,
                        onSpeedMultChange = { draftSpeedMult = it },
                        availableVoices = catalogState.voices,
                        isPreviewPlaying = isSpeakingPreview && activePreviewKey == "draft",
                        onPreviewToggle = {
                            if (isSpeakingPreview && activePreviewKey == "draft") {
                                onStopPreview()
                                activePreviewKey = null
                            } else {
                                activePreviewKey = "draft"
                                onPreviewVoice(
                                    samplePreviewText,
                                    preferences.ttsEnginePackage,
                                    draftBaseVoice,
                                    draftPitch,
                                    draftSpeedMult
                                )
                            }
                        },
                        onSave = {
                            val cleaned = draftName.trim()
                            if (cleaned.isNotEmpty()) {
                                onSaveCustomVoice(
                                    CustomVoiceProfile(
                                        id = editingProfileId ?: UUID.randomUUID().toString(),
                                        name = cleaned,
                                        enginePackage = preferences.ttsEnginePackage,
                                        baseVoiceName = draftBaseVoice,
                                        pitch = draftPitch,
                                        speedMultiplier = draftSpeedMult
                                    )
                                )
                                showCustomEditor = false
                                editingProfileId = null
                            }
                        }
                    )
                }

                if (preferences.customVoices.isEmpty() && !showCustomEditor) {
                    FrostedGlassSurface(
                        shape = RoundedCornerShape(16.dp),
                        style = FrostedGlassDefaults.card(),
                        useLocalHaze = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.speech_custom_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        preferences.customVoices.forEach { profile ->
                            val isSelected = preferences.activeCustomVoiceId == profile.id
                            val previewKey = "custom_${profile.id}"
                            val isPreviewing = isSpeakingPreview && activePreviewKey == previewKey
                            val baseLabel = catalogState.voices
                                .firstOrNull { it.name == profile.baseVoiceName }
                                ?.localizedDisplayName(activeLocale)
                                ?: stringResource(R.string.speech_system_default_voice)

                            FrostedGlassSurface(
                                shape = RoundedCornerShape(18.dp),
                                style = FrostedGlassDefaults.card(
                                    accentBorderTint = if (isSelected) activeSpec.primary else null
                                ),
                                useLocalHaze = false,
                                onClick = { onSelectCustomVoice(profile.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_voice_card_${profile.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = stringResource(R.string.selected),
                                            tint = activeSpec.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = profile.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$baseLabel · ${formatMultiplier(profile.pitch, activeLocale)} · ${formatMultiplier(profile.speedMultiplier, activeLocale)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            if (isPreviewing) {
                                                onStopPreview()
                                                activePreviewKey = null
                                            } else {
                                                activePreviewKey = previewKey
                                                onPreviewVoice(
                                                    samplePreviewText,
                                                    profile.enginePackage.ifBlank { preferences.ttsEnginePackage },
                                                    profile.baseVoiceName,
                                                    profile.pitch,
                                                    profile.speedMultiplier
                                                )
                                            }
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = stringResource(
                                                if (isPreviewing) R.string.speech_stop_preview_button
                                                else R.string.speech_preview_button
                                            ),
                                            tint = activeSpec.secondary
                                        )
                                    }

                                    IconButton(
                                        onClick = { openEditCustomVoiceEditor(profile) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = stringResource(R.string.speech_edit_voice_cd),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { onDeleteCustomVoice(profile.id) },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.speech_delete_voice_cd),
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // System Voice Pitch Adjustment (when using a system voice)
            if (preferences.activeCustomVoice == null) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.speech_pitch_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = formatMultiplier(preferences.ttsPitch, activeLocale),
                            style = MaterialTheme.typography.labelMedium,
                            color = activeSpec.secondary
                        )
                    }
                    Slider(
                        value = preferences.ttsPitch,
                        onValueChange = onSetPitch,
                        valueRange = 0.6f..1.6f,
                        colors = SliderDefaults.colors(
                            thumbColor = activeSpec.secondary,
                            activeTrackColor = activeSpec.primary
                        ),
                        modifier = Modifier.testTag("speech_system_pitch_slider")
                    )
                }
            }

            // System Voices List
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.speech_system_voices_title),
                    style = MaterialTheme.typography.labelLarge
                )

                if (catalogState.voices.size > 6) {
                    OutlinedTextField(
                        value = voiceSearchQuery,
                        onValueChange = { voiceSearchQuery = it },
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.speech_search_voices_placeholder),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (voiceSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { voiceSearchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.close),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = activeSpec.primary,
                            unfocusedBorderColor = activeSpec.innerBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("speech_voice_search")
                    )
                }

                // System Default Voice option
                val isSystemDefaultSelected = preferences.activeCustomVoiceId == null &&
                    preferences.ttsVoiceName.isBlank()
                SystemVoiceRowCard(
                    title = stringResource(R.string.speech_system_default_voice),
                    subtitle = stringResource(R.string.speech_system_default_voice_sub),
                    badge = null,
                    selected = isSystemDefaultSelected,
                    isPreviewing = isSpeakingPreview && activePreviewKey == "sys_default",
                    onSelect = { onSelectSystemVoice("") },
                    onTogglePreview = {
                        if (isSpeakingPreview && activePreviewKey == "sys_default") {
                            onStopPreview()
                            activePreviewKey = null
                        } else {
                            activePreviewKey = "sys_default"
                            onPreviewVoice(
                                samplePreviewText,
                                preferences.ttsEnginePackage,
                                "",
                                preferences.ttsPitch,
                                1.0f
                            )
                        }
                    },
                    testTag = "speech_voice_default"
                )

                val hdLabel = stringResource(R.string.speech_voice_quality_hd)
                val highLabel = stringResource(R.string.speech_voice_quality_high)
                val filteredVoices = remember(catalogState.voices, voiceSearchQuery, activeLocale, hdLabel, highLabel) {
                    val q = voiceSearchQuery.trim()
                    if (q.isEmpty()) {
                        catalogState.voices
                    } else {
                        catalogState.voices.filter { voice ->
                            val localizedLocale = if (voice.localeTag.isNotBlank()) {
                                Locale.forLanguageTag(voice.localeTag).getDisplayName(activeLocale)
                            } else {
                                ""
                            }
                            voice.displayName.contains(q, ignoreCase = true) ||
                                localizedLocale.contains(q, ignoreCase = true) ||
                                voice.localeTag.contains(q, ignoreCase = true) ||
                                voice.name.contains(q, ignoreCase = true) ||
                                voice.shortCode.contains(q, ignoreCase = true) ||
                                hdLabel.contains(q, ignoreCase = true) && voice.quality >= Voice.QUALITY_VERY_HIGH ||
                                highLabel.contains(q, ignoreCase = true) && voice.quality >= Voice.QUALITY_HIGH
                        }
                    }
                }

                filteredVoices.forEach { voice ->
                    val selected = preferences.activeCustomVoiceId == null &&
                        preferences.ttsVoiceName == voice.name
                    val previewKey = "sys_${voice.name}"
                    val isPreviewing = isSpeakingPreview && activePreviewKey == previewKey
                    val badge = stringResource(
                        if (voice.isNetworkRequired) R.string.speech_voice_network
                        else R.string.speech_voice_offline
                    )

                    SystemVoiceRowCard(
                        title = voice.localizedDisplayName(activeLocale),
                        subtitle = voice.localizedLocaleLabel(activeLocale).ifBlank { voice.localeTag },
                        badge = badge,
                        selected = selected,
                        isPreviewing = isPreviewing,
                        onSelect = { onSelectSystemVoice(voice.name) },
                        onTogglePreview = {
                            if (isPreviewing) {
                                onStopPreview()
                                activePreviewKey = null
                            } else {
                                activePreviewKey = previewKey
                                onPreviewVoice(
                                    samplePreviewText,
                                    preferences.ttsEnginePackage,
                                    voice.name,
                                    preferences.ttsPitch,
                                    1.0f
                                )
                            }
                        },
                        testTag = "speech_voice_${voice.name}"
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun GeminiTtsStyleOption.localizedLabel(): String = when (this) {
    GeminiTtsStyleOption.NATURAL -> stringResource(R.string.speech_gemini_style_natural)
    GeminiTtsStyleOption.CALM -> stringResource(R.string.speech_gemini_style_calm)
    GeminiTtsStyleOption.EXPRESSIVE -> stringResource(R.string.speech_gemini_style_expressive)
    GeminiTtsStyleOption.STUDY -> stringResource(R.string.speech_gemini_style_study)
}

@Composable
private fun SourceSegmentPill(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val activeSpec = LocalAppThemeSpec.current
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (selected) accentColor.copy(alpha = 0.22f) else Color.Transparent)
            .then(
                if (selected) Modifier.border(1.dp, accentColor.copy(alpha = 0.65f), CircleShape)
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) activeSpec.textPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EngineChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val activeSpec = LocalAppThemeSpec.current
    Surface(
        shape = CircleShape,
        color = if (selected) accentColor.copy(alpha = 0.20f) else activeSpec.innerSurface,
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else activeSpec.innerBorder
        ),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CustomVoiceEditorCard(
    isEditing: Boolean,
    draftName: String,
    onNameChange: (String) -> Unit,
    draftBaseVoice: String,
    onBaseVoiceChange: (String) -> Unit,
    draftPitch: Float,
    onPitchChange: (Float) -> Unit,
    draftSpeedMult: Float,
    onSpeedMultChange: (Float) -> Unit,
    availableVoices: List<SystemVoiceInfo>,
    isPreviewPlaying: Boolean,
    onPreviewToggle: () -> Unit,
    onSave: () -> Unit
) {
    val activeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(20.dp),
        style = FrostedGlassDefaults.card(accentBorderTint = activeSpec.secondary),
        useLocalHaze = false,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_voice_editor_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(
                    if (isEditing) R.string.speech_edit_custom_voice else R.string.speech_add_custom_voice
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = activeSpec.secondary
            )

            OutlinedTextField(
                value = draftName,
                onValueChange = onNameChange,
                singleLine = true,
                label = { Text(stringResource(R.string.speech_custom_name_label)) },
                placeholder = { Text(stringResource(R.string.speech_custom_name_placeholder)) },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = activeSpec.primary,
                    unfocusedBorderColor = activeSpec.innerBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_voice_name_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.speech_custom_base_voice),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EngineChip(
                        label = stringResource(R.string.speech_engine_system_default),
                        selected = draftBaseVoice.isBlank(),
                        accentColor = activeSpec.secondary,
                        onClick = { onBaseVoiceChange("") },
                        testTag = "custom_base_voice_default"
                    )
                    availableVoices.take(24).forEach { voice ->
                        EngineChip(
                            label = voice.localizedDisplayName(activeLocale),
                            selected = draftBaseVoice == voice.name,
                            accentColor = activeSpec.secondary,
                            onClick = { onBaseVoiceChange(voice.name) },
                            testTag = "custom_base_voice_${voice.name}"
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.speech_pitch_label),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = formatMultiplier(draftPitch, activeLocale),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeSpec.secondary
                    )
                }
                Slider(
                    value = draftPitch,
                    onValueChange = onPitchChange,
                    valueRange = 0.6f..1.6f,
                    colors = SliderDefaults.colors(
                        thumbColor = activeSpec.secondary,
                        activeTrackColor = activeSpec.primary
                    ),
                    modifier = Modifier.testTag("custom_voice_pitch_slider")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.speech_pace_label),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Text(
                        text = formatMultiplier(draftSpeedMult, activeLocale),
                        style = MaterialTheme.typography.labelMedium,
                        color = activeSpec.secondary
                    )
                }
                Slider(
                    value = draftSpeedMult,
                    onValueChange = onSpeedMultChange,
                    valueRange = 0.7f..1.4f,
                    colors = SliderDefaults.colors(
                        thumbColor = activeSpec.secondary,
                        activeTrackColor = activeSpec.primary
                    ),
                    modifier = Modifier.testTag("custom_voice_pace_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = activeSpec.innerSurface,
                    border = BorderStroke(1.dp, activeSpec.innerBorder),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onPreviewToggle)
                        .testTag("custom_voice_preview_button")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isPreviewPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = activeSpec.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isPreviewPlaying) R.string.speech_stop_preview_button
                                else R.string.speech_preview_button
                            ),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                val canSave = draftName.isNotBlank()
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (canSave) activeSpec.primary else activeSpec.primary.copy(alpha = 0.35f),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = canSave, onClick = onSave)
                        .testTag("custom_voice_save_button")
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.speech_save_voice_button),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SystemVoiceRowCard(
    title: String,
    subtitle: String,
    badge: String?,
    selected: Boolean,
    isPreviewing: Boolean,
    onSelect: () -> Unit,
    onTogglePreview: () -> Unit,
    testTag: String
) {
    val activeSpec = LocalAppThemeSpec.current
    FrostedGlassSurface(
        shape = RoundedCornerShape(18.dp),
        style = FrostedGlassDefaults.card(
            accentBorderTint = if (selected) activeSpec.primary else null
        ),
        useLocalHaze = false,
        onClick = onSelect,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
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
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (selected) activeSpec.primary else activeSpec.innerSurface)
                    .border(
                        1.dp,
                        if (selected) activeSpec.primary else activeSpec.innerBorder,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.selected),
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badge != null) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(activeSpec.innerSurface)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = activeSpec.secondary
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onTogglePreview,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(
                        if (isPreviewing) R.string.speech_stop_preview_button
                        else R.string.speech_preview_button
                    ),
                    tint = activeSpec.secondary
                )
            }
        }
    }
}

@Composable
fun SystemVoiceInfo.localizedLocaleLabel(activeLocale: Locale): String {
    if (localeTag.isBlank()) return ""
    val parsed = Locale.forLanguageTag(localeTag)
    return parsed.getDisplayName(activeLocale).ifBlank { localeTag }
}

@Composable
fun SystemVoiceInfo.localizedDisplayName(activeLocale: Locale): String {
    val localeLabel = localizedLocaleLabel(activeLocale).ifBlank { displayName }
    val base = buildString {
        append(localeLabel)
        if (shortCode.isNotBlank()) {
            append(" · ")
            append(shortCode)
        }
    }
    val qualityLabel = when {
        quality >= Voice.QUALITY_VERY_HIGH -> stringResource(R.string.speech_voice_quality_hd)
        quality >= Voice.QUALITY_HIGH -> stringResource(R.string.speech_voice_quality_high)
        else -> ""
    }
    return if (qualityLabel.isNotBlank()) {
        stringResource(R.string.speech_voice_display_with_quality, base, qualityLabel)
    } else {
        base
    }
}

private fun formatMultiplier(value: Float, locale: Locale): String {
    val rounded = (value * 20f).roundToInt() / 20f
    return formatPlaybackSpeed(rounded, locale)
}
