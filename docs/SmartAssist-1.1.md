# Smart Assist 1.1.0 — what changed (2026-11-29)

Source: https://github.com/malgaroshy-maker/smart-assist-tv (also in `source/tv-assistant.zip`). The audit and plan
behind this release are `AUDIT.md` and `PLAN.md` in that repo. The 1.0 architecture is described in `SmartAssist-technical.md`.

## Security
- `ConfigReceiver` now requires `android.permission.DUMP`, so only `adb shell` can send `SET_CONFIG`, `PLAY_*`,
  `GET_EPG`, `FIND_EPG`, `REFRESH_WIZZI`, `DUMP_PERF` and `TEST_TEXT`. In 1.0 any app could redirect the IPTV login to
  its own server.
- `Redact.url()` / `Redact.text()` mask Xtream credentials in every log and PerfLog line.

## Answers and routing
- `web_search`, `deep_answer` and `series_info` use `tools:[{type:"google_search"}]` again.
  - On HTTP 429 (free-tier search quota), search is skipped for 15 min.
  - During that time the model answers from its own knowledge, prefixed "Without a live search…" / "بدون بحث مباشر،".
- The system prompt was rewritten with 12 few-shot examples taken from real misroutes in the perf log.
- New actions: `series_info`, `remind_match`, `sports_today`, `continue_watching`, `favorites`, `pick_item`,
  `sleep_timer`, `prayer_times`, `weather`.
- `play_series` accepts `param="latest"`.
- `switch_input` accepts `param="auto"` (`HdmiDetector`: `TvInputManager.getInputState`).
- `ConversationState` keeps the last 4 turns, the now-playing item and the last list for 10 min, and adds them to the prompt.
- Schedule results are de-duplicated by title, so reruns of the same match aren't listed again.
- **Replay detection:** a later airing of a title already in the guide counts as a replay, as does one marked
  replay/إعادة/ملخص. beIN's "the season is live" promo text is ignored.
  - Asking about a match that already happened gives "That match was already played at 16:45. The next showing is a
    replay at 23:00…".
  - Reminders are only set for the real (first) airing.
- **Reminders don't duplicate:** asking again for the same match replaces the old reminder.
  `am broadcast -a com.tv.smartassist.CLEAR_REMINDERS -n com.tv.smartassist/.ConfigReceiver` removes them all.
- **Reboot test (2026-11-29):** after the reboot, Smart Assist, Key Mapper and the pointer app all came back by
  themselves. A sleep timer does not survive a reboot (by design).

## Playback
- `WatchStore` saves the position every 10 s, on pause and on exit. Over 90 % watched counts as finished.
- `EpisodePicker` decides what plays next. It resumes an unfinished episode and moves on only once that episode is finished.
- Movies offer "Resume from mm:ss?".
- Live ▲/▼ stays in the current category, or in favourites when you tuned from that list. Long-press OK opens the
  category channel list.
- `FavoritesStore` holds favourite channels.
- "Close this app" now works inside `TvPlayerActivity`.
- Catalog sync caches each list (live/series/VOD) separately, streamed with JsonReader/JsonWriter, with a 20 s timeout.
  Series plots are no longer stored, to save RAM.

## Speed, voice and RAM
- The TLS warm-up starts when the mic opens.
- Hedged fallback: if the primary model has sent nothing after 2.5 s, the backup model is called in parallel and the
  loser is cancelled.
- End-of-speech waits 400 ms after short commands and 650 ms once speech is longer than 1.5 s.
- Local Android TTS speaks immediately. The neural voice is used only for answers over 100 chars, and only if it's
  ready within 1.5 s.
- The catalog is dropped on `onTrimMemory`. Measured RAM is 88 MB PSS after a trim, down from 103 MB.

## New features
- **Picker overlay:** up to 6 rows with posters (`PosterCache`, 160 px, 3 MB LRU). D-pad + OK; it doesn't auto-dismiss.
  Saying "the second one" also works.
- **Reminders** (`Reminders`, `ReminderReceiver`, `ReminderBannerActivity`):
  - An AlarmManager alarm fires 5 min before kickoff and shows a banner; OK tunes.
  - Reminders are stored as JSON and re-armed on boot by `BootReceiver`.
- **Sleep timer** (`SleepActivity`): a 1-minute warning, then a black screen and mute. True standby (KEYCODE_SLEEP via
  the pointer app's InjectServer) is a TODO.
- **Prayer times** (`PrayerTimes`): computed on the device, Egyptian General Authority method (Fajr 19.5°, Isha 17.5°),
  Tripoli. An optional adhan banner can be toggled by voice.
- **Weather** (`WeatherClient`): Open-Meteo, no key. Tripoli by default; other cities through Open-Meteo geocoding
  (the model sends city names in English).
- **Arabic UI** (`values-ar/strings.xml`, `Lang`): overlay, player, errors and spoken messages follow the spoken
  language, with RTL layout.

## Next matches and real standby (later fix)
- **Next match questions:** "متى مباراة برشلونة القادمة", "Real Madrid fixtures" and similar go to the `next_match` action.
  - It uses ESPN's public football feed (no key; covers leagues and cups).
  - It answers with the next 5 fixtures in Tripoli time.
- **Reminders check the fixtures feed first** for the real kickoff time. The TV guide only adds the channel.
  - The guide only covers about 2 days, so a replay of an older match can't be mistaken for the next one.
  - When the guide doesn't list the match yet, the channel is looked up when the alarm fires.
- **The sleep timer now puts the TV in real standby.** It sends `input keyevent KEYCODE_SLEEP` through the TV's own adbd at 127.0.0.1:5555, using adblib 1.3, the same method as the pointer app.
  - On a TV that hasn't authorised it, the first use shows *Allow USB debugging?* once; tick Always allow.
  - The black screen + mute remains the fallback.
  - Supported phrases: "after 5 seconds", "now" and minutes.
  - Tested 2026-11-29: the TV went to `mWakefulness=Asleep` and ADB stayed reachable.

## Test hook
`am broadcast -a com.tv.smartassist.TEST_TEXT -n com.tv.smartassist/.ConfigReceiver --es text "<command>" [--es lang ar] [--ez ui true]`
- Runs headless by default and logs `DECISION`, `STATUS`, `SPEAK[lang]`, `ANSWER`, `LIST` and `BODY` under
  `SmartAssistTest`. The same lines are mirrored to PerfLog.
- `--ez ui true` shows the overlay instead. The voice checklist is in `../TESTING.md`.
- Typed run on 2026-11-29: 25 of 27 passed. The two failures were web questions: the Search quota was exhausted, then
  Google returned 503s.

## IPTV player compatibility
Playback order:
1. Built-in Media3 player (`TvPlayerActivity`). It needs no other app.
2. VLC (`org.videolan.vlc`).
3. IPTV Smarters' internal player (`com.nst.iptvsmarterstvbox/.view.demo.PlayerActivity`).

Step 3 was **only tested with IPTV Smarters 3.1.5.1 (versionCode 112)**. Other versions may rename or remove that
activity. Keep VLC installed as the dependable fallback. IPTV Smarters itself is third-party software and isn't in this repo.

## Known limits
- **Evvoli R4, real standby and Wi-Fi:** on 2026-11-29 the TV was woken from KEYCODE_SLEEP standby. For about an hour afterwards its connection kept dropping (DNS failures, timeouts, ADB going offline), even though the router and the PC were fine. A reboot fixed it.
  - Smart Assist now resets its connections when the screen turns on or the network comes back, and retries once.
  - If the problem returns after a sleep timer, switch the sleep timer back to the black screen.
- The free Gemini key's Google Search quota runs out quickly.
- Reminder and sleep banners start from the background. Android 10+ background-activity rules may block them on some
  TVs; this hasn't been tested on a real alarm yet.
- French has no UI translation and falls back to English.

---

## Version 1.2.0 (2026-11-30)
See the smart-assist-tv README, "What is new in 1.2.0", for the full list.

**Player**
- OK pauses on the first press.
- Holding the arrows seeks faster, and number keys 1-9 jump to 10-90 %.
- A control row (press down): episodes, audio, subtitles, speed and aspect.
- Auto next episode, skip intro, and a live channel list with now/next.
- Voice while watching: وقف / كمل / رجع 30 ثانية / ترجمة عربي.

**Smart Assist Home** is a new launcher icon. The diagnostics screen moved to its Settings row.

**My team mode**
- "ضيف برشلونة لفرقي" sets reminders automatically for the next 7 days.
- Results and league tables come from ESPN.

**App Pilot**
- What it does: reads another app's screen through an accessibility service (`com.tv.smartassist/.PilotAccessibilityService`, appended to the existing services).
- Safety:
  - Never clicks download, install, update, purchase or login buttons.
  - If an ad opens another app, it goes back.
  - If a downloader, store or browser opens, it closes it and stops.
- Tested on AYA TV Pro 3.17: the pilot navigated and searched correctly.
  - In the test, an AYA ad opened a downloader app with an unknown APK link; nothing was downloaded.
  - AYA asks you to download its own external player ("WIZPLAYER", from a MediaFire link) before movies and series will play.
  - The pilot correctly refuses to do that. Installing that player is the owner's own decision, and Claude won't install it.

**App Pilot results (2026-11-30)**
- **AYA TV Pro**
  - Movies and series are handed to AYA's own player, WIZ Video Player (`com.wiz.videoplayer`), which the owner installed.
  - The pilot treats that hand-off as success.
  - On first launch, WIZ shows a usage agreement and a consent screen. The owner has to accept these once by hand.
- **Drama Live**
  - "شغل ام بي سي 2 في دراما لايف" opened the live player in 2 steps (about 9 s).
  - The pilot closes the pop-up ads and the modder pop-up itself. It now reads the topmost window, so it can see those dialogs.
  - It counts a video screen (one with no UI nodes) as success.

---

## Version 1.3.0 (2026-11-30): AYA, Drama Live and Oscar TV
- **Supported apps and players.**
  - Oscar TV (`com.drama.mp4`) plays through TDM (`com.tdm.manager`). TDM's download and install screens are never used.
  - AYA plays through WIZ (`com.wiz.videoplayer`).
  - Drama Live plays inside the app.
- **Recipes.** Steps that worked are replayed: Drama Live channels open about 1.6 s after the app appears, about 8-10 s
  in total. Learned recipes can be reset with `am broadcast -a com.tv.smartassist.CLEAR_RECIPES -n com.tv.smartassist/.ConfigReceiver [--es pkg <package>]`.
- **Catalog index.** Runs only when the TV is idle. Run it by hand with
  `RUN_INDEX --es pkg aya|drama|oscar [--ez matches true]`. Oscar indexed 116 entries and its match list is correct.
  AYA's films page often won't load, so AYA indexes only its matches.
- **One search.** When a title is in several sources, a picker lets you choose. "شغل X" now also checks films when
  the model guesses "series".
- **Pop-ups and health.** Pop-ups are closed automatically (not while the pilot is working), and "هل آية شغالة؟" reports app health.
- **Device tests, 2026-11-30.**
  - Passed:
    - Drama Live: MBC 2 and beIN 1.
    - Oscar: beIN 1 in TDM, the film/series عنبر الموت in TDM, and today's matches read correctly.
    - "هل آية شغالة؟".
    - "شغل صقر وكناريا" plays from Wizzi with a resume prompt.
  - AYA film search fails honestly: AYA's own search returns nothing.
  - The AYA live-match test was not possible because no match was live at the time.
  - Safety: no download, install, Telegram or website clicks.

---

## Version 1.4.0 (2026-11-30)
- **Home** is Netflix-style and right-to-left:
  - a smart hero banner (my team live, then a big live match, then continue watching, then a new film);
  - rows: continue watching, my teams (next fixture, last result, league position), today's matches from all sources
    with source chips, favourite channels, and new & trending.
- **Closing apps**:
  - "شنو اللي يشتغل؟" names the app that is playing sound;
  - "سكر كل شي" force-stops all non-system apps (Key Mapper, the pointer, the launcher and Smart Assist are protected);
  - **auto-stop** closes an app 30 s after you leave it while it still plays sound (SmartTube and VLC are exempt).
  - Tested on the TV: auto-stop closed Drama Live, and stop-all closed 13 apps.
  - Long-press Back was dropped: this TV does not pass Back presses to accessibility services.
- **Fallback**: when an app fails, the other sources are offered in the picker.
- **Assistant binding**: updating the app can clear the TV's assistant setting (the mic button then does nothing).
  Smart Assist now restores it itself on start and on update. Manual fix:
  `settings put secure voice_interaction_service com.tv.smartassist/.AssistantVoiceInteractionService`
  (and set `assistant` to the same value).

---

## Version 1.4.1 (2026-11-30)
- "Is there a match now? play it" plays the live match.
- "What romantic comedies are on Oscar?" answers with a list from Oscar's index; picking one opens it.
- Pilot:
  - A repeated click is retried as select + OK, then a tap.
  - After 4 identical steps the pilot stops.
  - A season helper selects the season tab and moves down to the episodes.
- Known issue: Oscar can still open the wrong episode of a series (its episode labels are not matched yet).
- The assistant binding is restored automatically after updates.
