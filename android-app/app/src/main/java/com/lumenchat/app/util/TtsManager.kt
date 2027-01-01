package com.lumenchat.app.util

import android.app.Application
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Dedicated Text-to-Speech manager using Application context to prevent leaks.
 * Strips Markdown formatting before speaking, tracks per-message speaking state
 * via UtteranceProgressListener, and shuts down cleanly in ViewModel.onCleared().
 */
class TtsManager(application: Application) : TextToSpeech.OnInitListener {

    private var tts: TextToSpeech? = TextToSpeech(application.applicationContext, this)
    private var isReady: Boolean = false

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isReady = true
            tts?.language = Locale.getDefault()
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _speakingMessageId.value = utteranceId
                }

                override fun onDone(utteranceId: String?) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }

                @Deprecated("Deprecated in Android API")
                override fun onError(utteranceId: String?) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    if (!interrupted && _speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }
            })
        } else {
            isReady = false
        }
    }

    /**
     * Reads [rawMarkdown] aloud with QUEUE_FLUSH. Tapping the currently speaking
     * message stops playback immediately.
     */
    fun toggleSpeak(messageId: String, rawMarkdown: String, speechRate: Float): Boolean {
        if (!isReady || tts == null) return false

        if (_speakingMessageId.value == messageId) {
            stop()
            return true
        }

        val plainText = stripMarkdownForSpeech(rawMarkdown)
        if (plainText.isBlank()) {
            stop()
            return false
        }

        tts?.setSpeechRate(speechRate.coerceIn(0.75f, 1.5f))
        _speakingMessageId.value = messageId
        val result = tts?.speak(
            plainText,
            TextToSpeech.QUEUE_FLUSH,
            null,
            messageId
        )
        if (result != TextToSpeech.SUCCESS) {
            _speakingMessageId.value = null
            return false
        }
        return true
    }

    fun setSpeechRate(rate: Float) {
        if (isReady) {
            tts?.setSpeechRate(rate.coerceIn(0.75f, 1.5f))
        }
    }

    fun stop() {
        tts?.stop()
        _speakingMessageId.value = null
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
        _speakingMessageId.value = null
    }

    companion object {
        private val CODE_BLOCK_REGEX = Regex("```[\\s\\S]*?```")
        private val INLINE_CODE_REGEX = Regex("`([^`]+)`")
        private val IMAGE_MD_REGEX = Regex("!\\[([^\\]]*)]\\([^)]+\\)")
        private val LINK_MD_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")
        private val URL_REGEX = Regex("https?://\\S+")
        private val HEADING_REGEX = Regex("(?m)^#{1,6}\\s+")
        private val BLOCKQUOTE_REGEX = Regex("(?m)^>\\s?")
        private val BOLD_REGEX = Regex("(\\*\\*|__)(.*?)\\1")
        private val ITALIC_REGEX = Regex("(\\*|_)(.*?)\\1")
        private val STRIKE_REGEX = Regex("~~(.*?)~~")
        private val LIST_MARKER_REGEX = Regex("(?m)^\\s*(?:[-*+]|\\d+\\.)\\s+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")

        fun stripMarkdownForSpeech(markdown: String): String {
            return markdown
                .replace(CODE_BLOCK_REGEX, " Code snippet omitted. ")
                .replace(INLINE_CODE_REGEX, "$1")
                .replace(IMAGE_MD_REGEX, "$1")
                .replace(LINK_MD_REGEX, "$1")
                .replace(URL_REGEX, "")
                .replace(HEADING_REGEX, "")
                .replace(BLOCKQUOTE_REGEX, "")
                .replace(BOLD_REGEX, "$2")
                .replace(ITALIC_REGEX, "$2")
                .replace(STRIKE_REGEX, "$1")
                .replace(LIST_MARKER_REGEX, "")
                .replace("|", " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }
    }
}
