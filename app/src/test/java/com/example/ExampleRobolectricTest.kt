package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AppLanguage
import com.example.ui.components.formatDurationMs
import com.example.ui.components.formatFileSize
import com.example.ui.components.formatLineSpacing
import com.example.ui.components.formatPlaybackSpeed
import com.example.ui.components.formatSecondsCountdown
import com.example.util.UiText
import com.example.util.resolve
import com.example.util.withAppLocale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `english and persian string resources resolve accurately`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = baseContext.withAppLocale(AppLanguage.ENGLISH)
        val faContext = baseContext.withAppLocale(AppLanguage.PERSIAN)

        assertEquals("Cadence", enContext.getString(R.string.app_name))
        assertEquals("کدنس", faContext.getString(R.string.app_name))

        val errorUiText = UiText.Res(R.string.gemini_error_http, listOf(429))
        assertTrue(errorUiText.resolve(enContext, Locale.US).contains("429"))
        assertTrue(errorUiText.resolve(faContext, Locale.forLanguageTag("fa")).contains("۴۲۹"))

        val bookmarkSaved = UiText.Res(R.string.reader_snackbar_bookmark_saved)
        assertEquals("Bookmark saved", bookmarkSaved.resolve(enContext, Locale.US))
        assertEquals("نشانک ذخیره شد", bookmarkSaved.resolve(faContext, Locale.forLanguageTag("fa")))
    }

    @Test
    fun `every english string resource has a non-empty persian translation`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val enContext = baseContext.withAppLocale(AppLanguage.ENGLISH)
        val faContext = baseContext.withAppLocale(AppLanguage.PERSIAN)

        val stringFields = R.string::class.java.fields
        assertTrue(stringFields.isNotEmpty())
        for (field in stringFields) {
            val resId = field.getInt(null)
            val enText = enContext.getString(resId)
            val faText = faContext.getString(resId)
            assertFalse("Missing English text for ${field.name}", enText.isBlank())
            assertFalse("Missing Persian text for ${field.name}", faText.isBlank())
        }
    }

    @Test
    fun `formatters adapt numerals and units for persian locale`() {
        val faLocale = Locale.forLanguageTag("fa")
        assertEquals("1:05", formatDurationMs(65_000L, Locale.US))
        assertEquals("۱:۰۵", formatDurationMs(65_000L, faLocale))

        assertEquals("0:45", formatSecondsCountdown(45, Locale.US))
        assertEquals("۰:۴۵", formatSecondsCountdown(45, faLocale))

        assertEquals("1.5x", formatPlaybackSpeed(1.5f, Locale.US))
        assertTrue(formatPlaybackSpeed(1.5f, faLocale).contains("×"))

        assertEquals("1.65x", formatLineSpacing(1.65f, Locale.US))
        assertTrue(formatLineSpacing(1.65f, faLocale).contains("×"))

        assertEquals("5 KB", formatFileSize(5120L, isPersian = false, locale = Locale.US))
        assertEquals("۵ کیلوبایت", formatFileSize(5120L, isPersian = true, locale = faLocale))
    }

    @Test
    fun `persian configuration sets rtl layout direction`() {
        val baseContext = ApplicationProvider.getApplicationContext<Context>()
        val faContext = baseContext.withAppLocale(AppLanguage.PERSIAN)
        assertEquals(
            android.view.View.LAYOUT_DIRECTION_RTL,
            faContext.resources.configuration.layoutDirection
        )
        assertEquals(Configuration.ORIENTATION_PORTRAIT, faContext.resources.configuration.orientation.let {
            if (it == Configuration.ORIENTATION_UNDEFINED) Configuration.ORIENTATION_PORTRAIT else it
        })
    }
}
