package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.service.TranscriptionNotificationHelper
import com.example.ui.CadenceApp
import com.example.viewmodel.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val appContainer by lazy { AppContainer.from(this) }
    private val pendingOpenBookId = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleOpenBookIntent(intent)

        // STEP 1: Enable full edge-to-edge display with crisp dark studio system bars
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        // STEP 3: Render Compose UI
        setContent {
            CadenceApp(
                container = appContainer,
                pendingOpenBookId = pendingOpenBookId,
                onConsumePendingOpenBookId = { pendingOpenBookId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOpenBookIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        appContainer.isAppForeground.value = true
    }

    override fun onStop() {
        appContainer.isAppForeground.value = false
        super.onStop()
    }

    private fun handleOpenBookIntent(intent: Intent?) {
        val bookId = intent?.getLongExtra(TranscriptionNotificationHelper.EXTRA_OPEN_BOOK_ID, -1L)
            ?: -1L
        if (bookId > 0L) {
            pendingOpenBookId.value = bookId
            intent?.removeExtra(TranscriptionNotificationHelper.EXTRA_OPEN_BOOK_ID)
        }
    }
}
