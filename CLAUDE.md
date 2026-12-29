# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

**slskdAndroid** is a native Android client for [slskd](https://github.com/slskd/slskd) — a headless Soulseek (peer-to-peer file sharing) daemon that exposes a REST API and a SignalR (WebSocket) interface. This app is the mobile front-end that talks to a user's running slskd instance over the network.

The UI target is **Material 3 Expressive** (the dynamic, motion-rich evolution of Material 3 — expressive shapes, spring-based motion, dynamic color), via `androidx.compose.material3` 1.5.0-alpha and `MaterialExpressiveTheme`.

## Toolchain (bleeding edge — June 2026)

Versions are centralized in `gradle/libs.versions.toml`.

- **Gradle 9.5.1**, **AGP 9.2.1**, **Kotlin 2.4.0**, **KSP 2.3.9** (KSP2, decoupled from the Kotlin version), **Hilt 2.59.2**.
- **compileSdk / targetSdk 37, minSdk 26.** Requires build-tools `37.0.0` and an `android-37*` platform. See "Locating the SDK" below — the path is per-workstation, don't assume one.
- **Compose:** BOM `2026.05.01` for the common artifacts, with `androidx.compose.material3` **pinned to `1.5.0-alpha23`** (overrides the BOM) for the Expressive APIs.
- **JDK 17** for compilation (system Java is 21; toolchain targets 17).

### Bleeding-edge gotchas already hit (don't re-discover these)

- **AGP 9 has built-in Kotlin** — do **not** apply `org.jetbrains.kotlin.android` (it errors). `com.android.application`/`com.android.library` compile Kotlin directly. The Compose compiler plugin `org.jetbrains.kotlin.plugin.compose` *is* still applied explicitly.
- **AGP 9 `CommonExtension` is non-generic** (`CommonExtension`, not `CommonExtension<*, *, *, *, *, *>`), and exposes only getters — use property access (`defaultConfig.minSdk = 26`, `buildFeatures.compose = true`), not the `defaultConfig { }` / `buildFeatures { }` block DSL, inside convention plugins. `targetSdk` was removed from the *library* DSL (set it only on the application).
- **Hilt 2.59.2 bundles `kotlin-metadata-jvm:2.2.20`** which can't read Kotlin 2.4.0 class metadata. The Hilt convention plugin force-adds `kotlin-metadata-jvm` (pinned to the Kotlin version) to the KSP processor classpath to fix it. Hilt 2.58+ also requires AGP 9.
- **`build-logic`'s `Project.libs` catalog accessor must be `internal`** — if public, it leaks onto module build scripts' classpath and shadows the generated `libs` accessor in the script body (symptom: `Unresolved reference: androidx` in `dependencies {}` while the `plugins {}` block still resolves).
- `hiltViewModel()` now lives in `androidx.hilt.lifecycle.viewmodel.compose` (the `androidx.hilt.navigation.compose` one is deprecated).
- **KSP2 masks plain Kotlin errors.** With Hilt, a missing import or unresolved symbol in a `@Module`/injected class surfaces as `[ksp] … 'SomeType' could not be resolved` / `PROCESSING_ERROR`, *not* a normal `unresolved reference`. To find the real error, temporarily remove the offending `@Module` (or the `slskd.hilt` plugin) and run `:module:compileDebugKotlin` — the Kotlin compiler then reports the true diagnostic. Also: a type that appears in an injected class's **public constructor or members** must be resolvable by the *consuming* module's KSP (so producing modules expose such deps with `api`, or keep third-party types out of the public surface — e.g. build the verifier's `OkHttpClient` inside the function, not as a field).

## Connection & auth (API key only)

There is **no username/password login** — the app authenticates with an slskd **API key** sent in the `X-API-Key` header. The user is **forced through a first-run setup**: `MainViewModel` reads persisted settings and gates the start destination — `CONNECTION_SETUP_ROUTE` when unconfigured, `SEARCH_ROUTE` once configured. Setup submits a URL + API key, which `DefaultConnectionSettingsRepository.verifyAndSave` **validates against the server** (`GET /api/v0/application`, which requires auth) before persisting; only on success does it save and navigate onward.

- Persistence: `core:datastore` (Preferences DataStore, file `slskd_connection`).
- Dynamic targeting: Retrofit is built with a **placeholder base URL**; `SlskdAuthInterceptor` rewrites scheme/host/port per request from `SlskdConnectionState.current` and adds the API key. `SlskdConnectionState` is a `@Singleton` mutable holder kept in sync with persisted settings by the repository (via an `@ApplicationScope` collector). Networking fails fast if unconfigured.
- `applicationId` is `pt.aguiarvieira.androidslskd` (debug builds get a `.debug` suffix). The source `namespace`/packages remain `com.slskdandroid`.

## Live search

`SearchRepository.startSearch(query)` POSTs the search over REST and returns its id; the caller navigates to the detail screen, which collects `observeSearch(id): Flow<SearchProgress>`. That flow **polls REST** (`getSearch` + `getSearchResponses`) every 2s, emitting a growing snapshot of responses (slskd's `/responses` endpoint returns the accumulated, peer-deduped set at any point mid-search) and completing once `isComplete` flips true. The UI shows incremental results with a live progress bar (`LinearProgressIndicator` while `!isComplete`).

**Why REST polling and not SignalR:** the search detail originally streamed the search SignalR hub, but the Microsoft SignalR **Java** client's long-polling handshake fails against slskd when the hub is actively broadcasting (it batches the handshake response `{}` with the first hub message in one poll frame), so opening an *ongoing* search threw a handshake error (issue #2). Polling REST — the same pattern `observeSearches`/downloads/chat/rooms already use — is robust and made the ongoing and already-complete paths identical. **The SignalR client stack was removed entirely** (no `com.microsoft.signalr` dependency remains).

## Understanding slskd (you will need to browse this)

The app is meaningless without matching slskd's contract. When implementing networking, **fetch and read the upstream docs rather than guessing**:

- **Repo:** https://github.com/slskd/slskd
- **REST API:** slskd serves an OpenAPI/Swagger spec from a running instance (typically `http://<host>:5030/swagger`). The API source lives under `src/slskd/**/API/Controllers` in the repo. Endpoints cover searches, transfers (downloads/uploads), browsing peer shares, rooms/chat, and server/session state.
- **Real-time:** slskd *can* push live updates over **SignalR** hubs (ASP.NET Core's WebSocket layer), mounted under `/hub/<name>` (e.g. `/hub/search`). **This app does not use them** — it polls the REST API instead. The Microsoft SignalR **Java** client's long-polling transport (the only transport that survives reverse proxies blocking WS upgrades) has a handshake bug against slskd when a hub is actively broadcasting; see the "Live search" section. If you ever reconsider SignalR, verify the handshake works against an *ongoing* search first, and note the Java client deserializes with Gson (not kotlinx.serialization), so hub wire types need nullable Gson-friendly fields.
- **Auth:** slskd uses API keys and/or JWT bearer tokens obtained from a login endpoint. Confirm the current scheme against the repo before implementing auth.

Use WebFetch on the above (or the live Swagger JSON of a configured instance) to confirm exact paths, request/response shapes, and hub method names before writing networking code — these change between slskd releases.

### Checking real HTTP responses

A live slskd instance is the only reliable way to confirm response shapes. **Never write a
server address or API key into this file, the repo, or a workflow** — they belong in the
environment or in repo secrets. Ask the user for a base URL and key when you need one, and
pass them through the shell:

```bash
curl -H "X-API-Key: $SLSKD_API_KEY" "$SLSKD_URL/api/v0/application"
```

## Architecture

Follow Google's official architecture guidance, as demonstrated by [NowInAndroid](https://github.com/android/nowinandroid). Kotlin + Jetpack Compose, MVVM, Hilt DI, multi-module by feature.

- **Offline-first**: a local source of truth (Room/DataStore) where it makes sense (e.g. saved searches, transfer history, server config). Live transfer/search state may be ephemeral and SignalR-driven rather than persisted — decide per feature.
- **Unidirectional data flow**: events down, immutable state up via Kotlin `Flow`/`StateFlow`.
- **Module layout**: `app/` (navigation + scaffolding), `feature:<name>:{api,impl}`, and `core:*`. Currently present: `app`, `core:{model,common,designsystem,datastore,network,data}`, and `feature:{search,connection,downloads,uploads,rooms,chat,users,browse,settings}:{api,impl}`. Add `core:database`/`core:ui` as features need them.
- **Settings & background notifications**: `feature:settings` is a non-tab screen reachable from every top-level screen's top-right gear (`SettingsActionButton` in `core:designsystem`, threaded as an `onSettings` callback through each `NavGraphBuilder.<x>Screen()`). It toggles background message notifications and the poll interval (persisted via `SettingsRepository`/`NotificationSettingsDataSource`, defaults: off, 15 min — the slider's floor, see below), plus a **Card style** appearance choice (`CardTintStyle` Neutral/Accent, persisted via `AppearanceSettingsDataSource`) that `MainViewModel` feeds into `SlskdTheme(useAccentCards=…)` — provided as the `LocalUseAccentCards` CompositionLocal in `core:designsystem` and read by `nestedCardColor` so Search/Downloads/Uploads restyle together. When enabled + configured, `MainActivity` schedules `app/notifications/MessageCheckWorker` via `NotificationWorkScheduler` — **WorkManager periodic work** (unique name `slskd-message-check`, `ExistingPeriodicWorkPolicy.UPDATE`, network-connected constraint) that calls `core:data`'s `MessageNotifier.scanOnce()`. slskd pushes nothing, so this pull loop polls conversations + joined-room messages and posts `MessagingStyle` notifications for new incoming DMs (with the peer's avatar) and room messages mentioning our own username (from `GET /api/v0/application`'s `user.username`). `POST_NOTIFICATIONS` is requested from `MainActivity`.
  - **Why WorkManager and not a foreground service:** the poll used to run in a `dataSync` foreground service, which required `FOREGROUND_SERVICE`/`FOREGROUND_SERVICE_DATA_SYNC`, showed a permanent notification, didn't survive reboot, and hits Android 15's cumulative `dataSync` runtime cap. WorkManager needs **no runtime permission** (`work-runtime`'s own manifest merges in a normal, non-prompting `RECEIVE_BOOT_COMPLETED` plus its `RescheduleReceiver`/`MyPackageReplaced` receivers — so the merged APK does list that permission even though `app/src/main/AndroidManifest.xml` doesn't declare it), is reboot- and process-death-persistent, and is the platform-sanctioned way to do this. The price is timing: periodic work has a **15-minute minimum period** and the system may defer it further (Doze/batching), so `NotificationSettings.MIN_INTERVAL_SECONDS` is 900 and `NotificationWorkScheduler.workIntervalMinutes` coerces anything lower (including intervals persisted by pre-0.3 versions, which allowed 30s — `NotificationSettingsDataSource` also clamps on read).
  - **What still needs a manual app launch:** `MainActivity.observeNotificationWork()` is the only caller of `NotificationWorkScheduler.schedule`, so the very first enqueue requires opening the app — a non-issue, since first-run setup and the default-off toggle already force that. After that the work self-sustains across reboot, process death and app update. It does *not* survive: a user **force-stop** (Android puts the package in the stopped state and drops all its jobs — unavoidable by any app), **app hibernation / unused-app restrictions** (Android 11+, auto-enabled on 12+ — a few months without the user opening the UI and the system cancels the work, which is a realistic fate for a background poller nobody visits), and aggressive OEM battery managers (Xiaomi/Huawei/Samsung/OnePlus). None of these are fixable in code; the most we could do is surface a battery-optimization hint in `feature:settings`.
  - The worker gets `MessageNotifier`/`SettingsRepository` through a Hilt `@EntryPoint` (`EntryPointAccessors`), **not** `@HiltWorker` — that would add the androidx.hilt worker KSP processor to this already bleeding-edge build for two singletons.
  - **Dedup is persisted** (`MessageWatermarks` in `core:model` → `MessageWatermarkStore` in `core:data` → `MessageWatermarkDataSource` in `core:datastore`), because each worker run may be a fresh process — an in-memory watermark would re-baseline every run and never notify. The first-ever scan silently baselines; later scans only notify newer messages. A scan whose conversation/room *listing* fails defers the baseline rather than persisting an empty one (which would make the next good scan replay every backlog).
- **Top-level navigation**: the 7 sections (Search, Downloads, Uploads, Rooms, Chat, Users, Browse) are driven by `app/navigation/SlskdApp.kt` using Material 3 **`NavigationSuiteScaffold`** (adaptive: bottom bar on compact, rail on medium, drawer on expanded). Each `feature:*:api` exposes a `<X>_ROUTE` constant; each `impl` exposes a `NavGraphBuilder.<x>Screen()` extension wired into the app's `NavHost`. `TopLevelDestination` (enum) maps route → label → icon. Most tabs are `PlaceholderScreen` (from `core:designsystem`) pending build-out; **Search** is the only fully-implemented one. The shell only renders once a connection is configured (the connection gate in `MainActivity`). The slskd REST client belongs in `core:network`; mapping to domain models and exposing `Flow`s belongs in `core:data` repositories. Base package is `com.slskdandroid`.
- **Convention plugins** in `build-logic/convention/` (`slskd.android.application[.compose]`, `slskd.android.library[.compose]`, `slskd.android.feature`, `slskd.hilt`) own all shared build config. New modules apply these aliases (e.g. `alias(libs.plugins.slskd.android.feature)`) rather than configuring AGP/Kotlin directly.
- **Material 3 Expressive theming** lives in `core:designsystem` — keep theme, dynamic color, motion specs, and shared components there; feature modules consume them and never define their own colors/shapes.
  - **Result/transfer groups (not nested cards)**: peer → folder → file hierarchies (Search, Downloads, Uploads) render as one M3 Expressive *connected list group* per peer — `SegmentedListItem` rows with `ListItemDefaults.segmentedShapes(index, count)` (large outer corners, small inner ones, `SegmentedGap` apart), *not* cards nested in cards (Material says never nest cards; the old `DepthCard` was removed). `flattenGroups` (`core:designsystem/component/ResultGroup.kt`, pure + unit-tested) turns the hierarchy into the visible rows with their in-group position and unique keys, so every row is its own `LazyColumn` item and collapse/expand animates through `animateItem()`. Row tonality comes from `resultGroupColors(kind)` → `nestedCardColor(depth)` (peer 0 / folder 1 / file 2, honouring `LocalUseAccentCards`); selected rows use the segmented `selected`/`checked` overloads (secondary container + shape morph). Reuse this for any such list so the three screens stay consistent. Chevrons are `ExpandChevron` (rotates with a spatial spring); multi-select actions are `SelectionToolbar` (a `HorizontalFloatingToolbar` with the primary action as FAB, in the Scaffold's FAB slot at `FabPosition.Center` — pad lists by `SelectionToolbarClearance`); full-area loading is `CenteredLoading` (`LoadingIndicator`).
  - **Motion: container transforms + transform-driven back** (`core:designsystem/component/SharedTransitions.kt`). `SlskdApp` wraps the `NavHost` in a `SharedTransitionLayout` (exposed as `LocalSharedTransitionScope`), and every `composable { }` body is wrapped in `ProvideNavAnimatedVisibilityScope(this)`. `Modifier.containerTransform(key, shape, level)` (a `sharedBounds` with the theme's expressive spatial spring) and `Modifier.sharedElementTransition(key, level)` are no-ops without a scope (previews/tests) or without a partner on the other side (then the plain enter/exit runs). Navigation pairs (decided centrally by `isContainerTransform` in `SlskdApp`, unit-tested): top-bar gear ↔ Settings (`SETTINGS_TRANSFORM_KEY`), search-list row ↔ results (`searchTransformKey`, with the query text as a shared element), and a peer's group header in Search/Downloads/Uploads → their Users/Browse/Chat page (`peerTransformKey`). All other section changes are **fade-through** (not a slide). In-screen list ↔ detail levels (Chat list ↔ thread, Rooms list ↔ room ↔ find — the FAB grows into Find — Browse tree ↔ files, Users prompt ↔ profile) use `PredictiveBackAnimatedContent`: an `AnimatedContent` over a `SeekableTransitionState` whose `PredictiveBackHandler` *seeks* it, so system back (and the predictive gesture, which scrubs it) runs the transform in reverse; those transforms pass `level = TransformLevel.Content`. Its `targetState` is a small *level key*, not the UI state, and screens keep a plain (non-snapshot) holder of the last state per level so the exiting/peeked level can still draw after the ViewModel moved on. NavHost back is seeked by Navigation Compose itself, so destination transforms reverse under the gesture too. The app uses Navigation Compose (`NavHost`), not Navigation3.
  - **Transfer progress/status**: Downloads/Uploads cards show a `TransferStatusLine` — a wavy progress bar when active, else a Complete/Queued/Errored (or mixed-count) label. Aggregation is the pure, unit-tested `transferStatusOf` (mean per-item completion: completed 100%, in-progress its live %, queued/errored 0%). Each feature maps its own state enum to the shared `TransferPhase`. In the grouped lists the status line sits in the peer/folder rows' supporting slot.

### Standard patterns
ViewModel exposes a single `StateFlow<UiState>` and a `onAction(action)` entry point; UiState is a `sealed interface` (Loading/Success/Error); Screens split into a stateful `Route` (collects state, holds `hiltViewModel()`) and a stateless `Screen` (pure, previewable). Repositories are interfaces with `OfflineFirst*`/network-backed implementations. See `~/.claude/skills/claude-android-skill/references/` for full templates.

**Testing:** plain JVM unit tests (`src/test`) with JUnit4 + kotlinx-coroutines-test (`runTest`) + Turbine (`flow.test { }` for Flow/StateFlow assertions) — these come from the library convention plugin, so any module has them. Prefer **hand-written fakes** over a mocking framework (none is on the classpath): fake the *interface* a class depends on (so depend on interfaces, not concrete classes — that's why `ConnectionTester` exists). ViewModels need `MainDispatcherRule` to set `Dispatchers.Main`. Templates to copy: `core:data`'s `DefaultSearchRepositoryTest` (+ reusable `FakeSlskdApi`) and `feature:search:impl`'s `SearchListViewModelTest`. Skip Compose UI/instrumented tests for now (slow/brittle on the alpha stack). **Coverage:** every `core:data` repository and every feature `ViewModel` has unit tests, *except* `AvatarRepository` (needs `android.util.Base64`/`Context` → Robolectric, deliberately skipped). When a class depends on a concrete networking type, put an interface in front of it (as with `ConnectionTester`) so it can be faked.

## Build & test

**Do not run Gradle builds (`assembleDebug`, etc.) — the user compiles and runs the app themselves.** Write the code and stop; don't invoke the wrapper to "verify" unless explicitly asked. The commands below are for reference / for the user.

Use the Gradle wrapper (`./gradlew`). All of these are verified working:

- **Build APK:** `./gradlew assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`
- **Unit tests:** `./gradlew testDebugUnitTest` (single test: `./gradlew :feature:search:impl:testDebugUnitTest --tests "com.slskdandroid.feature.search.impl.SearchListViewModelTest"`)
- **Lint:** `./gradlew lintDebug` (per module: `./gradlew :app:lintDebug`)

### Locating the SDK

`local.properties` is **gitignored**, so a fresh clone (or a new workstation) won't have one and the
build fails with *"SDK location not found"*. It must contain `sdk.dir=<path>` — but **the path
varies per machine, so never hardcode or assume one.** Discover it, in this order:

1. `$ANDROID_HOME`, then `$ANDROID_SDK_ROOT`.
2. An existing `local.properties` (it may already be correct).
3. Search the home directory — the usual locations are `~/Android/Sdk` (Android Studio's default on
   Linux), `~/Library/Android/sdk` (macOS), `~/android-sdk`, `/opt/android-sdk`,
   `/usr/lib/android-sdk`. More than one may exist and be incomplete; pick the one that actually
   has both `platforms/android-37*` and `build-tools/37.0.0`.

```bash
# Prints the first candidate that has the platform and build-tools this project needs.
for d in "$ANDROID_HOME" "$ANDROID_SDK_ROOT" ~/Android/Sdk ~/Library/Android/sdk ~/android-sdk \
         /opt/android-sdk /usr/lib/android-sdk; do
  [ -n "$d" ] && [ -d "$d/build-tools/37.0.0" ] && ls -d "$d"/platforms/android-37* >/dev/null 2>&1 \
    && { echo "sdk.dir=$d"; break; }
done
```

Write the result to `local.properties`. CI doesn't use this file — the workflow installs the SDK
itself and `ANDROID_HOME` is already set there.

## Screenshots

`.github/workflows/screenshots.yml` (**manual only**, `workflow_dispatch`) boots an API 37 emulator
by hand, runs `app/src/androidTest/kotlin/com/slskdandroid/ScreenshotTest.kt` against a **real slskd
instance**, pulls the PNGs off the device, writes half-scale JPGs to `screenshots/`, regenerates the
README gallery via `tools/update_readme_screenshots.py`, and commits both.

- **Secrets:** `SCREENSHOT_SERVER_URL`, `SCREENSHOT_API_KEY`. Never hardcode either (see the
  "Checking real HTTP responses" note above). Inputs `query` (default `zelda flac` — a term that
  reliably returns live peers) and `room` (default `slskd`) tune the content-dependent shots.
- **This is the repo's only instrumented test**, and it is not part of `ci.yml` — it needs an
  emulator, network, and credentials. `AndroidApplicationConventionPlugin` sets
  `testInstrumentationRunner` solely for it (the *feature* plugin sets its own; `app` doesn't apply
  that plugin, so it wasn't inherited).
- **Waits key off `SlskdTestTags`** (`core:designsystem`), not screen titles: every screen renders
  its chrome instantly, so a title match captures a spinner. Tags live in `core:designsystem`
  because `:app`'s androidTest can't see a feature module's `internal` declarations. When you add a
  screen worth capturing, tag its list row there rather than inventing a per-feature constant.
- **Side effects on the target server are deliberate and limited**: it starts a search and deletes
  that same search on the way out (in a `finally`, so a half-failed run still tidies up), and joins
  `room` if not already a member — that membership is left in place. It never queues a download or
  sends a message, and the only thing it deletes is the search it created, so the Downloads/Uploads
  shots show whatever the server already has, empty state included.
- **Full-device capture** (`UiAutomation.takeScreenshot()`), not `onRoot().captureToImage()`:
  dropdowns, dialogs and modal sheets are separate windows a Compose-root capture would miss.
- The workflow zeroes `animator_duration_scale` before instrumenting. That's not only cosmetic —
  Compose reads it through `MotionDurationScale`, and without it the wavy/indeterminate progress
  indicators keep the UI perpetually non-idle and hang `performClick`'s internal `waitForIdle`.

## Release, signing & CI

Full details live in `RELEASE.md`; the essentials:

- **Signing:** release builds are signed via `signingConfigs.release` in `app/build.gradle.kts`, which reads `keystore.properties` (gitignored, local) or the `KEYSTORE_FILE`/`KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` env vars (CI). With neither present the release is left **unsigned** (so forks/PRs still build). The upload keystore is `app/release/upload-keystore.jks` (gitignored — never commit it). Bump `versionCode` for every Play upload (it must strictly increase).
- **Optimized release:** `isMinifyEnabled` + `isShrinkResources` with R8 (`proguard-android-optimize.txt` + `app/proguard-rules.pro`). Keep rules cover kotlinx.serialization and Retrofit/OkHttp. `-assumenosideeffects` strips `Log.v/d/i`; OkHttp HTTP logging is already `Level.NONE` in release — so release logcat stays quiet (warnings/errors still log).
- **CI:** `.github/workflows/ci.yml`. Trigger model:

  | Trigger | What runs |
  | --- | --- |
  | any push / PR | `build` → `testDebugUnitTest` → `lintDebug`, then debug+release APK + AAB + `mapping.txt` as artifacts |
  | `v*` tag | build **+** Play upload (internal, live) **+** GitHub Release with APKs |

  - `build` job (every push/PR): runs unit tests, then **`lintDebug` (gating)**, then builds debug + release
    **APK and AAB** plus the R8 `mapping.txt`, uploaded as artifacts. Test and lint reports are uploaded too.
    Lint was added to CI in 0.2.0 — before that it was documented but never run, and two `MissingPermission`
    errors sat failing on `main` undetected.
  - `publish` job (`v*` tags only): uploads the signed AAB to the Play **internal** track with status `completed` (live to internal testers, no manual promotion — it was `draft` until 0.3.x, which left every tagged upload sitting unpromoted) via the Play Developer API (`r0adkll/upload-google-play`). **Do not use Gradle Play Publisher** — GPP 3.12.1 targets AGP's removed `BaseAppModuleExtension` and is incompatible with AGP 9.
  - `release` job (`v*` tags only): creates a **GitHub Release** with the debug + release APKs attached as downloads.
- **Runner gotcha:** GitHub runners' bundled `sdkmanager` can't see API 37. CI downloads the exact `commandlinetools-linux-14742923` build and installs `platforms;android-37.0` (note the `.0`) + `build-tools;37.0.0`.
- **Secrets** (repo Actions secrets): `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, `PLAY_SERVICE_ACCOUNT_JSON_BASE64`.
- **Cutting a release:** bump `versionCode`/`versionName`, then push a `vX.Y.Z` tag — the tag triggers both the Play internal-track release and the GitHub Release with APKs (`main` pushes only build).
- **Benign CI noise:** the marketplace actions still target Node 20, so runs show "Node.js 20 is deprecated" annotations (the runner force-runs them on Node 24). Cosmetic — ignore until those actions publish updates.
