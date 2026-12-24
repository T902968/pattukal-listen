# AGENT.md - Echo Music

Context file for AI agents (Antigravity, Claude Code, etc.) working in this repo.
Keep this file up to date as the project evolves — it's the fastest way to give
the agent full context without re-scanning the whole codebase every session.

## Development Rules & Guidelines

> **Maintenance rule:** whenever you add or change a feature, structure,
> module, build config, or convention in this repo, **update this file in
> the same PR/commit**. This file is only useful if it stays accurate —
> stale context is worse than no context, because the agent will act on it
> confidently and be wrong. Treat an out-of-date `AGENT.md` as a bug.

> **Dynamic Design Pattern rule:** Whenever you make ANY changes or updates to the UI, layout, or components, you **must automatically document** the new or updated design patterns directly in this `AGENT.md` file (and `DESIGN.md` if applicable) during the same session. This ensures that the AI's context regarding the project's visual aesthetic is dynamically kept up-to-date, so future tasks follow the newly introduced patterns accurately.

> **Attribution rule:** if a feature is ported from, adapted from, or
> inspired by another open-source project (even partially — a UI pattern,
> an algorithm, a parsing approach, a whole file), you **must** add or
> update an entry in `README.md`'s **Special Thanks** section in the same
> commit. Follow the existing table format there:
> `| **[Project Name](repo URL)** | What was taken/inspired, described specifically |`.
> Be specific in the description — not "inspiration" alone, but what part
> (e.g. "Material You UI inspiration", "Lyrics implementation reference",
> "Decryption handling and backup playback engine"), matching how existing
> entries like Metrolist, ArchiveTune, and SimpMusic are described. If code
> is copied or closely adapted rather than just conceptually inspired, say
> so plainly in the description, and check the source project's license is
> compatible before merging. Never port/adapt code without adding this
> credit — this applies even for small snippets, not just whole features.

> **Upcoming Update rule:** whenever you add a new feature, fix a bug, or merge
> a PR, you **must** update the `upcomingupdate.json` file in the root
> directory. Add your changes to the appropriate array (`features`, `bug_fixes`,
> or `contributors`) so that they are tracked for the next weekly release.

> **Do not push without explicit instruction.** Making code changes
> (editing files, committing locally) is fine whenever asked, but **never
> run `git push` — or otherwise publish changes to GitHub — unless I
> explicitly tell you to push** in that message (e.g. "push this",
> "push it", "commit and push"). Finishing a change, fixing a bug, or being
> asked to "commit" is not by itself permission to push. If you're unsure
> whether "push" was actually meant, stop and ask rather than assuming.
> This applies to every session, not just the current one.

> **Pre-push checklist — run through this every time before pushing:**
>
> 1. **Remove all temporary files.** Before committing and pushing, delete any
>    scratch/debug/automation scripts that were created during the session.
>    Common culprits:
>    - One-off Python/shell scripts (`fix_*.py`, `fix_*.sh`, `patch_*.py`, etc.)
>    - Debug log files (`build.log`, `*.log` — already in `.gitignore` but
>      double-check nothing slipped through)
>    - Temporary data files (`.json`, `.txt` scratch files created during
>      investigation)
>    Check with `git status` and `git ls-files | grep -E '\.(py|sh|log)'`
>    before staging. If a script is genuinely reusable project tooling, move
>    it to `scripts/` with a clear name and docstring; otherwise delete it.
> 2. **Verify the build is clean.** Run
>    `./gradlew :app:compileUniversalGmsDebugKotlin` and confirm
>    `BUILD SUCCESSFUL` with no errors before committing.
> 3. **Write a proper commit message.** Title + body in Conventional Commits
>    format (see "Commit message format" section below).
> 4. **Update `AGENT.md` and docs** if module structure, conventions, or
>    architecture changed — stale context is a bug.

> **Build & Installation rule:** During development, if you are asked to assemble or install the app, or if you are doing so autonomously for testing, **always use the Universal GMS variant** (e.g., `./gradlew assembleUniversalGmsDebug` or `./gradlew installUniversalGmsDebug`).

### UI rule: Nothing OS 5.0 Design (over Material You)

All UI work — new screens, new components, and edits to existing ones —
**must** follow the **Nothing OS 5.0 design** language (clean and minimal) rather than blindly
applying standard Material Design 3 guidelines or Material You.

We maintain a dedicated **[DESIGN.md](DESIGN.md)** file which serves as the central
hub for all design decisions, component usage, and style choices in the Echo Music codebase.

**Key Requirements:**
- **Clean and Minimal:** Emphasize the Nothing OS 5.0 aesthetic. Focus on high-contrast, typography-driven layouts, monochrome or minimal color palettes, and distinct geometry.
- **Avoid standard M3 containers:** Do not use standard M3 containers or generic Material You bouncy/rounded components. Replace them with stark, clean Nothing-style UI.
- **Do not refactor to strict M3:** Do not replace existing minimal components with `LargeTopAppBar` or standard M3 cards.

If a new feature needs a UI pattern not covered in `DESIGN.md`, create a minimal, Nothing-OS-inspired pattern rather than pulling from the official Material 3 guidelines.

### Conventions worth following

- Kotlin official style: `val` over `var`, data classes for simple holders,
  sealed classes/interfaces for UI/playback state.
- New dependency versions go in `gradle/libs.versions.toml`
  (`[versions]` + `[libraries]`), referenced via `libs.xxx` — don't hardcode
  version strings in module `build.gradle.kts` files except for one-off
  Google/Firebase classpath deps in the root `build.gradle.kts`.
- New cross-cutting integrations (lyrics source, canvas provider, metadata
  source) → new Gradle module, not a package inside `:app`.
- Feature flags / build-time toggles go through `buildConfigField` in
  `app/build.gradle.kts` (see `CAST_AVAILABLE`, `IS_NIGHTLY` patterns).
- Room schema changes require a migration in `db/` and the schema JSON is
  version-controlled under `app/schemas/` — don't skip migrations.
- **Networking:** Use Ktor for all new network requests. Retrofit is maintained for legacy endpoints but should not be used for new features.

### Things to double check before assuming

- Exact current contents of `com/music/echo/echomusic/` (contains core app-level initializers/application class) and `:unison` (cross-cutting/shared utilities and common base classes) — check source before editing.

## What this app is

Echo Music is a native **Android** music streaming client (Kotlin + Jetpack
Compose) that streams from YouTube Music's catalog ad-free, and layers on
offline downloads, real-time synced lyrics, music recognition ("Echo Find"),
podcasts, local media playback, Spotify import, "Listen Together" (synced
group listening), Discord Rich Presence, and more. It ships as a single
**GMS** build variant (Google Cast + Firebase enabled) — the previous FOSS
(no-Google-services) flavor has been removed. See "Build variants" below.

Package/namespace: `echo.music.iad1tya` (app module). Application ID matches.

## Tech stack

- **Language:** Kotlin (JVM target 21), Gradle Kotlin DSL (`.kts`)
- **UI:** Jetpack Compose (Material 3, `material3 = 1.5.0-alpha18`), adaptive
  layouts (`androidx.compose.material3.adaptive`), `haze` for blur effects,
  `materialKolor` for Material-You-style dynamic color, Coil 3 for image
  loading, Lottie for animations, `shimmer` for loading placeholders,
  `smoothCorner` for custom shapes.
- **Architecture:** MVVM — ViewModels (`viewmodels/`, 30 files) + Compose
  screens (`ui/screens/`) + Repository-ish data layer under `data/`/`db/`.
  Hilt (`dagger.hilt`) is used throughout for DI (see `di/AppModule.kt`,
  `di/NetworkModule.kt`).
- **Persistence:** Room (`db/entities/`, `db/daos/`), DataStore Preferences
  (`utils/dataStore`).
- **Playback:** Media3 / ExoPlayer (`media3`, `media3-session`, `media3-hls`,
  `media3-ui`, `media3-okhttp`) — core logic in `playback/` (`MusicService.kt`,
  `PlayerConnection.kt`, `ExoDownloadService.kt`, `ChunkingDataSource.kt`,
  `SleepTimer.kt`, `audio/`, `queues/`). FFmpegKit is used for audio export.
- **Networking:** Ktor client + Retrofit (both present — Retrofit mainly for
  legacy/simple calls, Ktor for newer code), OkHttp, Jsoup for scraping,
  kotlinx.serialization + Gson.
- **Other:** Protobuf (lite, for message serialization), Guava +
  coroutines-guava, WorkManager, Firebase Analytics/Crashlytics
  (**GMS flavor only**), Google Drive API (GMS flavor, for backup/sync),
  Play Services Cast (GMS flavor).
- **Build system:** Gradle version catalog at `gradle/libs.versions.toml`
  (always add new deps here, not inline). AGP `9.0.0`, Kotlin `2.3.10`,
  KSP for annotation processing (Room, Hilt).

## Module map (multi-module Gradle project)

Root `:app` depends on all of these library modules — each is a focused,
mostly-independent feature/integration:

| Module | Purpose |
|---|---|
| `:app` | Main application — UI, ViewModels, MusicService, DB, DI, app-level orchestration |
| `:core` | Shared models, constants, Room database, DataStore, and common utilities |
| `:playback` | Pure ExoPlayer/Media3 logic — Queues, Equalizer, ChunkingDataSource, SleepTimer, BeatAnalyzer |
| `:lyrics` | Lyrics orchestration — LyricsHelper, LyricsEntry, LyricsUtils, all provider impls, AI translation |
| `:innertube` | YouTube Music InnerTube API client (the core music source) |
| `:kugou`, `:lrclib`, `:betterlyrics`, `:youlyplus`, `:paxsenixlyrics`, `:simpmusic` | Individual lyrics source providers (each consumed by `:lyrics`) |
| `:shazamkit` | Music recognition ("Echo Find") |
| `:canvas`, `:echomusiccanvas`, `:applecanvas` | Canvas-style looping video backgrounds for tracks (different providers) |
| `:artistvideo` | Artist video features |
| `:unison` | Cross-cutting shared utility module (check source before editing) |

When adding a new external integration (a new lyrics source, a new canvas
provider, etc.), the existing pattern is: **new Gradle module**, register it
in `settings.gradle.kts`, add it as an `implementation(project(":name"))` in
`app/build.gradle.kts`, wire it up via Hilt in `di/`.

## App module internal structure

Path: `app/src/main/kotlin/com/music/echo/` (note: source dir is `kotlin/`,
not `java/` — despite what older internal docs may say).

```
ai/             AI features (lyrics translation providers, etc.)
api/            External API clients not covered by a dedicated module
constants/      Preference keys / constant definitions (DataStore keys live here)
data/           Data layer glue
db/
  entities/     Room entities (Song, Album, Artist, Playlist, Lyrics, etc.)
  daos/         Room DAOs
di/             Hilt modules (AppModule, NetworkModule, Qualifiers, entry points)
discord/        Discord Rich Presence integration
echomusic/      Core app-level classes (Application class, core initializers)
eq/             Equalizer
extensions/     Kotlin extension functions
listentogether/ "Listen Together" synced group listening feature
localmedia/     Local on-device media file playback
lyrics/         Lyrics orchestration (aggregates the lyrics provider modules)
models/         Shared data models
playback/       Media3/ExoPlayer service, download manager, queueing, audio
quicksettings/  Android quick settings tile
recognition/    Music recognition (Echo Find) app-side logic
spotify/        Spotify API integration
spotifyimport/  Import playlists/tracks from Spotify
ui/
  component/    Reusable Compose components (backdrop, floating tab bar, shimmer, etc.)
  menu/         Context/dropdown menus
  player/       Now-playing / player UI
  screens/      Top-level screens (Home, Search, Library, Podcasts, Album, Artist, Settings, etc.)
  theme/        Theme.kt, Type.kt, Font.kt, color extraction, dynamic color
  utils/        UI-specific utilities
utils/          General utilities (largest non-UI folder, 44 files)
viewmodels/     ViewModels, one (or a few) per screen/feature (30 files)
widget/         Home-screen widget
```

## UI / design system notes

- **Nothing OS 5.0 / Glassmorphism Aesthetic:**
  - When designing components that require a translucent or frosted glass effect (like bottom navbars or mini-players), use the custom `Modifier.liquidGlass(config = ...)` rather than standard alpha background colors.
  - To achieve a **dense, clean blur** (without a muddy grey tint), use a high `blurRadius` (e.g., `64f`) and explicitly set the `surfaceTintColor` to `MaterialTheme.colorScheme.surface` or `Color.Black` (if pureBlack), while keeping the `surfaceOpacity` moderate (e.g., `0.5f`).
  - **Flat Integration:** In floating toolbars or navbars, integrate action buttons (like FABs or overflow menus) directly as flat `FloatingNavigationToolbarActionItem`s or `StandardFloatingActionButton`s with `elevation = 0.dp`. Do NOT use `VibrantFloatingActionButton` or elements with default drop shadows, as they render a detached, ugly shadow beneath the translucent glass.

- Material 3 with **dynamic color**: on Android 12+, uses system dynamic
  color by default; otherwise generates a scheme from `DefaultThemeColor`
  (`0xFFED5564`) via `materialKolor`'s `rememberDynamicColorScheme`
  (spec `SPEC_2025`, style `TonalSpot`). See `ui/theme/Theme.kt`.
  A custom "pure black" dark mode variant is supported.
  Users can override the seed color from settings.
- Adaptive layouts (`androidx.compose.material3.adaptive`) are used —
  design new screens to work across phone/tablet/foldable widths.
  A "floating tab bar" custom component exists at
  `ui/component/floatingtabbar/` — prefer reusing it over building new nav UI.
- Icons: partly Material Symbols/Icons Extended
  (`androidx.compose.material.material-icons-extended`), plus custom SVG
  drawables generated via `scripts/compose_svg_drawable.py` and
  `scripts/download_material_icons.py` — check those scripts before manually
  adding new vector assets.
- Shimmer loading placeholders (`ui/component/shimmer/`, `libs.shimmer`) are
  the standard loading-state pattern — use them for new async-loading UI
  instead of spinners.

## Commit message format (required)

Every commit/PR title **must** follow Conventional Commits style, matching
this repo's actual history:

```
<type>(<scope>): <short, imperative summary>
```

Examples from this repo's own log:
- `feat(ui): implement Material You pill-shaped inputs and dialog buttons`
- `fix(db): prevent SQLiteConstraintException crash on map inserts`
- `fix(spotify): handle SSO popups in Spotify login by intercepting multiple windows`
- `fix(datastore): gracefully handle ClassCastException on corrupted preference keys`
- `build(deps): upgrade safe non-compose dependencies`

Rules:
- **type**: `feat`, `fix`, `build`, `chore`, `refactor`, `docs`, `perf`,
  `test`, or `ci` — pick the one that actually matches the change.
- **scope**: the module or area touched, lowercase, e.g. `ui`, `db`,
  `spotify`, `datastore`, `deps`, `playback`, `lyrics`, `di`. Keep it short
  and specific — this is what makes the log scannable.
- **summary**: imperative mood ("implement", "fix", "prevent" — not
  "implemented" or "fixes"), no trailing period, concise enough to read as
  a single line in `git log --oneline`.
- **Body** (commit description / PR description): a short paragraph
  explaining *what changed and why*, specific enough that someone reading
  it later understands the change without opening the diff — e.g. naming
  the exact components/files affected and the concrete before→after
  behavior, the way the pill-shaped-inputs commit names `OutlinedTextField`,
  `CircleShape (24.dp)`, and the `TextButton`→`Button` swap explicitly.
  Avoid vague bodies like "UI improvements" or "bug fixes."

When pushing a new feature or fix, generate both the title and body in this
format, and don't omit the body for anything beyond a trivial one-line fix.

## Build variants

**GMS only.** The `foss` product flavor has been removed — do not add code,
docs, or CI steps that reference a `foss` build, and do not re-introduce a
`foss` flavor without an explicit decision to do so. `variant` dimension now
has a single flavor: `gms` (Google Cast + Firebase enabled). The `abi`
dimension is unchanged: `universal`, `arm64`, `armeabi`, `x86`, `x86_64`.

```bash
# Debug build
./gradlew assembleUniversalGmsDebug

# Release build (needs signing env vars: STORE_PASSWORD, KEY_ALIAS,
# KEY_PASSWORD and app/keystore/release.keystore)
./gradlew assembleUniversalGmsRelease
```

Release builds are also GMS only — there is no separate FOSS release
artifact anymore. `gmsImplementation`-scoped dependencies (Firebase, Cast,
Play Services Auth, Google Drive API) are effectively always active now;
new Google-Play-Services-dependent code no longer needs flavor gating, but
keep using `gmsImplementation` in `build.gradle.kts` for consistency and in
case a FOSS flavor is reintroduced later.
min/target/compile SDK: `minSdk 26`, `targetSdk 36`, `compileSdk 36`.
NDK `27.0.12077973`. JDK 21 (kotlin/java toolchain).

## Config & secrets

- `local.properties` (from `local.properties.template`) — Android SDK path.
  Never commit.
- `app/google-services.json` — Firebase config, **optional**; app builds fine
  without it (GMS-only feature).
- Build-time secrets read from `local.properties` first, then env vars:
  `LASTFM_API_KEY`, `LASTFM_SECRET`, `GH_CLIENT_ID`, `GH_CLIENT_SECRET`.
  Also `FLOW_NEURO_BASE_URL` / `FLOW_NEURO_API_KEY` (defaults to
  `https://api.flowneuroengine.com`) as Gradle properties.
- AI lyrics translation is configured **in-app** (Settings → AI Settings),
  not at build time — supports OpenRouter (default) or custom
  OpenAI/Anthropic/Gemini-compatible providers.
- Never commit: `local.properties`, `*.keystore`, real `google-services.json`,
  any `gradle.properties` containing signing credentials.

## Testing

A 4-tier test suite covers database migrations, scoring algorithms, repository persistence, caching, and UI flows:
- **Tier 1 (Pure Logic):** `app/src/test/.../generate/LocalTasteScoringTest.kt` (pure JVM scoring, skip penalty, recency, time-of-day bonuses, candidate filter) and `RecommendationScoringTest.kt` (Last.fm additive scoring bonuses).
- **Tier 2 (Database Migration & Cache):** `core/src/test/.../db/Migration46To47Test.kt`, `Migration47To48Test.kt` (v47 -> v48 `taste_profile` table), and `app/src/test/.../generate/TasteProfileProviderTest.kt` (1-hour TTL cache, refresh, offline fallback).
- **Tier 3 (Repository Logic):** `app/src/test/.../generate/SongPlayStatsRepositoryTest.kt` (accumulated play time, skip tracking, error handling with fake DAOs).
- **Tier 4 (UI & Pipeline Flow Tests):** `app/src/test/.../generate/GenerateViewModelTest.kt` (state transitions, exclusions handling, cancel logic) and `RecommendationEngineTest.kt` (multi-source scoring, filtering, exclusion enforcement).

Run tests with:
```bash
./gradlew :core:testDebugUnitTest :app:testUniversalGmsDebugUnitTest
```

## CI

- `.github/workflows/android-build.yml` — runs `:core:testDebugUnitTest :app:testUniversalGmsDebugUnitTest` unit tests before assembling APK artifacts.
- `.github/workflows/codeql.yml` — static analysis / security scanning.

## Local Taste Engine

The Local Taste Engine (`echo.music.iad1tya.generate`) provides offline, account-free algorithmic recommendation and smart mix generation:
- **Database (v47, v48):**
  - v47: Introduces `song_play_stats` (keyed by normalized `trackKey` = `"${title.trim()}|${artist.trim()}".lowercase()`) and `recommendation_exclusions`. Auto-migration backfills legacy playback history without data loss.
  - v48: Re-introduces `taste_profile` table (`TasteProfileEntity`, `TasteProfileDao`) storing Last.fm top artists, tracks, and genre snapshots.
- **Last.fm Taste Integration (Slice 2 & 3):**
  - `LastFmTasteApi`: Ktor-based queries for `track.getSimilar`, `artist.getSimilar`, and `tag.getTopTags`.
  - `TasteProfileProvider`: Manages 1-hour TTL cache snapshot (in-memory + Room database cache, with fallback to 30-day local history).
  - `GenresRepository`: 1-hour in-memory TTL caching for track genres and weighted genre preferences derived from user history and taste profiles.
  - `RecommendationEngine`: Multi-source ranking with additive bonuses (`+2.0f` similar track, `+1.0f` similar artist, `+1.5f` user top genre match, `+1.0f` candidate genre match — max `+5.5f`), seed expansion, exclusion filtering, and YouTube music catalog resolution.
  - `:innertube` `fetchTasteSignals`: InnerTube query extracting candidate genre and mood signals from chip filters and shelf headers.
  - `GenerationStatus`: Cross-screen reactive status tracker (`StateFlow<GenerationState>`) coordinating generation states (`Idle`, `Running`, `Done`, `Failed`) across `GenerateViewModel` and dialogs.
- **Playback Hooks:** Integrated into `MusicService.kt` via `onPlaybackStatsReady` (Hook 1: listened duration and completion ratios) and `onMediaItemTransition` (Hook 2: skip detection).
- **Scoring & Candidate Expansion:** Pure function `scoreStats` applies play weights, heavy skip penalties (-3.0), liked bonuses (+5.0), 7-day recency boosts (+1.5), and time-of-day momentum (morning/night +1.3x). Seeds expand via YouTube related tracks, Last.fm similarity graph, and genre alignments.
- **UI & Navigation:** `GenerateScreen.kt` implements a clean Nothing OS 5.0 layout with surface translucency (`surfaceVariant.copy(alpha = 0.3f)`), flat elevation (`0.dp`), and `RoundedCornerShape(24.dp)` containers. Accessible via the Library Playlists tab and navigable to `local_playlist/{playlistId}` upon generation.
- **Quick Taste Generation:** `CreateAiPlaylistDialog` includes a "From Taste" quick action button, initiating local taste mix generation without requiring LLM setup.
- **Exclusion Action:** `SongMenu.kt` provides "Never recommend again" / "Allow in recommendations" action saving exclusions to `RecommendationExclusionEntity`.

## Ambient Mode Canvas

Ambient Mode keeps the existing album-art square and layers muted Canvas artwork inside that same clipped square. The normal album art remains underneath as the fallback; Canvas follows playback state and is non-interactive.

## Recent additions (player, languages, karaoke)

- **Player backgrounds:** `SelectablePlayerBackgroundStyles` (core `PreferenceKeys.kt`) is the list shown in pickers. Snowland, Tokyo, Fireworks and Car drift live in `ui/component/PlayerScenes.kt`; the old Blur / Glow animated / Gradient / Live mesh enum values remain only so saved settings still load.
- **Glass buttons:** `GlassIconButton` body is a barely-tinted clear liquid (not milky white); keep new buttons on that look.
- **Music languages:** `MusicLanguagesKey` + `MusicLanguageOptions` (core). `ui/component/MusicLanguages.kt` holds the first-launch popup, the chooser (also in AI Hub > AI feed) and the two Home rows. App language is never changed.
- **Karaoke:** `KaraokeModeKey`; `StereoWidenerAudioProcessor.vocalRemoval` does real-time centre-channel reduction; `LyricsUtils.romanizeIndic` (ICU) gives English-letter lyrics.
- **Bug reports:** `ui/screens/settings/BugReport.kt` posts to a FormSubmit relay that emails `BUG_REPORT_EMAIL`.
- **Companion AI:** `BuddyBrain.providers` always appends free keyless sources after the user's own key, so it auto-falls back.
- **Round 2:** `navLiquidGlass` (GlassButtons.kt) = the nav-bar liquid glass, used by Play Next; glass buttons have no rim/streak lines. `HomeMusicCube` + `CubeSongPickerDialog` (ui/immersive/CubeSongs.kt) drive the Home cube. Karaoke opens Cinema lyrics via `CinemaState.openLyrics()`. Hidden thumbnail uses `ic_launcher_nobg` untinted.

## Pattukal Taste AI / Performance (Update 1, batch 2)
- `ui/component/TasteAi.kt`: Home rows (Daily Mix, mood, Discover) built from liked + most played songs; toggles `TasteAi*Key` in AI hub (`AiSettings.kt`), all default on.
- `ui/component/SongCards.kt`: shared `SongCardRow` (tap = play, hold = Add to play next / Add to queue / Skip this forever). "Skip This Forever" ids live in `SkippedForeverKey`; `PlayerConnection.onMediaItemTransition` auto-skips them.
- Home order: Music Cube (reshuffles per refresh), chips, language rows, Taste AI rows, sections (QuickPicks last).
- `settings/performance` (`PerformanceSettings.kt`, `utils/Performance.kt`): `LowEndModeKey`, `BatterySaverKey`, `ReduceAnimationsKey`; lite mode disables liquid glass in MainActivity and stops PlayerScenes; scenes capped at 30 fps.
- Karaoke (`StereoWidenerAudioProcessor`): band-split DSP (bass and air kept, voice band attenuated), not ML stem separation.
- Test builds (`PATTUKAL_TEST_BUILD=1`) set `BuildConfig.IS_TEST_BUILD` and never show the update prompt.

## Audio quality, output info and Watch video (Nov update)
- **Quality tiers:** `AudioQuality` (core `PreferenceKeys.kt`: LOW, OPUS = Medium, HIGH, LOSSLESS, ATMOS) with separate Wi-Fi (`AudioQualityKey`) and mobile (`AudioQualityMobileKey`) settings in Player settings. LOW makes YouTube resolve at ~64 kbps; HIGH and above ask addon servers first (`extensions/ExtensionManager.resolveStream`) and fall back to YouTube. With no addon, High/Lossless/Atmos play as Medium. No built-in JioSaavn/Tidal sources by design.
- **Float output:** `FloatOutputKey` (default off) feeds `setEnableFloatOutput` in `MusicService.createRenderersFactory`; applies after an app restart. `playback/AudioOutputInfo.kt` records what the AudioTrack was really opened with and Player settings shows it.
- **Watch video:** `ui/player/SongVideo.kt` searches YouTube Music with official-music-video phrases first, then broader title/artist queries. Autoplay requires YouTube Music `MUSIC_VIDEO_TYPE_OMV` metadata plus matching title, artist and plausible duration; audio-track artwork and unclassified uploads are not auto-played as official videos. `SongItem` does not expose uploader/channel identity, so OMV is the strongest official classification available and cannot independently verify every distributor channel. If no reliable OMV result exists, show no matched video rather than choosing an unrelated upload. Video streams use the separate silent Media3 ExoPlayer and `InnerTubeXResolver.extractVideo`; the existing music player remains independent.
- Not done: porting Auris's `PrecisionAudioSink` (replaces the DSP chain; Media3 1.7.1 lacks the `configure(AudioSinkConfig)` it overrides) and FFmpeg decoding. Both postponed.



## Podcasts navigation and swipe navigation
- **Podcasts tab:** `Screens.Podcasts` routes to the dedicated audio-only Compose screen at `ui/screens/podcasts/PodcastsScreen.kt`. It discovers public podcast shows through Apple's public iTunes Search API, loads episode audio from RSS/Atom enclosure URLs, and sends those direct audio URLs to the existing Media3 player via `LocalPlayerConnection`. It does not extract YouTube audio or create a second player. Podcast artwork uses the publisher image when available and a Compose-generated title/category fallback otherwise. The catalog currently searches the India storefront; language/topic searches are query-driven. Keep the feed parser tolerant of missing optional metadata and never invent feed URLs.
- **Floating navigation:** `FloatingNavigationToolbar` retains one animated sliding selection pill on the existing liquid-glass surface. Horizontal swipes move to the adjacent navigation item; do not add separate bubbles or independent per-tab indicators.
- **Video cinema controls:** `SongVideo.kt` uses an independent silent video-only ExoPlayer; it does not synchronize video playback with the music player's timeline or transport. A single tap toggles temporary controls, which auto-hide during playback; double-taps on the left/right seek by 10 seconds. Playback state lives in `CinemaVideoSession` (`SongVideo.kt`): the ExoPlayer exists only while Cinema's Video stage is selected and is released when it is left, and it pauses on ON_STOP. The stage UI is `ui/immersive/CinemaVideoStage.kt`, rendered into a `TextureView` with its own aspect maths: Fit (whole picture), Fill (uniform scale until covered, crops, never stretches), Zoom (pinch 1-4x with pan; resets for every video). Fullscreen is in place inside Cinema mode (no `Dialog`): `VideoFullscreenEffect` requests `SCREEN_ORIENTATION_SENSOR_LANDSCAPE`, hides the system bars and restores the previous orientation and bars on exit; back leaves fullscreen first. `MainActivity` declares `configChanges` so rotating does not recreate it and kill the player. Quality: Auto picks the best height up to a cap (480 on lite/low-RAM devices, 720 on metered networks, else 1080) and steps down after errors or three stalls in 45 s; the manual list is exactly `VideoStream.availableHeights` from the resolver, never a fixed list. A progressive stream cannot adapt mid-playback, so Auto adapts by reloading at a lower height. The blurred ambient backdrop and colour glow come from the video's thumbnail (`mqdefault`), not live frames; API < 31 or lite mode uses a palette gradient instead of blur.


## Pattukal video and audio quality integration

- Cinema Mode's first stage is the inline video stage; it reuses the central artwork stage. "Watch video" in the player menu opens Cinema on this stage (`CinemaState.openVideo()`). Fullscreen is the same stage drawn edge to edge above the Cinema chrome, not a dialog or floating bubble; the original artwork view remains available as the final display mode.
- Video matching searches YouTube Music's video catalog and accepts relevant music uploads whether or not they carry the official music-video flag. Match title and available artist metadata, reject unrelated variants (such as karaoke, reaction, and instrumental uploads unless named in the track), and allow a 30-second duration difference when both durations are known.
- Audio quality is one global preference applied on Wi-Fi and mobile data. The existing addon-first resolver handles High/Lossless when an installed addon provides them; Data Saver continues to force Auto/OPUS. Do not promise a codec/bitrate unless the resolved stream reports it.


## Recent additions (Dec 2026 update)

- **Navigation:** `ui/component/FloatingNavBar.kt` wraps `ui/component/floatingtabbar/FloatingTabBar.kt` plus `GlassSelectionPill.kt` (BitChord port). Destinations come from `Screens.MainScreens`; `Screens.Explore` is routed to `ExploreScreen`. Recognition is a mic button in the Explore top bar.
- **Recap:** `RecapScreen.kt` builds a `pages` list from real data; add new pages in `RecapSlides.kt` and list them there. `ReplayStats` is computed once from `eventsForPeriod`.
- **Startup:** `PattukalStartupLoader.kt` chooses between the letter loader and `CinematicIntroView` (`isChristmasIntroSeason`). `PattukalStartup.homeReady` and `introHold` gate the closing sequence; `PattukalStartup.done` gates overlays that must wait.
- **Seasonal greeting:** `SeasonalGreeting.kt`, hosted from `WinterEffectsOverlay`.
- **Spotify / Google login:** `spotify/SpotifyAuth.kt`, `ui/screens/SpotifyLoginScreen.kt`, `SpotifyLoginWebView.kt` (needs `androidx.webkit`), `LoginScreen.kt`. Ported from Echo Music; keep them in step with upstream.
- **Podcasts:** categories in `PodcastsScreen.kt` (`podcastCategories`) are filled live from the public podcast directory; no episode is hard-coded.
- **AI companion:** `ui/buddy/BuddyBrain.kt` serialises requests and retries on 429/5xx with backoff.
