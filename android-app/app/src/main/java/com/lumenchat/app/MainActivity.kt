package com.lumenchat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lumenchat.app.ui.ChatScreen
import com.lumenchat.app.ui.theme.LumenChatTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LumenChatTheme {
                ChatScreen()
            }
        }
    }
}
