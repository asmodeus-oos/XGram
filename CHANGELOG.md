## Unreleased

### CI/CD
- Added `.github/workflows/xgram-ci.yml` for push and pull request checks (Gradle wrapper SHA-256 check, `version.properties` semver validation, `shellcheck`, Python syntax checks, JDK 25 + Gradle caching, JVM unit tests, Android Lint, and debug APK builds).
- Updated `.github/workflows/xgram-release.yml` to trigger automatically on `v*` tags (and `workflow_dispatch`), enforce semantic version matching against `version.xgram`, verify `SHA256SUMS.txt`, mark `-alpha`/`-beta`/`-rc` tags as pre-releases, and publish GitHub Releases using `GITHUB_TOKEN`.
- Removed all Telegram bot publishing workflows, secrets, and `scripts/ci/publish-telegram.sh`; migrated `xgram-upstream-check.yml` output to `$GITHUB_STEP_SUMMARY`.
- Pinned all third-party GitHub Actions to full commit SHAs with minimal per-job permissions and concurrency groups.

### Security & Bug Fixes
- **Mini Apps (`XgramMiniAppController`):** Enforced same-origin checks on `TelegramWebviewProxy.postEvent()`, disabled WebView file/content/geolocation access, blocked dangerous URI schemes (`file`, `content`, `javascript`, `data`, `blob`, `about`, `vbscript`), and added complete WebView teardown in `destroy()`.
- **Proxy Subscriptions (`XgramProxySubscriptions`):** Validated manual HTTP redirects (blocking unsafe schemes and HTTPS-to-HTTP downgrades), enforced an exact 2 MB download cap, and replaced unbounded thread creation with a bounded daemon `ExecutorService`.
- **Activity Sync (`XgramActivitySync`):** Added a strict schema allowlist for `meta` table columns in `readMeta()` and `writeMeta()`.
- **Custom Fonts (`XgramOwnFonts`):** Closed `ZipInputStream` in `try`-with-resources, handled null/Windows backslash zip entry names, and enforced the remaining `MAX_ZIP` byte budget per entry.
- **Message Effects (`XgramMessageEffects`):** Replaced unbounded static `played` `HashSet` with a bounded 500-entry LRU cache.
- **Input Widget (`NoClipEditText`):** Guarded `View.mScrollY` reflection with `Build.VERSION.SDK_INT < Build.VERSION_CODES.P` to prevent denied hidden-API reflection on Android 9+.

### Tests & Documentation
- Wired JUnit 4 (`testImplementation(libs.junit)`) into `app/build.gradle.kts` and added 5 JVM unit test suites under `app/src/test/java/com/fahadali/xgram/`.
- Added CI status badge to `README.md` and documented the full audit and CI/CD architecture in `REPORT.md`.

# [Telegram X](https://play.google.com/store/apps/details?id=org.thunderdog.challegram): Change Logs 

![Telegram X](/images/feature.png)

This file is a collection of full blog posts about major [**Telegram X** for Android](http://play.google.com/store/apps/details?id=org.thunderdog.challegram) updates. Note not all major updates had one, as some of them were limited to the change log on Google Play platform. 

If you want to see the exact changes between two versions, refer to `Changes in Source Code` in app settings, [**Releases**](https://github.com/TGX-Android/Telegram-X/releases) section of this repository, or directly by checking the commits list (the exact commit used in specific version can be found in app settings and [@tgx_log](https://t.me/tgx_log)).
   
---

* 10th June, 2024: https://telegra.ph/Telegram-X-06-08
* 10th May, 2024: https://telegra.ph/Telegram-X-05-10
* 1st January, 2024: https://telegra.ph/Telegram-X-2023-12-31
* 3rd August, 2023: https://telegra.ph/Telegram-X-08-02
* 2nd April, 2023: https://telegra.ph/Telegram-X-04-02
* 8th March, 2023: https://telegra.ph/Telegram-X-03-08
* 7th October, 2022: https://telegra.ph/Telegram-X-10-06
* 16th June, 2022: https://telegra.ph/Telegram-X-06-11 (open source)
* 12th November, 2021: https://telegra.ph/Telegram-X-11-08
* 6th June, 2020: https://telegra.ph/Telegram-X-06-06
* 15th May, 2020: https://telegra.ph/Telegram-X-04-23
* 3rd March, 2020: https://telegra.ph/Telegram-X-02-29
* 23rd January, 2020: https://telegra.ph/Telegram-X-01-23-2
* 21st September, 2019: https://telegra.ph/Telegram-X-09-21
* 26th April, 2019: https://telegra.ph/Telegram-X-04-25
* 21th October, 2018: https://t.me/tgx_android/129
* 15th October, 2018: https://telegra.ph/Telegram-X-10-14
* 27th July, 2018: http://telegra.ph/Telegram-X-07-27
* 31st March, 2018: http://telegra.ph/Telegram-X-03-26
* 31st January, 2018: https://telegram.org/blog/telegram-x

---

### Download on Google Play

http://play.google.com/store/apps/details?id=org.thunderdog.challegram

### Subscribe to Beta

https://play.google.com/apps/testing/org.thunderdog.challegram

### Change Logs

https://t.me/tgx_android — big announcements and stable change logs

https://t.me/tgx_log — beta change logs and automatic build status updates

https://t.me/tgx_bot — verify APK checksum for authenticity against modifications

### Source Code

https://github.com/TGX-Android/Telegram-X — main repository of Telegram X
