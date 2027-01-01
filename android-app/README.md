# Lumen Chat — Native Android App (Kotlin + Jetpack Compose + Material 3)

## Features Implemented
- **Firebase AI Logic (`gemini-4-hydrogen`) + App Check**: Real-time token streaming via Kotlin Coroutines & Flow (`generateContentStream`), protected with Play Integrity (release) and Debug App Check (debug).
- **Multimodal Attachments**:
  - **Camera**: `ActivityResultContracts.TakePicture` + `FileProvider` + runtime `CAMERA` permission handling.
  - **Gallery**: Native Android Photo Picker (`PickMultipleVisualMedia`) — no broad storage permissions required.
  - **PDF Q&A**: `OpenDocument("application/pdf")`, background byte reading on `Dispatchers.IO`, and strict 15 MB inline size validation with snackbar warnings.
  - **Image Compression**: Automatic downscaling to max 1024px longest edge at JPEG 80% quality off the main thread.
- **Voice-to-Text (`SpeechRecognizer` + Intent Fallback)**: Live partial transcripts streamed into the composer with animated wave feedback and `RECORD_AUDIO` runtime permission handling.
- **Text-to-Speech (`TtsManager`)**: Markdown-stripped read-aloud with per-message `UtteranceProgressListener` tracking, `QUEUE_FLUSH`, auto-read toggle, speech rate slider (`0.75x–1.5x`), and automatic stop on mic tap / send / chat switch / `onCleared()`.
- **Offline-First Room + Cloud Firestore Sync**: Multi-thread chat history, auto-generated titles, collapsible `ModalNavigationDrawer`, rename & delete dialogs, and attachment metadata persistence.

## How to Build & Run on Your Android Phone
1. Open the `android-app` folder in **Android Studio (Meerkat / Ladybug or newer)**.
2. In the [Firebase Console](https://console.firebase.google.com/), add an Android app with package name `com.lumenchat.app`, enable **Firebase AI Logic (Gemini Developer API)** and **App Check**, and download `google-services.json`.
3. Place `google-services.json` inside `android-app/app/google-services.json`.
4. Connect your Android phone via USB (with **USB Debugging** enabled) and click **Run (▶)** in Android Studio — or select **Build > Build Bundle(s) / APK(s) > Build APK(s)** to install the APK directly on your device.
