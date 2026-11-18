# Ghost Scroll — Product Specification (v1)

*Status: draft for review · Last updated: 18 Nov 2026*

---

## 1. Why Ghost Scroll exists

Almost everyone — adults and kids — now feels a small itch to pick up the phone and "just check" short videos. One reel becomes fifty. An hour disappears and nobody can say where it went. We call this **ghost scrolling**: scrolling on autopilot, without choosing to, without noticing the time.

The cost is real: lost hours, poor sleep, tired eyes, loud headphones, a bent neck, less time outdoors and with people, and a growing feeling that life looks better on the screen than in front of us.

**Ghost Scroll gently makes the invisible visible.** It never blocks the phone. It simply lets the user *see* the ghost scrolling as it happens — the screen slowly warms to orange, then red, a friendly ghost appears — and invites them, warmly, to put the phone down and go back to real life.

### The feeling we want

After a few days with the app, a user who sees the pop-up should think:

> *"That's enough. I'll put the phone down now and start fresh."*

Not guilt. Not fear. A gentle wake-up and a reason to look up.

---

## 2. Design principles

> **The core rule:** nobody should look at a screen or scroll unnecessarily for more than **30 minutes to 1 hour** at a time. After that, Ghost Scroll helps them think beyond the phone and do something real and productive. Every feature below serves this rule.

1. **Never block, never break.** The watched apps always keep working. No freezing, no slowing down, no locking. Every overlay lets touches pass through.
2. **Encourage, don't shame.** Every message invites the user towards something good (nature, people, rest, a book) rather than scolding them.
3. **Kid-safe.** Nothing scary, no jump-scares, no harsh language. A child should like the ghost, not fear it.
4. **Minimal permissions.** Only the two permissions the core idea cannot work without. No Accessibility Service, no notification access, no screen reading.
5. **Private by design.** All data stays on the phone. Version 1 does not even request internet access.
6. **Only addictive apps.** Reading, learning, work and everyday apps are never watched or interrupted.
7. **User is in control.** Limits, app lists and styles are adjustable.

---

## 3. Scope

### In version 1
- Watching a built-in list of short-video, social, dating apps and all games
- Adjustable time limit (global and per app)
- Gradual orange → red screen tint
- "Scrolly" the friendly ghost animation
- Encouraging pop-ups with a large rotating message pool
- "Take a break" flow, break timer and welcome-back reward
- 20-20-20 eye reminders
- Statistics with eye / ear / neck estimates
- Streaks
- Kids and Adult styles
- 34 languages; separate choice of app language and pop-up language

### Not in version 1 (see §15 Roadmap)
- Slowing, freezing or blocking anything — **permanently out of scope**
- Long-video vs short-video detection (needs an extra permission)
- Parent mode with PIN, family challenges, growing plant
- iPhone version
- Cloud sync / accounts

---

## 4. Permissions

Version 1 requests **only** these two special permissions:

| Permission | Why we need it | What we never do with it |
|---|---|---|
| **Usage access** (`PACKAGE_USAGE_STATS`) | To know which app is in the foreground and for how long | We never see what is inside the app — no screen content, no messages, no videos |
| **Display over other apps** (`SYSTEM_ALERT_WINDOW`) | To draw the tint, the ghost and the pop-ups on top of the watched app | Overlays never capture taps; everything passes through to the app underneath |

Explicitly **not** used: Accessibility Service, Notification Listener, internet access, location, contacts, camera, microphone, storage.

Standard (non-dangerous) permissions used: `FOREGROUND_SERVICE` (+ `FOREGROUND_SERVICE_SPECIAL_USE` on Android 14+), `RECEIVE_BOOT_COMPLETED`.

> Note: Android 13+ requires `POST_NOTIFICATIONS` for the foreground-service notification to appear in the shade. The service still runs without it, so we do **not** ask for it. All reminders are shown as on-screen pop-ups, not notifications.

### Onboarding explanation (plain language)
1. "Ghost Scroll needs to know **which app** you're using — not what you're doing inside it. Everything stays on your phone."
2. "Ghost Scroll needs to **draw on top** of social apps so it can show the gentle tint and the ghost. It never stops your taps."

---

## 5. Which apps are watched

### 5.1 Watched by default

| Group | Apps (package list maintained in `WatchedApps.kt`) |
|---|---|
| Short video | YouTube, TikTok, Likee, Moj, Josh, MX TakaTak, Kwai, Snack Video |
| Social | Instagram, Facebook, Facebook Lite, Snapchat, X (Twitter), Threads, Pinterest, Reddit, ShareChat, Tumblr |
| Dating | Tinder, Bumble, Hinge, OkCupid, Badoo, Happn, Coffee Meets Bagel, Tantan, Aisle, TrulyMadly, Grindr |
| Games | Every installed app whose Android category is **Game** (`ApplicationInfo.CATEGORY_GAME`, Android 8+) |

### 5.2 Never watched by default
Reading (Kindle, Play Books, news, PDF readers), learning (Duolingo, Coursera, Khan Academy, school apps), work (email, Office, Docs, Teams, Zoom), messaging (WhatsApp, Telegram, Messages), browsers, maps, banking & payments, camera, health, phone, settings, and Ghost Scroll itself.

Kids' **educational** games (e.g. Khan Academy Kids, ABCmouse) are on a built-in "educational" allow-list, so they are not watched even though Android labels them as games.

### 5.3 User control
- Settings shows two lists: **Watched apps** and **Useful apps**. Any app can be moved between them.
- Newly installed apps are auto-classified by §5.1 rules; the user sees a small "Now watching: *AppName*" toast inside Ghost Scroll the next time they open it.
- **Per-app limits** override the global limit (e.g. YouTube 60 min, Instagram 30 min, Games 45 min, Dating 20 min).

### 5.4 Long videos on YouTube (v1 approach)
Without extra permissions we cannot tell Shorts from a long lecture. v1 handles this with:
- A longer per-app limit if the user wants one.
- An **"I'm watching something useful"** button on the pop-up that pauses the timer for the rest of that session.
- Moving YouTube to the Useful list.

Smart detection is an opt-in v2 feature (§15).

---

## 6. How time is counted

- A **ghost-scroll session** counts time only while **a watched app is in the foreground and the screen is on**.
- Time across all watched apps **adds up** into one session (Instagram → YouTube → Instagram is one session).
- **Short switches don't reset the session.** If the user leaves watched apps for **less than 10 minutes**, the session continues when they return.
- **A real break resets it.** If the user stays away from all watched apps for **10 minutes or more** (screen off or using other apps), the session ends and the next one starts fresh at zero.
- **Per-app limits:** the session stage is driven by the strictest limit among apps used in the session, measured against total session time.
- **"Useful" pause:** after "I'm watching something useful", time is not counted until the session ends.
- **Snooze:** "5 more minutes" delays the next pop-up by 5 minutes (max 2 snoozes per session). Tint keeps progressing.

---

## 7. The stages

All stage times are relative to the user's **limit L** (default **30 min for Adult style, 20 min for Kids style**, adjustable 10–120 min in 5-min steps). Defaults shown for L = 30; with Kids style (L = 20) the stages start at ~13, 20, 30 and 40 min.

| Stage | Starts at | Default | Screen tint | Ghost | Pop-up |
|---|---|---|---|---|---|
| 0 · Calm | 0 | 0 min | none | hidden | — |
| 1 · Peek | ⅔ L | 20 min | none | peeks shyly from a corner for ~3 s, hides | — |
| 2 · Warm | L | 30 min | orange fades in over 5 min to 15% | floats slowly along the edge, yawns "Still here? 👀" | **First pop-up** (gentle) |
| 3 · Hot | 1.5 L | 45 min | shifts orange → red, up to 30% | drifts across the screen, looking tired | Pop-up (invitation) every 10 min |
| 4 · Red | 2 L | 60 min | see-through red, 45–55% | sits in the centre holding the message | Pop-up (strong, caring) every 10 min |

### Tint rules
- Colour moves smoothly (animated over ~60 s per step) — never a sudden flash.
- **Maximum combined opacity of all Ghost Scroll overlays is 0.55**, well below Android 12's 0.8 limit for pass-through overlays, so the user's taps always work.
- Tint is removed instantly when the user leaves the watched app, and restored (at the current stage) when they come back.
- Option in settings: **Grayscale-style tint** (a desaturating grey instead of red) for users who prefer it. *(Implementation note: a true grayscale filter needs system-level access; v1 approximates it with a neutral grey tint.)*

### 20-20-20 eye reminder
Independent of stages: every 20 minutes of continuous watched-app use, Scrolly briefly holds up a sign: *"Look at something 6 m away for 20 seconds 👀"* with a 20-second countdown ring. Dismisses itself. Can be turned off.

---

## 8. Scrolly — the friendly ghost

Scrolly is our own original character and the face of the app.

### Look
- Round, soft, slightly see-through white body, like a sleepy marshmallow.
- Big friendly eyes, small smile, tiny wavy tail.
- No teeth, no dark faces, no glowing red eyes, no sudden appearances.
- **Kids style:** rounder, brighter, extra cute, simple words.
- **Adult style:** slightly more mysterious and calm, still never scary.

### Story
> The longer you scroll, the bigger and more visible the scroll ghost becomes. Put the phone down — and it fades away.

### Animations (Lottie, each < 100 KB)

| Name | When | Duration |
|---|---|---|
| `scrolly_peek` | Stage 1 | 3 s |
| `scrolly_float_edge` | Stage 2 | 6 s |
| `scrolly_drift_tired` | Stage 3 | 8 s |
| `scrolly_sit_hold_sign` | Stage 4 + pop-up | loops while pop-up is open |
| `scrolly_eye_sign` | 20-20-20 reminder | 20 s |
| `scrolly_wave_goodbye` | User taps "Take a break" | 2 s, then fades out |
| `scrolly_celebrate` | Welcome back after a real break, streaks | 3 s |

### Rules
- Scrolly appears **at most once every 5 minutes** outside of pop-ups, so it stays noticeable but never annoying.
- Scrolly never covers more than ~20% of the screen outside pop-ups.
- Scrolly's overlay is **not touchable** — taps pass through.

---

## 9. The pop-up

### Purpose
Help the user *feel* "that's enough" and choose real life — kindly.

### Layout (top to bottom)
1. **Scrolly** (animated, holding a sign)
2. **Headline** — short, warm (e.g. "Hey, it's been 45 minutes 🌤️")
3. **Message** — one line from the message pool (`docs/messages.md`)
4. **Live fact** — e.g. "≈ 180 short videos · neck carrying ~27 kg"
5. **A small invitation** (optional) — e.g. "Try: step outside and find three different colours in nature."
6. **Buttons**
   - **Primary (large, green): "I'll take a break 🌳"**
   - Secondary (text): "5 more minutes" (hidden after 2 snoozes)
   - Tertiary (small text): "I'm watching something useful"

### Tone guide for every message
- Speak like a caring friend, not a teacher or a warning sign.
- Point **towards** something real and good: sky, trees, people, sleep, a book, silence, movement.
- Remind that **real life is not the highlight reel** — what short videos show is edited; what is outside the window is real.
- Short. Max ~15 words for the main line.
- Never insult, never threaten, never use fear about illness.
- Kids style: simpler words, playful, more emojis.

### Message selection
- Pool grouped by category and stage (see `docs/messages.md`).
- Never repeat the same message within the last 20 shown.
- Time-of-day aware (late night / morning).
- Game-specific messages when the current app is a game.
- `{minutes}`, `{videos}`, `{neck_kg}` placeholders filled with live values.

### Pop-up behaviour
- Appears with a soft fade + Scrolly floating in. Never a sudden flash.
- The pop-up is the only overlay that takes touches, and **only on its own card area**. Taps outside the card pass through to the app. Back button / swipe dismisses it (counts as "5 more minutes" if snoozes remain, else just closes).

---

## 10. "Take a break" flow

1. User taps **"I'll take a break 🌳"**.
2. Scrolly plays `scrolly_wave_goodbye`: *"See you outside! 🌳"*
3. Tint fades away. Ghost Scroll sends the user to the **home screen** (allowed: apps holding the overlay permission are exempt from background activity-start limits).
4. A small **break card** opens inside Ghost Scroll (only if the user opens our app) with a 10-minute timer and one suggested activity (walk, stretch, water, look at the sky, call someone, read 5 pages).
5. If the user stays away from watched apps for **10+ minutes**:
   - Session resets to zero.
   - Next time they open a watched app, Scrolly plays `scrolly_celebrate`: *"Welcome back! Fresh start ✨ You took a real break."*
   - Break counts towards the streak and "time reclaimed".
6. If they return early, a gentle line: *"Back already? The sky's still there 🙂"* and the session continues from where it was.

---

## 11. Settings

| Setting | Default | Options |
|---|---|---|
| Ghost-scroll limit (L) | 30 min (Adult) · 20 min (Kids) | 10–120 min |
| Per-app limits | off | per app or per group |
| Style | Adult | Adult / Kids |
| App language | phone's language (English if not supported) | any supported language (§11.1) |
| Pop-up language | same as app | any supported language |
| Show English too | off | on / off — adds the English line under the pop-up message |
| Scrolly animations | on | on / off (tint & pop-ups only) |
| Tint colour | Orange → Red | Orange → Red / Grey |
| 20-20-20 eye reminder | on | on / off |
| Ear-care reminder | on | on / off |
| Quiet hours | off | time range with no pop-ups (tint only) |
| Night mode messages | on | on / off |
| Watched apps / Useful apps | built-in lists | move apps between lists |
| Statistics | — | open dashboard |
| Reset all data | — | confirm |

### 11.1 Languages

The user chooses the language of the **whole app**, and can separately choose the language of **Scrolly's pop-up messages** (e.g. app in English, pop-ups in Tamil). Both can be changed at any time; the change applies instantly, no restart.

During onboarding, the first screen is **"Choose your language"**, pre-selected to the phone's language when supported.

#### Supported languages (v1)

| Group | Languages | Script |
|---|---|---|
| Global | English | Latin |
| | Spanish, Portuguese (Brazil), French, German, Italian, Turkish, Indonesian, Malay, Vietnamese, Filipino, Swahili | Latin |
| | Russian, Ukrainian | Cyrillic |
| | Arabic | Arabic (right-to-left) |
| | Persian | Arabic (right-to-left) |
| | Chinese (Simplified), Chinese (Traditional) | Han |
| | Japanese | Kana + Kanji |
| | Korean | Hangul |
| | Thai | Thai |
| Indian | Hindi, Marathi, Nepali | Devanagari |
| | Bengali, Assamese | Bengali-Assamese |
| | Tamil | Tamil |
| | Telugu | Telugu |
| | Kannada | Kannada |
| | Malayalam | Malayalam |
| | Gujarati | Gujarati |
| | Punjabi | Gurmukhi |
| | Odia | Odia |
| | Urdu | Arabic / Nastaliq (right-to-left) |

**34 languages, 16 scripts.** More can be added later without code changes (a new strings file + a new messages file).

#### How it works
- **App text:** standard Android `strings.xml` per language (`values-hi/`, `values-ta/`, …). The in-app picker uses Android's per-app language API (Android 13+) with an AppCompat fallback for older phones.
- **Pop-up messages:** one file per language, `messages/<lang>.json`, keyed by the message IDs in `docs/messages.md` (e.g. `real_03`). Rotation history uses IDs, so switching language never repeats a message.
- **Missing translation:** if a message ID has no translation yet, that message is skipped for that language (never shown half-translated); if a language has fewer than 30 messages ready, it is hidden from the picker.
- **Placeholders** (`{minutes}`, `{neck_kg}`, …) are filled using the language's own number format and digits where customary (e.g. Arabic-Indic digits for Arabic).
- **Right-to-left** (Arabic, Persian, Urdu): the pop-up card, statistics and settings mirror automatically; Scrolly floats in from the right.
- **Fonts:** Android's built-in Noto fonts cover all listed scripts; no fonts are bundled, keeping the app small. Text sizes are checked so longer languages (e.g. Tamil, Malayalam, German) still fit the pop-up card.
- **Kids style** messages are translated in simpler, child-friendly wording, not word-for-word.
- **Offline:** all languages ship inside the app (v1 has no internet access).

#### Translation quality
1. English (`docs/messages.md`) is the source text.
2. Drafts are produced for each language, adapting the meaning and warmth rather than translating word-for-word (idioms like "Silence is golden" use a local equivalent).
3. **Every language is reviewed by a native speaker before release.** Unreviewed languages stay hidden.
4. A short "Suggest a better translation" link in Settings opens an email to the team (no internet permission needed — uses the phone's email app).

---

## 12. Statistics

### Screens
- **Today:** time reclaimed (headline), total ghost-scroll time, change vs yesterday, sessions, longest session, breaks taken, current streak.
- **This week:** bar chart per day, per app breakdown, change vs last week ("↓ 18%").
- **By hour:** heat strip showing when ghost scrolling happens most (e.g. 11 pm – 1 am).
- **Health estimates:** eyes, ears, neck (below).
- **What you could have done instead:** conversions of this week's time.
- **Time reclaimed:** total time saved by breaks taken from pop-ups.
- **Weekly report card:** a shareable image (generated on device).

### Health estimates (always labelled *"estimate"*)

**Eyes**
- *Close-focus time* = ghost-scroll minutes.
- *Missed eye breaks* = (continuous minutes ÷ 20) − eye reminders acted on.
- Late-night screen time after 10 pm shown separately (sleep impact).

**Ears** *(no extra permission needed — uses `AudioManager` output device and volume, sampled every 60 s during watched sessions)*
- *Headphone minutes* during ghost scrolling.
- *Loud listening minutes* = headphone minutes with media volume ≥ 60%.
- Guidance shown: the "60/60" idea — keep volume under 60% and take a break after 60 minutes.
- **Ear-care pop-up:** after 30 loud headphone minutes in a session — *"Silence is golden 🎧 Give your ears a rest."*

**Neck** — estimated load on the cervical spine by head tilt (published biomechanics estimates):

| Head tilt | Approx. load |
|---|---|
| 0° (upright) | ~5 kg |
| 15° | ~12 kg |
| 30° | ~18 kg |
| 45° | ~22 kg |
| 60° | ~27 kg |

Phone scrolling is assumed at 45–60°. Shown as "Your neck carried ~22–27 kg for 2 h 10 min today". Explainer screen covers "text neck", rounded shoulders and stretches.

**Videos watched (estimate)** = short-video-app minutes × 4 (≈ 15 s per short). Labelled as an estimate.

### "What you could have done instead" (per hour)
- 📖 ~30 pages of a book
- 🚶 ~5 km walk
- 😴 one full sleep cycle (~90 min per 1.5 h)
- 🧘 six 10-minute stretch breaks
- 📞 a long call with someone you love

### Streaks
Simple rule, matching the core rule (§2): **a day counts if no ghost-scroll session went past the user's limit.**
- Stopping when Scrolly first asks still counts: there is a 5-minute grace after the first pop-up to finish what you were doing.
- Any session that goes beyond limit + 5 min means the day does not count.
- Shown as 🌱 → 🌿 → 🌳 as the streak grows. Milestones at 3, 7, 14, 30 and 100 days with a Scrolly celebration.
- A broken streak is never shamed: *"Tomorrow is a fresh start 🌱"*. The best streak is always remembered.

### Stats that encourage less phone time
Every statistic is shown to motivate **less** screen time, never to make the user feel bad.
- **Always compare to yesterday and last week**, and celebrate every decrease: *"23 minutes less than yesterday 🎉"*.
- **Gentle weekly goal:** by default, 10% less ghost-scroll time than last week. Scrolly cheers progress during the week.
- **Time given back to life:** the main number on the home screen is *time reclaimed* (from breaks and from scrolling less than last week), not time wasted.
- **Turn minutes into real things:** "This week you won back 2 h 40 min — that's a 13 km walk or 80 pages of a book."
- **Show the health side positively:** "Your neck carried 6 kg less load-hours than last week", "3 more eye breaks than yesterday".
- **When numbers go up:** one calm line, no red alarms: *"A bit more than usual this week. Small steps — try one break tomorrow."*
- **No leaderboards that shame.** Comparisons are only against your own past.

---

## 13. Privacy

- All data is stored locally in an on-device database.
- **No internet permission in v1** — the app physically cannot send data anywhere.
- Only app package names and timestamps are stored. No content, no screenshots, no text.
- "Reset all data" deletes everything.
- Privacy policy (required by Play Store) states the above in plain language.

---

## 14. Technical design (Android)

| Area | Choice |
|---|---|
| Language / UI | Kotlin, Jetpack Compose |
| Min / target SDK | 26 (Android 8.0) / latest |
| Foreground detection | `UsageStatsManager.queryEvents` polled every 1 s while screen is on; polling stops on `ACTION_SCREEN_OFF` |
| Background running | Foreground service, type `specialUse` (Android 14+), restarted on boot |
| Overlays | `WindowManager` + `TYPE_APPLICATION_OVERLAY`; tint & Scrolly layers use `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE`; pop-up card is a separate small touchable window |
| Opacity guard | Central `OverlayController` caps total alpha at 0.55 |
| Animations | Lottie (`com.airbnb.android:lottie`) |
| Storage | Room database: `sessions`, `app_usage`, `breaks`, `audio_samples`, `daily_summary` |
| Settings | Jetpack DataStore |
| Messages | Bundled `messages/<lang>.json` per language, keyed by message ID; English generated from `docs/messages.md` |
| Languages | `strings.xml` per locale; per-app language API (Android 13+) + AppCompat fallback; RTL supported |
| App classification | `WatchedApps.kt` built-in package list + `ApplicationInfo.category` + user overrides |
| Battery | Target < 2% per day; no wake locks; polling only when screen on |
| OEM battery killers | Onboarding step guides users on Xiaomi, Oppo, Vivo, Samsung, etc. to allow the app to run in background |

### Main components
```
GhostScrollService      – foreground service, owns the session clock
ForegroundAppTracker    – reads UsageStats events, emits current package
AppClassifier           – watched / useful / educational decision
SessionEngine           – counts time, grace periods, stages, snoozes
OverlayController       – tint layer, Scrolly layer, pop-up window, opacity cap
MessagePicker           – chooses message by stage, style, time, app type, history
AudioSampler            – headphone + volume sampling
StatsRepository         – Room DB + daily summaries
UI (Compose)            – onboarding, home, settings, app lists, statistics, break card
```

---

## 15. Roadmap

### v1 (this spec)
Everything in §3 "In version 1".

### v2
- **Parent mode:** PIN-locked settings, child profile, weekly summary for the parent.
- **Growing plant / tree** that grows with breaks and wilts with long sessions.
- **Family & friends challenges.**
- **Opt-in smart detection** of long videos vs shorts (requires notification access; strictly optional).
- **Pre-open nudge:** 3-second "Do you really want to scroll now?" screen.
- **iPhone version** using Apple's Screen Time APIs (full-screen break shield; no tint).

---

## 16. Play Store checklist
- [ ] Privacy policy URL
- [ ] Usage access declaration with justification (digital wellbeing)
- [ ] Display-over-other-apps justification
- [ ] Foreground service `specialUse` declaration and demo video
- [ ] Content rating (suitable for all ages)
- [ ] Store listing, screenshots featuring Scrolly, short demo video
- [ ] Families policy review if targeting children

---

## 17. Decisions
- **Ghost name:** Scrolly *(decided 18 Nov 2026)*
- **Languages:** all major languages and scripts (34 languages, 16 scripts, see §11.1). User picks the app language and, separately, the pop-up language. *(decided 18 Nov 2026, replaces "English only")*
- **Language choice scope:** app language and pop-up language are chosen separately and can be different (e.g. app in English, pop-ups in Hindi). *(decided 18 Nov 2026)*

- **Default limits:** 30 min for Adult style, 20 min for Kids style. Switching style changes the default unless the user has set their own limit. *(decided 18 Nov 2026)*

- **Core rule:** no unnecessary screen time or scrolling beyond 30 min – 1 h at a time; statistics are framed to encourage less phone use. *(decided 18 Nov 2026)*
- **Streaks:** a day counts only if no session went past the limit (+5 min grace after the first pop-up). *(decided 18 Nov 2026)*

## 18. Open questions
None at the moment.
