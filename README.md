# VOXA – Translator (Android, Kotlin, Jetpack Compose)

Package `com.voxa.translator` · minSdk 26 · target/compile SDK 35 · Kotlin 2.0.20 · AGP 8.6.1

## Build
1. Install Android Studio (Ladybug or newer, JDK 17).
2. Open the `VOXA` folder. Android Studio downloads Gradle 8.9 and generates the wrapper. Or run `gradle wrapper --gradle-version 8.9` once.
3. Sync, then Run on a device (Android 8.0+) or `./gradlew assembleDebug`.
First translation per language pair needs internet to download the ML Kit model (~30 MB each, then fully offline).

## Features -> files
| Feature | Files |
|---|---|
| Text translator, auto-detect, swap, copy, share, TTS | `TextScreen.kt`, `Engine.kt` |
| Voice translator (SpeechRecognizer + TextToSpeech) | `VoiceScreen.kt` |
| Live screen translator (MediaProjection + OCR + overlay) | `ScreenCaptureService.kt`, `ToolScreens.kt` |
| Floating bubble + panel | `FloatingService.kt`, `ToolScreens.kt` |
| Default assistant (VoiceInteractionService, ACTION_ASSIST, RoleManager) | `Assistant.kt`, `res/xml/voice_interaction_service.xml` |
| Languages + model download status/removal | `Common.kt` (LanguagePicker), `Engine.kt` |
| History (Room, search, delete, clear) | `Db.kt`, `HistoryScreen.kt` |
| Settings, permissions overview, privacy | `SettingsScreen.kt`, `Prefs.kt` |

## Honest limitations
- **Not compiled here.** This was written without network access, so Gradle was not run. Expect to fix a few small compile or version issues on first sync.
- **Translation** uses Google ML Kit On-Device Translation (free, no API key): ~59 languages, including all 14 you listed. No fake translations; errors are shown.
- **Voice input** depends on the device's speech recognizer. Some languages (e.g. Urdu, Bengali) may be unsupported on some phones; VOXA shows an error. TTS also needs the voice installed.
- **Screen translator**: Android shows its own consent dialog every session. Apps with FLAG_SECURE (banking, DRM video) capture blank. ML Kit OCR cannot read Arabic, Urdu or Bengali script; those can be translation targets but not on-screen sources. The panel hides for ~0.35 s per scan so it is not read by OCR. Dedicated OCR models are used for Hindi/Marathi/Nepali, Chinese, Japanese, Korean, otherwise Latin.
- **Floating bubble**: panel uses the language pair from Settings. Android 10+ blocks background clipboard reading, so "Paste" works only while the panel is focused.
- **Default assistant**: VOXA registers a VoiceInteractionService, so it can be chosen as default assistant. Behaviour of the assist gesture varies by OEM (MIUI/HyperOS on Redmi may require choosing it manually under Settings → Default apps → Digital assistant). VOXA opens its own translator only; it does not control other apps.
- All Kotlin files share one package (`com.voxa.translator`) for simplicity.
- Branding: your logo is used as launcher icon, splash, home header and bubble (`res/mipmap-nodpi`, `res/drawable-nodpi`). It is a square PNG icon, not a layered adaptive icon.

## Build APK with GitHub Actions (phone-friendly)
1. Upload the contents of this `VOXA` project folder to a GitHub repository (the `app` folder and root Gradle files must be at repository root).
2. Open the repository's **Actions** tab and enable workflows if GitHub asks.
3. Select **Build VOXA Android APK** and tap **Run workflow** (or push a commit to `main`).
4. When the run finishes, open it and download the `VOXA-debug-apk` artifact. Extract it to get `app-debug.apk`.

The workflow builds the debug APK with JDK 17 and Gradle 8.9. This workflow has been added but the project has not yet been compiled or verified; the first cloud build will reveal any source/dependency errors.
