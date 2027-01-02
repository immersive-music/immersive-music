# Immersive Music 6.7.133

**English** · [简体中文](README.zh-CN.md)

Immersive Music is a native Android arm64 music player mod for LeviLauncher / Minecraft Bedrock. The UI is built with native Android Views (the "Night Flight Radio" layout; no HTML/WebView), and the C++ host, Java backend and UI sources are all included in this repository. The mod installer downloads nothing at runtime.

> 💬 **Official QQ Group: 534396761** — Come join us to chat about music, share feedback, and get the latest updates!
> 📺 Feature demo video: [watch on Bilibili](https://www.bilibili.com/video/BV1CtUJzvEBh/)
> Feedback / bug reports: feel free to join our QQ group or open a [GitHub Issue](https://github.com/immersive-music/immersive-music/issues/new/choose).

> **Verification status (read this first)**
> - Maintainer-confirmed on device (Minecraft_1.26.71.1, final release build **6.7.57**):
>   - **Spotify / YouTube Music playback** (VISIONOS streaming from the original `www.youtube.com` player endpoint with full-file download; the intermediate 6.7.55 endpoint change that caused HTTP 403 is reverted).
>   - **Skip-failed-track behavior**: when a track fails to resolve, download, or decode, playback automatically advances to the next track instead of rolling back to the previous one.
>   - **Full metadata sync on track change**: title, artist, cover, lyrics and source tag switch together with the audio (no more "new audio, old title/cover" or overlap with the previous track).
>   - **3D world lyrics rendering fix (6.7.57)**: fixed the frequent corruption where 3D lyric characters turned into broken horizontal bars / semi-transparent ghosting, on the maintainer's chosen 3D lyric scheme.
> - Earlier features verified in 6.7.53 and kept unchanged: cover loading, panel visibility gating, today-list accumulation / auto-extension / highlight, all source lists rendering normally after reverting 6.7.51/6.7.52 viewport clipping, and 6.7.48 Spotify strict track matching.
> - **【Partially device-verified】Per-source "Favorite target" playlists & heart state**: custom Kugou (`listid=3`) and custom Spotify playlist writes + read-back are confirmed in logs, as is YouTube's default liked playlist (`VLLM`). Custom-target end-to-end writes for QQ Music, NetEase, other Kugou lists and custom YouTube Music playlists have **not** received explicit on-device confirmation.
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
- Track-change atomicity (6.7.56/6.7.57): switching tracks immediately stops and releases the previous `MediaPlayer`, and title / artist / cover / lyrics / source label are updated together via `syncNowTrackUi()` (bound to `sPlaySrc + sPlayId`, not just `sIndex`, so changing lists cannot pair old audio with new labels or vice versa). Stale `onPrepared` callbacks (`seq != sPlaySeq`) release their player immediately.
- Failed-track auto-advance (`failPlayNext`): resolve / download failure, `MediaPlayer` `onError`, or prepare exception releases the broken player and calls `next(true)` (temporarily bypassing repeat-one so a bad track cannot loop forever on itself). Consecutive auto-failures are capped at one full queue pass (`sFailStreak`); hitting the cap stops auto-skipping with a toast. Manual track selection, manual "next", or any successful playback resets `sFailStreak`.
- Stream download safety (6.7.54/6.7.56): downloads are serialized per cache key (`sStreamDlLocks`) and written to a unique `.<nanoTime>.part` file before atomic rename (foreground playback and precache never overwrite the same `.part`); `sYtUrlMeta` binds each stream URL to its own User-Agent and full-download flag so concurrent `ytStream` calls cannot clobber global headers; precache uses a single-flight `sPrecacheRunning` guard."
- Persistent playback queue (`queue.txt`, Q3 format, backward-compatible with Q1/Q2): stores source, current track and position; restored after restart and resumes at the previous position.
- Playlist sheet: shows the current queue with the playing row highlighted; named queues support create / rename / delete / adding tracks.
- Previous / next: "previous" restarts the current track after 3 seconds, otherwise goes to the previous track.
- Local music: asynchronous scan (`/Music`, `/Download`, custom SAF folders), storage permission prompt, ID3v2 tag reading (title / artist / lyrics), local folder management page.
- Pre-cache next tracks (0–10, default 2, 0 = off); continue playing outside the world / auto-play in world.
- Artwork: in-memory cache + local file cache (`covers/`, MD5-named); cover URL back-lookup when missing; toggleable (Settings → Playback → "Show album cover", off shows the initial letter).

## Lyrics

- 2D lyrics page: full / word-by-word lyrics, translation and romanization toggles; plain-text and untimed lyric handling; tolerant LRC parsing.
- 3D world lyrics: rendered in-world (per-pixel coverage geometry, glow / through-wall / follow / ground / pop & exit presets); fonts: bundled LXGW WenKai / system / imported; adaptive resolution; selectable 3D lyric schemes. **6.7.57**: glyph pixel-run quads are always submitted in full (`stride = 1`) instead of dropping every Nth horizontal bar when `totalRuns` exceeds `kQuadBudget`, fixing intermittent broken-bar / ghosted text.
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
- **6.7.42–6.7.48**: favorite-position pure-local persistence (never auto-reverts on write failure), favorite heart rule A aligned to the target playlist, strict Spotify→YouTube matching with cover/mismatch protection, rollback of chunked YouTube downloads to single `Range: bytes=0-` GET.
- **6.7.54–6.7.56 (intermediate test builds)**: per-URL stream UA metadata, serialized `.part` downloads, single-flight precache, stricter cross-language artist check against cover-version substitution, no overwriting Spotify official covers with `ytimg` thumbnails; intermediate 6.7.55 download-layer experiments (`music.youtube.com` endpoint for VISIONOS and `TOO_BIG` IOException retry) caused HTTP 403 and were **fully reverted** in 6.7.56. Intermediate rollback-on-failure (`parkCurrentPlayer` rollback) was replaced by `failPlayNext` in 6.7.56.
- **6.7.57**: fixed 3D world lyrics intermittently turning into broken horizontal bars by removing quad-budget stride decimation (`WorldMesh.cpp`); synced `SELFTEST` log version to 6.7.57.

## Release comparison: v6.7.53 -> v6.7.57 (for the dev team)

> Scope: this section compares **only the previous formal GitHub release `v6.7.53`** with formal release `6.7.57` (final net diff). Intermediate test iterations 6.7.54, 6.7.55 and 6.7.56 are **not** counted as separate release increments. Where an intermediate experiment was added and later reverted, it is noted under "Removed / reverted" with net diff = 0.

### Files changed
- **4 source/config files changed relative to `v6.7.53`:**
  - `src/java/com/immersive/rewrite/Backend.java`
  - `src/WorldMesh.cpp`
  - `mod/manifest.json` (`"version": "6.7.57"`)
  - `package.sh` (`VERSION=6.7.57`)
  - Version log string in `Backend.selfTest()` is synced: `"SELFTEST 6.7.57 start"`.
- **Unchanged (byte-for-byte or same class content) relative to `v6.7.53`:**
  - All UI sources under `ui_shell/` and `assets/ui.dex` (`409,676` B, md5 `11d70c41bde362dff6e73943b5c00612`, sha256 `d7f0616494f556e3dc29b3e687190b7adacf65efa369d2046335e47b2a2e38b1`) are unchanged — `ComponentFactory.java` list drawing and `pushList` mechanism are untouched.
  - `deps/ui-classes.jar` has identical `.class` entries inside (only zip timestamps differed locally; the repo's original file is kept).
  - `src/FontPick.cpp`, `src/JavaBridge.cpp`, `src/host.cpp`, `build.sh`, `MusicHttp.java`, `AccountStore.java`, `World.java` are unchanged.
- **Refreshed binary outputs in the `.levipack` release asset** (`dist/` is gitignored):
  - `libmusicmod.so`: 629,536 B, md5 `e9efd3ce44d10b9e953c3267dbefb066` (rebuilt from `src/WorldMesh.cpp` with NDK r27c clang 18 + libc++_static 19).
  - `classes.dex`: 443,896 B, md5 `1423b7072fe7ff08be8807950c967bf8`.
  - `mod/manifest.json`: 954 B, md5 `bdd3bb9e622fdb681920eae01a10ec11`.
  - `沉浸播放-6.7.57.levipack`: 13,573,073 B, md5 `3b080a55ef45dbf4a868a5f41d17cca4`, sha256 `2e87b1985da7c1fef704767f79e066c3b99a56ba30296a747bb902f5b6120fb1`.

### 1. Added

1. **Failed-track auto-advance (`failPlayNext(int seq, String why)`)**: replaces passive stop / toast on playback failure. Runs on the main thread guarded by `seq == sPlaySeq` and `sRollbackGuard`, bumps `sPlaySeq` to invalidate pending callbacks, releases the failed `sPlayer` and any `sParkedPlayer`, increments `sFailStreak`, and invokes `next(true)` (temporarily switching repeat-one `sPlayMode == 2` to sequential during the jump). If `T` is empty or `sFailStreak > max(1, T.size())`, it resets `sFailStreak` and stops with a toast (`多首播放失败，已停止自动切歌`) instead of looping forever. Emits a `playFailNext` record in `data/fav.log` and shows `这首歌播放失败，已自动下一首` when the skip actually advances.
2. **Per-URL YouTube stream metadata (`sYtUrlMeta`)**: maps stream URL -> `"<fullOk>|<ua>"` so `ytHttpBytesOnce` sends the exact `User-Agent` and `Range` (`bytes=0-` vs `bytes=0-1048575`) belonging to that URL's client, instead of racing on global `sLastYtUa` / `sLastYtPotUsed` during concurrent foreground + precache `ytStream` calls.
3. **Per-cache-key download serialization (`sStreamDlLocks`) & unique temp files**: concurrent downloads for the same cache key serialize on an interned lock, re-check the existing `.m4a` inside the lock, write to `.<nanoTime>.part`, verify length and `renameTo` atomically, and clean up `.part` in `finally`.
4. **Single-flight precache guard (`sPrecacheRunning`)**: `precacheNextAsync` skips starting a new precache thread while a previous batch is still downloading.
5. **Now-playing identity fields (`sNowTitle` / `sNowArtist`, `locateTitleOf`, `locateArtistOf`, `syncNowTrackUi()`)**: `applyState()` now derives title/artist from `sNowTitle`/`sNowArtist` (looked up by matching `id` or `"x"+src+":"+id` in `P` and `DP`, with fallback) instead of blindly indexing `T[sIndex]`/`A[sIndex]`.
6. **Visitor-data web fallback (`ytVisitor()`)**: if the music search response did not yield `visitorData`, fetches a YouTube embed page HTML and extracts `"VISITOR_DATA"` so VISIONOS URLs get valid visitor headers.
7. **Artist-mismatch hard rejection in Spotify→YouTube matching (`spPickYtMatch`)**: after picking the best candidate, if `artistMatch` fails against both the Spotify artist and `nativeA` (NetEase cross-check artist), throws (`spMatch REJECT artist mismatch`) rather than playing a cover version. `artistMatch` strips trailing `- Topic` from YouTube channel names.

### 2. Changed

1. **Track switching (`playSourceTrack` and `playLocalTrack`)**: both now call `parkCurrentPlayer()` + `releaseParkedPlayer()` immediately to cut off the previous track's audio during download/prepare, set `sNowTitle`/`sNowArtist`, and call `syncNowTrackUi()` (updates source code, clears and reloads cover, reloads lyrics, refreshes controls and `applyState()` without re-pushing the list). `parkCurrentPlayer`/`releaseParkedPlayer` are retained for clean release; there is **no** rollback to the parked track on failure.
2. **Remote & local `MediaPlayer` callbacks (`playRemotePrepared` — replacing the old `playRemote` — and `playLocalTrack`)**: `seq` is captured at method entry; `onPrepared` checks `seq == sPlaySeq && p == sPlayer` and immediately releases stale players, otherwise releases parked player, applies volume, starts playback, resets `sFailStreak = 0`, and pushes `UiShell.setTrackSource(code(sPlaySrc))`. `onError` and `prepare` exceptions call `failPlayNext` instead of only showing a toast.
3. **Spotify (`src == 5`) stream acquisition**: calls `spPickYtMatch` once per play request, then retries up to 3 times with `ytDownloadStream(ytStream(m.vid), "spv2_" + id + "_" + m.vid)` (fresh `ytStream` URL on each retry, sharing the same cache key as precache). Resolve/download failures are logged to `fav.log` (`playSourceTrack FAIL`, `spAudio attempt ...`) and routed to `failPlayNext`.
4. **Cross-language candidate scoring in `spPickYtMatch`**: when artist names do not match, `durDiff <= 8s` changes from `+65` to `-20` and `durDiff <= 15s` from `+20` to `-60`, so cross-language originals must be confirmed via `nativeA` rather than passing on duration proximity alone.
5. **Manual user actions reset failure streak**: `playDisplay`, manual `next`, and `queue.select` (queue view) reset `sFailStreak = 0`; `stopPlayerOnly()` also resets `sFailStreak`, clears `sNowTitle`/`sNowArtist`, clears cover and releases any parked player.

### 3. Removed / Reverted (net diff vs v6.7.53)

- **Intermediate VISIONOS endpoint change (6.7.55) reverted**: `ytStream` `apiBase` for `VISIONOS` is back to `https://www.youtube.com` (`WEB_REMIX` still uses `https://music.youtube.com`). Intermediate testing proved `music.youtube.com`-issued VISIONOS URLs returned HTTP 403 for full downloads, whereas `www.youtube.com` URLs download full files cleanly.
- **Intermediate `TOO_BIG` exception type change (6.7.55) reverted**: over-limit responses throw plain `Exception("TOO_BIG ...")` again, matching the original retry semantics instead of entering `ytHttpBytes` `IOException` backoff retries.
- **Intermediate rollback-on-failure design (6.7.55) removed**: `rollbackFailedPlay` and restoring the previous song's audio/position on failure do not exist in 6.7.57; playback failure now always advances (`failPlayNext`).
- **YouTube thumbnail overwriting Spotify cover removed**: `spPickYtMatch` no longer calls `rememberCover(5, spId, "https://i.ytimg.com/...")`, and `rememberCover` ignores `ytimg.com` URLs for Spotify when a non-`ytimg` official cover URL is already known.
- **No feature, setting, cache file or music source removed.** `ComponentFactory.java` and list rendering are unchanged.

### 4. Fixed

1. **3D world lyrics intermittently turning into broken horizontal bars / ghosting (`WorldMesh.cpp`)**: previously `drawRuns` and the main 16-band text pass computed `stride = ceil(totalRuns / kQuadBudget)` (`kQuadBudget = 2400 * panelRaster / 34`) and skipped every run where `emitIdx % stride != 0`. At raster 66 `kQuadBudget` is ~4,658; a normal merged sentence easily exceeds it, so full horizontal strokes were dropped in fixed modulo patterns, producing isolated 3px-tall bars and missing character parts. Sentences with fewer merged runs rendered sharply, explaining why the corruption appeared and disappeared seemingly at random. **Fix**: `stride` is hardcoded to `1` in both places (with comments); all merged horizontal runs are submitted every frame. User's selected 3D scheme and glow settings are unchanged.
2. **Spotify "completely unplayable / HTTP 403" regression**: root cause was the 6.7.55 `apiBase` switch for VISIONOS plus `TOO_BIG` retry change. Verified by direct download tests before release: VISIONOS streams from `www.youtube.com` with `X-Goog-Visitor-Id` and `Range: bytes=0-` downloaded 4,939,666 B and 4,915,377 B files completely in ~5s (HTTP 206, exact `contentLength`). Confirmed working by maintainer on device.
3. **Track switching only changing audio without updating title/cover/lyrics (or vice versa)**: fixed by immediate stop of old player + unified `syncNowTrackUi()` and id-based `locateTitleOf`/`locateArtistOf` lookup + stale `seq` guard in `onPrepared`. Confirmed by maintainer on device.
4. **Failed track getting stuck on error toast or bouncing back to the previous song**: replaced by bounded `failPlayNext` auto-advance. Confirmed by maintainer on device.
5. **Spotify official album cover drifting to YouTube thumbnails / changing on repeated plays**: blocked `ytimg` overwrites in `spPickYtMatch` and `rememberCover`.
6. **Cross-language cover songs substituting for the original**: fixed by penalizing artist-mismatch duration-only scores and hard-rejecting artist mismatches (e.g., cover version of "海阔天空" no longer replaces Beyond's original).

### 5. Verification status & known limits for this release

- **Verified on device by the maintainer (6.7.57)**:
  - Spotify and overall playback restored (maintainer: "其他都好了" / confirmed working on 6.7.56; 6.7.57 keeps the exact same playback Java logic).
  - Failed-track auto-advance and track-change title/artist/cover/lyrics sync working on 6.7.56 (6.7.57 keeps the same code).
  - 3D lyric broken-bar / blur issue fixed in 6.7.57 (maintainer confirmed "可以了").
- **Final 6.7.57 build note**: relative to the binary the maintainer tested for 3D lyrics, the release build only updates the `SELFTEST` log version string in `Backend.java` (6.7.56 -> 6.7.57); `libmusicmod.so` is byte-identical. All 9 instances were updated and verified by file md5 read-back.
- **Deployment verification**: `classes.dex`, `ui.dex`, `libmusicmod.so` and `manifest.json` inside `.levipack` were compared byte-for-byte with `dist/` and verified via md5 across all 9 deployed instances.
- **Still unverified (unchanged from 6.7.53)**: gamepad input (no hardware), midnight 0:00 auto full-refresh (no overnight test), and custom favorite-target playlist writes on QQ / NetEase / custom YT Music playlists.

## Known limitations and unverified items

- **Gamepad input: NOT device-verified** (no gamepad hardware).
- **Midnight full refresh: NOT specifically verified** (implemented, no overnight test).
- Spotify: audio is proxied through strict-matched YouTube Music tracks (account/region/YouTube availability and rate limits apply). If a track cannot be matched or downloaded within 3 retries, playback skips to the next track automatically.
- YouTube Music: uses VISIONOS client streaming; upstream changes may break playback; plain-text lyrics have no 3D lyric rendering.
- Kugou personal FM / Kugou favorites rely on undocumented APIs and may break when upstream changes.
- Local music only scans on-device folders; no cloud sync.
- Very large playlist paging (2000-track limits from 6.7.1/6.7.2) was only checked by self-test track counts, not full on-device regression.

## License

Released under the **GNU General Public License v3.0 (GPL-3.0)**; full text in `COPYING`. Third-party contents (OFL font, SPDX-marked files, `deps/` dependencies) follow their own licenses; see `LICENSE-STATUS.md`.
