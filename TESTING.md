# Smart Assist 1.1 — Test checklist / قائمة الاختبار

Press the **mic button** on the remote and say each command. Tick ☐ → ☑ when it does what the right column says.
اضغط **زر المايك** في الريموت وقل كل أمر. ضع علامة عندما يحصل المطلوب.

> Typed version (no mic) for Claude: `adb shell am broadcast -a com.tv.smartassist.TEST_TEXT -n com.tv.smartassist/.ConfigReceiver --es text "<command>" --es lang ar`, then read `adb logcat -s SmartAssistTest`.
> Typed-tested on 2026-11-29: 25 of 27 passed. The two failures were web questions, because the Gemini Search quota had run out.

## 1. Basics / الأساسيات
| ☐ | Say / قل | Expected / المتوقع |
|---|---|---|
| ☐ | شغل بي ان سبورتس 2 | beIN Sports 2 4K plays in the built-in player / يشتغل beIN 2 |
| ☐ | play MBC 1 | MBC 1 plays, top bar shows now/next programme |
| ☐ | ارفع الصوت / volume up | Volume goes up |
| ☐ | افتح سمارت تيوب وابحث عن أهداف برشلونة | SmartTube opens on the search results |
| ☐ | (long sentence with a pause) شغل لي… فيلم كوميدي جديد | Not cut off mid-sentence / لا يقطع الكلام |

## 2. Follow-ups / المتابعة (say within 10 minutes of the previous command)
| ☐ | Say | Expected |
|---|---|---|
| ☐ | play MBC 1 → **what is this channel showing?** | Tells you what's on MBC 1 now, without you naming it |
| ☐ | اقترح فيلم كوميدي → **الثاني** | Plays the 2nd movie in the list |
| ☐ | play Wednesday → **how many seasons does it have?** | "2 seasons, 16 episodes" |
| ☐ | (after an answer) press **OK** within 4 s | Listens again without pressing the mic |

## 3. Results list / قائمة النتائج
| ☐ | Say | Expected |
|---|---|---|
| ☐ | recommend a comedy movie | A list with small posters stays on screen. ▲▼ to move, OK plays, Back closes |
| ☐ | اقترح علي مسلسل تركي | Turkish series list, Arabic text, right-to-left |
| ☐ | continue watching / كمل المشاهدة | Your unfinished movies/episodes |

## 4. Playback & resume / التشغيل والاستكمال
| ☐ | Do | Expected |
|---|---|---|
| ☐ | Play a movie, watch 2 min, Back. Play it again | "Resume from 02:00?" OK resumes, ◄ starts over |
| ☐ | Play a series episode, stop halfway, say "play <series>" | Same episode resumes (does **not** skip to the next one) |
| ☐ | شغل آخر حلقة من <مسلسل> | Newest episode of the last season |
| ☐ | In live TV press ▲ / ▼ | Next/previous channel **in the same category** |
| ☐ | In live TV, long-press OK | Channel list of that category |
| ☐ | add this channel to favourites → my channels | Favourite list shows it |
| ☐ | While the player is open: close this app / سكر التطبيق | The player closes |

## 5. Sports & guide / الرياضة والدليل
| ☐ | Say | Expected |
|---|---|---|
| ☐ | متى مباراة برشلونة اليوم؟ | Time + channel from the TV guide (e.g. 23:00 beIN SPORTS 2) |
| ☐ | what matches are on tonight | Today's matches list |
| ☐ | شغل مباراة برشلونة (while it's live) | Tunes straight to the match |
| ☐ | **remind me when Barcelona plays** | "I'll remind you at …". **5 min before kickoff a banner appears** → OK tunes. ⚠ not yet tested at runtime |

## 6. Time, prayer & weather / الوقت والصلاة والطقس
| ☐ | Say | Expected |
|---|---|---|
| ☐ | متى صلاة المغرب؟ | Tripoli time (e.g. 18:01 in late November) |
| ☐ | next prayer / الصلاة القادمة | Next prayer name + time |
| ☐ | كيف الطقس بكرة؟ | Tripoli forecast for tomorrow |
| ☐ | weather in Benghazi | Benghazi forecast |
| ☐ | **turn off the TV in 2 minutes** | After ~1 min a warning banner (OK cancels), then the screen goes black + mute; any key brings it back. ⚠ not yet tested at runtime |
| ☐ | cancel the sleep timer | "Sleep timer cancelled" |

## 7. Other / أخرى
| ☐ | Say | Expected |
|---|---|---|
| ☐ | switch to the working HDMI / شغل الـ HDMI الشغال | Switches to the input that has a device on. ⚠ check with a device plugged in |
| ☐ | switch to HDMI 2 | HDMI 2 |
| ☐ | what's the latest news in Libya | Answer with a source. **If the free search quota is used up:** starts with "Without a live search…" (expected) |
| ☐ | ما عاصمة أستراليا؟ | "كانبرا" spoken in Arabic, instantly (no 5 s silence) |
| ☐ | Errors in Arabic: say something unclear in Arabic | Retry message in Arabic |

## 8. Health / الصحة
| ☐ | Check | Expected |
|---|---|---|
| ☐ | Reboot the TV, press mic | Assistant still opens; reminders still set |
| ☐ | Use the TV normally for a day | No launcher restarts or lag. Smart Assist RAM ~90 MB (`dumpsys meminfo com.tv.smartassist`) |

Report anything that fails with the exact sentence you said. Claude can find it in the perf log:
`adb shell am broadcast -a com.tv.smartassist.DUMP_PERF -n com.tv.smartassist/.ConfigReceiver` → `adb logcat -s SmartAssistPerfDump`.
