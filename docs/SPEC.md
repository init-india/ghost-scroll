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
- Nothing in the first 30 min (20 for kids); then a gradual orange → red screen tint and a message every 5 min
- "Scrolly" the friendly ghost animation
- Encouraging pop-ups with a large rotating message pool
- "Take a break" flow and automatic timer reset after a real break (5 min / 10 min)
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
- **Per-app limits:** the session is measured against the strictest limit among apps used in the session.
- **"Useful" pause:** after "I'm watching something useful", time is not counted until the session ends.

### When the timer resets (a real break)
The session ends and the timer goes back to zero when the user stays away from all watched apps (screen off or using other apps) for:

| When the user stops | Break needed to reset | What Scrolly does |
|---|---|---|
| Before the limit (0 – L) | **5 min** | Nothing; the user was never bothered |
| Orange phase (L – 2L, e.g. 30–60 min) | **5 min** | Stays silent; next session starts fresh at zero |
| Red phase (after 2L, e.g. after 60 min) | **10 min** | Stays silent; next session starts fresh at zero |

- If the user comes back **before** the break time is over, the session simply continues where it was (same tint, same message rhythm).
- After a reset, Scrolly says nothing at all until the limit is reached again. Only the statistics record the break (and the next time the user opens Ghost Scroll itself, a small "Nice break ✨" is shown there).

---

## 7. The timeline

All times are relative to the user's **limit L** (default **30 min for Adult style, 20 min for Kids style**, adjustable 10–120 min in 5-min steps). Example below for an adult, L = 30, who opens Facebook:

| Time | Screen | Scrolly | Messages |
|---|---|---|---|
| **0 – 30 min** | normal | hidden | **nothing — Ghost Scroll does not bother the user at all** |
| **30 min** | very light orange appears | floats in | **First pop-up card** (gentle) |
| **30 – 60 min** | stays **light orange**, getting slowly a little denser minute by minute | sneak-peeks between messages | **A message every 5 min** (35, 40, 45, 50, 55) |
| **60 min** | orange changes to **light red** | floats in | Pop-up card |
| **After 60 min** | light red, getting slowly a little denser, then holds | keeps sneak-peeking | **A message every 5 min, for as long as the user keeps scrolling** |

At every stage the tint is light enough that Facebook (or any watched app) can be used normally: text stays readable, photos stay recognisable, and every tap, swipe and scroll works.

With Kids style (L = 20) the same pattern runs: light orange from 20 min, light red from 40 min.

### Tint rules
- **0 – L:** no tint.
- **L → 2L (orange phase):** light orange only. Opacity rises slowly from **1% to 10%**, updated every minute so the change is gradual, never a sudden flash. No red in this phase.
- **At 2L:** the colour changes from orange to **light red**, starting again at **1%**, blended over about a minute.
- **2L → 3L (red phase):** light red rises slowly from **1% to 10%**, then holds at 10% for as long as scrolling continues.
- **Never in the way:** the tint is a gentle colour wash, not a cover. Text stays readable and every tap, swipe and scroll works normally.
- **Hard cap:** the tint itself never goes above **10%** opacity. Total of all Ghost Scroll layers stays far under Android 12's 0.8 limit for pass-through overlays.
- Tint disappears instantly when the user leaves the watched app, and comes back at the current colour when they return (unless the timer has reset).
- Option in settings: **Grey tint** instead of orange/red.

### Eye reminders
Eye-care lines (look far away, blink) are part of the 5-minute message rotation after the limit. A separate 20-20-20 reminder **before** the limit is available as an optional setting, **off by default**, so the first 30 minutes stay undisturbed.

---

## 7a. The app's own look

Ghost Scroll's own screens (onboarding, settings, statistics, language picker, the pop-up card) have **no custom background colours**. Everything follows the **phone's system defaults**:
- System light / dark theme, switching automatically with the phone.
- System default background, text colours and fonts (Material 3 defaults; Material You dynamic colours on Android 12+ so buttons and switches take the phone's own accent colour).
- The only colours Ghost Scroll adds on purpose are the **orange / red tint** over watched apps and **Scrolly** himself.

---

## 8. Scrolly — the friendly ghost

Scrolly is our own original character and the face of the app. Scrolly is the one who delivers every message.

### Look
- Round, soft, slightly see-through white body, like a sleepy marshmallow.
- Big friendly eyes, small smile, tiny wavy tail.
- No teeth, no dark faces, no glowing red eyes, no sudden appearances.
- **Kids style:** rounder, brighter, extra cute, simple words.
- **Adult style:** slightly more mysterious and calm, still never scary.
- **Colour option: White or Black Scrolly** (Settings, default White). Black Scrolly has a soft charcoal body with white eyes; both keep the same friendly face and pink cheeks, and both are clearly visible on light and dark apps.

### Story
> The longer you scroll, the more Scrolly shows up. Put the phone down — and Scrolly quietly goes away.

### How Scrolly appears (decided)

Every 5 minutes after the limit there is a **message moment**. Scrolly delivers it in one of two ways, so it stays noticeable without becoming annoying:

| Type | When | What happens | Touch |
|---|---|---|---|
| **Pop-up card** | At L, then every 15 min (30, 45, 60, 75 … min) | Scrolly floats in and sits on a card with the message, a live fact and buttons (§9) | Card has buttons; outside the card, taps pass through |
| **Scrolly banner** | The other 5-min moments (35, 40, 50, 55, 65, 70 … min) | Scrolly floats across the top or bottom of the screen holding a small banner with one message, then floats away after ~8 s | Not touchable; never blocks anything |
| **Sneak-peek** | Once between message moments, at a random time | Scrolly peeks out from a random edge for ~3 s, looks at the user, and hides. No text | Not touchable |

So between 30 and 60 min an adult sees: card (30) → peek → banner (35) → peek → banner (40) → peek → card (45) → peek → banner (50) → peek → banner (55) → peek → card (60) → … and the same rhythm continues after 60 min.

### Scrolly grows with time
- **L → 1.5 L:** small, curious, playful.
- **1.5 L → 2L:** a little bigger, looking sleepy and tired.
- **After 2L:** biggest (still under ~20% of the screen), holding up its sign with a "please?" face.

### Animations (Lottie, each < 100 KB)

| Name | Used for | Duration |
|---|---|---|
| `scrolly_peek` | Sneak-peek | 3 s |
| `scrolly_banner_fly` | Banner messages | ~8 s |
| `scrolly_sit_card` | Pop-up card | loops while card is open |
| `scrolly_tired` | Variants after 1.5 L | — |
| `scrolly_wave_goodbye` | User taps "I'll take a break" | 2 s, then fades out |
| `scrolly_celebrate` | Streak milestones (inside the Ghost Scroll app) | 3 s |

### Rules
- **Never before the limit.** Scrolly does not appear at all in the first L minutes.
- Scrolly never covers more than ~20% of the screen outside pop-up cards.
- Banner and peek layers are **not touchable** — taps pass through.
- After a break resets the timer, Scrolly stays silent.

---

## 9. The pop-up card

### Purpose
Help the user *feel* "that's enough" and choose real life — kindly.

### Layout (top to bottom)
1. **Scrolly** (animated, sitting on the card)
2. **Headline** — short, warm (e.g. "Hey, it's been 45 minutes 🌤️")
3. **Message** — one line from the message pool (`docs/messages.md`)
4. **Live fact** — e.g. "≈ 180 short videos · neck carrying ~27 kg"
5. **A small invitation** (optional) — e.g. "Try: step outside and find three different colours in nature."
6. **Buttons**
   - **Primary (large, green): "I'll take a break 🌳"**
   - Secondary (text): "Keep watching" — just closes the card; the 5-minute rhythm continues
   - Tertiary (small text): "I'm watching something useful" — pauses the timer for this session

### Tone guide for every message
- Speak like a caring friend, not a teacher or a warning sign.
- Point **towards** something real and good: sky, trees, people, sleep, a book, silence, movement.
- Remind that **real life is not the highlight reel** — what short videos show is edited; what is outside the window is real.
- Short. Max ~15 words for the main line (banners: max ~10 words).
- Never insult, never threaten, never use fear about illness.
- Kids style: simpler words, playful, more emojis.

### Message selection
- Pool grouped by category and stage (see `docs/messages.md`): gentle lines first, stronger "that's enough" lines after 2L.
- Never repeat the same message within the last 20 shown.
- Time-of-day aware (late night / morning).
- Game-specific messages when the current app is a game.
- `{minutes}`, `{videos}`, `{neck_kg}` placeholders filled with live values.
- Shown in the user's chosen **pop-up language** (§11.1).

### Card behaviour
- Appears with a soft fade + Scrolly floating in. Never a sudden flash.
- The card is the only touchable Ghost Scroll layer, and **only on its own area**. Taps outside the card pass through to the app. Back button / swipe closes it (same as "Keep watching").
- If the user ignores a card, it closes itself after 30 s.

---

## 10. "Take a break" flow

1. User taps **"I'll take a break 🌳"** (or simply puts the phone down).
2. Scrolly plays `scrolly_wave_goodbye`: *"See you outside! 🌳"*
3. Tint fades away and Ghost Scroll sends the user to the **home screen** (allowed: apps holding the overlay permission are exempt from background activity-start limits).
4. If the user stays away from watched apps for the break time (**5 min** in the orange phase, **10 min** in the red phase — §6), the timer resets to zero and Scrolly stays silent until the limit is reached again.
5. The break counts towards "time reclaimed" in the statistics.
6. If the user comes back early, the session continues where it was, with the same tint and the same 5-minute message rhythm.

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
| Scrolly colour | White | White / Black |
| Scrolly animations | on | on / off (tint & pop-ups only) |
| Tint colour | Orange → Red | Orange → Red / Grey |
| 20-20-20 eye reminder before the limit | off | on / off |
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
| Language / UI | Kotlin, Jetpack Compose, Material 3 with system light/dark theme and dynamic colour; no custom background colours |
| Min / target SDK | 26 (Android 8.0) / latest |
| Foreground detection | `UsageStatsManager.queryEvents` polled every 1 s while screen is on; polling stops on `ACTION_SCREEN_OFF` |
| Background running | Foreground service, type `specialUse` (Android 14+), restarted on boot |
| Overlays | `WindowManager` + `TYPE_APPLICATION_OVERLAY`; tint & Scrolly layers use `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE`; pop-up card is a separate small touchable window |
| Opacity guard | Central `OverlayController` caps tint alpha at 0.10 |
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
SessionEngine           – counts time, break resets (5 / 10 min), tint level, 5-min message rhythm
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
- **Timeline:** nothing for the first L minutes; from L to 2L the tint moves orange → red and a message appears every 5 min; after 2L the screen stays light red (never interfering) and messages continue every 5 min. *(decided 18 Nov 2026)*
- **Timer reset:** a 5-min break resets the timer before/during the orange phase; a 10-min break is needed after 2L. Scrolly stays silent after a reset. *(decided 18 Nov 2026)*
- **Scrolly's role:** pop-up cards every 15 min, Scrolly banners at the other 5-min moments, and short sneak-peeks in between. *(decided 18 Nov 2026)*
- **Tint:** light orange from L to 2L, slowly denser (1% → 10%); light red from 2L, slowly denser (1% → 10%) then holds at 10%; never interferes with using the app. *(decided 18 Nov 2026)*
- **App look:** no custom background colours; system defaults everywhere (light/dark, dynamic colour). *(decided 18 Nov 2026)*
- **Scrolly colour:** user can choose White (default) or Black. *(decided 18 Nov 2026)*

## 18. Open questions
None at the moment.
