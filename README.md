# Immersive Music 6.7.53

**English** · [简体中文](README.zh-CN.md)

Immersive Music is a native Android arm64 music player mod for LeviLauncher / Minecraft Bedrock. The UI is built with native Android Views (the "Night Flight Radio" layout; no HTML/WebView), and the C++ host, Java backend and UI sources are all included in this repository. The mod installer downloads nothing at runtime.

> 💬 **Official QQ Group: 534396761** — Come join us to chat about music, share feedback, and get the latest updates!
> 📺 Feature demo video: [watch on Bilibili](https://www.bilibili.com/video/BV1CtUJzvEBh/)
> Feedback / bug reports: feel free to join our QQ group or open a [GitHub Issue](https://github.com/immersive-music/immersive-music/issues/new/choose).

> **Verification status (read this first)**
> - The 6.7.39 → 6.7.41 fixes (cover loading, panel visibility gating, today list accumulation / auto-extension / highlighting), plus the 6.7.48 **Spotify track matching + original-artist audio playback + lyric alignment**, have been verified on a real device (Minecraft_1.26.71.1) by the maintainer.
> - In 6.7.53, after reverting the list viewport clipping from 6.7.51/6.7.52, **all source lists render normally again** (confirmed by the maintainer). Most other 6.7.53 UI fixes are built and deployed but have **not** yet received item-by-item on-device confirmation; see section 5 of the release comparison below.
> - **【Partially device-verified】Per-source "Favorite target" playlists & heart state**: writing + read-back confirmation to a custom Kugou playlist (`listid=3`) and a custom Spotify playlist (`1xgROZ9HhGfnwjEt91omlo`) is confirmed in logs, as is YouTube's default liked playlist (`VLLM`). End-to-end custom-target writes for QQ Music, NetEase, other Kugou lists and custom YouTube Music playlists are implemented but have **not** yet received explicit on-device confirmation from the maintainer.
> - **Gamepad input is NOT device-verified yet** (no gamepad available for testing).
> - **Midnight (0:00) full-refresh is NOT specifically verified yet** (code implemented, no overnight test performed).
> - Third-party APIs (Spotify, YouTube Music, Kugou) may change at any time; see "Known limitations" at the end.

---

## Audio sources

| Index | Source | Login | Notes |
|---|---|---|---|
| 0 | Kugou Concept | QR / web login | 4 personal-FM tabs (Liked / Explore / Niche / Radio) |
| 1 | Kugou Music | QR login | Daily / For-you / Hot chart tabs |
| 2 | NetEase Cloud Music | Web login | Daily / For-you / Hot chart tabs |
| 3 | Local music | None | `/Music`, `/Download` + SAF folders |
| 4 | QQ Music | Web login | Daily / For-you / Hot chart tabs |
| 5 | Spotify | In-app WebView (Google account) | Search / recs / favorites / playback (pathfinder GraphQL) |
| 6 | YouTube Music | In-app WebView (Google account) | Search / recs / favorites / playback (VISIONOS client, no PO token) |

- Account management: login / re-login / logout / profile refresh; Kugou Concept daily check-in (24h VIP); cookie expiry is shown only with explicit server evidence, otherwise "expiry unavailable".
- Account backup: plain-text JSON import/export (per-source preview, selection, overwrite; only validated logged-in fields are exported); diagnostic log zip export (known credential strings are replaced with ***, but response fragments may still be present — do not share publicly).
- Switching sources never interrupts playback or the current queue.

## Recommendation tabs and the "today list" (6.7.x focus)

- Fixed recommendation sub-tabs:
  - Kugou Concept: **Liked / Explore / Niche / Radio** (4 personal-FM stations)
  - Other online sources: **Daily / For You / Hot chart**
- A "**More**" button on the left of the tab bar lists that source's recommended playlists (with description subtitles). Picking one pins it as the first tab. Each source keeps at most one pinned playlist (new replaces old); **tapping any fixed tab immediately closes the pinned tab**; the pin is also cleared on a cross-day full refresh.
- **Today-list accumulation (stored per source + tab identity)**:
  - New songs fetched by any refresh during the same day (tab switch, source switch, re-entry, auto-extension at the bottom of the queue) are de-duplicated by locator, **appended after existing songs**, and written immediately to `todaylist_<source>_<key>.txt` (with cover URLs).
  - After restarting the game: you stay on the same source, main page and sub-tab you left; if the currently playing track is in the displayed today list, it is highlighted and scrolled into view automatically.
  - A failed refresh **never clears** the locally stored today list; the list skeleton is only shown when no local list exists.
  - Background recommendation requests never overwrite the screen while you are on Search / Favorites / My pages.
- **Auto-extension**: when a recommendation queue ends (sequential / list loop), the next batch is fetched (with a "For You" fallback), appended to the playback queue and continues playing; **these newly fetched tracks are also written into the today list**, so the queue and the visible list always match and the playing song can be located after a restart.
- **Cross-day full refresh**: after midnight the day cache and pin are cleared and a fresh list for the new day is fetched; recommendation-derived playback queues expire across days (non-recommendation sources such as search / manual playlists / local are not date-expired).

## Playback and queue

- Play modes: sequential / shuffle / repeat one / repeat all.
- Persistent playback queue (`queue.txt`, Q3 format, backward-compatible with Q1/Q2): stores source, current track and position; restored after restart and resumes at the previous position.
- Playlist sheet: shows the current queue with the playing row highlighted; named queues support create / rename / delete / adding tracks.
- Previous / next: "previous" restarts the current track after 3 seconds, otherwise goes to the previous track.
- Local music: asynchronous scan (`/Music`, `/Download`, custom SAF folders), storage permission prompt, ID3v2 tag reading (title / artist / lyrics), local folder management page.
- Pre-cache next tracks (0–10, default 2, 0 = off); continue playing outside the world / auto-play in world.
- Artwork: in-memory cache + local file cache (`covers/`, MD5-named); cover URL back-lookup when missing; toggleable (Settings → Playback → "Show album cover", off shows the initial letter).

## Lyrics

- 2D lyrics page: full / word-by-word lyrics, translation and romanization toggles; plain-text and untimed lyric handling; tolerant LRC parsing.
- 3D world lyrics: rendered in-world (per-pixel coverage geometry, glow / through-wall / follow / ground / pop & exit presets); fonts: bundled LXGW WenKai / system / imported; adaptive resolution; selectable 3D lyric schemes.
- Lyric priority (Kugou / QQ / NetEase native sources unchanged): NetEase word-by-word (yrc -> enhanced LRC) -> line LRC -> lrclib. **For Spotify (src 5) and YouTube Music (src 6) in 6.7.48**: `lrclibSearchLyric` (LRCLIB `/api/search`; synced lyrics preferred but `plainLyrics` may also be returned) -> `neLyricMatched` (NetEase) -> plain-text `ytLyric` fallback (Spotify uses the **same matched `m.vid`**; plain text has no MT translation). Reference duration is passed only for src 5 (`refDur=0` for src 6, so duration filtering is off for YT lyrics). Plain text is displayed as a static block only (no highlight/auto-scroll in the main lyric page, no 3D lyrics); fake evenly-spaced timestamps are no longer generated.
- Platform translation / romanization toggles; 2D lyric row heights adapt to visible sub-lines.

## UI, panels and floating lyrics

- Native Android View UI (LegacyLayout / ComponentFactory / Canvas drawing) with large / medium / small / capsule (Circle) / minimal panel forms and a track-change capsule notification.
- Draggable panels with saved positions, edge snapping, opacity, palette (Monet / manual / presets), theme color extraction, font size and font selection.
- Left-column main pages: **Search / Discover / Favorites / My**; the main page, source and recommendation sub-tab you were on are restored on next launch (never auto-switching because of the playing track).
- UI gating (6.7.40): with both "continue playing outside the world" and "hide panel on container/pause screen" enabled, **only the Esc pause screen keeps the panel visible**; containers and other screens hide it normally.
- Floating lyrics: draggable, 16–40sp font size, font choices, translation / romanization, position and opacity settings.
- Chinese / English bilingual UI (Settings → Interface → Language).
- Settings are grouped: Interface & panel / Playback / Discover / 3D lyrics / Floating lyrics / Lyrics / Opacity / Local folders / Account management, etc.

## Favorites and "Favorite target" (updated in 6.7.48)

- Account-backed writes with read-after-write confirmation (HTTP 2xx != business success; optimistic UI is rolled back if confirmation fails — success is never faked):
  - Kugou Concept / Kugou Music: numeric `listid` playlist writes & paged track queries (`kgNumericListId` resolves `collection_...` gids to numeric `listid`).
  - NetEase Cloud Music: default "Liked" or a chosen self-created playlist both use `playlist/manipulate/tracks` (`op=add/del` with `__csrf`), and read-back checks the same `pid`.
  - QQ Music: default "Liked" (`dirId=201, tid=0`) uses `IsSongFanByMid`; custom self-created playlists use `music.musicasset.PlaylistDetailWrite` (`AddSonglist`/`DelSonglist` with `dirId`+`tid`+`bFmtUtf8:true`, falling back to the legacy signed channel), and read-back checks the target playlist's track set.
  - Spotify: default target (`collection`) uses pathfinder `addToLibrary`/`removeFromLibrary`; custom playlists use `addToPlaylist`/`removeFromPlaylist`.
  - YouTube Music: default liked (`VLLM`) uses `like/like` and `like/removelike`; chosen editable playlists use `browse/edit_playlist` (`ACTION_ADD_VIDEO` / lookup `setVideoId` then `ACTION_REMOVE_VIDEO`). Only playlists whose cards carry `playlistEditorEndpoint` are listed.
- Candidate rules: fetched live every time the sheet opens, listing only **self-created playlists with write permission** (subscribed/other people's lists filtered out; duplicates against the default target removed). **Index 0 is the single default "Liked" entry** (QQ `201`, Spotify `collection`, YT `VLLM`, NetEase/Kugou real default ids) and its label uses the real server-side playlist name (e.g. YouTube's "赞过的音乐").
- Switching the favorite target takes effect locally **immediately and is persisted** (prefs key `ui_favtarget_<src>`). **It always succeeds locally and never auto-reverts**: if a later track write fails, the optimistic heart is withdrawn and an error is shown, while the selected target is kept.
- Heart Rule A: row hearts, single-track queries, batch `refreshFavSet`, writes and read-backs all target **the exact same playlist**. Switching target immediately clears stale heart caches and the 120s local-guard marks for that source and re-checks the currently playing track against the new target.
- The "Favorites" page (`tab==3`) lists only the user's real playlists; recommended playlists are no longer mixed into it.

## Gamepad (NOT device-verified)

Uses Android standard `KeyEvent` / `MotionEvent`; vendor-agnostic (XInput / DualShock / DualSense / generic Bluetooth):

| Input | Action |
|---|---|
| D-pad / left stick | Move list selection |
| A / center | Confirm / open folder / play |
| B / Back | Back / close current layer |
| X / Y | Previous / next track |
| L1 / R1 | Switch source |
| L2 / R2 | Volume down / up |
| Start | Play / pause |
| Select | Open queue |
| Mode / R3 | Switch recommendation sub-tab |
| Right stick left/right | Seek -/+ 5 seconds |
| Right stick up/down | Volume |
| Left-stick thresholds | enter `0.58`, release `0.32`, repeat `120ms` |

Gamepad selection is UI state, not Android View focus; touch, keyboard, system Back and the search field keep normal behavior.

## Accounts and data

Data directory (since 6.7.41 this is derived from the mod folder passed in by the launcher):

`/storage/emulated/0/Android/media/org.levimc.launcher/minecraft/<version dir>/mods/<mod folder>/data/`

- Accounts/settings are stored locally (never uploaded).
- Today lists: `todaylist_<source>_<key>.txt` (key `t0..t3` or `pin<md5-prefix>`; L3 format with cover URLs; invalidated by date on read).
- Queue: `queue.txt` (Q3 format with source tab identity key `sPlayRecKey` and pin id).
- Logs: `data/` holds `fav.log`, `world_mesh.log`, `world_mesh2.log`; the mod folder holds `sp_login.log` (plus `ui_action.log`, which the current code writes to `/storage/emulated/0/Download/ui_action.log`); cover cache images under `covers/`.
- Diagnostic log export: open **Mine → Accounts → Export diagnostic log zip**; the system file picker saves `沉浸播放-日志.zip` (zips the existing `fav.log`, `world_mesh.log`, `world_mesh2.log`, `sp_login.log`, `ui_action.log`, reading at most 4,000,000 bytes per file, plus `README.txt`); known credential strings are replaced with `***`, but response fragments may still be present — do not share publicly.
- Account export: only validated logged-in fields are exported (plain-text credentials; keep it safe).

## Building

Requires JDK 17, Android SDK `android.jar`, R8/D8 (`d8.jar`), an Android NDK sysroot (only when rebuilding C++), and Python 3 (`gen_icon_paths.py`).

```sh
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export D8_JAR=/path/to/android-sdk/build-tools/36.0.0/lib/d8.jar
export ANDROID_JAR=/path/to/android-sdk/platforms/android-36/android.jar
export SYSROOT=/path/to/ndk/sysroot

sh tools/build_ui_dex.sh   # ui_shell/java -> assets/ui.dex + deps/ui-classes.jar
sh build.sh                # full: UI + Java backend + C++ libmusicmod.so -> dist/
sh package.sh              # -> dist/沉浸播放-<version>.levipack
```

- Keep the version in sync in three places: `package.sh` `VERSION=`, `mod/manifest.json` `"version"`, and `Backend.java` `SELFTEST <ver> start`.
- If an arm64 NDK sysroot is unavailable, rebuild only the Java UI/backend and reuse the existing `dist/libmusicmod.so` (when C++ is unchanged).
- Installer package: `dist/沉浸播放-<version>.levipack` (contains `manifest.json`, `icon.png`, `config/`, `fonts/`, `classes.dex`, `ui.dex`, `libmusicmod.so`).

## Layout

```text
src/host.cpp, JavaBridge.*             C++ host: dex loading, JNI callbacks, activity probing
src/WorldMesh.cpp/.hpp                 3D world lyrics rendering and version signatures
src/FontPick.cpp/.hpp                  3D font selection / fallback
src/java/com/immersive/rewrite/
  Backend.java                         backend: sources/recommendations/today list/playback/lyrics/favorites/accounts
  MusicHttp.java                       shared HTTP helpers
  AccountStore.java                    credential storage
  World.java                           3D native bridge
src/java/org/json/                     org.json compile stubs (provided by Android at runtime)
ui_shell/java/com/immersive/music/ui/  native UI sources (UiShell/LegacyLayout/ComponentFactory ...)
ui_shell/stubs/                        Material compile stubs
mod/manifest.json, mod/icon.png, mod/config/, mod/fonts/   mod metadata and bundled font
assets/ui.dex, deps/ui-classes.jar     generated UI dex / class jar (refreshed by build)
deps/                                  fmt, preloader headers, androidx-webkit.jar
tools/build_ui_dex.sh                  compile UI sources -> assets/ui.dex + deps/ui-classes.jar
tools/gen_icon_paths.py                generate IconPaths.java from icon sources
docs/PUBLIC-ARCHITECTURE.md            public architecture notes
build.sh, package.sh                   build and packaging scripts
```

## What changed in 6.7.x (vs 6.6.4)

- 6.7.0–6.7.10: horizontally scrollable recommendation tabs; "Recommended playlists" tab for all sources; raised track limits (Spotify 2000 / NetEase 1000 / QQ 1000 / Kugou 3000 / YouTube 2000); favorite-target fixes and self-test output; play-mode icon swap and restoring list-loop mode.
- 6.7.11–6.7.26: Kugou Concept 4 personal-FM stations; "More" button for all sources; pinned playlist (one per source, new replaces old, closes when a fixed tab is tapped); scroll-position memory for More expand/collapse.
- 6.7.27–6.7.36: Spotify home fix, Kugou favorite-playlist opening fix, More scroll position, 3D lyric blur fix, account JSON import/export + diagnostic zip export, `CoverArt` memory cache, local folder management page, gamepad support.
- 6.7.37–6.7.38: self-drawn marquee for the pinned tab; fixed pinned/liked cache collision (`recTabKey` identity key); fixed artwork not loading on all sources; added "Show album cover" toggle.
- **6.7.39**: cover loading fix (local cover cache first + Kugou/QQ cover URL back-lookup + atomic file write + today list upgraded to L3 with cover URLs); deployment script now copies `libmusicmod.so`.
- **6.7.40**: panel visibility gating fix — with both "continue outside world" and "hide on container/pause" enabled, only the Esc pause screen keeps the panel; container UI etc. hide normally.
- **6.7.41**: today-list accumulation rewrite (per-source/per-tab identity memory + dedup append + atomic write); auto-extension at the queue end writes into the today list; `queue.txt` upgraded to Q3 with tab identity key, all recommendation queues expire across days; fixed UI re-attach re-running init and overwriting the live queue; fixed background recommendation fetches overwriting Search/Favorites pages; restored 60-second cross-day full refresh; restored last main page/source/sub-tab on launch; auto-highlight & scroll to the playing track when it is in the today list; fixed "More" using Kugou playlists on other sources.

## Release comparison: v6.7.48 -> v6.7.53 (for the dev team)

> Scope: this section compares **only the previous formal GitHub release `v6.7.48`** with formal release `6.7.53` (final net diff), excluding intermediate test iterations 6.7.49–6.7.52. Those intermediate builds had added viewport row clipping to `CanvasList` plus list-push snapshot/locking and single-flight local scanning to mitigate a local-directory ANR; because they caused truncated or blank lists, **all of them were fully reverted in `6.7.53`**. `ComponentFactory.java` is byte-for-byte identical to v6.7.48, and `pushList` / `scanLocal` / `scanLocalTree` are restored to their v6.7.48 implementations.

### Files changed
- **10 source/config files** across backend and UI:
  - `src/java/com/immersive/rewrite/Backend.java`
  - `ui_shell/java/com/immersive/music/ui/`: `UiShell.java`, `UiState.java`, `LegacyLayout.java`, `FormState.java`, `PanelView.java`, `MonetPalette.java`, `Lang.java`
  - Version string synced in 3 places: `mod/manifest.json` (`"version": "6.7.53"`), `package.sh` (`VERSION=6.7.53`), and `Backend.java` `selfTest()` log (`"SELFTEST 6.7.53 start"`).
- **Refreshed build artifacts**: `assets/ui.dex`, `deps/ui-classes.jar` (`dist/classes.dex` and `dist/libmusicmod.so` are bundled into the `.levipack`; `dist/` is gitignored).
- **Unchanged**: all C++ sources and `libmusicmod.so` (still 650,496 B, md5 `bcd31d7617f1490a0fcbb73ce76b65aa`), `ComponentFactory.java` (list drawing identical to 6.7.48), `build.sh`, `ytStream()`/`ytHttpBytes()` download chain, Spotify matching and lyric matching logic.
- Collaborator doc/template changes on `master` (English `README.md` default, Chinese `README.zh-CN.md`, QQ group 534396761, `.github/ISSUE_TEMPLATE/`) are all preserved.

### 1. Added

1. **Adjustable hint/toast opacity**: new "提示不透明度" (hint opacity) slider under Settings -> Opacity (20%–100%, default 95%), applied live to the hint bar and persisted in SharedPreferences `nightdeck_layers` under key `hint` (`UiShell.hintOpacity()` / `hintOpacityChanged()`).
2. **Real default-liked playlist names fetched and persisted per source**: new `Backend.refreshDefaultFavLabelAsync(src)` (30s throttle, background thread) fetches the server's real default playlist name (e.g. YouTube Music's `VLLM` title) and persists it to `ui_def_fav_label_<src>`. `sDefaultFavLabel` now loads from prefs and stays empty until fetched. `UiShell.setFavPosLabel` refreshes automatically when the target is the default playlist.
3. **`UiState.localFolderLabel()` and `ROLE_FAV_POS` binding**: the local-source row now reflects actual added folders (0: "本地目录：点我添加", 1: "本地目录：<name>", N: "本地目录：<first> 等 N 个"), registered as `PanelView.ROLE_FAV_POS` and refreshed in both `FormState.bind` and `LegacyLayout`; non-local sources show "收藏位置：<current target>".
4. **`UiShell.setWorldPresentUi(boolean)`**: `Backend.pollWorldPresence()` now pushes `World.worldPresent()` to the UI every tick to distinguish main-menu from world-enter loading states.

### 2. Changed

1. **Hint z-order and placement**: `UiShell.hint(String)` now attaches the hint `TextView` to the top-level host (`sHost`, last child, `elevation`/`translationZ` = `64dp`, `bringChildToFront` + `bringToFront` on every show) so lyric overlays/sheets cannot cover it. Positioned at the **bottom-left inside the panel** with 10dp inset (`positionHintAtPanelBottomLeft()` using `panelRect()`). Background `0xEE101418`, 8dp corner radius with thin stroke, 11sp white text, visible for 2.6s.
2. **Local directory sheet interaction & lifecycle**:
   - `UiShell` handles `localpage.open` / `localpage.close` locally; `openLocalPage` deduplicates same-state calls (repeated `false` returns immediately) to avoid double panel rebuilds from backend + UI.
   - `local.remove=` optimistically removes the folder from `sState.localFolderNames` and calls `bindState()` immediately; backend then persists and pushes confirmation.
   - `Backend.LocalTreeFragment` adds `dismissSelf()`: removes itself from `FragmentManager` when returning from the SAF picker (selected or cancelled) and when launching the picker throws, preventing an invisible fragment from blocking touches.
   - Backend `localpage.close` also calls `pushLocalFolders()`, and `pushLocalFolders()` is called on init.
3. **Login button labels & target source**: `UiState.loginLabel()` now has explicit branches for all sources (Kugou Concept "扫码登录（酷狗概念）", Kugou "扫码登录（酷狗）", NetEase "登录 网易云音乐", QQ "登录 QQ 音乐", Spotify "登录 Spotify", YouTube Music "登录 YouTube Music", local "本地音乐无需登录"); English entries added in `Lang.java`. Login action is now `login.qr=<sourceIndex>` and `Backend` starts login for that source index instead of always `sSource`. Kugou QR web page title distinguishes "酷狗概念版" vs "酷狗".
4. **World-enter loading page visibility**: `UiShell` tracks `sMenuBase` (set to 1 when `ps==1`, world rendering, or container open; set to 0 when `mn==0`). With both "continue playing outside world" and "hide on container/pause" enabled, the loading screen when entering a world from the main menu (`continueOutsideWorld && !onPauseScreen && sMenuBase == 0`) keeps the UI visible. Other hide rules are unchanged.
5. **Favorite-target label fallback & instant echo**: `UiState.favPosLabel` default/fallback changed from "我喜欢" to the generic "默认喜欢" (replaced by the real server playlist name once fetched). Selecting `favpos.set=` immediately updates `sState.favPosLabel` to the chosen playlist name.

### 3. Removed

- **Hardcoded default-liked playlist names**: removed the hardcoded `"我喜欢"` / `"喜欢的音乐"` initial values in `sDefaultFavLabel` (now shows generic "默认喜欢" until the real server name is fetched and persisted).
- **Intermediate list changes (net diff vs 6.7.48 = 0)**: `CanvasList` visible-row clipping (`getClipBounds` / `ScrollView` viewport math), `Backend.pushList` `sListLock` snapshots, and `scanLocal` single-flight + temp-list replacement introduced in 6.7.51/6.7.52 are all reverted.
- No existing features, cached files, or music sources were removed.

### 4. Fixed

1. **Local folder button stuck on "点我添加" and not refreshing after add/remove**: the label was hardcoded and backend matched `n.startsWith("local.remove=")` after splitting action on `=` (so `n` was `"local.remove"`, never matching). Now the label is built from real folders and refreshed via `bind`, backend checks `"local.remove".equals(n)`, and UI removes optimistically.
2. **Local directory sheet could not be closed / exited**: `LegacyLayout`'s `addSheet` lacked a `"local"` branch (no title bar / close button). Added the `"local"` branch (title "本地目录", close action `localpage.close`), local open/close handling in `UiShell`, and `dismissSelf()` cleanup.
3. **3D lyric color swatch selection ring not moving without reopening, and page jumping to top**: `colorSwatch` had no indexed `tag`, and an initial `substring(6)` on `tag="wcolor:"+idx` extracted `":3"` causing a swallowed `NumberFormatException`. Now each swatch gets `tag="wcolor:"+wci` and `refreshWorldColorSwatches` parses with `substring("wcolor:".length())`. Clicking `world.color=` refreshes swatch strokes in place (selected: `C_ACCENT` 2.4dp stroke; others: null background) and immediately dispatches the action; `setWorld` also refreshes in place when `colorIdx` changes — **no panel rebuild, no scroll-position loss**.
4. **"Favorited" hint covered by 3D lyrics / panel content**: hint view is now on top of the host container `sHost` (see Changed #1).
5. **Startup theme (Monet palette) not applied on cold start (default amber until preset tapped)**: `MonetPalette.init()` loaded `monet_seed` from prefs but never called `recompute()`. Added `recompute()` before `applyToLegacy()`.
6. **Favorite-target label mismatching the actual playlist / duplicate or wrong default entry**: default name is no longer hardcoded; the real server name is fetched in background, persisted, and shared between candidate item 0 and the button label.

### 5. Verification status & known limits for this release

- **Verified on device (maintainer)**:
  - All music-source lists render normally again after reverting the clipping changes (maintainer confirmed "可以了" and approved release).
  - 6.7.48 features (Spotify original-track matching & playback, lyric alignment, core favorite-target flow) remain verified.
- **Implemented and deployed to all 9 instances (file md5 and manifest verified per instance), but NOT individually confirmed on device by the maintainer for each item below**:
  - Actual visual placement of the hint at bottom-left of the panel, non-occlusion by lyrics, and the "hint opacity" slider.
  - Instant refresh of the local-folder button label after SAF add/remove, the local-directory sheet close button, and whether the previous ANR on returning from SAF still occurs (note: intermediate list-clipping / scan-concurrency changes were all reverted; only `openLocalPage` same-state dedup and `dismissSelf()` remain. External MC OpenGL context loss on SAF return still exists and needs on-device observation).
  - 3D color selection ring moving immediately while keeping scroll position.
  - Monet theme auto-applied on cold start, world-enter loading page visibility with both toggles enabled, Kugou Concept QR login entry, and real default-liked playlist names auto-fetched and echoed.
- **Still unverified (unchanged from 6.7.48)**: gamepad input and midnight 0:00 auto full-refresh.

## Known limitations and unverified items

- **Gamepad input: NOT device-verified** (no gamepad hardware).
- **Midnight full refresh: NOT specifically verified** (implemented, no overnight test).
- Spotify: Web Player tokens can hit rate limits (HTTP 429); some features rely on pathfinder GraphQL and account region and may change.
- YouTube Music: uses VISIONOS client streaming; upstream changes may break playback; plain-text lyrics have no 3D lyric rendering.
- Kugou personal FM / Kugou favorites rely on undocumented APIs and may break when upstream changes.
- Local music only scans on-device folders; no cloud sync.
- Very large playlist paging (2000-track limits from 6.7.1/6.7.2) was only checked by self-test track counts, not full on-device regression.

## License

Released under the **GNU General Public License v3.0 (GPL-3.0)**; full text in `COPYING`. Third-party contents (OFL font, SPDX-marked files, `deps/` dependencies) follow their own licenses; see `LICENSE-STATUS.md`.
