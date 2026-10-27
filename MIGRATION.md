# OsraTube: staged migration to Kotlin Multiplatform

Branch: feature/android-tv (current; shared/desktop migration history from feature/kmp-shared)
Goal: share core logic and data across Android, Desktop, and future iOS without changing the current Android UI. Android TV is a separate `:tv` app and must not change phone behavior.

## Done
- AGP 9 KMP plugin (com.android.kotlin.multiplatform.library) configured
- :shared module created (Android + JVM desktop targets)
- Phase 1: pure domain config, navigation, models, utils migrated
- NewPipe mappings split out of shared models
- :app depends on :shared; compilation and tests verified
- Phase 2: Room database, entities, DAOs, and converter moved to :shared
- Room KMP setup: @ConstructedBy + AppDatabaseConstructor
- Migrations use SQLiteConnection; DB name, version 10, and schema unchanged
- nowMillis() expect/actual replaces System.currentTimeMillis()
- Desktop Room isolation test added and passing
- Phase 3A: shared VideoExtractor contract and PageToken paging
- Phase 3B: video details, search, and channel resolution abstracted
- Player, search, and onboarding use the shared extractor contract
- Shared KeyValueStore with Android and desktop implementations
- Onboarding, time limits, SponsorBlock, metadata, and PIN storage migrated
- Phase 4: :desktop JVM app/harness with summary, seed, and data commands
- :desktop uses Room with BundledSQLiteDriver and file-backed settings

## Decisions
- No Compose Multiplatform UI yet.
- No Hilt.
- Package names must NOT change.
- Use stable Room 2.8.5 and KSP 2.3.12; not room3 alpha.
- Android keeps the default framework SQLite driver; Desktop uses BundledSQLiteDriver.
- No @ForeignKey constraints added; keep existing composite primary keys and schema.
- fallbackToDestructiveMigration(dropAllTables = false) preserves previous behavior.
- NewPipe remains the app-side implementation behind the shared extractor contract.
- Desktop is a CLI harness, not a UI shell.
- iOS targets are enabled only on macOS hosts so Linux builds remain unaffected.
- iOS framework is static, named Shared, with BundledSQLiteDriver and NSUserDefaults storage.

## Android TV (`feature/android-tv`)
Status: Phase 2 child home, channels, playlists, and video details implemented in `:tv`; build and real-TV verification pending.

### Decisions
- Separate `:tv` Android application module with applicationId `com.osratube.tv` and independent data.
- `:tv` depends on `:shared` and `:extractor-newpipe`; no `:shared` changes were required.
- TV data uses the shared Room factory and is isolated by the separate `com.osratube.tv` application sandbox.
- No changes to `:app`; phone UI and behavior remain frozen.
- TV setup uses `PinManager(createDefaultPin = false)`; parent PIN `0000` is rejected and any existing default PIN forces a change.
- First child has an optional PIN hashed with `ProfilePinHasher` and verified through `ProfilePinManager`.
- TV language is English/Arabic only. Selecting a language immediately applies it and advances the wizard.
- Additional languages require translated TV `values-*` resources and entries in `TvLocaleManager.languages`; no architecture change is needed.
- TV layouts target a 960x540dp worst-case viewport; frame padding is 48dp horizontal / 28dp vertical.
- PIN screens use a two-column landscape layout with 88x60dp keys; all 12 keys stay visible at 960x540dp without scrolling.
- Onboarding keeps Back and the step label in a fixed header; system Back still moves back one step.
- Scrollable onboarding steps use verticalScroll plus bring-into-view on focus; child name entry also uses IME padding with adjustResize.
- Child-name IME action is Next and moves focus to the first gender card.
- TV presets use 12 animal avatars stored as `tv-avatar:<id>` tokens in the existing `ChildProfile.avatarPath`; no `:shared` change is needed.
- Avatar token parsing/rendering is TV-only. Phone/TV profile sync would require a future shared avatar renderer.
- TV uses the supplied dark-teal palette, coral focus accent, display/headline/label/body type scale, spacing/radius, and 150ms motion tokens.
- Phase 2 reuses shared ChildFeedStore/ChildFeedSyncCoordinator/ChannelScreenRepository; no shared changes were needed.
- TV video/card thumbnails use Coil2 (same as `:app`, direct dependency; no catalog change) because the catalog Coil3 3.3.0 lacks an Android network variant.
- Child video cards are 16:9 with metadata; channels/playlists are D-pad focusable.
- Video details fetch the description from NewPipe; playback remains Phase 3, and the Play button is a placeholder entry.
- Search/Favorites tabs remain placeholders until Phase 4.
- TvNavRail is 80dp icon-only when unfocused and expands to 220dp with labels while any nav item is focused; content reflows beside it.
- Initial focus goes to the first content card so the nav rail starts collapsed.
- Selected navigation may use a coral fill; general focus uses a coral ring/glow and scale. Selected+focused uses a dark surface, coral ring, and a coral active marker.
- Keypad is the explicit focus-fill exception (coral key with white text).
- Reusable design-system components now include TvPrimaryButton/TvSecondaryButton, TvFocusCard (16:9), TvFocus/TvSpacing/TvMotion tokens, and nav icon assets.
- Preset channel data is duplicated in `:tv` with a sync comment pointing to the phone and desktop lists.
- `androidx.tv:tv-material:1.1.0` with Compose BOM 2026.05.00 and Kotlin 2.2.10.
- compileSdk/targetSdk 37, minSdk 26, JVM toolchain 17.
- Leanback-only launcher, landscape, placeholder 320x180 banner; final banner supplied later.
- Simplified first-launch onboarding is required in Phase 1.
- Parent area is read-only in Phase 5; full parent management is Phase 6 and deferred.
- Player scope: quality, captions, playlist queue; SponsorBlock only if low-risk; no Cast.
- Search uses the system on-screen keyboard first; voice search later.
- No phone-TV sync.
- Testing uses the Android TV emulator plus the real 720p Haier TV.

### Phases
- Phase 0: TV shell, theme, focus, and Leanback entry (accepted).
- Phase 1: TV language setup, parent/child PIN, first child with preset avatars, preset channels, profile picker, 720p layout hardening, and design-system unification (code complete; verification pending).
- Phase 2: child home, channels/playlists, and video details (code complete; verification pending).
- Phase 3: TV player with quality, captions, and queue; optional SponsorBlock.
- Phase 4: search, favorites, and child profile switching.
- Phase 5: read-only parent dashboard.
- Phase 6: full parent management (deferred/optional).
- Phase 7: TV polish, accessibility, performance, and release checks.

## Known issues
- Child profile PIN lockout is not working.
  - Issue: temporary lockout after several incorrect PIN attempts does not trigger.
  - Appears on: child profile PIN screen on Android and Desktop.
  - Works correctly on: Parent portal PIN screen.
  - Status: resolved in Batch B with a shared ProfilePinManager (5 attempts, 30-second lockout, persisted).
- Desktop minimum window size distorts elements.
  - Issue: resizing the window to its minimum size distorts elements in the Parent dashboard and Child interface.
  - Appears on: Desktop Parent dashboard and Child interface.
  - Status: resolved in Batch B with compact/medium/expanded window size classes across desktop screens.
- Child search enable/disable is not enforced in Desktop ChildShell.
  - Issue: when `searchEnabled` is disabled for a child, the Search tab remains visible in the child sidebar.
  - Appears on: ChildShell on Desktop.
  - Reference: Android honors this setting; Desktop ChildShell likely does not read `searchEnabled` from the child record.
  - Status: resolved in Batch B; the Search nav item is hidden when `searchEnabled` is false.
- Desktop player fills the whole app window instead of showing a watch page.
  - Issue: the video player takes the entire window; there is no 16:9 video area with suggestions beside or below it.
  - Appears on: Desktop video player.
  - Expected: a watch page with a 16:9 video area and suggestion list, plus optional fullscreen; exiting fullscreen returns to the watch page.
  - Status: resolved in Batch A. The player is a watch page with suggestions; fullscreen is an in-app mode and does not change native window decorations.
- Clicking the video restarts playback from the beginning.
  - Issue: clicking anywhere on the video surface restarts playback instead of toggling pause/play.
  - Appears on: Desktop video player.
  - Expected: clicking the video toggles play/pause; restart is only available through the replay action after the video ends.
  - Status: resolved in Batch A. Clicking toggles play/pause; replay is only available after the video ends.

## In Progress
- Android TV Phase 1: final nav/focus verification still pending before acceptance.
- Android TV Phase 2: home/channel/playlist/video-detail code complete; run `:tv:assembleDebug` and verify on the 720p TV.
- iOS Phase 5: iOS adaptation
  - Shared iOS targets, Room factory, clock, and KeyValueStore added
  - Requires macOS/Xcode to build and verify
  - iOS UI shell and native extractor are not implemented
- Desktop Phase 8c (packaging: deb/MSI) deferred. Desktop frozen at phase 8b.
