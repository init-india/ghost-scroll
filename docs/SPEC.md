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
| Adult style | **15 min** | Stays silent; next session starts fresh at zero |
| Kids style | **10 min** | Stays silent; next session starts fresh at zero |

- If the user comes back **before** the break time is over, the session simply continues where it was (same tint, same message rhythm).
- After a reset, Scrolly says nothing at all until the limit is reached again. Only the statistics record the break (and the next time the user opens Ghost Scroll itself, a small "Nice break ✨" is shown there).

---

## 7. The timeline

All times are relative to the user's **limit L** (default **30 min for Adult style, 20 min for Kids style**, adjustable 10–120 min in 5-min steps). Example below for an adult, L = 30, who opens Facebook:

| Time | Screen | Scrolly | Messages |
|---|---|---|---|
| **0 – 30 min** | normal | hidden | **nothing — Ghost Scroll does not bother the user at all** |
| **30 min** | very light orange appears | first flight across the screen | short message in his trail |
| **30 – 60 min** | stays **light orange**, getting slowly a little denser minute by minute | flies across every 5 min (35, 40, 45, 50, 55), ~2 s each | **a short see-through message in his trail each time** |
| **60 min** | orange changes to **light red** | flies across | short message in his trail |
| **After 60 min** | light red, getting slowly a little denser, then holds | keeps flying across every 5 min | **for as long as the user keeps scrolling** |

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

Ghost Scroll's own screens (onboarding, settings, statistics, language picker, the catch bubble) have **no custom background colours**. Everything follows the **phone's system defaults**:
- System light / dark theme, switching automatically with the phone.
- System default background, text colours and fonts (Material 3 defaults; Material You dynamic colours on Android 12+ so buttons and switches take the phone's own accent colour).
- The only colours Ghost Scroll adds on purpose are the **orange / red tint** over watched apps and **Scrolly** himself.

---

## 8. Scrolly — the flying ghost

Scrolly is our own original character and the face of the app. He is how the user *notices* that they are ghost scrolling — quickly, without covering the app.

### Look
- A real ghost: a flowing hooded cloak with a tattered hem and a long sweeping tail, a dark face inside the hood with two round glowing eyes and a small smile. Spooky-cute, never scary (no blood, no skulls, no jump-scares).
- He rides a **scythe** like a flying broom, holding the handle.
- His tail has a **fire exhaust**: little orange-yellow flames and sparks.
- A **red cloth on his shoulder** shows how long the user has been scrolling: **"SCROLLING 1h 05m"**.
- **Colour option:** White cloak (default) or Black cloak (Settings).

### Normal and Scary mode (decided 4 Dec 2026)
| Style | Normal mode (default) | Scary mode |
|---|---|---|
| **Adult** | friendly Scrolly, adult messages (`docs/messages.md` §13), gentle sound | seriously scary Scrolly, scary messages (§14), scary sounds |
| **Kids** | cute Scrolly, kids messages (§15), cute sound | **not available** |

**Scary look:** black tattered cloak with long ragged edges, empty black face with glowing slanted red eyes and a jagged grin, bony fingers on the scythe, red fire exhaust, dark red aura, dark red shoulder cloth, and red-glowing text in his trail. No blood or gore.

### Sounds (decided 4 Dec 2026)
- Every built-in sound is **generated by the app's own code** (`SoundSynth.kt`): no recordings, no sound files, no royalties, no third-party licences.
- **Scrolly never reads his message aloud.** The whisper is a wordless, generated ghostly whisper (decided 5 Dec 2026; the earlier text-to-speech whisper was removed).
- **Your own sounds:** in Settings the user can choose any audio file on the phone (music or scary sounds) for the **flight sound** (first 3 s), the **pip** (2 s) and the **arrival signal** (30 s), with Play and "Use built-in" buttons. Files are picked with Android's file picker, so no storage permission is needed.
- Scary: evil cackle, deep villain laugh, ghostly wail, whisper (speaks the message), chains and wind, creaking door and groan, heartbeat, horror sting, reverse laugh, or a **random mix (default)**.
- Normal: whoosh with fire crackle (default), soft whoosh, gentle chime, or silent. Kids: cute "boo!" and giggle (default), cartoon boing, soft whoosh, gentle chime, or silent.
- One sound per flight (1–2 s). Volume = **60 % of the phone's media volume by default**, adjustable 10–100 % in Settings. **Play** buttons let the user hear each sound.
- No sound when the phone is on silent or vibrate. Scary sounds are quiet from 10 pm to 6 am ("Quiet at night", on by default).
- Audio focus is never taken, so the video keeps playing.

### Arrival signal (decided 4 Dec 2026)
- **30 seconds before Scrolly's first flight in a session**, a suspense sound fades in from quiet to full (in Demo mode it starts right away).
- Like the build-up in a horror film. **Night and day never share a sound.**
  - **Night (7 pm – 6 am):** wolves howling in the wind, owl hooting in the dark, frogs croaking by a pond, distant bell tolling midnight, slow footsteps on a creaking floor, out-of-tune music box, whispering voices, heavy breathing in the dark, creaking rocking chair, old door slowly opening, window creaking open in the wind, tap dripping into a tub, snake crawling and rattling, old bulb buzzing and cracking, heartbeat getting faster, kite birds screeching overhead, bats flying past, old drums in the distance (dham… dham… dham), river flowing in the dark.
  - **Day (6 am – 7 pm):** crickets, crows cawing, clock ticking faster, eerie wind chimes, thunder and rain, horror violins rising, water dripping in an empty room, old radio static and voices, eerie buzzing.
- **A different one each time** (never the same twice in a row). Kids style only uses gentle ones: owl, frogs and river at night; crickets, ticking clock and wind chimes by day.
- Generated in code like all other sounds; same volume setting; silent when the phone is on silent or vibrate; stops if the user leaves the app. Setting: "Arrival signal" (on by default) with a "Play a sample" button.

### Flights, the "Tap me!" label and pips (decided 4 Dec 2026, updated)
- **Flights:** after the limit Scrolly flies across the screen every **5 minutes by default**; the user can choose **2, 3, 5, 10 or 15 minutes** in Settings ("Scrolly flies every").
- **"Tap me!" label:** shown on only **about 3 in 10 flights, at random** (*"Watching something useful? Tap me! 👆"*, Kids: *"Catch me! 👆"*). On those flights it is Scrolly's only text (no trail message), so the two never clash. Setting: "Catch-me reminder".
- **Catching:** the user can tap Scrolly on **every** flight, label or not; he always asks "Are you watching something useful?" with "Yes, keep watching" / "No, take a break".
- **Pip (separate from flights):** **halfway between two flights** Scrolly pips once: a ghostly "woo-oo" sound (deeper in Scary mode, cute for Kids) and his glowing eyes appear for about 1.5 s at a random edge of the screen, to show he is watching. Setting: "Scrolly is watching (pip)".

### Timetable (Adult, 30-minute limit, flights every 5 min)
| Time in the session | What happens |
|---|---|
| 0:00 – 29:30 | Nothing at all |
| 29:30 – 30:00 | **Arrival signal**: 30 s of suspense, getting louder |
| 30:00 | Light orange begins. **Flight** (~2 s) with sound |
| 32:30 | **Pip**: ghostly sound + glowing eyes at the edge |
| 35:00 | Flight |
| 37:30 | Pip |
| … | A flight every 5 min, a pip halfway between; about 3 in 10 flights carry "Tap me!" |
| 60:00 | Colour changes to light red; flights and pips continue |

With any limit L and flight interval F: arrival at L − 30 s, flights at L, L+F, L+2F …, pips at L+F/2, L+3F/2 …, light red from 2L. Kids style: limit 20 min (arrival 19:30, first flight 20:00).

**Breaks:** a break of **15 minutes for adults, 10 minutes for kids** (away from all watched apps) resets the timer, the arrival signal and everything else. Coming back earlier continues the session. Demo mode runs 60× faster.

Each flight: Scrolly crosses the screen in about 2 s; his sound lasts 1–2 s; a trail message stays 2.5–5 s while it fades. Each pip: about 1.5 s.

### Status card and troubleshooting (decided 5 Dec 2026)
The top card on the home screen shows: whether Ghost Scroll is running, the current session, **when the next flight is due**, the result of the last flight ("shown at 21:35" or why it could not be shown), and a **Test Scrolly now** button that flies him across the screen at once.
- If the phone blocked Scrolly, the card explains which permission to allow (Display over other apps; on Xiaomi/Redmi/POCO "Display pop-up windows while running in the background"; on Oppo/Vivo/Realme "Floating windows") and opens Ghost Scroll's app permissions.
- After "Yes, keep watching" the card says Scrolly is paused for this session and offers **Resume Scrolly**.
- Sounds only play when Scrolly was really shown. The schedule is kept as session times, so changing the flight interval never causes a long gap.

### Volume
"Scrolly's voice volume" has its own card near the top of the app: switch, slider 10–100 % of the phone's media volume (100 % = same as the phone), quick buttons 25 / 50 / 60 / 100 %, and "Test Scrolly's voice".

### How he appears (decided 18 Nov 2026)
- **Never before the limit.**
- **Every 5 minutes after the limit** (30, 35, 40 … min for adults; 20, 25, 30 … for kids), Scrolly **flies once across the screen**, from a random point on one side to a random point on the other, with a gentle wave in his path.
- Each flight lasts only **about 2 seconds**.
- His fire exhaust leaves a **see-through message** written in the smoke trail behind him, which fades away within ~2.5 seconds. Messages are very short: *"You're ghost scrolling 👻"*, *"Stop the ghost scrolling"*, *"Take a break"*, *"Give your health priority"* (full list: `docs/messages.md` §13).
- No pop-up cards, no banners, nothing that stays on screen or covers the app.
- The orange/red tint (§7) is unchanged.

### Catch Scrolly = "I'm watching something useful"
If the user is really watching something useful, they **tap Scrolly while he flies**.
1. Scrolly stops, smiles: *"You caught me! 👻 Are you watching something useful?"* in a small, slightly see-through bubble (about a third of the screen width, not half the screen).
2. **"Yes, keep watching"** → the timer pauses for this session, the tint goes away, and Scrolly flies off with *"Enjoy! I'll stay quiet 🙂"*.
3. **"No, take a break 🌳"** → Ghost Scroll takes the user to the home screen (§10).
4. No answer in 8 seconds → the bubble closes and nothing changes.

For kids this also works as a little game: catching the ghost.

### Rules
- The trail and message layer is **not touchable**: taps always reach the app underneath.
- Only Scrolly himself (about 200 × 125 dp) can be tapped, and only during his 2-second flight.
- After a break resets the timer, Scrolly stays away until the limit is reached again.
- Scrolly is drawn in code (no image files), so he is sharp on every screen and costs almost no battery.

---

## 9. Messages

### Tone guide for every message
- Speak like a caring friend, not a teacher or a warning sign.
- Point **towards** something real and good: sky, trees, people, sleep, a book, silence, movement.
- **Flight messages are very short** (max ~5 words) so they can be read in 2 seconds.
- Never insult, never threaten, never use fear about illness.
- Kids style: simpler words, playful.

### Message selection
- Flight messages come from `docs/messages.md` §13, chosen by stage: gentle (L – 1.5 L), firmer (1.5 L – 2L), strongest after 2L.
- Kids style only uses lines tagged for kids.
- The same message is not repeated within the last 6 flights.
- Shown in the user's chosen **pop-up language** (§11.1).
- The longer messages in `docs/messages.md` §1–§12 are kept for the statistics screens and future features.

---

## 10. "Take a break" flow

1. User catches Scrolly and taps **"No, take a break 🌳"** (or simply puts the phone down).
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
| Scrolly flights | on | on / off (tint only) |
| Scrolly mode | Normal | Normal / Scary (Adult style only) |
| Scrolly's sounds | on | on / off |
| Sound volume | 60 % of media volume | 10–100 % |
| Sound | depends on mode | list with Play buttons |
| Quiet at night (Scary) | on | on / off |
| Arrival signal | on | on / off, Play a sample |
| Scrolly flies every | 5 min | 2 / 3 / 5 / 10 / 15 min |
| Catch-me reminder ("Tap me!" on ~3 in 10 flights) | on | on / off |
| Scrolly is watching (pip between flights) | on | on / off |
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
- **Right-to-left** (Arabic, Persian, Urdu): the catch bubble, statistics and settings mirror automatically.
- **Fonts:** Android's built-in Noto fonts cover all listed scripts; no fonts are bundled, keeping the app small. Text sizes are checked so longer languages (e.g. Tamil, Malayalam, German) still fit Scrolly's trail and the catch bubble.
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
| Overlays | `WindowManager` + `TYPE_APPLICATION_OVERLAY`; tint & trail layer uses `FLAG_NOT_TOUCHABLE` + `FLAG_NOT_FOCUSABLE` at window alpha 0.8; Scrolly is a small touchable window moved with `updateViewLayout` during his 2-s flight; the catch bubble is a small touchable window |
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
- ~~**Scrolly's role:** pop-up cards every 15 min, banners and sneak-peeks~~ *(replaced below)*
- **Tint:** light orange from L to 2L, slowly denser (1% → 10%); light red from 2L, slowly denser (1% → 10%) then holds at 10%; never interferes with using the app. *(decided 18 Nov 2026)*
- **App look:** no custom background colours; system defaults everywhere (light/dark, dynamic colour). *(decided 18 Nov 2026)*
- **Scrolly colour:** user can choose White (default) or Black. *(decided 18 Nov 2026)*
- **Scrolly redesigned:** a hooded cloaked ghost riding a scythe with a fire-exhaust tail and a shoulder cloth showing scrolling time; flies across the screen for ~2 s every 5 min after the limit, writing a short see-through message in his trail. Pop-up cards, banners and peeks removed. Tapping (catching) him asks "Are you watching something useful?". *(decided 18 Nov 2026, replaces the earlier card/banner design)*
- **Scary mode and sounds:** Adult-only Scary mode with a frightening Scrolly; message sets chosen by the user; all sounds generated in code (royalty-free); 60 % media volume by default, adjustable. *(decided 4 Dec 2026)*
- **Flights / pips / breaks:** flight interval adjustable (default 5 min); "Tap me!" on ~3 in 10 flights at random; a pip (sound + glowing eyes) halfway between flights; breaks reset after 15 min (adults) / 10 min (kids). *(decided 4 Dec 2026)*

## 18. Open questions
None at the moment.
