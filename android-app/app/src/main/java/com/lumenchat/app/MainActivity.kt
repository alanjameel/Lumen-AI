package com.lumenchat.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lumenchat.app.ui.ChatScreen
import com.lumenchat.app.ui.theme.LumenChatTheme
import com.lumenchat.app.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) finishSignIn(intent)
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LumenChatTheme(themeMode = uiState.settings.themeMode) {
                ChatScreen(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        finishSignIn(intent)
    }

    /** Continues a sign-in when the website opened the app. */
    private fun finishSignIn(intent: Intent?) {
        val link = intent?.data ?: return
        // Opening the app again from recent apps repeats its last link
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        viewModel.finishGoogleSignIn(link)
    }
}
