package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.example.data.preferences.GeminiModelOption
import com.example.data.preferences.GeminiPipelineModels
import com.example.network.GeminiConnectionTestState
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppThemeSpec
import com.example.util.asString
import com.example.ui.theme.LocalIsDarkTheme
import com.example.ui.theme.LocalIsPersianLocale
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun GeminiModelOption.localizedShortName(): String = when (this) {
    GeminiModelOption.GEMINI_2_5_FLASH -> stringResource(R.string.ai_model_flash_2_5_short)
    GeminiModelOption.GEMINI_2_5_FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_2_5_short)
    GeminiModelOption.GEMINI_2_5_PRO -> stringResource(R.string.ai_model_pro_2_5_short)
    GeminiModelOption.GEMINI_2_0_FLASH -> stringResource(R.string.ai_model_flash_2_0_short)
    GeminiModelOption.HYDROGEN -> stringResource(R.string.ai_model_hydrogen_short)
    GeminiModelOption.FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_short)
}

@Composable
fun GeminiModelOption.localizedDisplayName(): String = when (this) {
    GeminiModelOption.GEMINI_2_5_FLASH -> stringResource(R.string.ai_model_flash_2_5_name)
    GeminiModelOption.GEMINI_2_5_FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_2_5_name)
    GeminiModelOption.GEMINI_2_5_PRO -> stringResource(R.string.ai_model_pro_2_5_name)
    GeminiModelOption.GEMINI_2_0_FLASH -> stringResource(R.string.ai_model_flash_2_0_name)
    GeminiModelOption.HYDROGEN -> stringResource(R.string.ai_model_hydrogen_name)
    GeminiModelOption.FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_name)
}

@Composable
fun GeminiModelOption.localizedDescription(): String = when (this) {
    GeminiModelOption.GEMINI_2_5_FLASH -> stringResource(R.string.ai_model_flash_2_5_desc)
    GeminiModelOption.GEMINI_2_5_FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_2_5_desc)
    GeminiModelOption.GEMINI_2_5_PRO -> stringResource(R.string.ai_model_pro_2_5_desc)
    GeminiModelOption.GEMINI_2_0_FLASH -> stringResource(R.string.ai_model_flash_2_0_desc)
    GeminiModelOption.HYDROGEN -> stringResource(R.string.ai_model_hydrogen_desc)
    GeminiModelOption.FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_desc)
}

@Composable
fun GeminiModelOption.localizedTierLabel(): String = when (this) {
    GeminiModelOption.GEMINI_2_5_FLASH -> stringResource(R.string.ai_model_flash_2_5_tier)
    GeminiModelOption.GEMINI_2_5_FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_2_5_tier)
    GeminiModelOption.GEMINI_2_5_PRO -> stringResource(R.string.ai_model_pro_2_5_tier)
    GeminiModelOption.GEMINI_2_0_FLASH -> stringResource(R.string.ai_model_flash_2_0_tier)
    GeminiModelOption.HYDROGEN -> stringResource(R.string.ai_model_hydrogen_tier)
    GeminiModelOption.FLASH_LITE -> stringResource(R.string.ai_model_flash_lite_tier)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiAiSettingsSheet(
    currentApiKey: String,
    currentModel: GeminiModelOption,
    connectionTestState: GeminiConnectionTestState = GeminiConnectionTestState.Idle,
    onSaveApiKey: (String) -> Unit,
    onSelectModel: (GeminiModelOption) -> Unit,
    onTestConnection: (String, GeminiModelOption) -> Unit = { _, _ -> },
    onResetConnectionTest: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val themeSpec = LocalAppThemeSpec.current
    val isDark = LocalIsDarkTheme.current
    val isPersian = LocalIsPersianLocale.current
    val clipboardManager = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var keyInput by remember(currentApiKey) { mutableStateOf(currentApiKey) }
    var showKey by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    val savedToast = stringResource(R.string.ai_api_key_saved_toast)
    val clearedToast = stringResource(R.string.ai_api_key_cleared_toast)
    val isKeySaved = currentApiKey.isNotBlank()
    val maskedSavedKey = remember(currentApiKey) { formatMaskedGeminiKey(currentApiKey) }

    val wavePhase = 0.65f
    val pulseAlpha = 0.92f

    CadenceModalBottomSheet(
        onDismissRequest = {
            onResetConnectionTest()
            onDismiss()
        },
        sheetState = sheetState,
        dragHandle = null,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = themeSpec.sheetBg,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Sculpted Frosted Sheet Handle
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(42.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(themeSpec.innerBorder)
                )
            }

            // 1. Atmospheric Luminous Hero Stage
            FrostedGlassSurface(
                shape = RoundedCornerShape(26.dp),
                style = FrostedGlassDefaults.elevatedCard(
                    isDark = isDark,
                    accentBorderTint = if (isKeySaved) themeSpec.secondary else themeSpec.primary
                ),
                useLocalHaze = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val w = size.width
                        val h = size.height
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    (if (isKeySaved) themeSpec.secondary else themeSpec.primary).copy(alpha = 0.24f),
                                    themeSpec.meshOrb2.copy(alpha = 0.08f),
                                    Color.Transparent
                                ),
                                center = Offset(w * 0.14f, h * 0.20f),
                                radius = w * 0.56f
                            ),
                            radius = w * 0.56f,
                            center = Offset(w * 0.14f, h * 0.20f)
                        )
                        val wavePath = Path()
                        val steps = 32
                        val baseY = h * 0.62f
                        for (i in 0..steps) {
                            val frac = i.toFloat() / steps.toFloat()
                            val x = w * frac
                            val y = baseY + sin(frac * 4.6f + wavePhase) * 9.dp.toPx()
                            if (i == 0) wavePath.moveTo(x, y) else wavePath.lineTo(x, y)
                        }
                        drawPath(
                            path = wavePath,
                            brush = Brush.horizontalGradient(
                                listOf(
                                    Color.Transparent,
                                    themeSpec.primary.copy(alpha = 0.24f),
                                    themeSpec.secondary.copy(alpha = 0.24f),
                                    Color.Transparent
                                )
                            ),
                            style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Dual-Layer Sculpted Medallion
                            Box(modifier = Modifier.size(48.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(15.dp))
                                        .background(
                                            Brush.linearGradient(
                                                listOf(themeSpec.meshOrb2, themeSpec.primary, themeSpec.secondary)
                                            )
                                        )
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.45f),
                                            RoundedCornerShape(15.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(themeSpec.sheetBg)
                                        .border(1.dp, themeSpec.innerBorder, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = if (isKeySaved) themeSpec.secondary else themeSpec.tertiary,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.ai_settings_overline),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        letterSpacing = if (isPersian) 0.sp else 1.2.sp
                                    ),
                                    color = themeSpec.secondary
                                )
                                Text(
                                    text = stringResource(R.string.ai_settings_title),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.ai_settings_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            IconButton(
                                onClick = {
                                    onResetConnectionTest()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .size(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .background(themeSpec.innerSurface)
                                    .border(1.dp, themeSpec.innerBorder, CircleShape)
                                    .testTag("gemini_ai_settings_close")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.close),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        // Live Armed Engine Telemetry Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(15.dp))
                                .background(themeSpec.innerSurface)
                                .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(15.dp))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val statusColor = if (isKeySaved) themeSpec.secondary else MaterialTheme.colorScheme.error
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = pulseAlpha))
                            )
                            Text(
                                text = if (isKeySaved) {
                                    stringResource(R.string.ai_api_key_active_masked, maskedSavedKey)
                                } else {
                                    stringResource(R.string.ai_api_key_unconfigured_hint)
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = CircleShape,
                                color = themeSpec.primary.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, themeSpec.primary.copy(alpha = 0.42f))
                            ) {
                                Text(
                                    text = currentModel.localizedShortName(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = themeSpec.primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Sculpted Manual Key Vault Card
            FrostedGlassSurface(
                shape = RoundedCornerShape(24.dp),
                style = FrostedGlassDefaults.card(isDark = isDark),
                useLocalHaze = false,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = themeSpec.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.ai_api_key_label),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Quick 1-Tap Paste from Clipboard Pill
                        Surface(
                            shape = CircleShape,
                            color = themeSpec.innerSurface,
                            border = BorderStroke(1.dp, themeSpec.innerBorder),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable {
                                    val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                                    if (pasted.isNotEmpty()) {
                                        keyInput = pasted
                                        statusFeedback = null
                                        onResetConnectionTest()
                                    }
                                }
                                .testTag("gemini_api_key_paste_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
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
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Always force LTR inside the API key field for clean AIza... entry in both EN & FA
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
                                    text = stringResource(R.string.ai_api_key_placeholder),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = if (keyInput.isNotBlank()) themeSpec.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { showKey = !showKey },
                                        modifier = Modifier.testTag("gemini_api_key_visibility_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                            contentDescription = stringResource(
                                                if (showKey) R.string.ai_api_key_hide_cd
                                                else R.string.ai_api_key_show_cd
                                            ),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    if (keyInput.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                keyInput = ""
                                                onSaveApiKey("")
                                                statusFeedback = clearedToast
                                                onResetConnectionTest()
                                            },
                                            modifier = Modifier.testTag("gemini_api_key_clear_button")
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
                                .testTag("gemini_api_key_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GeminiConnectionTestButton(
                            isTesting = connectionTestState is GeminiConnectionTestState.Testing,
                            enabled = keyInput.isNotBlank() && connectionTestState !is GeminiConnectionTestState.Testing,
                            onClick = {
                                statusFeedback = null
                                onTestConnection(keyInput.trim(), currentModel)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("gemini_api_key_test_connection_button")
                        )

                        LiquidGradientButtonBox(
                            onClick = {
                                val trimmed = keyInput.trim()
                                onSaveApiKey(trimmed)
                                keyInput = trimmed
                                statusFeedback = if (trimmed.isNotEmpty()) savedToast else clearedToast
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .testTag("gemini_api_key_save_button")
                        ) {
                            Row(
                                modifier = Modifier.align(Alignment.Center),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.ai_api_key_save),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    if (isKeySaved) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable {
                                    keyInput = ""
                                    onSaveApiKey("")
                                    statusFeedback = clearedToast
                                    onResetConnectionTest()
                                }
                                .testTag("gemini_api_key_remove_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.ai_api_key_clear_cd),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.ai_api_key_clear_action),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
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
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(themeSpec.secondary.copy(alpha = 0.14f))
                                    .border(1.dp, themeSpec.secondary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = themeSpec.secondary,
                                    modifier = Modifier.size(16.dp)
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

            // 2b. Automatic Pipeline Model Routing Overview
            FrostedGlassSurface(
                shape = RoundedCornerShape(20.dp),
                style = FrostedGlassDefaults.card(accentBorderTint = themeSpec.secondary.copy(alpha = 0.45f)),
                useLocalHaze = false,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_pipeline_routing_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_pipeline_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    PipelineRouteRow(
                        icon = Icons.Rounded.GraphicEq,
                        title = stringResource(R.string.ai_pipeline_transcribe_title),
                        subtitle = stringResource(R.string.ai_pipeline_transcribe_desc),
                        modelBadge = GeminiPipelineModels.TRANSCRIBE_PRIMARY,
                        accent = themeSpec.primary
                    )

                    PipelineRouteRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = stringResource(R.string.ai_pipeline_tts_title),
                        subtitle = stringResource(R.string.ai_pipeline_tts_desc),
                        modelBadge = GeminiPipelineModels.FLASH_TTS,
                        accent = themeSpec.secondary
                    )

                    PipelineRouteRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = stringResource(R.string.ai_pipeline_companion_title),
                        subtitle = stringResource(R.string.ai_pipeline_companion_desc),
                        modelBadge = currentModel.localizedShortName(),
                        accent = themeSpec.tertiary
                    )
                }
            }

            // 3. Gemini Engine Selector Deck
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.ai_model_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = CircleShape,
                        color = themeSpec.innerSurface,
                        border = BorderStroke(1.dp, themeSpec.innerBorder)
                    ) {
                        Text(
                            text = if (isKeySaved) stringResource(R.string.ai_api_key_saved_badge)
                            else stringResource(R.string.ai_api_key_missing_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isKeySaved) themeSpec.secondary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                GeminiModelOption.entries.forEach { model ->
                    val selected = model == currentModel
                    val modelAccent = when (model) {
                        GeminiModelOption.GEMINI_2_5_FLASH -> themeSpec.primary
                        GeminiModelOption.GEMINI_2_5_FLASH_LITE -> themeSpec.secondary
                        GeminiModelOption.GEMINI_2_5_PRO -> themeSpec.tertiary
                        GeminiModelOption.GEMINI_2_0_FLASH -> themeSpec.secondary
                        GeminiModelOption.HYDROGEN -> themeSpec.meshOrb2
                        GeminiModelOption.FLASH_LITE -> themeSpec.primary
                    }
                    val modelIcon = when (model) {
                        GeminiModelOption.GEMINI_2_5_FLASH -> Icons.Rounded.Bolt
                        GeminiModelOption.GEMINI_2_5_FLASH_LITE -> Icons.Rounded.Speed
                        GeminiModelOption.GEMINI_2_5_PRO -> Icons.Rounded.AutoAwesome
                        GeminiModelOption.GEMINI_2_0_FLASH -> Icons.Rounded.VerifiedUser
                        GeminiModelOption.HYDROGEN -> Icons.Rounded.GraphicEq
                        GeminiModelOption.FLASH_LITE -> Icons.Rounded.Bolt
                    }
                    val cardScale by animateFloatAsState(
                        targetValue = if (selected) 1.012f else 0.992f,
                        animationSpec = spring(
                            dampingRatio = 0.70f,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "gemini_model_scale_${model.storageKey}"
                    )

                    FrostedGlassSurface(
                        shape = RoundedCornerShape(22.dp),
                        style = FrostedGlassDefaults.elevatedCard(
                            isDark = isDark,
                            accentBorderTint = if (selected) modelAccent else null
                        ),
                        useLocalHaze = false,
                        onClick = {
                            onSelectModel(model)
                            onResetConnectionTest()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .scale(cardScale)
                            .testTag("gemini_model_${model.storageKey}")
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (selected) {
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                modelAccent.copy(alpha = 0.22f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.92f, size.height * 0.18f),
                                            radius = size.width * 0.55f
                                        ),
                                        radius = size.width * 0.55f,
                                        center = Offset(size.width * 0.92f, size.height * 0.18f)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 15.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                            .background(
                                                if (selected) modelAccent.copy(alpha = 0.24f)
                                                else themeSpec.innerSurface
                                            )
                                            .border(
                                                1.dp,
                                                if (selected) modelAccent.copy(alpha = 0.65f)
                                                else themeSpec.innerBorder,
                                                RoundedCornerShape(13.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = modelIcon,
                                            contentDescription = null,
                                            tint = if (selected) modelAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Text(
                                                text = model.localizedDisplayName(),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = modelAccent.copy(alpha = if (selected) 0.22f else 0.12f),
                                                border = BorderStroke(1.dp, modelAccent.copy(alpha = 0.40f))
                                            ) {
                                                Text(
                                                    text = model.localizedTierLabel(),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                                    fontWeight = FontWeight.Bold,
                                                    color = modelAccent,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = model.modelId,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = FontFamily.Monospace
                                            ),
                                            color = themeSpec.textSecondary
                                        )
                                    }

                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(themeSpec.meshOrb2, modelAccent)
                                                    )
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = stringResource(R.string.selected),
                                                tint = Color.White,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .border(1.5.dp, themeSpec.innerBorder, CircleShape)
                                        )
                                    }
                                }

                                Text(
                                    text = model.localizedDescription(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // 4. Device-Only Privacy Assurance Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(themeSpec.innerSurface)
                    .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = themeSpec.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.ai_api_key_footer_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun PipelineRouteRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    modelBadge: String,
    accent: Color
) {
    val themeSpec = LocalAppThemeSpec.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(themeSpec.innerSurface)
            .border(1.dp, themeSpec.innerBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        ) {
            Text(
                text = modelBadge,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp
                ),
                fontWeight = FontWeight.SemiBold,
                color = accent,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}

internal fun formatMaskedGeminiKey(rawKey: String): String {
    val trimmed = rawKey.trim()
    if (trimmed.isEmpty()) return ""
    if (trimmed.length <= 8) return "••••${trimmed.takeLast(2)}"
    return "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
}

@Composable
internal fun GeminiConnectionTestButton(
    isTesting: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    Surface(
        shape = CircleShape,
        color = themeSpec.innerSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled || isTesting) themeSpec.secondary.copy(alpha = 0.55f) else themeSpec.innerBorder
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isTesting) {
                CircularProgressIndicator(
                    color = themeSpec.secondary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.NetworkCheck,
                    contentDescription = null,
                    tint = if (enabled) themeSpec.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(5.dp))
            Text(
                text = stringResource(
                    if (isTesting) R.string.ai_testing_connection else R.string.ai_test_connection
                ),
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                fontWeight = FontWeight.SemiBold,
                color = if (enabled || isTesting) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun GeminiConnectionTestStatusBanner(
    state: GeminiConnectionTestState,
    modifier: Modifier = Modifier
) {
    val themeSpec = LocalAppThemeSpec.current
    val activeLocale = LocalActiveLocale.current

    AnimatedVisibility(
        visible = state !is GeminiConnectionTestState.Idle && state !is GeminiConnectionTestState.Testing,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        when (state) {
            is GeminiConnectionTestState.Success -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(themeSpec.secondary.copy(alpha = 0.14f))
                        .border(1.dp, themeSpec.secondary.copy(alpha = 0.40f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("gemini_connection_test_success"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = themeSpec.secondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = stringResource(
                            R.string.ai_test_connection_success,
                            state.model.localizedShortName(),
                            formatLocalizedNumber(state.latencyMs.toInt(), activeLocale)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = themeSpec.secondary
                    )
                }
            }

            is GeminiConnectionTestState.Failure -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                        .testTag("gemini_connection_test_error"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = state.message.asString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            GeminiConnectionTestState.Idle,
            GeminiConnectionTestState.Testing -> Unit
        }
    }
}
