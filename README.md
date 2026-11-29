# android-tv-kit

A Claude Code–driven kit to set up and optimize a budget Android TV — built on an **Evvoli R4**
(Android TV 11, Realtek RTD2851M, 2 GB RAM) on the **Giga** ISP in Libya. Claude inspects the TV first,
shows a menu, and only applies what you tick. Every change is reversible and logged.

**الدليل بالعربي:** [GUIDE_AR.md](GUIDE_AR.md)

## Quick start

1. On a Windows PC on the same Wi-Fi as the TV, install [Claude Code](https://claude.com/claude-code).
2. Download this repo (Code → Download ZIP) and extract it.
3. Open Claude Code in the extracted folder.
4. Paste the contents of [MASTER_PROMPT.md](MASTER_PROMPT.md) (everything below its line) and follow along.

## What it can do (you choose)

| # | Module | Notes |
|---|---|---|
| 1 | Wi-Fi fix | 20 MHz channel width fix for Wi-Fi that "connects" then fails |
| 2 | Cleanup | Disable bloat, stop auto-start/adware apps (reversible) |
| 3 | Speed & privacy | Animations, caches, diagnostics off, ad ID |
| 4 | Free apps | SmartTube, Projectivy, VLC, X-plore, Send Files to TV |
| 5 | Home screen | Projectivy grid, wallpaper, font, clock |
| 6 | Arabic | Arabic TV language for voice + Arabic keyboard |
| 7 | Remote | Bluetooth voice pairing, remap Netflix/Prime buttons (Key Mapper) |
| 8 | Mouse pointer | On the Shahid button, for phone-style apps (Evvoli/Realtek only) |
| 9 | Giga IPTV | Wizzi server moved to `wizzitv.ly`; movie availability checker |
| 10 | Smart Assist | Gemini voice assistant (Arabic/English) for movies, series, live TV, EPG |
| 11 | Health check | Verify, reboot test, change log |

## Contents

| Path | What |
|---|---|
| `MASTER_PROMPT.md` | The prompt for Claude Code |
| `GUIDE_AR.md` | Arabic guide |
| `apps/SmartAssist.apk` | Smart Assist voice assistant (no keys inside; you add your own Gemini key) |
| `apps/MousePointer-ShahidKey.apk` | Patched MATVT pointer (see below) |
| `tools/check-movies.ps1` | Lists which IPTV movies actually play (you run it and enter your own login) |
| `docs/` | Smart Assist technical notes, verified movie list |
| `source/` | Source for both apps |

## Notes

- **Mouse pointer app** is a modified build of [MATVT](https://github.com/virresh/matvt) v1.0.6 (GPL-3.0).
  It uses the package name `net.mbc.shahidTV` only so the TV firmware's Shahid button launches it; it is
  **not affiliated with MBC/Shahid** and contains none of their code or branding. Source and patch:
  `source/matvt-src.zip`, `source/matvt-shahidkey.patch`. Licensed GPL-3.0 like the original.
- **Smart Assist** needs your own free Gemini API key from https://aistudio.google.com/apikey.
- **Giga IPTV** works only on the Giga network.
- No passwords, API keys or modded/cracked apps are included. Claude won't install modded apps or log in for you.
- ADB tools are downloaded from Google by Claude when needed.

Use at your own risk; everything is designed to be reversible (`adb shell pm enable <package>`).
