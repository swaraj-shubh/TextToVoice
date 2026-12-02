# BhashaVoice

**Your words, in every voice.** BhashaVoice is an Android app. You type text in one Indian language (or English), it translates the text into another, and it reads the translation aloud in a natural voice. Translation uses **Sarvam Translate** and speech uses **Sarvam Bulbul v4 Flash**.

It is a college demo project with two parts: a **Java Android app** and a **Java Spring Boot backend**. The backend holds the Sarvam API key and enforces a strict spending budget.

---

## Features

- Translate text between 11 languages and hear the result spoken (one tap)
- "Translate only" option, which is cheaper and skips speech
- Light and dark themes (espresso-brown night palette): follows the system by default, or choose in Settings → Theme
- Animated launch intro: the logo pops in with sonar rings, a glow and a voice equaliser, then zooms past the screen into the home page (tap to skip; skipped when system animations are off)
- Claymorphism UI in a warm beige-brown palette: soft, puffy surfaces drawn by a custom `ClayDrawable`, which squish when pressed
- Searchable language picker in a bottom sheet, plus a swap button
- Female voice by default, with a choice of female voices for each target language, and speech speed from 0.5× to 2×
- Audio player with play/pause, seek bar, elapsed and total time, and replay
- Save audio to `Downloads/BhashaVoice/` as a `.wav` file, with no storage permission needed
- Copy the translation to the clipboard
- Usage screen showing characters, requests, estimated ₹ cost and remaining budget
- Server address can be changed in the app, with presets for a USB phone and the emulator
- Empty, loading, error and success states throughout
- Hard budget limiter on the backend, with a reservation taken before every paid call

## Architecture

```mermaid
flowchart LR
    subgraph Phone["Android app (Java, XML, Material 3)"]
        UI[MainActivity + sheets] --> VM[MainViewModel<br/>background executor]
        VM --> RF[Retrofit / OkHttp]
        VM --> MP[MediaPlayer]
        VM --> MS[MediaStore Downloads]
    end
    RF -- "HTTP JSON + WAV<br/>(no API key)" --> C
    subgraph Server["Spring Boot backend (Java 21)"]
        C[Controllers] --> S[SpeechService]
        S --> RL[RateLimiter]
        S --> UT[UsageTracker<br/>budget + reservations<br/>data/usage.json]
        S --> SC[SarvamClient]
        S --> AS[AudioStore<br/>30-min in-memory]
    end
    SC -- "api-subscription-key<br/>(from env)" --> T[Sarvam /translate<br/>sarvam-translate:v1]
    SC --> TTS[Sarvam /text-to-speech<br/>bulbul:v4-flash, WAV]
```

What happens when you tap **Translate & Generate Voice**:
1. The app sends `POST /api/speech/generate` to the backend.
2. The backend validates the request, checks the rate limit, and **reserves** the estimated translation and speech cost against the budget. The request is rejected if it doesn't fit.
3. It translates the text through Sarvam. The reservation is refunded if Sarvam rejects the call.
4. It **re-prices** the speech reservation to the real length of the translation, checks the budget again, and then calls Bulbul v4 Flash.
5. It decodes the base64 WAV, checks that it is a real RIFF/WAVE file, stores it in memory for 30 minutes, and returns `translatedText` plus a short-lived `audioUrl`.
6. The app downloads the WAV and plays it with `MediaPlayer`.

## Technology stack

| Part | Tech |
|---|---|
| Android | Java 17, XML layouts, ViewBinding, Material Design 3 (1.12), RecyclerView, Retrofit 2.11 + Gson, MediaPlayer, SharedPreferences, AndroidX ViewModel/LiveData. minSdk 29, targetSdk 36 |
| Backend | Java 21, Spring Boot 3.5 (Web, Validation, Actuator), Maven, Jackson, Spring `RestClient` on the JDK `HttpClient` |
| AI | Sarvam Translate (`sarvam-translate:v1`) and Bulbul v4 Flash (`bulbul:v4-flash`), called through the official REST API. Sarvam has no official Java SDK; only Python and JS SDKs exist |

## Folder structure

```
MAD_AAT/
├── README.md
├── .gitignore                      # ignores .env, build output, usage data
├── backend/
│   ├── .env.example                # copy to .env and add your key
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/bhashavoice/
│       │   ├── BhashaVoiceApplication.java
│       │   ├── config/             # Language catalog, properties, HTTP client, request-size filter
│       │   ├── controller/         # MetaController (health/languages/usage), SpeechController
│       │   ├── dto/                # request/response records
│       │   ├── exception/          # ApiException, ErrorCode, GlobalExceptionHandler
│       │   └── service/            # SpeechService, SarvamClient, UsageTracker, RateLimiter, AudioStore, WavUtil
│       ├── main/resources/application.yml
│       └── test/java/com/bhashavoice/   # mocked unit + HTTP tests, opt-in live smoke test
└── android/
    ├── gradle.properties           # default backend URL
    └── app/src/main/
        ├── java/com/bhashavoice/app/
        │   ├── data/               # BhashaApi, ApiClient, ApiException, Models, Prefs, AudioSaver
        │   └── ui/                 # MainActivity, MainViewModel, AudioPlayerController, sheets, adapter
        └── res/                    # layouts, Material 3 theme, vector icons, strings
```

## Supported languages

Only languages that **both** `sarvam-translate:v1` and `bulbul:v4-flash` support are listed. The list lives in one place: `backend/.../config/Language.java`. The app downloads it from `GET /api/languages`.

| Language | Code | Default voice (female) | Measured pitch |
|---|---|---|---|
| English | en-IN | sanchita_en_companion | 286 Hz |
| Hindi | hi-IN | ritu_hi_conversation | 286 Hz |
| Bengali | bn-IN | roopa_bn_conversational | 240 Hz |
| Gujarati | gu-IN | pooja_gu_customer | 242 Hz |
| Kannada | kn-IN | suchitra_kn_narration | 259 Hz |
| Malayalam | ml-IN | shalini_enhi_companion* | 269 Hz |
| Marathi | mr-IN | neha_mr_narration | 269 Hz |
| Odia | od-IN | shalini_enhi_companion* | 302 Hz |
| Punjabi | pa-IN | shalini_enhi_companion* | 266 Hz |
| Tamil | ta-IN | pooja_te_conversation* | 256 Hz |
| Telugu | te-IN | pooja_te_conversation | 266 Hz |

All voices offered in the app are **female**. Sarvam's docs don't state gender, so each voice was checked by generating a sample and measuring its fundamental frequency. Female speech is typically 165–255 Hz and above; Sarvam's male Tamil voice measured 112 Hz.

\* Sarvam has no female v4 Flash voice for Punjabi or Tamil, and no v4 voice at all for Malayalam or Odia. These languages use female voices from other languages. Sarvam accepts them, and `language_code` sets the spoken language. Their pronunciation may be slightly less native than a dedicated voice.

---

## Sarvam API setup

1. Sign in at the Sarvam dashboard and create an **API key**.
2. **Turn off Auto-Recharge** in the Sarvam billing settings (see [Credit protection](#credit-protection) below).
3. Put the key in `backend/.env`:

```bash
cd backend
cp .env.example .env
# edit .env and set:
SARVAM_API_KEY=your_key_here
```

The backend reads `SARVAM_API_KEY` from the environment, or from `backend/.env` when you start it from the `backend/` folder. Rules for the key:
- It is never hardcoded, never logged and never sent to the Android app.
- `.env` is git-ignored. Commit only `.env.example`, which has empty values.
- You can also use a real environment variable: `export SARVAM_API_KEY=...`

If the key is missing, the backend still starts. `GET /api/health` then shows `"apiKeyConfigured": false`, and every paid endpoint returns `503 API_KEY_MISSING` **without contacting Sarvam**.

## Backend setup

Requirements: JDK 21+ and Maven 3.9+.

```bash
cd backend
mvn test                     # 28 tests, all mocked, no API calls, no credits
mvn spring-boot:run          # or: mvn package && java -jar target/bhashavoice-backend-1.0.0.jar
curl localhost:8080/api/health
```

### First real integration test (spends about ₹0.08)

This makes one real translation and one real TTS call ("Hello, how are you?" from English to Hindi). The audio is saved to `backend/target/smoke-test.wav`. The test is **excluded from normal builds** and runs only when you ask for it:

```bash
cd backend
mvn test -Dgroups=live -DexcludedGroups=none
```

It goes through the real usage limiter, so its cost shows up on the Usage screen.

## Android setup

Requirements: Android Studio (or the command line with Android SDK 36) and JDK 17+.

- Open the `android/` folder in Android Studio, or build from the terminal:

```bash
cd android
./gradlew assembleDebug                  # APK at app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

The app never talks to Sarvam. It only talks to your backend, whose address you can change in **Settings** (the sliders icon) in the app. The address built into the APK comes from `android/gradle.properties` (`bhashavoice.backendUrl`).

### Physical phone over USB (recommended, no network setup)

1. On the phone, enable **Developer options → USB debugging**.
   - **Xiaomi / Redmi / POCO (MIUI or HyperOS)**: also enable **Install via USB** and **USB debugging (Security settings)**. Without them, install fails with `INSTALL_FAILED_USER_RESTRICTED`. These settings need a Mi account and a SIM card.
2. Connect the phone, then run:

```bash
adb devices                              # phone should be listed as "device"
adb reverse tcp:8080 tcp:8080            # phone's 127.0.0.1:8080 → your PC's 8080
cd android && ./gradlew installDebug
```

3. In the app, the server is `http://127.0.0.1:8080/` (the **USB** preset in Settings).

`adb reverse` is reset when you unplug the phone, so run it again after reconnecting.

### Physical phone over Wi-Fi

1. Connect the phone and the PC to the same Wi-Fi network.
2. Find your PC's LAN IP: `ip addr` on Linux, `ipconfig` on Windows, or `ipconfig getifaddr en0` on macOS. For example `192.168.1.20`.
3. Allow port 8080 through the PC firewall.
4. In the app, go to **Settings** and enter `http://192.168.1.20:8080/`.

### Android emulator

The emulator reaches your PC at `10.0.2.2`. In the app, go to **Settings → Emulator** (`http://10.0.2.2:8080/`).

---

## API endpoints

| Method | Path | Paid? | Description |
|---|---|---|---|
| GET | `/api/health` | no | `{status, apiKeyConfigured, usageLimitReached}` |
| GET | `/actuator/health` | no | Spring Boot health probe, for hosting platforms |
| GET | `/api/languages` | no | Source and target languages with voices |
| GET | `/api/usage` | no | Characters, requests, estimated costs, remaining budget |
| POST | `/api/translate` | yes | `{text, sourceLanguage, targetLanguage}` → `{translatedText, ...}` |
| POST | `/api/speech/generate` | yes | `{text, sourceLanguage, targetLanguage, voice?, speed?}` → `{translatedText, voice, audioId, audioUrl, contentType, sizeBytes}`. Translation is skipped when the source and target languages are the same |
| GET | `/api/speech/audio/{id}` | no | The WAV bytes (`audio/wav`). Expires after 30 minutes |

Errors always use the format `{"code": "...", "message": "..."}` and carry a matching HTTP status. They never include stack traces or raw Sarvam responses.

| Situation | HTTP | code |
|---|---|---|
| Empty or invalid input, bad JSON | 400 | `VALIDATION_ERROR` |
| Text over the limit | 400 / 422 | `TEXT_TOO_LONG` |
| Unknown language or voice | 400 | `UNSUPPORTED_LANGUAGE` / `INVALID_VOICE` |
| Demo budget used up | 403 | `USAGE_LIMIT_REACHED` |
| Too many requests (app limit) | 429 | `RATE_LIMITED` |
| Sarvam rate limit | 429 | `UPSTREAM_RATE_LIMITED` |
| Sarvam account has no credits | 402 | `INSUFFICIENT_CREDITS` |
| Key missing or invalid | 503 | `API_KEY_MISSING` / `INVALID_API_KEY` |
| Sarvam down or timed out | 503 / 504 | `UPSTREAM_UNAVAILABLE` / `UPSTREAM_TIMEOUT` |
| Unexpected Sarvam response | 502 | `MALFORMED_RESPONSE` |
| Body larger than 32 KB | 413 | `PAYLOAD_TOO_LARGE` |

## Usage limits

All limits are environment variables. Set them in `backend/.env` or in your shell.

| Variable | Default | Meaning |
|---|---|---|
| `APP_BUDGET_INR` | `80` | Maximum estimated spend through this app. ₹20 of your ₹100 is kept as a reserve |
| `APP_MAX_INPUT_CHARS` | `2000` | Maximum characters per request (also Sarvam Translate's own limit) |
| `APP_MAX_TRANSLATION_CHARS` | `20000` | Total translation characters allowed |
| `APP_MAX_TTS_CHARS` | `20000` | Total speech characters allowed |
| `APP_REQUESTS_PER_MINUTE` | `10` | Paid requests per minute, across all users |
| `PRICE_TRANSLATE_PER_1000` | `2.0` | ₹ per 1,000 translation characters |
| `PRICE_TTS_PER_1000` | `2.0` | ₹ per 1,000 TTS characters |
| `USAGE_STORE_FILE` | `data/usage.json` | Where usage totals are stored |

The speech step also has a hard per-request cap of 2,500 characters, which is Bulbul's API limit. If a translation comes out longer than that, the request is rejected before the speech call is made.

## Estimated costs

These are Sarvam pay-as-you-go prices from the official pricing page. **They exclude GST.**

| Service | Price |
|---|---|
| Sarvam Translate | ₹2.00 / 1,000 characters |
| Bulbul v4 Flash | ₹2.00 / 1,000 characters |
| Both (translate + speak) | **about ₹4.00 / 1,000 input characters** |

What that means for this demo:

| Action | Approx. cost |
|---|---|
| "Hello, how are you?" (19 chars) translated and spoken | about ₹0.08 |
| A 100-character sentence translated and spoken | about ₹0.40 |
| The full ₹80 app budget | 20,000 translated + 20,000 spoken characters, which is **about 1,000 sentences of 20 characters** or **about 200 sentences of 100 characters** |

A typical college demo of 20–50 generations of short sentences costs **₹2–₹10**.

> **GST note:** if Sarvam deducts 18% GST from your prepaid credits as well, real usage would be about 1.18× the app's estimate. ₹80 would then become about ₹94.40, which is still under ₹100. For extra headroom, set `PRICE_TRANSLATE_PER_1000=2.36` and `PRICE_TTS_PER_1000=2.36` so the app's estimates include GST. Your **Sarvam dashboard is always the source of truth**.

## Credit protection

How the backend protects your credits:
- **Reserve before every paid call.** Before contacting Sarvam, the backend checks the remaining budget and character allowance, estimates the cost, and **records it as spent**. A request that could go over the budget is rejected before anything is sent.
- **Reconcile afterwards.** The speech reservation is re-priced to the real translated length, and the budget is checked again before the speech call. If Sarvam definitely refused a call (any 4xx response), the reservation is refunded. Timeouts and 5xx errors stay counted, because Sarvam may have billed them.
- **Hard stop.** Once the budget or a character cap is reached, every paid request returns *"Demo usage limit reached. No further API requests will be made."* and Sarvam is never contacted again. The budget is never raised automatically, and nothing ever buys or recharges credits.
- **Survives restarts.** Totals are saved to `backend/data/usage.json` with an atomic write. Restarting the server does **not** reset the budget. If the file is corrupt, the server refuses to start rather than silently starting again from zero. To reset the budget on purpose, stop the server and delete the file.
- **Rate limit.** At most `APP_REQUESTS_PER_MINUTE` paid requests are allowed per minute.

**Important limitations:**
- The limiter protects **only requests made through this backend**. It cannot see or block other apps, scripts or API keys that use the same Sarvam account. It also cannot control Sarvam's billing; the Sarvam API offers no way to do that.
- **Disable Auto-Recharge** in the Sarvam dashboard. Then the worst case is your prepaid balance, and Sarvam returns `402 insufficient_quota_error` (shown in the app as "The Sarvam account has no credits left") when it runs out.
- Don't share the API key, and create a separate key just for this project so you can revoke it after the demo.
- The backend has no login. Anyone who can reach it on your network can use the demo budget, which is still capped. Don't expose it publicly without adding authentication.

## Security notes

- The Sarvam key exists only in the backend's environment. It is sent only in the `api-subscription-key` header to `api.sarvam.ai`, and it is never logged. `SarvamProperties.toString()` masks it.
- Sarvam failures are logged with the HTTP status and Sarvam's error code only. Request text, response bodies and headers are never logged.
- User text is not stored. Generated audio is kept in memory for at most 30 minutes, under an unguessable ID.
- Input is validated: required fields, length limits, a fixed allow-list of languages and voices, a speed range of 0.5–2.0, and a 32 KB body limit.
- The Android app allows plain HTTP (cleartext) so it can reach a local or LAN demo server. Use HTTPS for any hosted deployment.

## Deployment (optional)

Any platform that runs a Java 21 JAR works, for example Render, Railway, Fly.io or a small VM:

```bash
cd backend && mvn package -DskipTests
java -jar target/bhashavoice-backend-1.0.0.jar
```

- Set the `SARVAM_API_KEY` environment variable in the platform dashboard. Do **not** upload `.env`.
- The server listens on `$PORT` (default 8080). Use `/actuator/health` as the health check.
- Usage is saved to `data/usage.json`. On platforms with temporary disks, mount a persistent volume and set `USAGE_STORE_FILE` to a path on it. Otherwise the budget resets on every redeploy.
- In the app, go to **Settings** and enter `https://your-app.example.com/`.
- Add authentication before sharing a public URL (see the limitations above).

## Troubleshooting

| Problem | Fix |
|---|---|
| App: "Can't reach the BhashaVoice server" | Is the backend running (`curl localhost:8080/api/health`)? On USB, run `adb reverse tcp:8080 tcp:8080` again. On Wi-Fi, check the IP and the firewall. On the emulator, use `10.0.2.2` |
| "The server has no Sarvam API key configured" | Put `SARVAM_API_KEY` in `backend/.env` and restart the backend **from the `backend/` folder** |
| "The server's Sarvam API key is invalid" | Copy the key again from the dashboard. Sarvam returns 403 for a bad key |
| "The Sarvam account has no credits left" | Your Sarvam balance is ₹0 (HTTP 402) |
| "Demo usage limit reached…" | The app budget is used up. This is on purpose. Raise `APP_BUDGET_INR` only if you choose to, or delete `data/usage.json` |
| `INSTALL_FAILED_USER_RESTRICTED` | Xiaomi/Redmi phones: enable **Install via USB** in Developer options |
| Server refuses to start: "Usage file … is unreadable" | `data/usage.json` is corrupt. Fix it, or delete it if you accept resetting the counters |
| No sound | Check the media volume. Saved files are in `Downloads/BhashaVoice/` |

## Tests

- **Backend (28 tests, all mocked, no credits used):** budget maths, reservations, reconciliation, refunds, exhaustion, character caps, persistence and corrupt-file handling, rate limiting, WAV parsing and merging, the Sarvam client (request format, base64 WAV decoding, 402/403/429/5xx mapping, malformed responses, no request when the key is missing), and full HTTP tests (validation, unsupported language or voice, text too long, budget exhaustion blocking calls, upstream refunds, audio download).
- **Live test (opt-in):** `mvn test -Dgroups=live -DexcludedGroups=none`
- **Android:** `./gradlew testDebugUnitTest` (URL normalisation, formatting, file names)
# TextToVoice


## Hosted backend (Vercel, Node.js)

`vercel-backend/` is a Node.js port of the same API (same endpoints and JSON), deployed on Vercel at
**https://bhashavoice-api.vercel.app**, so the phone works anywhere without USB or Wi-Fi to the laptop.

- Secrets live only in Vercel env vars (`SARVAM_API_KEY`, `APP_KEY`), never in the app or the repo.
  The app sends `APP_KEY` as `X-App-Key`; requests without it get 401. The app's copy comes from
  `bhashavoice.appKey` in `android/local.properties` (gitignored).
- Generated audio is stored in Vercel Blob (public unguessable URL, deleted after ~30 minutes).
- **No spend tracking or budget cap** on this backend (deliberate): the only guards are the app key and the
  per-request length limits. The Java backend still has its strict ₹ budget.
- Deploy: `cd vercel-backend && vercel deploy --prod`. Tests: `npm test`.
- In the app: Settings → **Cloud** / **USB cable** / **Emulator** switches the server.
