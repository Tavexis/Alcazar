# Alcazar
<<<<<<< HEAD


<--- THIS PROJECT IS SCRAPPED, PLEASE LOOK ELSEWHERE. SORRY --->


--- THIS IS A TEST NO STREAMING WILL OCCUR, NO FURTHER UPDATES COME ---

A native Android multi-source video streaming app. Kotlin, Jetpack Compose and AndroidX Media3
ExoPlayer — no WebView, no embedded browser.

- **Version:** 1.0.0 (versionCode 1)
- **Package:** `com.alcazar.stream` (debug builds use `com.alcazar.stream.debug`)
- **minimum SDK:** 26 (Android 8.0)
- **compile SDK:** 37.2 (Android 17), **target SDK:** 37
- **Player:** AndroidX Media3 ExoPlayer 1.11.1
- **Build stack:** AGP 9.5.3, Gradle 9.9.3, Kotlin 2.4.10 (AGP built-in Kotlin), Jetpack Compose BOM 2026.12.00

## What is implemented

| Area | Status |
| --- | --- |
| Native Compose UI (dark navy/blue theme, rounded cards) | Implemented |
| Home (featured carousel, categories, continue watching, source status) | Implemented |
| Search (title/genre/description, genre filters) | Implemented |
| Details (backdrop, poster art, year, description, genres, play/resume) | Implemented |
| Full-screen player, landscape, immersive, keep-screen-on | Implemented |
| Play/pause, seek slider, ±10 s, playback speed | Implemented |
| Subtitle selection (CC menu), audio-track selection, video-quality selection | Implemented |
| Buffering indicator, typed error overlay, one automatic retry then manual retry | Implemented |
| Source selection (availability → resolve → validate → play), manual switching | Implemented |
| Four independent configurable provider slots: Light, Nebula, Polaris, Sirius | Implemented |
| HLS (.m3u8), MPEG-DASH (.mpd), progressive MP4 | Implemented (Media3) |
| Demo playback with public test streams | Implemented |
| Provider API contract, HTTPS-only, timeouts, HTTP error mapping | Implemented |
| Unit tests, instrumented navigation tests | Implemented |
| DRM-protected streams | **Not supported** (never bypassed, by design) |
| Live provider endpoints | **Not bundled** (operator credentials required) |

## Project layout

```
alcazar/
├── app/src/main/java/com/alcazar/stream/
│   ├── MainActivity.kt                 # single activity, edge-to-edge Compose host
│   ├── AlcazarApplication.kt           # app-level container + Coil image loader
│   ├── di/AppContainer.kt              # manual dependency wiring
│   ├── data/
│   │   ├── model/MediaModels.kt        # Video, VideoSource, SubtitleTrack, StreamKind
│   │   ├── net/ProviderException.kt    # typed provider/network errors
│   │   ├── provider/
│   │   │   ├── ProviderAdapter.kt      # provider contract + availability model
│   │   │   ├── ProviderConfig.kt       # four configurable slots
│   │   │   ├── HttpProviderAdapter.kt  # configurable HTTP implementation
│   │   │   ├── ProviderDtos.kt         # documented JSON contract
│   │   │   ├── ProviderRegistry.kt
│   │   │   └── DemoCatalog.kt          # verified public test media
│   │   ├── repository/
│   │   │   ├── CatalogRepository.kt    # aggregates slots, probes availability
│   │   │   ├── StreamResolver.kt       # availability → resolve → validate
│   │   │   ├── SettingsRepository.kt
│   │   │   └── WatchHistoryRepository.kt
│   │   └── validation/SourceValidator.kt
│   ├── player/
│   │   ├── Media3PlayerManager.kt      # ExoPlayer, tracks, retry, state
│   │   ├── PlayerViewModel.kt
│   │   └── PlaybackState.kt
│   └── ui/
│       ├── navigation/AlcazarNavHost.kt
│       ├── screens/                    # Home, Search, Details, Player, Settings + VMs
│       ├── components/                 # cards, chips, provider rows, icons
│       └── theme/                      # dark navy/blue Material 3 theme
├── app/src/main/assets/posters/        # locally generated demo poster art
├── app/src/main/assets/subtitles/      # demo WebVTT tracks
├── app/src/test/                       # 23 JVM unit tests
├── app/src/androidTest/                # startup/navigation/rotation tests
├── dist/                               # built debug + release APKs
├── keystore.properties                 # local signing config (gitignored)
└── alcazar-release.jks                 # local signing key (gitignored)
```

Networking, provider integration, UI and playback are separated: UI never creates an HTTP client
or a player, providers never touch Compose, and `Media3PlayerManager` only sees validated sources.

## Provider model

The four slots (`Light`, `Nebula`, `Polaris`, `Sirius`) are **configurable identifiers, not public
APIs**. The app ships **no provider URLs, no server addresses and no credentials**.

Each slot has its own settings:

- enabled / disabled
- **demo mode** (on by default) — serves the built-in public test catalog
- authorised API base URL (HTTPS only)
- optional access token (sent as `Authorization: Bearer …`)

Out of demo mode with no endpoint, the slot reports *"No authorised API configured"* and
`missingIntegration = true`. It never guesses a provider URL.

### Contract a provider operator must document

Base URL must be HTTPS. Optional bearer token from Settings.

| Method & path | Response |
| --- | --- |
| `GET /v1/health` | any `2xx` when the slot is healthy |
| `GET /v1/catalog` | `{"items":[ProviderItemDto…]}` |
| `GET /v1/items/{id}` | `ProviderItemDto` |
| `GET /v1/items/{id}/sources` | `{"sources":[ProviderSourceDto…]}` |

```json
// ProviderItemDto
{"id":"m1","title":"Movie","description":"…","year":2021,
 "posterUrl":"https://cdn.example/p.jpg","backdropUrl":"https://cdn.example/b.jpg",
 "genres":["Drama"],"durationMinutes":101}

// ProviderSourceDto
{"url":"https://cdn.example/master.m3u8","type":"HLS","label":"Adaptive HLS",
 "quality":"auto",
 "subtitles":[{"url":"https://cdn.example/en.vtt","language":"en","label":"English"}]}
```

`type` accepts `HLS`/`m3u8`, `DASH`/`mpd`, `MP4`/`progressive` (and related MIME types). If omitted,
the format is inferred from the URL extension. Sources are rejected before playback if they are not
HTTPS, contain embedded credentials, have no host, or have an unsupported format.

Timeouts: connect 10 s, read 20 s, call 30 s. HTTP errors map to typed failures (401/403 → auth,
404, 429 → rate limit, 5xx → server), and messages never include the token. The app respects
provider rate limits by making a single availability probe and a single resolution attempt per
user action.

Do not integrate a provider unless its operator explicitly permits third-party access and supplies
the documentation above.

## Demo media

Demo mode is labelled throughout the UI. It exists so playback can be verified without fabricating
a provider API. All URLs are public test/authorised open media and were reachability-checked:

- **HLS:** `test-streams.mux.dev` (Mux test stream), Apple `devstreaming-cdn.apple.com` BipBop
  reference stream, `storage.googleapis.com/shaka-demo-assets/bbb-dark-truths-hls` (Shaka demo)
- **MPEG-DASH:** `dash.akamaized.net/akamai/bbb_30fps` (Akamai test asset),
  `storage.googleapis.com/shaka-demo-assets/angel-one` (Shaka demo)
- **MP4:** W3C `media.w3.org` Sintel trailer, Blender `download.blender.org` Sintel trailer 720p,
  `test-videos.co.uk` Big Buck Bunny 10 s H.264 clip

Titles are Blender open-movie/test-asset names; poster art is locally generated abstract artwork.
The demo WebVTT files are sample captions, not the films' real subtitles.

## Build

### Requirements

- JDK 17+ (the bundled local toolchain uses JDK 21)
- Android SDK platform **37.2**, build-tools 36.0.0+ (installed)
- Gradle is provided via the wrapper; no global install needed

### Android Studio

Open the `alcazar` folder. Studio will use `local.properties` (`sdk.dir`) or its own SDK path. Sync
and run. `compileSdk` uses the AGP 9 block syntax with `minorApiLevel = 2`.

### Command line

```bash
cd alcazar
export ANDROID_HOME=/path/to/Android/Sdk
export JAVA_HOME=/path/to/jdk-21
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
```

This repository includes a self-contained toolchain under `.toolchain/` (gitignored), used for the
verified builds:

```bash
export JAVA_HOME="$PWD/.toolchain/jdk-21.0.13.1+2"
export ANDROID_HOME="$PWD/.toolchain/android-sdk"
export GRADLE_USER_HOME="$PWD/.gradle-home"
./gradlew :app:assembleDebug :app:assembleRelease
```

Outputs:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`
- copies for distribution in `dist/alcazar-1.0.0-debug.apk` and `dist/alcazar-1.0.0-release.apk`

Release builds enable R8 minification and resource shrinking.

## Signing

A local key was generated with `keytool` (RSA 4096, 10 000-day validity) and configured through
gitignored `keystore.properties`:

```properties
storeFile=alcazar-release.jks
storePassword=…
keyAlias=alcazar
keyPassword=…
```

Regenerate on another machine:

```bash
keytool -genkeypair -v -keystore alcazar-release.jks -alias alcazar \
  -keyalg RSA -keysize 4096 -validity 10000 \
  -dname "CN=Alcazar Demo, OU=Mobile, O=Alcazar, L=Local, ST=Local, C=US"
```

Then create `keystore.properties` with the same alias and passwords. If the properties file is
absent the release build falls back to the debug key so the project still compiles, but such an APK
is not suitable for distribution. **Never commit `*.jks`, `*.keystore` or `keystore.properties`** —
they are in `.gitignore`.

Verify the signature:

```bash
$ANDROID_HOME/build-tools/37.0.0/apksigner verify --print-certs \
  dist/alcazar-1.0.0-release.apk
```

## Install and update

```bash
adb install -r dist/alcazar-1.0.0-release.apk
adb shell am start -n com.alcazar.stream/.MainActivity
```

- Debug APK uses `com.alcazar.stream.debug` and can be installed alongside release.
- Updating requires the same signing key as the installed build. A build signed with a different key
  must be uninstalled first (`adb uninstall com.alcazar.stream`), which removes local settings and
  history.
- Bump `versionCode`/`versionName` in `app/build.gradle.kts` for each new release.

## Tests

JVM unit tests (23, run and passing):

```bash
./gradlew testDebugUnitTest
```

Covers HTTPS-only validation, format detection, demo catalog integrity, provider HTTP contract
parsing, auth/5xx/429 mapping, missing-integration reporting, disabled providers, and the full
availability → resolve → validate pipeline including preference for HLS.

Instrumented tests (startup, catalog rendering, search navigation, settings/provider slots, activity
recreation):

```bash
./gradlew connectedDebugAndroidTest
```

They need a running emulator/device.

## Security

- No private API keys, provider URLs or credentials in the APK or repository.
- Tokens are entered at runtime and stored in app-private `SharedPreferences`, excluded from cloud
  backup and device transfer. They are not encrypted at rest; use short-lived operator tokens.
- `usesCleartextTraffic=false` plus a network security config that trusts only system CAs.
- Playback sources must be HTTPS; URLs embedding credentials are rejected.
- DRM/authentication is never bypassed. Encrypted streams are simply not handled.
- Provider error messages never echo tokens.

## Verification (7 Dec 2026)

- **Build:** `assembleDebug`, `assembleRelease`, `assembleDebugAndroidTest` all succeed.
- **Unit tests:** 23/23 pass (`testDebugUnitTest`).
- **Release APK:** signed with the local RSA-4096 key, `apksigner verify` passes, `targetSdk 37`.
- **Install/launch:** `dist/alcazar-1.0.0-release.apk` installed and launched on an Android 16
  (API 36) x86_64 emulator; no crash, home shows *4 of 4 sources available*.
- **End-to-end HLS playback:** Big Buck Bunny resolved from the Light slot, player opened
  full-screen landscape (2400×1080), ExoPlayer/MediaCodec created the audio and video decoders and
  the film rendered.
- **Screenshots:** `docs/screenshots/home.png`, `docs/screenshots/player.png`.
- **Covered by unit tests:** provider availability, disabled/missing endpoint, auth failure (token
  not leaked), 5xx/429 mapping, catalog/source DTO parsing, HTTPS/invalid URL rejection, HLS
  preference, empty-source failure, demo catalog formats.
- **Not yet exercised manually:** DASH/MP4 demo titles, subtitle/audio/quality menus, source
  switching during playback, background/foreground resume. Instrumented tests compile but were not
  run on the emulator before delivery.

## Known limitations

- Live provider integration is absent until an operator supplies an authorised endpoint and
  documentation; the four slots clearly report that state instead of inventing APIs.
- DRM-protected content is not supported.
- The demo catalog is fixed (5 titles) and uses public test streams, not a real content catalogue.
- Provider config is local only (no accounts or sync).
- `Icons.Filled.ArrowBack` and the `Slider` float overload are deprecated in the current Compose
  version; they still work and only produce build warnings.
=======
A free media streaming service
>>>>>>> 8f9daa984f4913e4426f8abb8cb682c1b968d5b5
