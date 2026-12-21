# Night Melody Pro — Product Execution Specification and Repository Gap Audit

**Date:** 2026-12-21  
**Repository:** `mohamadtaha-gift/night-melody`  
**Target branch:** `rebuild/night-melody-pro-final`  
**Baseline commit audited:** `aeef4635d3b9afe396280af4bf104953e55a3d7f`  
**Status:** Living execution specification; feature statuses below describe source-code evidence, not device certification.

## 1. Product decision

Build Night Melody Pro as a premium, local-first Android music player with optional online discovery. Local playback, library management, queues, tags, and audio controls must remain useful without network access. Online features must use documented APIs, licensed catalogues, or provider-authorized download flows. Never scrape protected services or promise unrestricted downloads from streaming catalogues.

### Non-negotiable UX rules

1. Main and destination headers stay at the top and remain compact.
2. The main header shows a concise app/section title. Search is represented by a small magnifying-glass icon; tapping it opens the search field or search destination. No permanently expanded, full-width search field in the main header.
3. Main content scrolls vertically whenever it exceeds available height. No clipping, hidden controls, or fixed-height split panes on phones.
4. Every major destination has its own screen and its own scroll container: Library, Albums, Artists, Folders, Playlists, Queue, Lyrics, Equalizer/Audio, Downloads, Artist Following/Discover, and Settings.
5. Settings is a directory of categories. Each category opens a dedicated screen. Do not put unrelated settings and the equalizer in two simultaneously visible halves of a phone screen.
6. Long labels and metadata must wrap or ellipsize intentionally; no mid-word clipping. Test Persian, Arabic, English, mixed-script metadata, font scaling, and narrow screens.
7. Bottom navigation and mini-player must not consume so much vertical space that primary content becomes cramped. Keep the mini-player compact and make the full player a separate destination.
8. Preserve accessible touch targets, TalkBack labels, contrast, and RTL/LTR mirroring.

## 2. Repository baseline audit

Evidence inspected at the baseline commit: `MainActivity.kt`, `PlaybackService.kt`, `MusicRepository.kt`, `TrackArtwork.kt`, `AudioTagEditor.kt`, `AudioTuningScreen.kt`, `ResponsiveSettingsScreen.kt`, `ReplayGain.kt`, `LrcLyrics.kt`, `BrowserScreen.kt`, `ArtistReleaseRepository.kt`, `SavedPlaybackQueues.kt`, `PlayerQueueStore.kt`, `ThemePalette.kt`, the manifest, Gradle configuration, and existing unit tests.

Status meanings:
- **Implemented (code):** implementation is present in the inspected source; still subject to device validation.
- **Partial:** a useful subset exists, but the requested product capability is incomplete.
- **Missing:** no implementation was found in the inspected repository.
- **Needs verification:** implementation exists but depends on provider/device behavior or lacks adequate automated/device tests.

### 2.1 Existing capabilities

| Area | Baseline status | Evidence / gap |
|---|---|---|
| Native Android / Compose / Media3 | Implemented (code) | Kotlin, Compose, ExoPlayer, MediaLibraryService, MediaController. |
| Local audio scan | Implemented (code) | MediaStore query, external audio, folder metadata, content observer/cache in service. Internal MediaStore scan exists in service observer but repository scan is primarily external; verify whether internal storage tracks are surfaced. |
| Track / album / artist / folder library | Implemented (code), UX incomplete | Library destinations and grouping exist. Navigation and content hierarchy need redesign. |
| Search | Partial | Query filtering and MediaLibrarySession search index exist; current top-level header uses a permanently expanded TextField, contrary to new requirement. |
| Compact top header | Missing | Current library header is tall, branded, padded, includes refresh/settings buttons and a full-width search field. Internal destination header is 64dp with duplicated app branding. |
| Vertical scrolling | Partial | Some screens use LazyColumn/verticalScroll. Current phone settings layout splits settings and AudioTuning vertically with weighted heights; this is not a single naturally scrolling destination and can squeeze content. Audit every destination for nested/fixed-height clipping. |
| Dedicated settings categories | Missing / partial | ResponsiveSettingsScreen combines sleep timer, ReplayGain, language, appearance, wallpaper, backup, and AudioTuning in one screen. Dedicated settings sub-destinations are not present. |
| Full player | Implemented (code), visual review required | NowPlayingScreen exists with playback controls and artwork surface. Verify responsive behavior, typography, gestures, and all controls. |
| Mini-player | Implemented (code), needs compact redesign | Bottom area contains track controls, seek slider, time labels, shuffle/repeat, queue, and navigation; too tall for the desired compact layout. |
| Playback / background service | Implemented (code), device verification required | ExoPlayer in PlaybackService, MediaLibrarySession, foreground media playback declaration, noisy-route handling, audio attributes, controller connection and error mapping. |
| Queue persistence / named queues | Implemented (code) | PlayerQueueStore, QueueRestorePolicy, SavedPlaybackQueues and tests. Verify real permission revocation and file deletion cases. |
| Shuffle / repeat / playback speed | Implemented (code) | Media3 controls and persisted speed. |
| Crossfade | Missing | No real overlapping dual-player crossfade implementation found. Do not represent sequential fades or gapless as crossfade. |
| Gapless | Needs verification | Media3 playback path exists; no dedicated product setting or regression/device coverage confirming gapless transitions was found. |
| Equalizer / audio effects | Partial | Five UI bands/presets and AudioEffectsController with Equalizer, BassBoost, Virtualizer and LoudnessEnhancer. Device support, actual band mapping, persistence, lifecycle, and effect conflicts need verification. |
| ReplayGain | Implemented (code), device verification required | Track/album tag parsing, preamp/clipping policy, ExoPlayer volume and LoudnessEnhancer integration. Hardware effect support varies. |
| Visualizer | Implemented (code), permission/device verification required | Android Visualizer, FFT conversion, RECORD_AUDIO permission, capture helper and tests. |
| Lyrics | Partial | LRC parser and lyrics screen exist. No reliable online lyrics provider or full synchronized-lyrics acquisition workflow established. |
| Sleep timer | Implemented (code), UX and lifecycle verification required | SleepTimer and settings entry exist. |
| Tag editor | Implemented (code), provider/format verification required | Reads and writes selected audio Content URIs via temporary copies and verification/rollback; supports a declared set of formats. SAF write grants and provider semantics vary. |
| Manual artwork override | Implemented (code) | Track and album artwork selection stored in preferences/collections. |
| Automatic embedded artwork | Partial / needs verification | MusicStore album-art URI and MediaMetadata artwork are used. TrackArtwork decodes a supplied URI and caches it. A robust embedded-tag artwork extraction pipeline is not established. |
| Online artwork and artist photos | Missing | No dedicated authorized metadata/artwork provider, matching policy, cache refresh, or attribution flow found. |
| Playlist management | Implemented (code) | Create/rename/delete, add/remove tracks, playlist artwork, favorites, play counts and recent history. Smart playlists and export formats need work. |
| Backup / restore | Implemented (code), test coverage needed | AudioLibraryBackup and collection JSON import/export. Validate corrupt, partial, large and older backups. |
| Browser / bookmarks | Partial | BrowserScreen with bookmarks and selected music websites. This is not a vetted music-download system and must not be treated as one. |
| Artist release discovery | Partial | ArtistReleaseRepository queries Apple's public iTunes Search API for catalog metadata; BrowserScreen lets user manually check favorite artists. It is not a scheduled release monitor and does not download audio. |
| Follow artists | Partial | Favorite artists are inferred from favorite tracks; there is no independent follow/unfollow artist catalogue and durable follow list. |
| Automatic new-release notifications | Missing | No WorkManager/periodic check, release-difference store, notification channel, opt-in controls, or notification permission flow found. |
| Authorized music downloads | Missing | No download manager, provider-specific licensed download adapter, task queue, storage controls, or download verification found. |
| Localization EN/FA/AR | Implemented (resources), layout verification required | Locale resources and locale config exist. Need systematic parity, RTL, mixed text, font-scale and screenshot verification. |
| Accessibility | Partial / needs audit | Some controls expose semantics; full TalkBack, focus order, contrast and scalable typography audit is outstanding. |
| Android Auto | Declared / needs verification | Automotive metadata and MediaLibraryService exist. Test browse/play flows on compatible head unit/emulator. |
| Cast / Chromecast | Missing | No cast integration found. |
| Smart playlist / Auto DJ | Missing | No rule-based playlist engine or Auto DJ found. |
| Audio format coverage | Partial / needs verification | Media3 decoder availability varies by Android/device; tag editor supports a separate declared list. Do not promise universal codec support. |

### 2.2 Confirmed design defects to address

- MainActivity library top bar is visually oversized and contains an always-visible full-width search field.
- Library content adds another large heading/subtitle and track-count panel below the top bar, consuming additional vertical space.
- Destination header repeats NIGHT MELODY PRO branding and uses a 64dp bar even when a compact title and back affordance would suffice.
- Bottom player area contains a large control row plus a second seek/control row before the navigation bar.
- ResponsiveSettingsScreen on narrow layouts puts SettingsOptions and AudioTuningScreen into separate weighted vertical regions. Each region can become too short; the audio screen itself also scrolls, producing a cramped nested-scroll experience.
- PlaylistsScreen has its own title/header and content; it should use a common compact destination scaffold rather than inventing separate header behavior.
- Several feature destinations are represented by selectedTab/detail flags rather than a consistent navigation/back-stack model. Audit nested detail and Back behavior before adding more destinations.

## 3. Target information architecture

### Primary navigation
Use a compact, consistent bottom navigation with a restrained number of primary destinations:
- Home
- Library
- Discover (online; clearly distinguish local catalogue from online catalogue)
- Playlists
- Settings

Queue and Now Playing are reachable from the compact mini-player and player actions, not additional crowded bottom tabs.

### Destination structure
- **Home:** scrollable sections; recently played, recently added, favorites, continue listening, saved mixes, followed artists' new releases (when online data is available).
- **Library:** tracks, albums, artists, folders, genres, years, composers, history, most played.
- **Search:** opened by tapping the small magnifying-glass icon; search tracks, albums, artists, playlists and available online catalogue separately.
- **Album detail:** cover, album metadata, artist, year, track list, play/shuffle/add-to-queue, edit tags/art.
- **Artist detail:** image, metadata, local albums/tracks, followed state, verified online releases.
- **Now Playing:** immersive artwork-led screen, progress, transport, queue, lyrics, audio output and contextual actions.
- **Queue:** active queue, reorder, remove, play next, save/restore named queue.
- **Playlists:** local and smart playlists, import/export, artwork and batch actions.
- **Lyrics:** embedded/LRC/authorized provider source, sync controls and typography.
- **Equalizer & Audio:** dedicated full-height scrollable destination with device capability status and saved profiles.
- **Downloads:** active, queued, completed, failed; source and license details; storage and Wi-Fi rules.
- **Artist Following / Discover:** follow/unfollow, release feed, check status, notifications and source links.
- **Settings:** category directory; each category opens a dedicated page.

### Settings categories
1. Appearance and themes
2. Home layout
3. Navigation and header
4. Library scan and filters
5. Playback and queue
6. Audio effects and output
7. Artwork and metadata
8. Lyrics
9. Downloads and network
10. Artist following and notifications
11. Language and accessibility
12. Backup and restore
13. Privacy and permissions
14. About and diagnostics

## 4. Online discovery and download architecture

### Allowed sources
- Use documented public catalogue APIs for metadata and store links.
- Audio downloads are allowed only when the provider exposes an explicit authorized download endpoint or the content is otherwise licensed for download.
- A catalogue search result or store listing is not proof that the audio file itself may be downloaded.
- Do not scrape web pages, bypass DRM, extract streaming URLs, or download from services whose terms do not authorize it.

### Required components
1. `MusicCatalogProvider`: provider-neutral metadata contract (search artist, releases, artwork URLs, attribution, canonical store URL, release date, territory).
2. Provider adapters: start with the existing iTunes Search metadata integration; add further sources only after reviewing their current terms, API limits and attribution requirements.
3. `FollowedArtistStore`: explicit artist identity and stable provider ID, not merely artists inferred from favorite tracks.
4. `ReleaseSyncWorker`: opt-in periodic WorkManager job with network constraints, backoff, rate limits and last-success timestamp.
5. `ReleaseDiffStore`: deduplicate releases using provider ID plus track/album identity and release date; distinguish genuinely new releases from catalogue backfill.
6. `ReleaseNotificationManager`: notification channel, runtime permission handling where required, per-artist controls, quiet hours and deep links to the release/provider.
7. `AuthorizedDownloadProvider`: provider-specific licensed download capability. If a provider has no permitted audio download, show its official store/listening link instead.
8. `DownloadManager`: persistent task state, pause/resume where supported, retry, checksum/size validation, storage selection, Wi-Fi-only option, duplicate detection, cancellation and cleanup.
9. Clear source attribution and license/availability messaging in release and download details.

### Online acceptance criteria
- User can explicitly follow/unfollow an artist.
- Background checks are opt-in, respect Android background limits and network settings, and do not run continuously.
- A new release notification is sent only after a release is newly observed and deduplicated.
- Every release has a provider/source link and release metadata.
- A download action appears only when the source explicitly authorizes audio download.
- No fake progress, placeholder success, scraping, DRM circumvention or silent download.
- App remains fully functional offline; online failures are non-fatal and actionable.

## 5. Execution roadmap and acceptance criteria

### Phase A — UX foundation and visual correction (highest priority)
- Replace oversized top bar with compact title + small search icon.
- Search field opens on demand in its own search state/destination.
- Create a shared destination scaffold: compact top app bar, scrollable content, consistent insets and back behavior.
- Redesign bottom navigation and mini-player to reduce vertical occupation.
- Make Home vertically scrollable and section-based.
- Give every major section a dedicated destination.
- Split Settings into category directory and independent category pages.
- Fix responsive layouts and text overflow for 320dp-wide screens and large font scales.
- Add screenshot/Compose UI tests for top bar, Home, Settings, Equalizer, Album detail and Now Playing in FA/AR/EN.

**Acceptance:** no clipped text or controls at 320dp width; headers remain at the top; search is icon-only until opened; each primary settings category opens a separate screen; content scrolls without fixed-height clipping; Back returns to the expected prior destination.

### Phase B — Artwork and library correctness
- Define artwork source priority: user override > embedded artwork when safely extracted > MediaStore album art > authorized online provider > deterministic placeholder.
- Implement embedded tag artwork extraction without blocking the main thread.
- Add provider-backed artwork lookup only with correct artist/album matching, caching, attribution and stale-cache handling.
- Add image size bounds, decode sampling, memory/disk cache and cancellation.
- Provide artist images and album detail pages.
- Re-scan/refresh artwork after tag edits and manual override changes.

**Acceptance:** test files with embedded artwork, MediaStore artwork, no artwork, malformed artwork, duplicate album titles across artists, revoked URI permission and network-offline behavior. No artwork is silently assigned to the wrong album/artist.

### Phase C — Playback and audio engineering
- Audit audio effects session lifecycle and actual equalizer band mapping.
- Add a real crossfade coordinator and dual-player overlap only after policy tests for pause, seek, skip, queue edit, repeat/shuffle, errors, focus changes and service destruction.
- Keep gapless playback separate from crossfade.
- Add audio profiles per output/device only when Android routing information supports stable identification.
- Add device capability reporting and gracefully disable unsupported effects.
- Verify ReplayGain transitions, positive gain limiting, clipping policy and effect release.
- Test visualizer permission denial and service reconnection.

**Acceptance:** no overlapping stale tracks after skip/pause; no player leak; correct media-session metadata and notification after transition; no unbounded gain; unsupported effects fail gracefully.

### Phase D — Lyrics, playlists, metadata and backup
- Expand smart playlist rules (artist, genre, year, rating, play count, recently added, duration).
- Add M3U/M3U8 import/export with URI validation.
- Improve tag editor tests for supported formats, preservation of unedited fields, write failure and rollback limitations.
- Add authorized lyrics provider integration only after source/license review; retain embedded and LRC support.
- Harden backup versioning and corrupt-file handling.

### Phase E — Artist following, releases and authorized downloads
- Introduce explicit followed-artist identities and provider adapter interface.
- Upgrade current manual iTunes lookup into a provider-backed discovery page; do not label it automatic until WorkManager and notification flow exist.
- Add opt-in periodic release sync, deduplication, notification settings and deep links.
- Add downloads only for providers with authorized downloadable assets; otherwise provide official store/listening links.
- Build persistent download task UI and storage/network preferences.

### Phase F — Quality, performance and release
- Unit tests for pure policies and repositories.
- Compose UI/screenshot tests for all primary destinations and all locales.
- Accessibility audit (TalkBack, touch target, semantics, contrast, large font).
- Device matrix: Android API 26 minimum, current Android, small phone, large phone/tablet, at least one device with restricted audio effects.
- Playback matrix: permission grant/revoke, missing file, unsupported file, headset connect/disconnect, Bluetooth route, phone call/audio focus, background, process recreation, queue restore and notification controls.
- Measure library scan time, scroll jank, image memory and cold start.
- CI: compile, unit tests, lint, APK build, checksum and artifact upload.
- Physical-device validation is a separate release gate; CI alone is not sufficient.

## 6. Existing automated baseline

At the time of this audit, GitHub Actions run **50876328162** for baseline commit `aeef4635d3b9afe396280af4bf104953e55a3d7f` completed successfully. Its steps succeeded:
- Kotlin compilation
- JVM regression tests
- Android Lint
- Debug APK build
- APK checksum verification
- Artifact upload

This confirms the automated pipeline for that commit, not that all product requirements are implemented or that the APK has passed physical-device testing.

## 7. First implementation batch

Proceed in this order; do not combine unrelated risky changes:
1. Add a compact shared top-app-bar and destination scaffold.
2. Change main search to a magnifying-glass action that opens a dedicated search field/screen.
3. Simplify the bottom mini-player and navigation bar.
4. Replace the phone Settings/AudioTuning split with a settings category directory and dedicated scrollable subpages.
5. Add navigation and Compose UI regression tests for header, scrolling, settings and back-stack behavior.
6. Run CI and inspect screenshot/test evidence before artwork or online feature expansion.

## 8. Product integrity rules

- Keep a clear distinction between implemented, partially implemented, planned, and device-verified.
- Do not mark a feature complete because a button or placeholder screen exists.
- Do not invent catalogue coverage, artist release detection, download permissions, artwork matches, or device audio support.
- Do not ship a release APK or merge the draft PR solely because CI passes.
- Preserve local-first operation, user consent, source attribution and privacy.
- Keep this document updated as implementation and verification evidence changes.
