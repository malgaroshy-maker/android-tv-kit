# Smart Assist (`com.tv.smartassist`) â€” Complete Architecture & Session Documentation

## 1. Target Device & Build Environment

- **Device:** EVVOLI R4 Android TV 11 (`rtd2851m`, 2 GB RAM, `ar_DZ` RTL locale, `Africa/Tripoli` EET timezone) connected over Wi-Fi ADB (`<TV-IP>:5555`).
- **Debloat & Replacement:** Disabled stock Google Assistant (`com.google.android.katniss`) and `com.apps.wwalexa` for user `0` (`pm disable-user --user 0`) and bound `com.tv.smartassist/.AssistantVoiceInteractionService` (`AssistantSessionService`) as the system `VoiceInteractionService` triggered by the remote Mic/Assist button (`KEYCODE_ASSIST`).
- **Build Toolchain:** Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 (`compileSdk 34`, `minSdk 26`, `targetSdk 34`, `minifyEnabled true`), requiring **JDK 17** (`C:\Program Files\Microsoft\jdk-17.0.18.8-hotspot`, configured via `gradle.properties` and `$env:JAVA_HOME`).
- **Secrets Storage:** API key and IPTV credentials live exclusively in `<kit>\.env` (`gemini_api`, `iptv_user` / fallback `iptv_usee`, `iptv_pass`) and are pushed to TV `SharedPreferences` via `ConfigReceiver` (`SET_CONFIG`) â€” never hardcoded in source or APK assets.

---

## 2. Problems Diagnosed & Fixes Implemented

### A. Microphone Silence ("Didn't Catch That") & Voice Latency
- **Root Cause:** Inspecting `/vendor/etc/audio_policy_configuration.xml` on the TV revealed the `16 kHz` `Built-In Mic` route was silent (`-93.5 dB`), whereas the `48 kHz PCM_16_BIT` `primary input` route carries the remote microphone. Additionally, synchronous chime delays and loose non-speech RMS thresholds wasted upload/API time on room noise.
- **Fix ([VoiceRecorder.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/VoiceRecorder.kt)):**
  - Acquires `AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE`, initializes and starts `AudioRecord` at `48000 Hz` (`PCM_16_BIT`) first, plays a non-blocking async ready beep (`playReadyChimeAsync`), skips initial button click/chime pop frames (`POP_GUARD_FRAMES = 3`), applies VAD (`TRAILING_SILENCE_MS = 400L`, `POST_ROLL_FRAMES = 4`, `NO_SPEECH_TIMEOUT_MS = 3400L`, `MIN_FALLBACK_AUDIBLE_RMS = 115.0`), trims leading/trailing silence, and downsamples 3:1 in memory to `16 kHz` WAV before upload.

### B. Gemini API Migration, Rate Limits & Speed
- **Root Cause:** Legacy `gemini-2.5-*` models were replaced, Free Tier `google_search` grounding had 0 quota (`429`, wasting ~300â€“600 ms per web query), recommendations ran 2 sequential Gemini calls even for simple category/year filters, and IPv6/connection cold starts added overhead.
- **Fix ([GeminiClient.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/GeminiClient.kt), [ConfigStore.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/ConfigStore.kt), [AssistantController.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AssistantController.kt)):**
  - Migrated to `POST https://generativelanguage.googleapis.com/v1beta/interactions` (`store = false`) with IPv4-first DNS, `ConnectionPool(4, 5, TimeUnit.MINUTES)`, HTTP timing telemetry (`TimingListener`), and `4.5s` read / `5.5s` call fail-fast timeouts (`fastClient`).
  - Failover chain honoring Free Tier limits:
    - Primary fast audio+JSON: `gemini-3.5-flash-lite` (`15 RPM / 250K TPM / 500 RPD`, `thinking_level="minimal"`).
    - Backup fast: `gemini-3.1-flash-lite` (`thinking_level="minimal"`).
    - Deep reasoning / fallback: `gemini-4-hydrogen` (`5 RPM / 250K TPM / 20 RPD`, `thinking_level="low"`).
    - Neural TTS: `gemini-3.8-flash-lite-tts` (`3 RPM / 10K TPM / 10 RPD`), reserved for answers `> 100` chars with instant local `TtsSpeaker` (`GoogleTtsService`) fallback.
  - Removed the 0-quota `google_search` call from `answerDeepOrSearch`.
  - Split recommendations cleanly: straightforward category/language/year queries resolve in **1 Gemini call** via local picking (`MovieCatalog.pickMoviesLocal`, `WizziCatalog.pickSeriesLocal`), reserving the 2nd semantic pass (`GeminiClient.pickFromCatalog`) for plot/actor/similarity prompts (`TextNorm.needsSemanticPick`).

### C. Catalog Search Latency Bug (`TextNorm`)
- **Root Cause:** Running uncached regex compilations (`Regex(...)`) and 35 recursive phrase-alias replacements inside 896-item `findBestMatch` loops caused heavy CPU/GC stalls (`>10s` during `ConfigReceiver` broadcast tests).
- **Fix ([TextNorm.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TextNorm.kt), [MovieCatalog.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/MovieCatalog.kt), [WizziCatalog.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/WizziCatalog.kt)):**
  - Precompiled all regexes once, lazily normalized aliases once with an ASCII fast-path (`hasNonAscii`), and prepared query tokens once (`TextNorm.prepare`) outside catalog loops (`scorePrepared`).
  - Added channel-number preservation (`4k` kept distinct from channel numbers like `4`) and foreign-feed weighting (`FR:`/`ES:`/`IT:`/`US:` `-60.0` penalty unless explicitly requested; `+15` vs `-15` for `4K` vs `HD` preference).

### D. Wizzi IPTV Integration (Movies, Live TV, Series & Watch Progress)
- **Wizzi (`http://wizzitv.ly/player_api.php`) Catalogs Synced:**
  - **Live TV:** **115 channels** across 11 categories (`Bein Sports 4K`, `Bein Sport`, `Arabic Sports`, `Europe Channels`, `Onc & Alwan`, `Bein Entertainment`, `OSN`, `MBC`, `News`, `Libya`, `ARABIC KIDS`).
  - **Series:** **253 shows** across 7 categories (`Ø±Ù…Ø¶Ø§Ù† 2026`, `Ø±Ù…Ø¶Ø§Ù† 2025`, `Ø±Ù…Ø¶Ø§Ù† 2024`, `Ù…Ø³Ù„Ø³Ù„Ø§Øª Ø¹Ø±Ø¨ÙŠ`, `Ù…Ø³Ù„Ø³Ù„Ø§Øª ØªØ±ÙƒÙŠ`, `Ù…Ø³Ù„Ø³Ù„Ø§Øª Ø§Ø¬Ù†Ø¨ÙŠØ©`, `Ø±Ø³ÙˆÙ… Ù…ØªØ­Ø±ÙƒØ©`).
  - **VOD Movies:** Prioritizes the **773 verified titles** bundled in `assets/movies-working.csv` (`verified = true`), merges newly added Wizzi VOD titles (**896 total** on server, `verified = false`) into `filesDir/wizzi_cache.json`, inherits known `container_extension` values to skip `get_vod_info` hops, and HTTP `HEAD`-probes unverified streams before playback.
  - **Series Episode Resume:** Persists per-series watch history (`SharedPreferences` `smart_assist_series_progress`) to auto-resume the next episode when launched via Smart Assist, start at S01E01 for new shows, honor explicit `season`/`episode` requests, and support `"next episode"`.

### E. Stuck `"IPTV Smarters Pro"` Header & Live Stream Reliability
- **Root Cause:**
  1. Decompiling IPTV Smarters (`com.nst.iptvsmarterstvbox`) showed its custom fullscreen players (`NSTIJKPlayer*`, `HoneyPlayer`) are non-exported, while its only exported player (`.view.demo.PlayerActivity`) wraps Google's sample ExoPlayer inside an `AppCompat` ActionBar permanently pinned with `"IPTV Smarters Pro"` and ignores the `"title"` Intent extra.
  2. Live HLS playlists (`live/.../<id>.m3u8`) on Wizzi's XUI backend returned cold `404 Not Found` (`nginx`) when the on-demand HLS packager hadn't spun up segments for a channel yet (`beIN SPORTS 2 4K` id `8357`), whereas raw MPEG-TS (`live/.../<id>.ts`) returned `200 OK` (`video/mp2t`) immediately.
  3. Sharing an API `OkHttpClient` with `callTimeout = 8s` caused `ExoPlayer`'s `OkHttpDataSource` to abort continuous video streams after 8 seconds.
- **Fix ([TvPlayerActivity.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TvPlayerActivity.kt), [activity_tv_player.xml](./source/tv-assistant/app/src/main/res/layout/activity_tv_player.xml), [XtreamClient.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/XtreamClient.kt)):**
  - Built an integrated fullscreen AndroidX Media3 `ExoPlayer` (`media3-exoplayer`, `media3-exoplayer-hls`, `media3-ui`, `media3-datasource-okhttp` `1.4.1`) with `Theme.SmartAssist.Player` (`NoActionBar.Fullscreen`) and LTR-locked OSD bars (`android:layoutDirection="ltr"`).
  - Header displays channel/movie/series title, live `Now` / `Next` EPG schedule, resolution pill (`4K`/`1080p`/`720p`), and local clock, fading out automatically after **4 seconds** (staying visible while VOD/Series playback is paused).
  - Supports D-pad `OK` (toggle OSD/pause), `â–²`/`â–¼` (Live channel zap / focus Next Ep), `â—„`/`â–º` (10s seek on VOD/Series), auto-advance on Series episode end, automatic Media3 audio focus ducking/pause during voice capture, `callTimeout = 0` / `readTimeout = 15s` streaming client, `.ts` primary Live TV transport with `.m3u8` single-retry failover, and Smarters/VLC fallback if needed.

### F. Inaccurate Provider EPG ("Barcelona in La Liga on beIN Sports 2")
- **Root Cause:** Querying `wizzitv.ly/player_api.php?...&action=get_short_epg` revealed matching Africa/Cairo timestamps (`+0200`), but Wizzi mapped **French/US** XMLTV IDs (`BEINSPT` `lang=fr` Bundesliga, `BEINS2` Handball, `BEINSP5..9` `SIGN OFF`) onto MENA Arabic `beIN SPORTS 1â€“9 4K` channels.
- **Fix ([EpgManager.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/EpgManager.kt), [TextNorm.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TextNorm.kt)):**
  - Integrated streaming `XmlPullParser` (`GZIPInputStream`) over **Open-EPG Qatar** (`https://www.open-epg.com/files/qatar1.xml.gz`, ~28 KB, cached 2h) covering all MENA beIN Sports feeds (`31` channels parsed, showing e.g. `Deportivo La Coruna vs Barcelona - Spanish LaLiga 2026/2027 - Week 14` `16:45â€“19:45` on `beIN SPORTS 2 4K`).
  - Integrated whitelisted streaming over **epgshare01 AE1** (`https://epgshare01.online/epgshare01/epg_ripper_AE1.xml.gz`, cached 4h) filtering to `20` Arabic general/news/sports/kids channels (`MBC 1â€“4`, `MBC Drama`, `MBC Masr 2`, `Al Jazeera`, `Al Arabiya`, `Al Hadath`, `Sky News Arabic`, `France 24 Arabic`, `TRT News Arabic`, `AD Sports 1â€“2`, `Libya Sport 1â€“2`, `Libya Al Ahrar`, `Libya Alhadath`, `Libya Alrasmia`, `Spacetoon`), retaining Wizzi `get_short_epg` only for European/CNN channels.
  - Added schedule search (`EpgManager.searchSchedule`) with Arabic/English football club aliases (`Barcelona`/`Ø¨Ø±Ø´Ù„ÙˆÙ†Ø©`, `Real Madrid`/`Ø±ÙŠØ§Ù„ Ù…Ø¯Ø±ÙŠØ¯`, `Arsenal`, `Liverpool`, `Manchester City/United`, `USMA`, etc.) so `"where is Barcelona playing?"` or `"play the Barcelona match"` finds and tunes directly to the live channel.

---

## 3. Application Source & Resource Map (`<kit>\tv-assistant`)

| File | Responsibility |
| :--- | :--- |
| [AndroidManifest.xml](./source/tv-assistant/app/src/main/AndroidManifest.xml) | Permissions (`RECORD_AUDIO`, `PACKAGE_USAGE_STATS`, `KILL_BACKGROUND_PROCESSES`, `INTERNET`), exported `AssistActivity`, `TvPlayerActivity` (`Theme.SmartAssist.Player`), `VoiceInteractionService`, and `ConfigReceiver` actions. |
| [build.gradle](./source/tv-assistant/app/build.gradle) | Core Android/Coroutines/OkHttp + Media3 `1.4.1` (`exoplayer`, `exoplayer-hls`, `ui`, `datasource-okhttp`). |
| [SmartAssistApp.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/SmartAssistApp.kt) | Startup pre-warming for `AppCatalog`, `WizziCatalog`, `EpgManager`, `MovieCatalog`, `GeminiClient`, and local `TtsSpeaker`. |
| [VoiceRecorder.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/VoiceRecorder.kt) | `48 kHz -> 16 kHz` WAV recorder, async ready chime, pop guard, and VAD silence trimming. |
| [GeminiClient.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/GeminiClient.kt) | Interactions API audio+JSON classifier, failover chain, `pickFromCatalog`, and `3.8-flash-lite-tts` (>100 chars). |
| [AssistantController.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AssistantController.kt) | Orchestrates voice overlay, local vs Gemini catalog picks, EPG/match lookup, Live TV/Series/Movie playback, and `PerfLog`. |
| [TvPlayerActivity.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TvPlayerActivity.kt) | Fullscreen Media3 player with 4s auto-hiding header/footer HUD, channel surfing, seek, Next Episode, and retry failover. |
| [XtreamClient.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/XtreamClient.kt) | Resolves Wizzi Live `.ts`, Movie `.mp4`/`.mkv`, and Series episode streams and delegates to `TvPlayerActivity` + EPG/fallback. |
| [WizziCatalog.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/WizziCatalog.kt) | Syncs/caches Live TV (115), Series (253), and VOD (896) from Wizzi and persists per-series watch progress. |
| [MovieCatalog.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/MovieCatalog.kt) | Merges verified `assets/movies-working.csv` (773) with live Wizzi VOD extras and provides fast matching/local picks. |
| [EpgManager.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/EpgManager.kt) | Streaming XMLTV EPG sync (`Open-EPG Qatar` + whitelisted `epgshare01 AE1`), Now/Next guides, and match search. |
| [TextNorm.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TextNorm.kt) | Precompiled multilingual Arabic/Darija/French/English normalization, alias expansion, and scored fuzzy matching. |
| [AppCatalog.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AppCatalog.kt) | Caches installed TV apps (`SmartTube`, `IPTV Smarters`, `Yacine TV`, `MATVT Mouse Toggle`, etc.) with aliases. |
| [TvActionExecutor.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TvActionExecutor.kt) | Executes app launch/kill (`UsageStatsManager`), SmartTube/YouTube search (`youtube://search?q=...`), volume, media keys, Projectivy HDMI/TV inputs, and settings. |
| [ConfigStore.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/ConfigStore.kt) | Manages `.env`-pushed secrets and daily Free Tier cooldowns for `gemini-4-hydrogen` / `gemini-3.8-flash-lite-tts`. |
| [ConfigReceiver.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/ConfigReceiver.kt) | ADB broadcast receiver for headless config injection, log dumps, and automated end-to-end smoke testing. |
| [PerfLog.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/PerfLog.kt) | Rolling `filesDir/perf.log` (60 entries) so high-volume TV `RtkTv` logcat spam never erases timing records. |
| [TtsSpeaker.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/TtsSpeaker.kt), [WaveformView.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/WaveformView.kt), [MainActivity.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/MainActivity.kt), [AssistActivity.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AssistActivity.kt), [AssistantVoiceInteractionService.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AssistantVoiceInteractionService.kt), [AssistantSessionService.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AssistantSessionService.kt), [AssistantRecognitionService.kt](./source/tv-assistant/app/src/main/java/com/tv/smartassist/AssistantRecognitionService.kt) | Hybrid local/WAV TTS playback, overlay waveform visualizer, TV status screen, and Android `VoiceInteraction` / `RecognitionService` entrypoints. |

---

## 4. ADB Operations & Diagnostic Commands

```powershell
# Build release APK (Windows PowerShell)
$env:JAVA_HOME = 'C:\Program Files\Microsoft\jdk-17.0.18.8-hotspot'
Set-Location <kit>\tv-assistant
.\gradlew.bat assembleRelease --no-daemon

# Install & grant required permissions
<kit>\platform-tools\adb.exe install -r <kit>\tv-assistant\app\build\outputs\apk\release\app-release.apk
<kit>\platform-tools\adb.exe shell "pm grant com.tv.smartassist android.permission.RECORD_AUDIO"
<kit>\platform-tools\adb.exe shell "appops set com.tv.smartassist GET_USAGE_STATS allow"

# Push API/IPTV config from .env (replace placeholders with .env values)
adb shell "am broadcast -a com.tv.smartassist.SET_CONFIG -n com.tv.smartassist/.ConfigReceiver --es api_key '<GEMINI_API>' --es iptv_server 'http://wizzitv.ly' --es iptv_user '<USER>' --es iptv_pass '<PASS>'"

# Diagnostic & Playback test broadcasts
adb shell "am broadcast -a com.tv.smartassist.DUMP_PERF -n com.tv.smartassist/.ConfigReceiver"
adb shell "am broadcast -a com.tv.smartassist.REFRESH_WIZZI -n com.tv.smartassist/.ConfigReceiver"
adb shell "am broadcast -a com.tv.smartassist.GET_EPG -n com.tv.smartassist/.ConfigReceiver --es channel_name 'beIN Sports 2'"
adb shell "am broadcast -a com.tv.smartassist.FIND_EPG -n com.tv.smartassist/.ConfigReceiver --es query 'Barcelona'"
adb shell "am broadcast -a com.tv.smartassist.PLAY_LIVE -n com.tv.smartassist/.ConfigReceiver --es channel_name 'beIN Sports 2'"
adb shell "am broadcast -a com.tv.smartassist.PLAY_MOVIE -n com.tv.smartassist/.ConfigReceiver --es movie_name 'Dune: Part Two'"
adb shell "am broadcast -a com.tv.smartassist.PLAY_SERIES -n com.tv.smartassist/.ConfigReceiver --es series_name 'Squid Game' --ei season 1 --ei episode 1"
adb shell "am broadcast -a com.tv.smartassist.PLAY_SERIES -n com.tv.smartassist/.ConfigReceiver --ez next true"
```

---

## 5. Verification Snapshot (Latest Build on `<TV-IP>:5555`)

- **Gradle Build & Install:** `assembleRelease` succeeded cleanly (`BUILD SUCCESSFUL`); `adb install -r` returned `Success`.
- **Voice Binding:** `dumpsys voiceinteraction` confirmed `com.tv.smartassist/.AssistantVoiceInteractionService` (`Session service=com.tv.smartassist.AssistantSessionService`).
- **EPG & Match Search (`ConfigReceiver` logs):**
  - `GET_EPG 'beIN SPORTS 2 4K'`: `Deportivo La Coruna vs Barcelona - Spanish LaLiga 2026/2027 - Week 14 until 19:45. Next at 19:45: Real Madrid vs PSV Eindhoven - UEFA Champions League MD5.`
  - `FIND_EPG 'Barcelona'`: `[beIN SPORTS 2 4K] live=true | Deportivo La Coruna vs Barcelona - Spanish LaLiga 2026/2027 - Week 14 (16:45-19:45)`.
  - `GET_EPG 'MBC 1'`: `Travel Road until 18:30. Next at 18:30: The Distant City.`
- **Built-in Media3 Player (`TvPlayerActivity`):**
  - `beIN SPORTS 2 4K` (`.ts`): decoded `video_decoder.hevc` (`1920x1080`) in `< 1s`; screenshot inspection confirmed the aligned top header (`beIN SPORTS 2 4K` + live Barcelona match + `LIVE â€¢ 1080p` + clock) and verified it auto-hid cleanly after ~4 seconds with no errors.
  - `Dune: Part Two (2024)` (verified `.mp4`) and `Squid Game S01E01` (`.mp4`) both launched and stayed active inside `TvPlayerActivity` (`9s` continuous playback test passed with zero `SmartAssistPlayer` errors).
- **Previous Live Microphone `PerfLog` Measurements (pre-player upgrade):** Voice turns recorded at `rec=1817â€“6070ms` and `gem=1204â€“2049ms` on `gemini-3.5-flash-lite` (covering SmartTube search, movie recommendation, movie playback, and closing the foreground app).

