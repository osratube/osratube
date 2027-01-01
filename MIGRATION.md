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
Status: Phase 0, 1, 2 accepted on real TV. Phase 3 Batch A + B code complete in `:tv`. TV Polish Batch A complete (see below). Verification pending on hardware.

### Decisions
- Direct fullscreen video playback: tapping a video card in Home, Channel, or Playlist opens `TvPlayerScreen` directly. `TvVideoDetailScreen` removed.
- Video description is accessible directly in the player via an info icon button opening `TvPlayerDescriptionPanel` (side overlay, D-pad scrollable, Back key closes panel first).
- Player controls overlay redesigned with circular 56dp icon buttons (72dp play/pause) using copied vector drawables (`ic_play`, `ic_pause`, `ic_replay_10`, `ic_forward_10`, `ic_skip_previous`, `ic_skip_next`, `ic_speed`, `ic_captions`, `ic_loop`, `ic_info`, `ic_favorite`, `ic_favorite_border`, `ic_settings`, `ic_sleep_timer`, `ic_audio_track`, `ic_quality`).
- Control layout: Bottom-Start = Favorite, Repeat, Settings button (opens unified dialog). Bottom-Center = Previous (if playlist), Play/Pause, Next (if playlist). Bottom-End = Channel avatar button (navigates to channel screen), Description button.
- Settings dialog is a two-level menu: main list (Speed, Audio track [only if >1 track], Captions, Sleep timer) → sub-dialog per item. Closing any sub-dialog returns focus to the main menu; closing the main dialog returns focus to play/pause.
- Repeat = repeat current video only (One/Off). No repeat-all. Triggered by the repeat button; handled in `Player.Listener.onPlaybackStateChanged`.
- Favorite toggle: `VideoLibraryDao.upsertFavorite` / `deleteFavorite` via reactive `observeFavoriteCount`. Changes are immediate, persisted to Room.
- Audio track selection updates `trackSelectionParameters.preferredAudioLanguage`.
- Sleep timer: countdown runs in the playback loop tick (1-second interval), pauses the player when it expires.
- Quality is set from parent settings (`KeyValueStore` key `default_quality`, default `"720"`). Children cannot change quality from the player (Settings dialog does not include a quality option at runtime).
- Suggestions row: same-channel videos from `VideoLibraryDao.getVideos(channelKey)`, current video excluded, blocked videos excluded via `ChannelDao.isVideoBlocked`. Peeking at 52dp; D-pad Down expands to 160dp / focuses first card; D-pad Up or Back collapses and returns focus to play/pause.
- Focus-return policy: every dialog dismiss explicitly calls `playPauseFocusRequester.requestFocus()` (wrapped in `withFrameNanos`). If controls become visible with no focused element, any D-pad key shows controls and focuses play/pause.
- Back key priority: description panel → any open dialog → suggestions collapse → hide controls → exit player.
- Timeline progress bar and center seek controls are strictly LTR in all layouts including Arabic.
- Channel avatar in player shows `TvAvatarPreset` if the avatar URL is a `tv-avatar:` token; otherwise shows first letter of channel name (YouTube channels always show the letter fallback).
- Focus styling: 2dp coral `#FF6F61` ring with `#1A2B3D` fill; active toggles (repeat, favorite, sleep timer active) use `#1FA3A3` fill.
- Separate `:tv` Android application module with applicationId `com.osratube.tv` and independent data.
- `:tv` depends on `:shared` and `:extractor-newpipe`; no `:shared` changes were required.
- TV data uses the shared Room factory and is isolated by the separate `com.osratube.tv` application sandbox.
- No changes to `:app`; phone UI and behavior remain frozen.
- TV setup uses `PinManager(createDefaultPin = false)`; parent PIN `0000` is rejected and any existing default PIN forces a change.
- First child has an optional PIN hashed with `ProfilePinHasher` and verified through `ProfilePinManager`.
- TV language is English/Arabic only. Selecting a language immediately applies it and advances the wizard.
- Additional languages require translated TV `values-*` resources and entries in `TvLocaleManager.languages`; no architecture change is needed.
- TV layouts target a 960x540dp worst-case viewport; frame padding is 24dp horizontal per side (48dp total) / 28dp vertical per side.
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
- TvNavRail is a push navigation rail in a Row layout (rail + content); content takes the remaining width and is displaced, not covered.
- The rail is attached to the screen start edge, full height, with width animating 0dp <-> 220dp (150ms) based only on whether focus is inside the rail.
- Background: solid #1A2B3D with a 1dp #2E4660 divider on the content side. No gradient, no outer border, no rounded corners on the screen-edge side.
- Left (Right in RTL) at the first content item focuses the rail; exit direction or Back closes it and returns focus to content; the next Back at the root opens the profile picker.
- Navigation does not reset the rail state and content screens do not steal focus while the rail is open.
- Selected navigation may use a coral fill; general focus uses a coral ring/glow and scale. Selected+focused uses a dark surface, coral ring, and a coral active marker.
- Content cards use a subtle 1.04 focus scale; general controls keep 1.1.
- Rail items use 56dp height, 8dp spacing, 24dp icons, 22sp labels, and 16dp edge padding.
- Rail focus uses a 28dp pill with Primary at 25% opacity and a 2dp coral outline inside the rail bounds, with no scale. The current-destination dot is hidden while focused to avoid colliding with the outline.
- Home/channel/playlist video content uses horizontal rows at 198dp card width. With 48dp total horizontal overscan and 8dp row padding, roughly 4.2 cards are visible when the rail is closed, and ~3.1 cards when the rail is open.
- Back buttons in channel/playlist/video details are on the END side; onboarding header remains unchanged.
- Keypad is the explicit focus-fill exception (coral key with white text).
- Reusable design-system components now include TvPrimaryButton/TvSecondaryButton, TvFocusCard (16:9), TvVideoRow, TvFocus/TvSpacing/TvMotion tokens, and nav icon assets.
- `tv/DESIGN.md` documents the current palette, 16/24dp radii, Noto Naskh Arabic font (copied from shared-ui with OFL), and focus scale. The TV theme uses #101820 background, #1A2B3D surface with #2E4660 border, #1FA3A3 primary, and #FF6F61 focus.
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
- Phase 1: TV language setup, parent/child PIN, first child with preset avatars, preset channels, profile picker, 720p layout hardening, and design-system unification (accepted).
- Phase 2: child home, channels/playlists, video details, horizontal rows, and push nav rail behavior (accepted).
- Phase 3: TV player with quality, captions, queue, SponsorBlock, favorite toggle, single-video repeat, unified settings dialog, sleep timer, audio track, filtered suggestions row, focus-return policy (Batch A + B code complete; verify on hardware).
- Phase 4: search, favorites, and child profile switching (code complete; verify on hardware).
- Phase 5: read-only parent dashboard (code complete; verify on hardware).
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
- Android TV Phase 3, 4 & 5: code complete; run `:tv:assembleDebug` then `:tv:installDebug` to verify on hardware.
- Android TV Phase 6: full parent management (deferred/optional).
- Android TV Phase 7: TV polish, accessibility, performance, and release checks (next phase).
- iOS Phase 5: iOS adaptation
  - Shared iOS targets, Room factory, clock, and KeyValueStore added
  - Requires macOS/Xcode to build and verify
  - iOS UI shell and native extractor are not implemented
- Desktop Phase 8c (packaging: deb/MSI) deferred. Desktop frozen at phase 8b.

## TV Polish – Batch A (complete; verify on hardware)

### 1. Fixed action-card labels in parent settings
`TvParentDashboardScreen.kt`
- Replaced generic "Change child code" / "Continue" button labels with `btn_change` / `btn_exit`.
- Row titles (Parent PIN, Default quality, Language) remain alongside each button so the action is unambiguous.
- Added `tv_parent_pin_subtitle` string (EN + AR).

### 2. Custom daily-limit option
`TvChildManagementScreen.kt`
- Added a **Custom** chip next to the preset time chips.
- Selecting it opens `CustomTimeLimitDialog` — a remote-friendly stepper dialog with −15 / −5 / +5 / +15 buttons and a numeric text field.
- Values < 5 min or > 720 min are rejected; 0, empty, and negative inputs are blocked.

### 3. Video description renders formatted HTML
`TvPlayerDescriptionPanel.kt`
- Replaced raw `Text(description)` with `HtmlCompat.fromHtml(description, FROM_HTML_MODE_LEGACY)`.
- Links are rendered as plain underlined text (not clickable).

### 4. Channel screen: videos first, playlists below
`TvChannelScreen.kt`
- Moved the channel-videos `LazyRow` above the playlists `LazyRow` in the `LazyColumn`.

### String resources added (EN + AR)
- `btn_change`, `btn_exit`, `tv_parent_pin_subtitle`
- `tv_custom_time_limit`, `tv_custom_time_limit_dialog_title`, `tv_custom_time_limit_minutes`, `tv_custom_time_limit_set`

### Files modified
| File | Change |
|---|---|
| `tv/…/parent/TvParentDashboardScreen.kt` | label fix, quality dialog |
| `tv/…/parent/TvChildManagementScreen.kt` | custom limit chip + dialog |
| `tv/…/player/TvPlayerDescriptionPanel.kt` | HTML description rendering |
| `tv/…/child/TvChannelScreen.kt` | videos-first ordering |
| `tv/src/main/res/values/strings.xml` | new EN strings |
| `tv/src/main/res/values-ar/strings.xml` | new AR strings |

## TV Polish – Batch B (complete; verify on hardware)

### 5. Focusable progress bar with seek acceleration
`TvPlayerControlsOverlay.kt`
- Progress bar is now a first-class focusable `Box` with `progressBarFocusRequester`.
- Focus ring: 2 dp coral `#FF6F61` border; bar height animates 6 dp → 12 dp when focused.
- D-pad Up from the buttons row → focuses the bar.
- While bar is focused:
  - **Left/Right** seek ±10 s; holding accelerates → ±30 s (after ~4 events) → ±60 s (after ~8).
  - **Up ×1** → shows hint "Press ↑ again to hide" (auto-clears after 2 s if not pressed again).
  - **Up ×2** → calls `onHideControls()` (hides all controls, only video remains).
  - **Down** → returns focus to play/pause button.

### 6. Bottom suggestions tray (4-column grid) + real pagination
`TvPlayerControlsOverlay.kt`:
- D-pad Down from any button in the button row directly opens the bottom suggestions tray (`onOpenSuggestionsPanel(lastFocusedFr)`).
- Progress bar and seeking remain fully intact.

`TvPlayerSuggestionsPanel.kt`:
- Anchored at bottom of screen (`Alignment.BottomCenter`).
- Uses `BoxWithConstraints` to dynamically measure available height (`maxHeight`).
- Starts as a bottom tray (~290 dp, showing ~1.5 rows).
- Moving focus to Row 1 or beyond (`index >= 4`) smoothly expands the tray (`animateDpAsState`) to occupy up to `maxHeight - 28dp` (showing ~3 full rows of 4 columns).
- Moving focus back to Row 0 (`index < 4`) smoothly collapses the tray back to 290 dp.
- Video and audio continue playing uninterrupted behind the dark translucent gradient backdrop.
- D-pad Down moves to the corresponding video in the next row without skipping.
- D-pad Up from Row 0 (items 0..3) or Back closes the tray and restores focus to `returnFocusRequester` on the player controls.
- Auto-loads more videos when approaching the end of the grid.

`TvPlayerScreen.kt`:
- Added `ChannelScreenRepository` wiring for video suggestions.
- Initial load instantly displays local cached videos from `videoLibraryDao` and fetches the first online channel page with `PageToken`.
- `onLoadMore` triggers `channelRepository.fetchMore(header, token)` to load real batches of videos dynamically, filtering out blocked videos and updating the list.
- BackHandler chain and focus restoration preserved.

### String resources added (EN + AR)
- `player_bar_up_hint` — "Press ↑ again to hide" / "اضغط ↑ مرة أخرى للإخفاء"

### Files modified
| File | Change |
|---|---|
| `tv/…/player/TvPlayerControlsOverlay.kt` | Focusable bar, button Down opens suggestions tray, focus management |
| `tv/…/player/TvPlayerSuggestionsPanel.kt` | Bottom-anchored 4-column suggestions tray with ~1.5 rows visible |
| `tv/…/player/TvPlayerScreen.kt` | ChannelScreenRepository integration, real pagination, focus restoration |
| `tv/src/main/res/values/strings.xml` | `player_bar_up_hint` EN |
| `tv/src/main/res/values-ar/strings.xml` | `player_bar_up_hint` AR |

### Command to verify
```
./gradlew :tv:assembleDebug
```

## TV Polish – Batch C (in progress)

### 7. Unified PIN Screen (`TvUnifiedPinScreen`)
Unified PIN component replacing all fragmented PIN implementations across the TV app.

`TvUnifiedPinScreen.kt`:
- Two-column landscape layout (`TvUnifiedPinContent` inside `TvScreenFrame`).
- Left column: Title, subtitle, stage instruction ("Enter PIN" / "Confirm PIN" in Setup mode), `TvPinDots`, error / lockout message.
- Right column: 3x4 `TvPinKeypad` (all 12 keys fully visible at 960x540dp without vertical scrolling).
- Supports two modes via `TvPinMode`:
  - `Verify`: checks PIN against callback, monitors lockout countdown (1s polling from `PinManager`/`ProfilePinManager`), never logs PIN.
  - `Setup`: 2-stage entry + confirmation, optional `rejectDefault` (rejects "0000"), passes final PIN to callback for hashing.
- Fullscreen sticky Back button with `onCancel()`.

Call sites replaced (all 7 sites):
1. `TvApp.kt` (`ParentStage.Gate`): uses `TvPinMode.Verify`, checks `isDefaultPin()` to route to `ForceChange` or `Granted`.
2. `TvApp.kt` (`ParentStage.ForceChange`): uses `TvPinMode.Setup` with `rejectDefault = true`.
3. `TvApp.kt` (`ParentStage.ChangePin`): uses `TvPinMode.Setup` with `rejectDefault = true`.
4. `TvProfilePickerScreen.kt` (`profileToUnlock`): child unlock verification with `profilePinManager`.
5. `TvParentPinStep.kt`: onboarding parent setup with `TvUnifiedPinContent`.
6. `TvChildStep.kt`: onboarding child PIN setup fullscreen with focus restoration.
7. `TvChildManagementScreen.kt`: child management PIN setup fullscreen with focus restoration.

Obsolete screens archived:
- `TvPinGateScreen.kt`, `TvPinSetup.kt`, `TvPinSetupDialog.kt` moved to `OsraTube_backups/` after verifying zero remaining usages.

### Files modified in Sub-batch 7
| File | Change |
|---|---|
| `tv/…/pin/TvUnifiedPinScreen.kt` | New unified PIN component (`TvUnifiedPinScreen`, `TvUnifiedPinContent`, `TvPinMode`) |
| `tv/…/TvApp.kt` | Replaced `TvPinGateScreen` and `TvPinSetupScreen` in Gate, ForceChange, ChangePin |
| `tv/…/picker/TvProfilePickerScreen.kt` | Replaced `TvPinGateScreen` for child unlock |
| `tv/…/onboarding/TvParentPinStep.kt` | Replaced `TvPinSetupContent` with `TvUnifiedPinContent` |
| `tv/…/onboarding/TvChildStep.kt` | Replaced `TvPinSetupDialog` with fullscreen `TvUnifiedPinScreen`, nested in Onboarding |
| `tv/…/parent/TvChildManagementScreen.kt` | Replaced manual dialog with fullscreen `TvUnifiedPinScreen` |

### 8. Fullscreen Add & Edit Child Screens (`TvChildProfileScreen`)
Unified fullscreen child profile management replacing dialogs and extracting shared components across Onboarding, Add Child, and Edit Child.

`TvChildProfileScreen.kt`:
- `TvChildProfileMode`: `Add` (default empty form) and `Edit(profile: ChildProfile)` (prefilled with existing profile data).
- `TvChildProfileContent`: extracted shared 3-column layout (190dp left avatar/name preview, flex center for name/gender/PIN/submit, 300dp right for 3x4 avatar presets).
- Optional child PIN setup integrated directly using `TvUnifiedPinContent(mode = Setup)`, supporting PIN creation, updating, or removal without extra dialogs.
- Fits 960x540dp within `TvScreenFrame` with sticky Back button and overscan padding.

`TvParentDashboardScreen.kt`:
- Replaced `AddChildDialog` (`AlertDialog`) with fullscreen `TvChildProfileScreen(mode = Add)`.
- Restores focus to `btn_add_child` via `addChildButtonFocusRequester` on cancel or save.
- Completely removed obsolete `AddChildDialog` composable.

`TvChildManagementScreen.kt`:
- Added "Edit Profile" button (`btn_edit_child`) in the top bar.
- Opens fullscreen `TvChildProfileScreen(mode = Edit(currentChild))`.
- Persists updates via `channelDao.insertProfile(currentChild.copy(...))` preserving `dailyLimitMinutes`, `timeLimitEnabled`, channels, and history.
- Restores focus to `btn_edit_child` via `editButtonFocusRequester` on cancel or save.

`TvChildStep.kt`:
- Refactored to delegate to `TvChildProfileContent`, keeping the exact same composable signature and zero duplication.

Form Hardening & Confirmation Popups:
- Replaced inline text message with `TvConfirmDialog` popup in the center of the screen when Back is pressed with unsaved changes. Cancel button receives default focus; Back key dismisses without data loss.
- `TvChildManagementScreen`: Replaced delete account `AlertDialog` with `TvConfirmDialog`, ensuring Cancel receives default focus on TV.
- Fixed focus target jumping after updating or deleting child PIN:
  - Focus returns reliably to the PIN toggle button in both set and delete flows via multi-frame retrying `LaunchedEffect`.
  - Added a 500ms barrier (`lastPinActionMs`) guarding the Delete Child button against rapid trailing remote clicks after PIN entry.
  - Focus restoration on dialog dismiss restores focus to originating buttons (Delete button on dismiss, Edit button on edit return, PIN button on PIN return).

### Files modified in Sub-batch 8
| File | Change |
|---|---|
| `tv/…/components/TvConfirmDialog.kt` | New reusable TV confirmation popup component with default focus on Cancel and remote navigation support |
| `tv/…/parent/TvChildProfileScreen.kt` | Fullscreen add/edit screens, shared content, discard changes `TvConfirmDialog`, cooldown protection |
| `tv/…/onboarding/TvChildStep.kt` | Refactored to reuse `TvChildProfileContent` |
| `tv/…/parent/TvParentDashboardScreen.kt` | Replaced `AddChildDialog` with fullscreen `TvChildProfileScreen`, focus restoration |
| `tv/…/parent/TvChildManagementScreen.kt` | Added Edit Profile button, converted delete dialog to `TvConfirmDialog`, fixed PIN set/remove focus jumps and trailing-click protection |
| `tv/src/main/res/values/strings.xml` | Added edit child and discard dialog strings |
| `tv/src/main/res/values-ar/strings.xml` | Added edit child and discard dialog strings in Arabic |

### Command to verify
```bash
./gradlew :tv:assembleDebug
```

## Local Channel Indexing & Child Search (`feature/channel-index`)
Goal: index approved channels locally into Room database so child search runs entirely offline/locally without relying on YouTube's global search.

### Decisions & Corrections
- Keep original title next to normalized title:
  - `channel_videos.title` stores the original, unmodified title from YouTube for display purposes. It is never overwritten.
  - `channel_videos.normalizedTitle` stores the normalized title computed via `TextNormalizer` at write time, used for matching.
  - FTS indexes `normalizedTitle`. Original `title` is not duplicated inside FTS.
  - Search results carry both `title` and `normalizedTitle`; the UI displays `title`.
  - Favorites and history continue storing the original `title` only.
- The declared `@Fts4` entity must exactly match the migration SQL so Room schema validation passes; require a migration test on a copy of a real phone DB before merging.
- Search query: join FTS on `channelKey` and `videoId`, avoid DISTINCT slowness, benchmark with 10k rows.
- WorkManager runner: any connected network for the initial ~200-video pass; unmetered Wi-Fi for the full index; configure via `Application` setup.
- Reference-counted removal: unapproving a channel removes indexed videos only if no other child profile uses the channel.
- Pure Kotlin normalization in `:shared` commonMain: zero platform dependencies.

### Phase 1: TextNormalizer & Index Models (Complete)
- Created `TextNormalizer` in `shared/…/core/util/TextNormalizer.kt` (Arabic diacritics, tatweel, alef unification, taa marbuta, yaa/alef maqsura, Latin accent stripping, punctuation collapsing).
- Created domain models in `shared/…/core/model/ChannelIndexModels.kt`:
  - `IndexableVideo`: carries both `title` (original) and `normalizedTitle`, with natural keys (`videoId`, `channelKey`), `videoType`, and `normalizationVersion`.
  - `ChannelIndexPage`: paged results with continuation token and estimate count.
  - `ChannelIndexProgress`, `ChannelIndexStatus`, `ChannelIndexMetadata`.
- Created `ChannelIndexSource` interface in `shared/…/core/extractor/ChannelIndexSource.kt` for pluggable local/cloud index providers.
- Created unit tests in `shared/…/core/util/TextNormalizerTest.kt`:
  - Arabic diacritics, tatweel, alef variants, taa marbuta, yaa unification.
  - Latin accents and lowercasing.
  - Mixed Arabic and Latin titles.
  - Punctuation, symbols, and whitespace collapsing.
  - Preservation test proving `IndexableVideo.title` is strictly unchanged after normalization.

### Phase 2: Database Schema & Migration 10 -> 11 (Complete)
- Updated `ChannelVideo` entity with `normalizedTitle`, `normalizationVersion`, and `videoType` columns.
- Created `ChannelVideoFts` Room `@Fts4` virtual entity indexing `normalizedTitle`, with `videoId` and `channelKey` for JOINs.
- Created `ChannelIndexState` entity and `ChannelIndexStatusConverter` for tracking per-channel indexing metadata.
- Implemented `MIGRATION_10_11` in `AppDatabase.kt` and bumped schema version to 11.
- Updated `VideoLibraryDao`:
  - `searchVideosFts` joining FTS and base table on `(channelKey, videoId)` with blocked video filtering and no DISTINCT overhead.
  - `upsertVideosWithFts` atomic base and FTS upsert transaction.
  - `rebuildFts` one-command rebuild from base table.
  - Full CRUD and reactive observation for `ChannelIndexState`.
- Added `countChannelUsages` query in `ChannelDao` for reference-counted channel deletion.
- Added comprehensive unit tests in `shared/…/data/local/MigrationTest.kt`:
  - Verified MIGRATION_10_11 on SQLite connection: existing v10 data and original titles preserved unchanged.
  - Verified Room v11 schema validation, FTS search, blocked video exclusion, and FTS rebuild.

### Phase 3: NewPipe Index Source & Shared Indexing Coordinator (Complete)
- Implemented `NewPipeChannelIndexSource` in `:extractor-newpipe`:
  - Sequentially pages through channel videos.
  - Filters out Shorts (`YouTubeExtractorHelper.isShortVideo`, `ShortsPolicy.isShort`, `/shorts/`, duration in 1..59s).
  - Filters out Live Streams (`StreamType.LIVE_STREAM`, `StreamType.AUDIO_LIVE_STREAM`, duration <= 0).
  - Preserves original video title in `IndexableVideo.title` and computes normalized title via `TextNormalizer`.
- Implemented `ChannelIndexCoordinator` in `shared/…/data/repository/ChannelIndexCoordinator.kt`:
  - Initial sync mode (~200 videos quick pass for immediate child search readiness).
  - Full sync mode (resumable across interruptions via stored `nextPageToken`).
  - Incremental refresh mode (stops as soon as already-indexed videos are reached).
  - Polite rate-limiting between page requests (1.5s - 2.5s jittered delay).
  - Atomic batch upsert into base table and FTS index via `upsertVideosWithFts`.
  - Reference-counted channel removal: unapproving removes videos, FTS entries, and index metadata only if no other child profile uses the channel.
- Added `ChannelIndexCoordinatorTest` in `shared/…/data/repository/`:
  - Initial sync indexing and state population test.
  - Incremental sync termination test.
  - Interrupted / failed sync state and token persistence test.
  - Reference-counted channel removal test.

### Phase 4: Local Search Engine & Multi-Tier Ranking (Complete)
- Added `getRecentApprovedVideos` query in `VideoLibraryDao.kt` for candidate pool retrieval.
- Created `LocalSearchEngine` in `shared/…/data/repository/LocalSearchEngine.kt`:
  - Normalizes search queries via `TextNormalizer`.
  - Primary FTS4 prefix matching with AND logic (`word1* word2*`).
  - Multi-word OR fallback with synonym expansion (`نشيد`/`انشودة`, `حروف`/`ابجدية`, `letters`/`alphabet`).
  - Candidate pool fallback for typo matching via in-memory Levenshtein distance ($\le 2$).
  - Multi-tier ranking:
    1. Exact title match (Score 1000)
    2. Exact phrase match (Score 850 / 750)
    3. All query words present (Score 600)
    4. Prefix matches for all words (Score 450)
    5. Partial word matches (Score 200..350)
    6. Fuzzy / typo match (Score 50..150)
    - Tie-breaker: `publishedAtEpochMs DESC` (newer videos first).
  - Returns `ChannelVideo` keeping original `title` intact for UI display.
- Added `LocalSearchEngineTest` in `shared/…/data/repository/`:
  - Exact phrase ranking above partial matches.
  - Arabic diacritics and Alef/Taa Marbuta normalization matching.
  - Prefix matching.
  - Fuzzy typo tolerance with Levenshtein.
  - Blocked video exclusion from search results.
  - Publish date tie-breaker for equal relevance scores.

### Command to verify Phase 4
```bash
./gradlew :shared:desktopTest && ./gradlew :app:assembleDebug
```

### Phase 5: WorkManager Background Runners & Platform Approval Wiring (Complete)
- Added `work = "2.10.0"` to `gradle/libs.versions.toml` and applied `libs.androidx.work.runtime.ktx` to `:app` and `:tv` build scripts.
- Created `ChannelIndexWorker` and `ChannelIndexScheduler` in `:app` (`com.osratube.worker`):
  - Initial sync: `NetworkType.CONNECTED`, ~200 videos for immediate child search readiness.
  - Full sync: `NetworkType.UNMETERED` (Wi-Fi only), resumable full index.
  - Incremental sync: periodic (daily), `NetworkType.CONNECTED`.
  - `cancelChannelIndexing` cancels all pending WorkManager tasks for a given `channelKey`.
- Created mirror `ChannelIndexWorker` and `ChannelIndexScheduler` in `:tv` (`com.osratube.tv.worker`) with identical scheduling logic.
- Created `DesktopChannelIndexRunner` in `:desktop` as a coroutine-based background runner (no WorkManager).
- Updated `DesktopServices` and `DesktopChildManagementActions` to trigger `startIndexing` on approval and `unapproveChannel` + `cancelIndexing` on removal.
- Wired approval trigger (`enqueueInitialSync`) in `:app` at all channel approval call sites:
  - `SearchAndAddTab.kt` (child-details search and add)
  - `SearchAndCurateTab.kt` (parent multi-child curate search)
  - `ApproveChannelsScreen.kt` (parent bulk approve)
- Wired approval trigger (`enqueueInitialSync`) in `:tv` at the confirmation dialog in `TvDadSearchTab.kt`.
- Wired removal cleanup in `:app` `ChildDetailsManagementScreen.kt`: `unapproveChannel` + `cancelChannelIndexing`.
- Wired removal cleanup in `:tv` `TvChildManagementScreen.kt`: `unapproveChannel` + `cancelChannelIndexing`.
- Note: `OnboardingFlow.kt` channel insertions are intentionally left without initial sync (onboarding channels are batch-added before the user can search; WorkManager periodic incremental sync will cover them).

### Command to verify Phase 5
```bash
./gradlew :shared:desktopTest && ./gradlew :app:assembleDebug && ./gradlew :tv:assembleDebug
```

### Phase 6: Search UI Integration (Complete)
- Connected Child Search UI to `LocalSearchEngine` across all three platforms (Phone, TV, Desktop):
  - **Phone (`:app`)**:
    - `ChildSearchScreen.kt`: queries `LocalSearchEngine` first for instant offline search on indexed videos.
    - If results are empty or child needs more, provides a polite "Search YouTube / البحث في يوتيوب" button strictly filtered to approved channels.
    - `ChildShellScreen.kt`: passes `videoLibraryDao` to `ChildSearchScreen`.
  - **TV (`:tv`)**:
    - `TvSearchScreen.kt`: queries `LocalSearchEngine` first for instant offline Room search.
    - Adds accessible D-pad friendly "Search YouTube" secondary button in the top action row and primary button in the empty results state.
    - `TvChildShellScreen.kt`: passes `videoLibraryDao` to `TvSearchScreen`.
  - **Desktop (`:shared-ui` / `:desktop`)**:
    - `ChildSearchScreen.kt`: queries `LocalSearchEngine` first and maps matches to `SearchVideo`.
    - Provides "Search YouTube" fallback button when offline search is performed.
    - `ChildShellScreen.kt`: passes `videoLibraryDao` and `profileId`.
    - `DesktopApp.kt`: passes `videoLibraryDao` from `DesktopServices`.
- Added localized strings for "Search YouTube / البحث في يوتيوب" across English and Arabic in `:app`, `:tv`, and `:shared-ui`.

### Command to verify Phase 6
```bash
./gradlew :shared:desktopTest && ./gradlew :app:assembleDebug && ./gradlew :tv:assembleDebug
```

### Phase 7: Parent UI Indexing Status & Manual Refresh (Complete)
- Added reactive index-status badge and manual refresh button to the Approved Channels tab on Phone and TV.
- **Phone (`:app`)**:
  - `ApprovedChannelsTab.kt`: added `videoLibraryDao: VideoLibraryDao` parameter. Each channel row observes `videoLibraryDao.observeIndexState(channel.channelKey)` as state. Shows a compact badge below the channel name:
    - `PENDING` / `null` → grey "Pending indexing"
    - `RUNNING` → teal spinner + "Indexing… N videos"
    - `COMPLETED` → green "✓ N videos indexed"
    - `FAILED` → red "Index failed — tap ↺ to retry"
  - Added an `IconButton` with `ic_replay.xml` calling `ChannelIndexScheduler.enqueueInitialSync` for manual re-indexing.
  - `ChildDetailsManagementScreen.kt`: passes `AppDatabase.getDatabase(context).videoLibraryDao()` to `ApprovedChannelsTab`.
  - Added strings (`btn_refresh`, `index_status_pending`, `index_status_indexing`, `index_status_complete`, `index_status_failed`) in EN + AR.
- **TV (`:tv`)**:
  - `TvChildManagementScreen.kt`: `ApprovedChannelsTabContent` now takes `videoLibraryDao: VideoLibraryDao` and `onReindexChannel` callback. Each channel card observes index state and shows a TV-styled status label plus a "Refresh" `TvSecondaryButton` using `ic_replay.xml`.
  - Copied `ic_replay.xml` from `:app` drawable to `tv/src/main/res/drawable/`.
  - Added strings (`tv_btn_refresh`, `tv_index_status_*`) in EN + AR.

### Command to verify Phase 7
```bash
./gradlew :app:assembleDebug && ./gradlew :tv:assembleDebug
```

### Phase 8: Indexing Modes Redesign & Safe Reconcile (Complete)
- **Three distinct indexing modes**:
  - `INITIAL`: indexes newest ~200 videos; upon completion automatically enqueues `ADD` (on unmetered Wi-Fi).
  - `ADD`: newest-first until reaching already-indexed videos, then resumes and completes any unfinished old archive. Never deletes or soft-deletes.
  - `SYNC` (Reconciliation): walks all pages, updates modified metadata, and safely marks missing videos.
- **Safe 2-strike confirmation and soft delete**:
  - No magic percentages: handles 80%+ bulk deletions accurately.
  - Requires two independent, successful full sync walks (`nextPageToken == null`, 0 failed pages).
  - Strike 2 requires `>= 24h` interval from `lastMissAt` to prevent rapid false strikes.
  - Anomaly guard: empty live response when DB contains videos aborts sync without data modification.
  - Soft-delete via `deletedAt`: records kept locally for 30 days before purge. Restores immediately if creator un-privates/re-uploads.
- **Database updates & Migration 11 -> 12**:
  - `ChannelVideo`: added `missCount`, `missingSince`, `lastMissAt`, `lastSeenAt`, `deletedAt` with `@ColumnInfo` defaults and indices on `(channelKey, deletedAt)` and `(deletedAt)`.
  - `ChannelIndexState`: added `lastSuccessfulSyncAt`.
  - `ChannelSyncLog`: new entity and table `sync_log` recording full sync cycle metrics.
  - Room queries across `VideoLibraryDao` and `ChannelDao` updated with `deletedAt IS NULL`.
  - FTS rows preserved and filtered via `deletedAt IS NULL` in queries.
- **Unit tests**:
  - `MigrationTest.kt`: verifies Migration 11 -> 12 on raw SQLite connection.
  - `ChannelIndexReconcileTest.kt`: comprehensive test suite covering empty feed anomaly, page failure safety, 24h strike separation, soft-delete on strike 2, restoration, and 80% bulk delete.

### Command to verify Phase 8
```bash
./gradlew :shared:desktopTest && ./gradlew :app:assembleDebug && ./gradlew :tv:assembleDebug
```

### Phase 9: TV Crash Fixes, O(1) Home Screen & Sequential Indexing Queue (Complete)
- **Resolved crashes**:
  - `IllegalStateException: Couldn't read row 855, col 0 from CursorWindow` and `SQLiteBlobTooBigException` in `VideoLibraryDao.observeFeed`.
  - `OutOfMemoryError` (heap 160MB) during rapid Room invalidations and unconstrained object allocations.
- **Home Screen O(1) Architecture**:
  - Fixed-size shelves: Continue Watching ($\le 10$), Channels (round icons), New Videos (keyset paged, 20 per page), max 2 "From channel X" shelves ($\le 10$ each), and Discover (15-20 varied items).
  - Keyset pagination: SQL `LIMIT 40` using `(publishedAtEpochMs, cachedAt, videoId)` with composite index; zero window functions.
  - In-memory diversity interleaver: `FeedInterleaver` selects 20 items ($\le 2$ items per channel per page) with backfilling.
  - Snapshot state: One-shot query on entry (`TvChildHomeState` / `ChildHomeState`). Returning from video player retains identical list, scroll offset, and TV focus. Background index completion surfaces a non-intrusive refresh badge.
  - Lightweight projection: `FeedCardItem` avoids large FTS and sync columns.
- **Database updates & Migration 12 -> 13**:
  - `ChannelVideo`: added composite index `index_channel_videos_feed_order` on `(deletedAt, publishedAtEpochMs, cachedAt, videoId)`.
  - `AppDatabase`: bumped version to 13 with `MIGRATION_12_13`.
  - `WatchHistoryDao`: added `getContinueWatching` filtering `lastPositionMs > 5000` and `lastPositionMs < (durationSeconds * 1000 - 5000)`.
  - `VideoLibraryDao`: added `getFeedCandidates`, `getChannelVideosShelf`, `getDiscoverVideos`.
- **Memory & Coil Optimization**:
  - Created `TvApplication : Application(), ImageLoaderFactory` limiting Coil memory cache to 15% of heap and 50MB disk cache.
  - Bounded card dimensions with strict sizing.
- **Sequential Indexing Queue**:
  - Single sequential WorkManager queue for INITIAL passes (`ExistingWorkPolicy.APPEND_OR_REPLACE`).
  - Single daily loop for ADD passes across all channels with 3-second delay between channels.
  - Bi-weekly reconciliation SYNC with charging + unmetered Wi-Fi constraints.
  - One-time bootstrap for channels added prior to indexing.

### Command to verify Phase 9
```bash
./gradlew :shared:desktopTest && ./gradlew :app:assembleDebug && ./gradlew :tv:assembleDebug
```
