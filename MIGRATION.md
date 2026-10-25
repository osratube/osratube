# OsraTube: staged migration to Kotlin Multiplatform

Branch: feature/kmp-shared
Goal: share core logic and data across Android, Desktop, and future iOS without changing the current Android UI.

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
- Phase 5: iOS adaptation
  - Shared iOS targets, Room factory, clock, and KeyValueStore added
  - Requires macOS/Xcode to build and verify
  - iOS UI shell and native extractor are not implemented
- Phase 8c (packaging: deb/MSI) deferred. Desktop frozen at phase 8b.
