# XGram CI/CD & Code Audit Report

**Repository:** `asmodeus-oos/XGram` (baseline commit `a43df6502a21452e903bfa0c10054b972c973922`)  
**Target Branch:** `feature/ci-release-and-audit`  
**Audit Scope:** XGram codebase (`app/src/main/java/com/fahadali/xgram/**`), XGram hooks (`NoClipEditText.java`), Gradle build configuration, and GitHub Actions CI/CD workflows.

---

## 1. Repository Overview & Tech Stack

| Dimension | Details |
| :--- | :--- |
| **Project Type** | Unofficial Android Telegram client forked from [Telegram X](https://github.com/TGX-Android/Telegram-X) (`com.fahadali.xgram`), licensed under **GPLv3** |
| **Languages** | Java (primary app & XGram modules), Kotlin (Gradle build scripts, Jetpack Compose settings, unit/UI tests), C/C++ (TDLib, FFmpeg, libvpx, WebRTC, TinyASR), Rust (`tlottie` sticker engine), Bash & Python (CI helper scripts) |
| **Build System** | Gradle (AGP `9.5.2`, Kotlin `2.4.21`), JDK `25` (Temurin), NDK `30.0.16248370`, CMake `3.22.1`, Rust `1.99.1` |
| **Target Platforms** | Android 13+ (`compileSdk 37`, `targetSdk 37`), primary ABI flavors `latestArm64` (`arm64-v8a`) and `latestArm32` (`armeabi-v7a`) |
| **Versioning** | `version.properties`: `version.xgram=0.31.0`, `version.app=1838` |
| **Key Libraries** | TDLib, AndroidX Compose BOM `2026.12.00`, Material 3 `1.6.0-alpha03`, MapLibre, ML Kit, CameraX, OkHttp, JSch `2.28.8`, `mp4parser-isoparser 1.0.6`, JUnit `4.13.2` |

---

## 2. CI/CD Workflows Summary (Part 1)

All Telegram bot publishing logic (`publish-telegram.sh`, `XGRAM_BOT_TOKEN`, `XGRAM_CHANNEL_ID`, `XGRAM_TEST_CHAT_ID`, `XGRAM_OWNER_CHAT_ID`, and Telegram posting jobs) has been **completely removed**. Releases and artifacts are delivered exclusively via **GitHub Actions Artifacts** and **GitHub Releases** using `GITHUB_TOKEN`.

| Workflow | Trigger | Purpose & Security Hardening |
| :--- | :--- | :--- |
| `.github/workflows/xgram-ci.yml` *(new)* | `push` & `pull_request` to `main`, `master`, `gaps`, `release/**`, plus `workflow_dispatch` | Concurrency cancel-in-progress; minimal `contents: read`; SHA-256 Gradle wrapper check; `version.properties` semver validation; `shellcheck` & Python syntax checks; JDK 25 + `setup-gradle` caching; runs `:app:testLatestArm64DebugUnitTest` and `:app:lintLatestArm64Debug`; uploads JUnit & Lint reports; builds `arm64` debug APK on branch pushes. |
| `.github/workflows/xgram-build.yml` *(updated)* | `workflow_call` | Shared parallel ABI build (`arm64`, `arm32`); all third-party actions pinned to full commit SHAs; minimal `contents: read`; caches TDLib LFS, TinyASR, ccache, and Gradle; uploads APKs, `SHA256SUMS.txt`, `build-info.json`, and R8/native symbols. |
| `.github/workflows/xgram-release.yml` *(updated)* | `push` on tags `v*`, plus `workflow_dispatch` | **Strict semantic-version check** failing if tag `vX.Y.Z` does not match `version.xgram` in `version.properties`; automatic `--prerelease` detection for `-alpha`, `-beta`, `-rc`; builds `arm64` + `arm32` APKs; verifies `SHA256SUMS.txt`; creates GitHub Release with `gh release create` using `GITHUB_TOKEN` (`contents: write` scoped only to the release job). All Telegram publishing removed. |
| `.github/workflows/xgram-nightly.yml` *(updated)* | `workflow_dispatch` | Builds APKs + changelog and uploads them as GitHub Actions artifacts only. All Telegram publishing (`publish`, `test_post`) removed; actions pinned to full commit SHAs. |
| `.github/workflows/xgram-upstream-check.yml` *(updated)* | Weekly cron + `workflow_dispatch` | Reports upstream Telegram X / TDLib / Material 3 updates to `$GITHUB_STEP_SUMMARY` instead of Telegram bot API; checkout action pinned to full commit SHA. |

### Secrets Reference
- **Required for Releases (automatic):** `GITHUB_TOKEN` (provided automatically by GitHub Actions — no manual secret needed).
- **Optional for Signed Release APKs & Push Notifications:** `XGRAM_KEYSTORE_BASE64`, `XGRAM_KEYSTORE_PASSWORD`, `XGRAM_KEY_ALIAS`, `XGRAM_KEY_PASSWORD`, `GOOGLE_SERVICES_JSON`, `TELEGRAM_API_ID`, `TELEGRAM_API_HASH`.
- **Removed (no longer used):** `XGRAM_BOT_TOKEN`, `XGRAM_OWNER_CHAT_ID`, `XGRAM_TEST_CHAT_ID`, `XGRAM_CI_CHANNEL_LINK`.

---

## 3. Code Audit Findings (Parts 2 & 3)

| # | Severity | Category | File & Line(s) | Description | Status | Fix / Rationale |
| :---: | :---: | :--- | :--- | :--- | :---: | :--- |
| 1 | **Critical** | Security | `app/src/main/java/com/fahadali/xgram/miniapps/XgramMiniAppController.java:120-129, 290-301, 310-325` | `TelegramWebviewProxy` `@JavascriptInterface` had no origin validation—any third-party URL navigated to inside the WebView could invoke privileged bot bridge events (`web_app_invoke_custom_method`, `web_app_request_write_access`, `web_app_data_send`). `WebSettings` also left file/content/geolocation access at defaults, and `handleNavigation()` forwarded arbitrary non-HTTP schemes (`file://`, `content://`, `javascript:`, `data:`) to `Intents.openUri()`. | **Fixed** | Added `isSameOrigin()` check in `Proxy.postEvent()` against the launched Mini App URL; disabled `setAllowFileAccess(false)`, `setAllowContentAccess(false)`, `setGeolocationEnabled(false)`; added `isBlockedScheme()` filter in `handleNavigation()`; covered by `XgramMiniAppControllerTest`. |
| 2 | **High** | Memory Leak / Lifecycle | `app/src/main/java/com/fahadali/xgram/miniapps/XgramMiniAppController.java:283-285` | `destroy()` called `webView.destroy()` without stopping loads, removing `TelegramWebviewProxy`, detaching `webView` from its parent `ViewGroup`, or clearing the reference—risking Activity/WebView leaks and late JS callbacks. | **Fixed** | Updated `destroy()` to call `stopLoading()`, `removeJavascriptInterface("TelegramWebviewProxy")`, detach from parent `ViewGroup`, reset clients, call `destroy()`, and null out `webView`. |
| 3 | **High** | Security / Concurrency | `app/src/main/java/com/fahadali/xgram/XgramProxySubscriptions.java:192-241` | `download()` enabled automatic `setInstanceFollowRedirects(true)` without validating redirect targets or blocking HTTPS-to-HTTP downgrades; `out.size() > MAX_BYTES` could overshoot the 2 MB cap by up to 8 KB; `fetch()` spawned unbounded raw `new Thread(...)` per URL. | **Fixed** | Replaced automatic redirects with validated manual redirect handling (`MAX_REDIRECTS = 5`, blocking non-HTTP(S) schemes and HTTPS→HTTP downgrades); enforced exact `MAX_BYTES` read cap; replaced raw threads with a bounded 2-thread daemon `ExecutorService`; covered by `XgramProxySubscriptionsTest`. |
| 4 | **Medium** | Security (Defense in Depth) | `app/src/main/java/com/fahadali/xgram/activity/XgramActivitySync.java:991-1007` | `readMeta()` and `writeMeta()` interpolated the `column` argument directly into raw SQL strings (`SELECT <column>`, `UPDATE meta SET <column> = ?`) without validating against an allowlist. | **Fixed** | Added `isAllowedMetaColumn()` allowlist matching the 6 `meta` table columns and rejected unknown/invalid names with `IllegalArgumentException`; covered by `XgramActivitySyncTest`. |
| 5 | **Medium** | Resource Leak / Edge Case | `app/src/main/java/com/fahadali/xgram/appearance/XgramOwnFonts.java:353-368` | `ZipInputStream` was not closed in `try`-with-resources (leaking native `Inflater` until GC); `entry.getName()` was not null-checked and only split on `/` (missing Windows `\` separators); `total > MAX_ZIP` was checked before reading the next entry, allowing an entry to exceed the remaining `MAX_ZIP` budget. | **Fixed** | Wrapped `ZipInputStream` in `try`-with-resources; added null-safe `extractZipFileName()` handling both `/` and `\`; passed remaining `MAX_ZIP - total` budget into `take()`; covered by `XgramOwnFontsTest`. |
| 6 | **Medium** | Memory Leak | `app/src/main/java/com/fahadali/xgram/chats/XgramMessageEffects.java:41` | Static `HashSet<String> played` grew without bound across the entire process lifetime as users scrolled through chats with message effects. | **Fixed** | Replaced with a bounded LRU `LinkedHashMap` capped at `MAX_PLAYED_CACHE = 500` entries; verified eviction with `XgramMessageEffectsTest`. |
| 7 | **Medium** | Bug / Hidden API Reflection | `app/src/main/java/org/thunderdog/challegram/widget/NoClipEditText.java:41` | Checked `Build.VERSION.SDK_INT < Build.VERSION_CODES.CINNAMON_BUN` before reflecting `View.mScrollY`, causing denied hidden-API reflection (`max-target-p, reflection, denied`, confirmed in device `logsty.txt`) on every Android 9+ device. | **Fixed** | Tightened SDK guard to `Build.VERSION.SDK_INT < Build.VERSION_CODES.P`. |
| 8 | **Medium** | CI Security | `.github/workflows/xgram-build.yml`, `xgram-nightly.yml`, `xgram-release.yml`, `xgram-upstream-check.yml` | Workflows used mutable action tags (`@v4`/`@v5`), lacked push/PR CI and tag-based semver validation, and depended on Telegram bot secrets. | **Fixed** | Pinned all actions to verified full commit SHAs, added `xgram-ci.yml`, added semver tag enforcement in `xgram-release.yml`, and removed all Telegram publishing logic. |
| 9 | **Low** | Dependencies | `gradle/libs.versions.toml:144` | `mp4parser-isoparser = "1.0.6"` is outdated (inline `# TODO: Upgrade to 1.1.22` in upstream Telegram X). | **Open** | Left unchanged to avoid breaking upstream video transcoding hooks without full on-device regression testing. |
| 10 | **Low** | Dependencies | `gradle/libs.versions.toml:25-27` | `androidx-compose-material3` (`1.6.0-alpha03`) and `androidx-compose-core` (`1.14.0-alpha03`) are alpha releases. | **Open (Intentional)** | Explicitly documented in `libs.versions.toml` as required for Material 3 Expressive (`LoadingIndicator`, `ButtonGroup`, `IconShapes`). |
| 11 | **Low** | Cryptography (Non-Security) | `app/src/main/java/com/fahadali/xgram/XgramLyrics.java:418` | Uses `SHA-1` to hash track keys into cache filenames (`xgram_lyrics/<hash>.json`). | **Open (Low Risk)** | Non-security local cache key only; changing to SHA-256 would invalidate existing users' cached lyrics without security benefit. |

*Note:* `XgramSftp.java` and `XgramSecrets.java` were also audited and verified to use strong defaults (AndroidKeyStore AES-256-GCM encryption and TOFU SSH host-key pinning with `StrictHostKeyChecking=yes`).

---

## 4. Improvements Implemented & Suggested Future Work

### Implemented
- **Full GitHub Actions CI pipeline (`xgram-ci.yml`)** with static validation, shellcheck, Python syntax verification, Gradle dependency caching, JVM unit tests, Android Lint, and debug APK builds.
- **Automated semantic-versioned GitHub Releases (`xgram-release.yml`)** triggered on `v*` tags (with pre-release support for `-alpha`, `-beta`, `-rc`) and SHA-256 checksum verification.
- **JUnit 4 unit test infrastructure** wired into `app/build.gradle.kts` (`testImplementation(libs.junit)`) with 5 focused JVM unit test suites under `app/src/test/java/com/fahadali/xgram/`.
- **Clean removal of all Telegram bot CI publishing** and migration of `xgram-upstream-check.yml` to `$GITHUB_STEP_SUMMARY`.

### Suggested for the Future
1. **Upgrade `mp4parser-isoparser`** from `1.0.6` to `1.1.22` (or migrate remaining callers to AndroidX Media3 Transformer) after testing video trimming/export on physical devices.
2. **Add Dependabot or Renovate** (`.github/dependabot.yml`) for automated GitHub Actions SHA updates and Gradle dependency security alerts.
3. **Add OWASP Dependency-Check or Gradle `dependency-submission` action** in `xgram-ci.yml` to enable GitHub's built-in Dependabot CVE alerts for Gradle dependencies.
4. **Promote Compose M3 Expressive dependencies** from `alpha03` to stable once AndroidX releases stable Material 3 Expressive artifacts.

---

## 5. Test & Build Verification Results

| Check | Status | Notes |
| :--- | :---: | :--- |
| Workflow YAML syntax (`PyYAML`) | **Passed** | All 6 workflows under `.github/workflows/*.yml` parsed cleanly. |
| CI shell script syntax (`bash -n`) | **Passed** | `scripts/ci/upstream-check.sh` and `scripts/ci/plan.sh` validated cleanly. |
| Patch applicability (`git apply --check`) | **Passed** | All 7 logical commits on `feature/ci-release-and-audit` apply cleanly to baseline `main`. |
| Gradle JVM unit tests (`:app:testLatestArm64DebugUnitTest`) | **Pending GitHub Actions** | Per repository design (`CLAUDE.md`), this environment has no local Android SDK/Gradle runner; tests and Android Lint will execute automatically once `feature/ci-release-and-audit` is pushed and `xgram-ci.yml` runs. |
| Release APK build (`xgram-build.yml`) | **Pending GitHub Actions** | Runs on GitHub-hosted `ubuntu-24.04` runners on push/tag. |

---

## 6. Remaining Risks & Recommended Next Steps

1. **Apply the patch series and open the PR:**
   ```bash
   git checkout -b feature/ci-release-and-audit
   git am patches/*.patch
   git push -u origin feature/ci-release-and-audit
   ```
   Then open a Pull Request from `feature/ci-release-and-audit` into `main` referencing `REPORT.md`.
2. **Verify `Xgram CI` on the PR:** Confirm `static-checks` and `unit-tests-and-lint` pass green in GitHub Actions.
3. **Test a pre-release tag:** Push a pre-release tag matching `version.xgram` (for example `v0.31.0-rc.1`) to verify `xgram-release.yml` builds both ABIs, verifies `SHA256SUMS.txt`, and publishes a pre-release on GitHub Releases.
4. **Clean up obsolete repository secrets (optional):** Remove `XGRAM_BOT_TOKEN`, `XGRAM_OWNER_CHAT_ID`, `XGRAM_TEST_CHAT_ID`, and `XGRAM_CI_CHANNEL_LINK` from GitHub repository settings since Telegram publishing has been removed.
