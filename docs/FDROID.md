# Publishing Ghost Scroll on F-Droid

F-Droid builds every app itself from the public source code, signs it with its own key and publishes it. To get Ghost Scroll in, we send F-Droid a small metadata file through a merge request on GitLab.

## Already done in this repository
- [x] Licence: GPL-3.0-or-later (`LICENSE`)
- [x] Only free and open-source dependencies (AndroidX / Jetpack Compose); no Google Play Services, Firebase, ads or trackers; no internet permission
- [x] Google's dependency-info block turned off (`dependenciesInfo` in `app/build.gradle.kts`), which F-Droid's scanner would otherwise flag
- [x] Gradle wrapper 8.14.3 with checksum
- [x] Release build checked on every push (`.github/workflows/build-apk.yml`)
- [x] Store listing in `fastlane/metadata/android/en-US/`: title, short and full description, changelog for versionCode 1, icon, 4 screenshots
- [x] Version: `versionName 0.2.0`, `versionCode 2` (after pull request #4 is merged)
- [x] Metadata file for F-Droid: [`fdroid/com.initindia.ghostscroll.yml`](../fdroid/com.initindia.ghostscroll.yml)

## Step 1: Create the tag v0.2.0 on GitHub (2 minutes)
First merge pull request #4 (Scary mode, version 0.2.0). F-Droid builds from the tag `v0.2.0`.
1. Open https://github.com/init-india/ghost-scroll/releases/new
2. **Choose a tag** → type `v0.2.0` → **Create new tag: v0.2.0 on publish**. Target: `main`.
3. Title: `Ghost Scroll 0.2.0`. Description: paste `fastlane/metadata/android/en-US/changelogs/2.txt`.
4. **Publish release**.

## Step 2: Send the merge request to F-Droid (about 15 minutes)
You need a free GitLab account: https://gitlab.com/users/sign_up
1. Open https://gitlab.com/fdroid/fdroiddata and click **Fork**.
2. In your fork, create a branch named `com.initindia.ghostscroll` (**+** → **New branch**).
3. On that branch, go to the `metadata/` folder → **+** → **New file**.
   File name: `com.initindia.ghostscroll.yml`. Content: copy [`fdroid/com.initindia.ghostscroll.yml`](../fdroid/com.initindia.ghostscroll.yml) exactly.
   Commit message: `New App: com.initindia.ghostscroll`
4. Click **Create merge request** into `fdroid/fdroiddata` `master`. Use the **App inclusion** template and tick its checklist.
5. F-Droid's CI then builds the app from our tag. If it shows errors, paste them to Claude and we fix them.
6. A maintainer reviews it. Answer their questions in the merge request; review often takes from a few days to a few weeks.

## Notes for the review
- **Permissions:** `PACKAGE_USAGE_STATS` (to see which app is open) and `SYSTEM_ALERT_WINDOW` (to draw the tint and Scrolly). Both are explained in the app before the user grants them. No Accessibility Service.
- **Anti-features:** none. No network access, no tracking, no non-free dependencies.
- **Category:** Sports & Health.

## Future versions
1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` (e.g. 3 / 0.3.0).
2. Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
3. Merge to `main`, then create the tag `v<versionName>` (Step 1 above).

F-Droid checks the tags (`UpdateCheckMode: Tags`, `AutoUpdateMode: Version`) and builds the new version on its own, usually within a few days.
