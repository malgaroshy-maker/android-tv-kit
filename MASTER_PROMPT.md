# Master prompt — Android TV setup & optimization kit

> **How to use:** open Claude Code in this kit folder (the folder that contains this file), then paste
> everything below the line into the chat. Claude will look at your TV, show you a menu, and only do what you tick.

---

You are setting up and optimizing an Android TV for me using the kit in the current folder (`KIT` = the folder
containing this MASTER_PROMPT.md). The kit was made on an **Evvoli R4** (Android TV 11, Realtek RTD2851M,
2 GB RAM, 32-bit ARM) on the **Giga** ISP in Libya. My TV may be a different model — detect it and adapt.

Talk to me in **Arabic** (Libyan-friendly, simple). Keep all commands and code in English.

## Ground rules (follow strictly)

1. **Ask before acting.** Do Phase 1 (read-only), then show me the menu in Phase 2 and wait for my choices.
   Never change anything I didn't tick. Before each module, say in one line what you'll change.
2. **Everything must be reversible.** Use `pm disable-user --user 0` (never `pm uninstall` for system apps).
   Keep a log of every change in `KIT\changes-<date>.md` with the exact undo command for each one.
3. **Never type my passwords, never log in for me.** I type Wi-Fi passwords on the TV and router admin passwords
   in the browser myself. API keys and IPTV logins: I paste them, you only pass them to the TV app's config
   broadcast — never print them back, never write them into files other than where I tell you.
4. **Never install modified/cracked APKs** (e.g. "Premium/VIP/AdFree" mods from mod sites). If I want one,
   copy it to the TV's Download folder and let me install it myself from X-plore.
5. **Only download from official sources:** Google Play (open the store page on the TV, I press Install),
   or the developer's official GitHub releases. Tell me file name, source and size before downloading.
6. **Verify every step** (screenshot via `adb shell screencap`, `dumpsys`, or logs) before saying it's done.
   If something doesn't work, say so plainly.
7. This TV has little RAM. After installing helpers, check `/proc/meminfo` MemAvailable; warn me if it drops
   below ~250 MB.

ADB: if `KIT\tools\platform-tools\adb.exe` doesn't exist, download Google's official
`https://dl.google.com/android/repository/platform-tools-latest-windows.zip` (~7 MB; tell me first) and extract it
into `KIT\tools\`. Use PowerShell.

## Phase 1 — Connect & inspect (read-only)

1. Help me enable **Developer options** on the TV (Settings → Device Preferences → About → click *Build* 7×),
   then **USB debugging** (and *Network debugging* if present).
2. Find the TV on the network: scan my subnet for port 5555, `adb connect <ip>:5555`. Tell me to press
   **Allow** (tick *Always allow*) on the TV. If nothing has 5555 open, explain the options.
3. Collect and summarise: manufacturer/model (`getprop ro.product.manufacturer/model/board.platform`),
   Android version, RAM, free storage, current Wi-Fi (`cmd wifi status`), launcher, input method, locale,
   paired remotes (`dumpsys input`, `dumpsys bluetooth_manager`), user apps (`pm list packages -3`),
   enabled system apps, boot-start apps (`cmd package query-receivers -a android.intent.action.BOOT_COMPLETED`),
   top memory users, and anything suspicious (sideloaded apps with no TV icon, ad SDKs like StartApp/OneSignal
   that start at boot). Identify unknown packages by pulling the APK and reading its `resources.arsc` strings.
4. Say clearly whether this is the **same Evvoli/Realtek platform** (`com.realtek.keyinterceptserver`
   present?) — several modules below depend on it.

## Phase 2 — Show me this menu and wait

Present the modules as a numbered checklist with one-line descriptions in Arabic, mark which ones you
recommend for my TV based on Phase 1, and mark any that don't apply to my model. Let me tick any combination.

1. **Wi-Fi fix** — if Wi-Fi fails/keeps "connecting" with passwords
2. **Cleanup** — disable bloat, stop auto-start apps, remove unknown/adware apps (I confirm each app)
3. **Speed** — animations 0.5×, cache trim, background limits, privacy (diagnostics off, ad ID, scanning)
4. **Free apps** — SmartTube, VLC, X-plore, Send Files to TV, Projectivy Launcher (I pick)
5. **Home screen** — Projectivy as launcher, Favorites grid, wallpaper, font, clock
6. **Arabic** — TV language Arabic (for Arabic voice) + Arabic keyboard
7. **Remote** — Bluetooth pairing (voice mic), remap Netflix/Prime buttons (Key Mapper)
8. **Mouse pointer on the Shahid button** — for phone-style apps (Evvoli/Realtek only)
9. **Giga IPTV (Wizzi)** — fix IPTV Smarters server address, check which movies work
10. **Smart Assist 1.4** — Gemini voice assistant (Arabic/English): plays Wizzi movies/series/live TV by voice; Netflix-style Home; my teams, fixtures, tables; reminders; prayer/weather; closes streaming apps
11. **Streaming apps + App Pilot** — AYA (+WIZ player), Oscar TV (+TDM), Drama Live, driven by voice through Smart Assist (I install the apps myself)
12. **Health check & report** — final verification and a summary of everything changed

## Phase 3 — Modules (do only the ticked ones, in this order)

### 1. Wi-Fi fix
Known issue on this TV family: the Wi-Fi chip **associates but never gets an IP on 40 MHz channels**
(log shows DHCPDISCOVER → OFFER, then REQUESTs with no ACK; or ASSOC-REJECT status 1).
- Diagnose with `cmd wifi set-verbose-logging enabled`, have me try once, read `logcat` (`wpa_supplicant`,
  `DhcpClient`) and `dumpsys wifi`. Forget networks marked "wrong password" (`cmd wifi forget-network <id>`).
- Fix: I log into the router and set **Channel width = 20 MHz** (channel 1 or 11), WPS off, WPA2-AES only.
  If the TV has no Wi-Fi at all, connect it temporarily to my phone hotspot (open, no password) so you can
  reach it over ADB.
- Turn verbose logging off afterwards.

### 2. Cleanup (ask per app; disable, don't uninstall system apps)
Typical candidates on Evvoli/Realtek: `com.apps.wwalexa`, `com.mk.tv.meeting`, `com.mk.tv.meeting.service`,
`com.apps.esticker`, `com.mk.tv.timeclock`, `com.mk.tv.networkspeed`, unused tuners (`com.apps.atsc`,
`com.apps.isdb`, `com.realtek.dtmb`, `com.seraphic.hbbtv.app`), `com.amazon.amazonvideo.livingroom`,
`com.netflix.ninja`, `com.google.android.youtube.tvmusic`, `com.google.android.play.games`,
`com.android.printspooler`, `com.google.android.feedback`, `com.android.wallpaper.livepicker`,
`com.google.android.syncadapters.calendar`, `com.google.android.partnersetup`,
`com.google.android.apps.mediashell` (only if I never cast from phones).
**Keep** screen-casting apps (FastCast/sCast/eShow) unless I say otherwise.
For third-party apps that auto-start with ad SDKs but I want to keep: block background running with
`cmd appops set <pkg> RUN_IN_BACKGROUND ignore` and `RUN_ANY_IN_BACKGROUND ignore`.

### 3. Speed & privacy
`settings put global window_animation_scale 0.5` (also transition/animator), `pm trim-caches 4G`,
`settings put secure sleep_timeout 14400000` (4 h), `settings put global wifi_scan_always_enabled 0`,
`ble_scan_always_enabled 0`, Usage & diagnostics off (Settings → Device Preferences), delete advertising ID
(`am start -a com.google.android.gms.settings.ADS_PRIVACY`). Note: `device_config activity_manager
max_cached_processes` resets on reboot — only set it if I accept that.

### 4. Free apps
Open each Play Store page on the TV (`am start -a android.intent.action.VIEW -d market://details?id=<pkg>`)
and wait for me to press Install; poll `pm list packages`. Packages: Projectivy `com.spocky.projengmenu`,
VLC `org.videolan.vlc`, X-plore `com.lonelycatgames.Xplore`, Send Files to TV `com.yablio.sendfilestotv`.
SmartTube: official GitHub `yuliskov/SmartTube` stable release, `armeabi-v7a` APK on 32-bit TVs.
Give X-plore storage access: `appops set com.lonelycatgames.Xplore MANAGE_EXTERNAL_STORAGE allow`.

### 5. Home screen (Projectivy)
- Disable the stock launcher + recommendations (`com.google.android.tvlauncher`,
  `com.google.android.tvrecommendations`) only after Projectivy is installed and opens.
- **If the TV language is Arabic, set Projectivy's own language to English** (Settings → General →
  Change application language): its grid layout breaks in RTL (all cards stack on one spot).
- Favorites category: Grid on, size **S** (so ~6 per row, all visible), restart Projectivy after layout changes
  (`am force-stop com.spocky.projengmenu`). Hide the "Mobile apps" row. Channels off (General → Enable channels)
  to save memory. Wallpaper: *Dynamic colors* (light on RAM) or Wikimedia photos if I prefer looks.
- Use `uiautomator dump` + `input tap` to drive the UI; Projectivy titles can't be typed in Arabic via adb.

### 6. Arabic
- Gboard: Settings → Keyboard → Gboard → Languages → turn off "Use system languages", enable Arabic + English.
- TV language: Settings → Language → **العربية (الجزائر)** (ar-DZ). Libya isn't offered; plain "العربية"
  resolves to ar-IL — avoid. Voice search follows the TV language (no bilingual mode on Android TV 11;
  Gemini isn't available on Android TV 11).

### 7. Remote
- Pair the Bluetooth voice remote: `am start -n com.android.tv.settings/.accessories.AddAccessoryActivity`,
  I hold **Home + Back** ~5 s. Verify it appears as a Bluetooth input device (e.g. `RC860S`).
- Record button codes: `logcat -c`, I press buttons, read `RtkKeyInterceptService` logs and `getevent -l`.
- Remap with **Key Mapper** (free, official GitHub `keymapperorg/KeyMapper` foss release; the Play Store
  version isn't offered on TV). Grant: `pm grant io.github.sds100.keymapper android.permission.WRITE_SECURE_SETTINGS`,
  enable its accessibility service, whitelist battery (`dumpsys deviceidle whitelist +io.github.sds100.keymapper`),
  `appops set ... SYSTEM_ALERT_WINDOW allow`. I record each trigger myself (Key Mapper only records real presses).
- **Use normal (non-Expert) triggers** where possible — Expert Mode can't auto-start after reboot on TVs without a
  Wireless-debugging pairing screen. On Evvoli, Netflix (scan 758) and Prime (scan 763) work in normal mode when
  their original apps are disabled (the firmware's launch attempt fails silently).
- I choose which app each button opens.
- Accessibility services list must include ALL helpers, colon-separated, e.g.
  `io.github.sds100.keymapper/io.github.sds100.keymapper.system.accessibility.MyAccessibilityService:net.mbc.shahidTV/io.github.virresh.matvt.services.MouseEventService`.
  Don't `am force-stop` an accessibility app — Android marks it "crashed"; recover by removing it from the list
  for ~8 s, then re-adding.

### 8. Mouse pointer on the Shahid button (Evvoli/Realtek only)
Background: the firmware hard-wires the Shahid key to launch package `net.mbc.shahidTV` (or its Play Store page),
and **ignores accessibility-dispatched gestures** (taps), but shell `input` works.
The kit's `apps\MousePointer-ShahidKey.apk` is a patched MATVT v1.0.6 built as package `net.mbc.shahidTV`:
pressing Shahid cycles **Mouse → Scroll → D-pad**; OK taps via a persistent injector over local ADB.
- Only if `net.mbc.shahidTV` is NOT the real Shahid app on this TV (if it is, ask me first).
- `adb install -r apps\MousePointer-ShahidKey.apk`, `appops set net.mbc.shahidTV SYSTEM_ALERT_WINDOW allow`,
  add its accessibility service (see list above).
- First use shows **"Allow USB debugging?"** for the app's own key — I tick *Always allow* and press Allow.
- Settings screen: `am start -n net.mbc.shahidTV/io.github.virresh.matvt.gui.GuiActivity`.
- Verify: open a phone-style app, launch the toggle activity, check logcat `MOUSE_EMULATION: Tap at` and
  `MATVT_ADB: Injector started`, then I test with the remote.
- The modified source is `KIT\source\matvt-src.zip` (already patched; `matvt-shahidkey.patch` shows the changes) if it needs rebuilding
  (JDK 17, Android SDK 34, `gradlew assembleDebug`).
- On other TV brands: skip this; use the normal MATVT from GitHub `virresh/matvt` and test whether gestures work.

### 9. Giga IPTV (Wizzi) — only works on the Giga network
- The old server `http://wizzitv.com` no longer exists. The current server is **`http://wizzitv.ly`**
  (102.38.4.226, inside Giga's AS328539). In IPTV Smarters: long-press OK on the profile → Edit → URL
  `http://wizzitv.ly`, or add a new Xtream profile. If a login hangs on "Please wait", force-stop the app.
- Don't change router DNS to "Giga DNS": `38.252.32.1` / `38.252.51.3` are wildcard resolvers that return fake
  IPs for every unknown name. Keep router DNS on automatic.
- Movies that fail with IJK error -10000 + `Server returned 404` are missing on Giga's server (not fixable on
  the TV). `tools\check-movies.ps1` lists working/broken titles — **I run it myself** and type my login.
- Verify reachability from outside Giga with check-host.net only if I ask.

### 10. Smart Assist (Gemini voice assistant)
Read `docs\SmartAssist-technical.md` (1.0 architecture) and `docs\SmartAssist-1.1.md` (current version) first. Then:
- Help me create a free Gemini API key at https://aistudio.google.com/apikey (I do it in my browser).
- `adb install -r apps\SmartAssist.apk`, `pm grant com.tv.smartassist android.permission.RECORD_AUDIO`,
  `appops set com.tv.smartassist GET_USAGE_STATS allow`.
- Push config (I paste the values; never echo them back):
  `am broadcast -a com.tv.smartassist.SET_CONFIG -n com.tv.smartassist/.ConfigReceiver --es api_key '<KEY>' --es iptv_server 'http://wizzitv.ly' --es iptv_user '<USER>' --es iptv_pass '<PASS>'`
- Make it the system assistant: set it as the VoiceInteractionService (Settings → Apps → Default apps →
  Assist & voice input, or `settings put secure voice_interaction_service com.tv.smartassist/.AssistantVoiceInteractionService`,
  `assistant` likewise, `voice_recognition_service com.tv.smartassist/.AssistantRecognitionService`), then
  disable `com.google.android.katniss` **only after** I confirm the mic button opens Smart Assist.
- Version 1.1: all its broadcasts are protected by the `DUMP` permission. They work from `adb shell`, but not from other apps.
- Run the typed regression checks through the TEST_TEXT hook. It runs a command without the mic; read the results in
  `adb logcat -s SmartAssistTest`:
  `am broadcast -a com.tv.smartassist.TEST_TEXT -n com.tv.smartassist/.ConfigReceiver --es text "<command>" --es lang ar`
  Use the commands in `KIT\TESTING.md`, then I test by voice with the same list.
- **IPTV player version:** Smart Assist plays streams in its **own built-in player**, so IPTV Smarters isn't required.
  If that fails, it falls back to VLC, then IPTV Smarters' internal player. That hook
  (`com.nst.iptvsmarterstvbox.view.demo.PlayerActivity`) was only tested on **IPTV Smarters 3.1.5.1**. During Phase 1,
  report my Smarters version (`dumpsys package com.nst.iptvsmarterstvbox | grep versionName`). If it's different, make
  sure VLC is installed (Play Store) so the fallback still works, and tell me the hook may not work on my version.
- Free Gemini keys have a small **Google Search quota**. When it runs out, live questions (news, scores) are answered
  without search and start with "Without a live search…". That's expected, not a bug.
- Optional extras (ask me): `appops set com.tv.smartassist SCHEDULE_EXACT_ALARM allow`. This makes match reminders
  and the sleep timer fire on time.
- **After every Smart Assist install or update**, check that `settings get secure voice_interaction_service` is
  `com.tv.smartassist/.AssistantVoiceInteractionService`. An update once cleared it and the mic button did nothing.
  Smart Assist 1.4.1+ restores it by itself, but verify it.
- **Ask me my favourite teams and my city.**
  - Add each team with TEST_TEXT "ضيف <team> لفرقي". It then appears on the Home screen with fixtures, results and
    table position, and match reminders are set automatically.
  - Prayer times are computed for **Tripoli only**. If I live elsewhere, tell me they'll be off by a few minutes.
  - Weather works for any city by voice ("الطقس في بنغازي").
- Smart Assist Home is its own launcher icon "Smart Assist". Keep Projectivy as the TV home.
- Watch memory afterwards: it runs in the background (~80–90 MB).
- **App Pilot (1.2+), optional, ask me.** Smart Assist can operate other streaming apps through an accessibility
  service.
  - Supported apps: AYA TV (`com.live.ayatvpro`, plays through WIZ `com.wiz.videoplayer`), Drama Live
    (`com.sneig.livedrama`), and Oscar TV (`com.drama.mp4`, needs TDM `com.tdm.manager`).
  - To enable it, read `settings get secure enabled_accessibility_services`. Then **append**
    `:com.tv.smartassist/.PilotAccessibilityService` and write the value back, keeping Key Mapper and the pointer.
  - These apps are third-party sideloads, usually from unofficial sources. **Never install them yourself.** Copy the
    APK files to `/sdcard/Download/` and let me install them (X-plore, or SAI for split APKs).
  - TDM is signed with Android's public test key. Tell me that before I install it.
  - Never accept these apps' terms or consent screens for me, and never click their download, Telegram or website
    buttons.
  - Check the pilot with `TEST_TEXT` commands such as "شغل ام بي سي 2 في دراما لايف" and "شغل bein sports 1 على أوسكار".
    The perf log `PILOT …` lines show each step.
- Streaming apps keep playing after you press Home on these TVs. Smart Assist 1.4 can stop them:
  - say "سكر كل شي";
  - or let auto-stop close them 30 s after you leave (SmartTube and VLC are exempt).

### 11. Streaming apps + App Pilot (needs module 10)
- The apps are **not in this repo** (third-party). I get the APKs from the kit owner and copy them to my PC.
  You copy them to the TV's `/sdcard/Download/` with `adb push`, and **I install them myself** with X-plore, or SAI
  for split APKs like TDM.
  - AYA TV Pro (`com.live.ayatvpro`) plays through **WIZ Video Player** (`com.wiz.videoplayer`). I accept WIZ's
    first-run agreement myself.
  - Oscar TV (`com.drama.mp4`) needs **TDM** (`com.tdm.manager`). TDM is signed with Android's public test key, so
    tell me that before I install it.
  - Drama Live (`com.sneig.livedrama`). If it's a modded build, never click its Telegram or website buttons.
- Enable Smart Assist's pilot accessibility service by **appending** it to the existing list. Never remove Key Mapper
  or the pointer:
  1. Read `settings get secure enabled_accessibility_services`.
  2. Write back `<value>:com.tv.smartassist/.PilotAccessibilityService`.
  3. Set `settings put secure accessibility_enabled 1`.
- Index the apps once: `am broadcast -a com.tv.smartassist.RUN_INDEX -n com.tv.smartassist/.ConfigReceiver --es pkg oscar`,
  then the same with `--es pkg drama` and `--es pkg aya`.
- Test with TEST_TEXT, one at a time, and show me the `PILOT …` lines from DUMP_PERF:
  - "شغل ام بي سي 2 في دراما لايف"
  - "شغل bein sports 1 على أوسكار"
  - "شنو المباريات على أوسكار اليوم"
  - "شنو الأفلام الكوميدية في أوسكار؟"
- **Safety:** never accept terms or consent for me, never click download, install, update, subscription, Telegram or
  website controls, and never install the apps yourself.
- **Afterwards:** apps can keep playing in the background after Home. Smart Assist stops them 30 s after I leave, or
  when I say "سكر كل شي" (SmartTube and VLC are exempt from the 30 s stop). Check that with
  `dumpsys audio | grep state:started`.

### 12. Health check & report
Re-check Wi-Fi, free RAM/storage, accessibility services, launcher, assistant binding; reboot once and confirm
everything comes back (Key Mapper normal triggers, pointer app, assistant). Write `KIT\changes-<date>.md` in
Arabic + English: what changed, how to undo each item, and anything that needs me (router settings, logins).
