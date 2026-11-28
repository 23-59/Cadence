package com.example.ui.components

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import android.text.TextUtils
import android.view.View
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.os.ConfigurationCompat
import com.example.data.preferences.AppLanguage
import com.example.ui.theme.LocalActiveLocale
import com.example.ui.theme.LocalAppLanguage
import com.example.ui.theme.LocalIsPersianLocale
import java.util.Locale

/**
 * Provides instant, zero-lag in-Compose locale, Configuration, Context, and LayoutDirection
 * (LTR <-> RTL) overrides without recreating the Activity, preserving audio playback,
 * Haze blur layers, scroll offsets, and navigation backstack.
 *
 * Also re-invoked inside Dialog and ModalBottomSheet windows because AndroidComposeView's
 * ProvideAndroidCompositionLocals resets LocalContext, LocalConfiguration, and
 * LocalLayoutDirection back to the host Activity's unlocalized resources inside separate windows.
 */
@Composable
fun ProvideAppLocaleAndDirection(
    appLanguage: AppLanguage = LocalAppLanguage.current,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val baseConfig = LocalConfiguration.current
    val activityResultRegistryOwner = LocalActivityResultRegistryOwner.current
    val onBackPressedDispatcherOwner = LocalOnBackPressedDispatcherOwner.current

    val targetLocale = remember(appLanguage, baseConfig) {
        when (appLanguage) {
            AppLanguage.ENGLISH -> Locale("en")
            AppLanguage.PERSIAN -> Locale("fa")
            AppLanguage.SYSTEM -> {
                ConfigurationCompat.getLocales(Resources.getSystem().configuration).get(0)
                    ?: ConfigurationCompat.getLocales(baseConfig).get(0)
                    ?: Locale.getDefault()
            }
        }
    }

    val isPersian = targetLocale.language.equals("fa", ignoreCase = true)
    val isRtl = isPersian ||
        TextUtils.getLayoutDirectionFromLocale(targetLocale) == View.LAYOUT_DIRECTION_RTL
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val localizedResourcesContext = remember(baseContext, baseConfig, targetLocale) {
        val newConfig = Configuration(baseConfig).apply {
            setLocale(targetLocale)
            setLayoutDirection(targetLocale)
        }
        val configContext = baseContext.createConfigurationContext(newConfig)
        // Wrap baseContext so Activity/Dialog unwrappers keep finding their host Context
        // while Compose stringResource() reads the updated locale's Resources.
        object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = configContext.resources
            override fun getAssets(): AssetManager = configContext.assets
            override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
                configContext.createConfigurationContext(overrideConfiguration)
        }
    }

    val providers = buildList {
        add(LocalAppLanguage provides appLanguage)
        add(LocalContext provides localizedResourcesContext)
        add(LocalConfiguration provides localizedResourcesContext.resources.configuration)
        add(LocalLayoutDirection provides layoutDirection)
        add(LocalActiveLocale provides targetLocale)
        add(LocalIsPersianLocale provides isPersian)
        activityResultRegistryOwner?.let { add(LocalActivityResultRegistryOwner provides it) }
        onBackPressedDispatcherOwner?.let { add(LocalOnBackPressedDispatcherOwner provides it) }
    }.toTypedArray()

    CompositionLocalProvider(*providers, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadenceModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    sheetMaxWidth: Dp = BottomSheetDefaults.SheetMaxWidth,
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    contentColor: Color = contentColorFor(containerColor),
    tonalElevation: Dp = 0.dp,
    scrimColor: Color = BottomSheetDefaults.ScrimColor,
    dragHandle: @Composable (() -> Unit)? = { BottomSheetDefaults.DragHandle() },
    contentWindowInsets: @Composable () -> WindowInsets = { BottomSheetDefaults.windowInsets },
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    content: @Composable ColumnScope.() -> Unit
) {
    val appLanguage = LocalAppLanguage.current
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        sheetState = sheetState,
        sheetMaxWidth = sheetMaxWidth,
        shape = shape,
        containerColor = containerColor,
        contentColor = contentColor,
        tonalElevation = tonalElevation,
        scrimColor = scrimColor,
        dragHandle = dragHandle?.let { handle ->
            {
                ProvideAppLocaleAndDirection(appLanguage = appLanguage) {
                    handle()
                }
            }
        },
        contentWindowInsets = contentWindowInsets,
        properties = properties
    ) {
        val columnScope = this
        ProvideAppLocaleAndDirection(appLanguage = appLanguage) {
            columnScope.content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CadenceAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: @Composable (() -> Unit)? = null,
    icon: @Composable (() -> Unit)? = null,
    title: @Composable (() -> Unit)? = null,
    text: @Composable (() -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties()
) {
    val appLanguage = LocalAppLanguage.current
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        properties = properties
    ) {
        ProvideAppLocaleAndDirection(appLanguage = appLanguage) {
            Surface(
                shape = shape,
                color = containerColor,
                tonalElevation = tonalElevation
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (icon != null) {
                        CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                icon()
                            }
                        }
                    }
                    if (title != null) {
                        CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = if (icon != null) Alignment.Center else Alignment.CenterStart
                                ) {
                                    title()
                                }
                            }
                        }
                    }
                    if (text != null) {
                        CompositionLocalProvider(LocalContentColor provides textContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    text()
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}
