# VocalVerse — Multilingual voice generator

Type text in one Indian language (or English). VocalVerse translates it into another language and reads it
aloud in a young female voice. You can play, seek, replay and save the audio.

- **Translation:** Sarvam Translate. **Speech:** Sarvam Bulbul v4 Flash.
- **11 languages:** English, Hindi, Bengali, Gujarati, Kannada, Malayalam, Marathi, Odia, Punjabi, Tamil, Telugu.
- **Voice and speed:** pick a voice per language, speed 0.5×–2×.
- **UI:** claymorphism, light and dark themes, animated launch intro.
- **Saves audio** as WAV to `Downloads/BhashaVoice` (no permission needed).

## How it works

```
Android app  ──►  Backend  ──►  Sarvam API
(no API key)      (holds the key)
```

The app never contains the Sarvam key. It talks to a backend, and the backend calls Sarvam. There are two
interchangeable backends with the same API, and the app can connect to either one in three ways:

| Mode | Backend | Phone connects via | Works |
|---|---|---|---|
| **Cloud** (default) | `vercel-backend/` (Node.js on Vercel) | Internet | Anywhere |
| **USB** | `backend/` (Java Spring Boot) on your PC | `adb reverse` | Phone plugged in |
| **Wi-Fi** | `backend/` on your PC | PC's LAN IP | Same network |

Switch in the app: **Settings → Cloud / USB cable / Emulator**, or type any URL.

## Setup

You need a **Sarvam API key** (https://dashboard.sarvam.ai). Never commit it.

### 1. Cloud backend (Vercel)

Requires Node 22 and the Vercel CLI (`npm i -g vercel`, then `vercel login`).

```bash
cd vercel-backend
npm install && npm test
vercel link                                   # create/link a project
vercel blob store add <name>                  # answer yes to link it (stores the audio files)
vercel env add SARVAM_API_KEY production --sensitive
vercel env add APP_KEY production --sensitive # any long random string, e.g. `openssl rand -hex 24`
vercel deploy --prod
```

The app sends `APP_KEY` in an `X-App-Key` header; requests without it get 401. This backend has **no spend
limit**, so keep the key private and watch your Sarvam credits.

### 2. Local backend (Java, for USB or Wi-Fi)

Requires JDK 21 and Maven.

```bash
cd backend
cp .env.example .env          # put your key in SARVAM_API_KEY=
mvn test                      # 28 tests, all mocked, no credits used
mvn spring-boot:run           # http://localhost:8080
```

It enforces a hard budget (default ₹80, ₹2 per 1,000 characters, tracked in `backend/data/usage.json`) and
stops with *"Demo usage limit reached"*. Limits are set by env vars, see `backend/.env.example`.

### 3. Android app

Requires Android Studio (or the SDK) with Android 10+ on the phone (minSdk 29).

1. Create `android/local.properties` (gitignored):
   ```
   sdk.dir=/path/to/Android/Sdk
   bhashavoice.appKey=<the same APP_KEY you gave Vercel>
   ```
2. Set the default server in `android/gradle.properties` (`bhashavoice.backendUrl=https://<your-project>.vercel.app/`).
3. Build and install:
   ```bash
   cd android
   ./gradlew installDebug               # to a connected phone
   ./gradlew assembleDebug              # APK: app/build/outputs/apk/debug/app-debug.apk
   ```

### Run it

- **Cloud:** open the app and use it. Nothing else needs to be running.
- **USB:** start the local backend, plug the phone in (USB debugging on), then
  `adb reverse tcp:8080 tcp:8080`. In the app choose **USB cable**. Run `adb reverse` again after each replug.
  On Xiaomi phones also enable *Developer options → Install via USB*.
- **Wi-Fi:** start the local backend, find your PC's IP, and in the app enter `http://<PC-IP>:8080/`.
  Both devices must be on the same network and the PC firewall must allow port 8080.
- **Emulator:** choose **Emulator** (`http://10.0.2.2:8080/`).

## API

Both backends expose the same JSON API. The cloud one needs the `X-App-Key` header on everything except `/api/health`.

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/health` | Status and whether the key is configured |
| GET | `/api/languages` | Languages, voices and default voice |
| POST | `/api/translate` | `{text, sourceLanguage, targetLanguage}` → translated text |
| POST | `/api/speech/generate` | Same plus optional `voice`, `speed` → text + `audioUrl` (WAV) |
| GET | `/api/usage` | Spend so far (Java backend only) |

Errors look like `{"code": "...", "message": "..."}`. Limits: 2,000 characters per request.

## Project layout

```
android/          Android app (Java, XML, Material 3, Retrofit)
backend/          Java Spring Boot backend, with the budget limiter
vercel-backend/   Node.js backend for Vercel
release/          Built APK to share
```

## Troubleshooting

| Problem | Fix |
|---|---|
| "Can't connect to the server" | Check the URL in Settings. Cloud: `curl <url>/api/health`. USB: re-run `adb reverse`. Wi-Fi: check IP and firewall. |
| "not authorised" (401) | The app's `bhashavoice.appKey` doesn't match Vercel's `APP_KEY`. Rebuild the app after changing it. |
| "Demo usage limit reached" | Java backend's budget is used up. Raise `APP_BUDGET_INR` deliberately, or delete `backend/data/usage.json` to reset. |
| Install fails with `INSTALL_FAILED_USER_RESTRICTED` | Xiaomi: enable *Install via USB* in Developer options. |

## Security

- The Sarvam key lives only in `backend/.env` or Vercel env vars, and is never logged or sent to the app.
- The app key is inside the APK, so only share the APK with people you trust.
- Voices are checked to be female by measuring pitch; Tamil, Punjabi, Malayalam and Odia borrow female voices from
  other languages, so their accent may be slightly less native.
