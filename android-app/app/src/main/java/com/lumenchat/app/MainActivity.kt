package com.lumenchat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lumenchat.app.ui.ChatScreen
import com.lumenchat.app.ui.theme.LumenChatTheme
import com.lumenchat.app.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ChatViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            LumenChatTheme(themeMode = uiState.settings.themeMode) {
                ChatScreen(viewModel = viewModel)
            }
        }
    }
}
