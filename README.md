# Ghost Scroll 👻

An Android app that gently shows people when they're **ghost scrolling** — scrolling short videos and feeds on autopilot without noticing the time — and kindly invites them to put the phone down and go back to real life.

## How it works
- Watches only addictive apps: short video, social media, dating apps and games. Reading, learning, work and everyday apps are never touched.
- After your limit (default 30 min), the screen slowly warms to **orange**, then **red**.
- **Scrolly**, a friendly (never scary) ghost, appears and grows as the scrolling continues.
- Encouraging pop-ups invite you to take a break, step outside and start fresh.
- Never blocks, freezes or slows anything. Your taps always work.
- Available in 34 languages — choose the app language and Scrolly's pop-up language separately.
- Statistics: time spent, estimated eye, ear and neck strain, streaks and time reclaimed.

## Privacy
Only two permissions: **Usage access** and **Display over other apps**. No Accessibility Service, no internet access. All data stays on your phone.

## Docs
- [Product specification](docs/SPEC.md)
- [Pop-up message pool](docs/messages.md)

## Try it on your phone
Download the latest test build: **[ghost-scroll.apk](https://github.com/init-india/ghost-scroll/releases/download/preview/ghost-scroll.apk)** (Android 8 or newer).
Open the link on your Android phone, install it (allow "install unknown apps" for your browser when asked), open Ghost Scroll and allow the two permissions.
Turn on **Demo mode** in Settings to see a whole session in about a minute (1 second = 1 minute).

## F-Droid
Submission steps and metadata: [docs/FDROID.md](docs/FDROID.md).

## Build
Every push builds the APK with GitHub Actions (`.github/workflows/build-apk.yml`) and updates the [preview download page](https://github.com/init-india/ghost-scroll/releases/tag/preview).
Locally: `./gradlew assembleDebug` with JDK 17 and the Android SDK.
Scrolly's messages come from `docs/messages.md`; after editing it run `python3 tools/gen_messages.py`.

## Licence
Ghost Scroll is free software, licensed under the [GNU General Public License v3.0 or later](LICENSE).
