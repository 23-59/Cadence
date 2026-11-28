package com.example.util

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.ConfigurationCompat
import com.example.R
import com.example.data.preferences.AppLanguage
import com.example.network.GeminiApiKeyMissingException
import com.example.ui.theme.LocalActiveLocale
import java.text.NumberFormat
import java.util.Locale

sealed interface UiText {
    data class Res(
        @param:StringRes val resId: Int,
        val args: List<Any> = emptyList()
    ) : UiText

    data class Plain(val text: String) : UiText
}

fun uiTextOf(@StringRes resId: Int, vararg args: Any): UiText =
    UiText.Res(resId, args.toList())

fun AppLanguage.resolveLocale(baseConfig: Configuration? = null): Locale = when (this) {
    AppLanguage.ENGLISH -> Locale("en")
    AppLanguage.PERSIAN -> Locale("fa")
    AppLanguage.SYSTEM -> {
        val cfgLocale = baseConfig?.let { ConfigurationCompat.getLocales(it).get(0) }
        cfgLocale ?: Locale.getDefault()
    }
}

fun Context.withAppLocale(language: AppLanguage): Context {
    val targetLocale = language.resolveLocale(resources.configuration)
    val config = Configuration(resources.configuration).apply {
        setLocale(targetLocale)
        setLayoutDirection(targetLocale)
    }
    return createConfigurationContext(config)
}

fun UiText.resolve(context: Context, localeOverride: Locale? = null): String {
    return when (this) {
        is UiText.Plain -> text
        is UiText.Res -> {
            val activeLocale = localeOverride
                ?: ConfigurationCompat.getLocales(context.resources.configuration).get(0)
                ?: Locale.getDefault()
            if (args.isEmpty()) {
                context.getString(resId)
            } else {
                val resolvedArgs = args.map { arg ->
                    when (arg) {
                        is UiText -> arg.resolve(context, activeLocale)
                        is Int -> NumberFormat.getIntegerInstance(activeLocale).format(arg)
                        is Long -> NumberFormat.getIntegerInstance(activeLocale).format(arg)
                        else -> arg
                    }
                }.toTypedArray()
                context.getString(resId, *resolvedArgs)
            }
        }
    }
}

@Composable
fun UiText.asString(): String {
    val context = LocalContext.current
    val activeLocale = LocalActiveLocale.current
    return resolve(context, activeLocale)
}

class LocalizedAppException(
    val uiText: UiText,
    fallbackMessage: String = ""
) : IllegalStateException(fallbackMessage)

fun Throwable.toUiText(@StringRes fallbackResId: Int): UiText = when (this) {
    is LocalizedAppException -> uiText
    is GeminiApiKeyMissingException -> UiText.Res(R.string.ai_api_key_missing_error)
    else -> {
        val raw = (localizedMessage ?: message)?.trim()
        if (!raw.isNullOrEmpty()) UiText.Plain(raw) else UiText.Res(fallbackResId)
    }
}
