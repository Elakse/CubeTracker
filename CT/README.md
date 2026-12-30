# QBo

Formerly CubeTracker: the folder, `Start CubeTracker.cmd` and the saved data keep that name, so nothing you have breaks.

A local speedcubing workspace with an interactive 3D cube, timer, algorithm trainer, solve library, and progress analytics.

See [the look of the app](docs/look.md) for the rules every screen follows, and [2×2 and 4×4 cubes](docs/even-cube-previews.md) for the size selector in the Cube dialog.

## Open it

Double-click **Start CubeTracker.cmd**. It opens [CubeTracker](http://127.0.0.1:4173) and runs the local saver in the background. Node.js 22 or newer is required; it is already available on this computer. Use **Stop CubeTracker.cmd** when you are finished.

1. Create a category with any name you like, or import an existing CSV into a new category from **Settings → Import CSV**.
2. The timer is the home screen. Hold Space until the digits light up, then release. Press any key to stop. Turn on **Start on a single press** in Settings to start on one press instead of a hold. On touch screens, press and hold the timer, then tap to stop. Enter provides an instant-start alternative when the timer is focused. **Settings → Record solves on video** adds per-solve camera recording with camera, resolution, and frame-rate controls.
3. Every attempt saves right away; the category's CSV follows within a few minutes and always when the app stops. An attempt far too short to be real is held until you choose **Keep** or **Discard**. Change a penalty with **OK**, **+2**, or **DNF**. Deleted solves can be restored with **Undo**.

The app also works by opening **CTU.html** directly, with the `assets` folder beside it. In this mode, data initially saves in the browser. Use **Storage details → Connect a folder** in a supported browser to enable automatic CSV writes, or use **Export CSV**. Folder access must be reconnected after reopening. The launcher is the easiest way to get automatic saving beside the HTML.

## Your files

Storage details show where they are, and make and restore backups. **Move data folder.cmd** takes everything to another folder (see `docs/storage.md`).

- Category CSVs use `category-name-unique-id.csv`. Importing preserves the source file and creates a working copy for continued recording. Renaming a category keeps its existing filename.
- Deleting a category removes it from the workspace only; its CSV stays in the folder, so importing that file brings the solves back.
- `library.db` stores the complete library: category types, underlying DNF times, notes, virtual reconstructions and archived virtual history, and the Trainer's alg sets with their per-case times. If this folder is synced by OneDrive it lives in `%LOCALAPPDATA%\QBo` instead; Storage shows where. Ordinary CSV files retain their original four-column format; virtual CSVs append source, reconstruction and underlying-time columns. `.cubetracker.json` is the library as it was before SQLite, no longer used.
- `videos/solve-id.webm` (or `.mp4` when the browser requires it) stores one independent recording per solve. Video bytes never enter the CSV or library JSON. The button on a recording, in its solve, saves a copy with the time and the QBo logo in the picture (`assets/video-export.js`). Deleting a solve or category also removes its recordings after the Undo window. In standalone HTML mode, clips use the browser's dedicated video storage instead.
- `backups/library-<date>.qbo` is the whole library, once a day. Storage → Restore reads it.
- `backups/category-name-unique-id.csv.bak` contains the previous CSV version. Copy it to a `.csv` filename and import it to recover an earlier version.
- `backups/CTU.original.html` is the original website.
- Local browser recovery copies protect pending writes. Failed saves are shown explicitly. Concurrent windows cannot silently overwrite each other's changes; reload and use the recovery CSVs if a conflict is reported.
- Files edited outside the app should be imported again. The workspace metadata is the source used at startup.

The app has no account (one is ready but not connected: `../cloud/README.md`), telemetry, external fonts, or CDN dependencies. The local server listens only on this computer. Keep the entire folder together when moving it.

## CSV format

```csv
Index,Time,Scramble,Date
"3","DNF","R2 U F'","2026-09-06T12:02:00.000Z"
"2","64.50+","F2 D R'","2026-09-06T12:01:00.000Z"
"1","12.34","R U R' U'","2026-09-06T12:00:00.000Z"
```

Exported times are decimal **seconds**. A trailing `+` means the two-second penalty is **already included**. DNFs export as plain `DNF` for compatibility with the original site; underlying DNF timing and notes remain in the workspace metadata. The importer also understands `minutes:seconds`, `DNF(time)`, quoted dates, legacy dates with unquoted commas, and a UTF-8 BOM. Exports retain millisecond precision when an imported time uses it. New timer attempts use centiseconds.

Exports are newest first, matching the original file workflow. The app analyzes solves chronologically. Invalid time rows reject the import with an explanation rather than silently disappearing. Missing dates and unsupported scramble notation are retained with a warning. Appending an import skips exact duplicates on date, time, penalty, and scramble.

## Interface

An icon rail on the left is always there and leaves only while a solve runs; an icon shows its name on hover (`node tests/navigation-rail.cjs`). The category is the title of each screen: click it to switch, make a new one, or go to **3x3 Virtual**, which is always first.

The theme follows your system setting until you choose another in **Settings → Look**.

The timer fills the window and is where the app opens. Between attempts the scramble sits in one line directly above the time, both on the window's centre line, with the 3D cube to their left, the penalty controls below, and every solve in the panel on the right. Click the scramble for a new one, or click the cube to switch between 3D and the flat net. Starting an attempt slides the panel out and fades everything but the time; it all comes back when you stop. With video enabled, the warmed camera begins immediately at inspection start or the initial hold, and its rounded live feed fades onto the stage. Single-press mode begins recording on the initiating release. The camera records video only, without microphone audio.

The solve panel lists times newest first, each coloured by where it stands in its category with a bar for its length; hovering a row swaps the bar for its number and a cross to delete it. It loads more as you scroll with no scrollbar of its own. The four stats sit on the panel itself (best, mean, ao5, ao12; ao5 and ao12 show their PB). Clicking a row opens that solve's details. Averages and the personal best sit above the list.

Dialogs share one look: grouped switches, no Done button where changes save by themselves, and one dropdown style for every selector in the app. See `docs/dialogs-and-controls.md` for the building blocks and how to add a dialog, switch or dropdown.

There is no top bar: the bottom of the rail holds **Cube** (model, size, colours, lighting) and **Settings**, with the sections Look, Timer, Scramble, Video, Data and Guide. Where your solves are saved shows in the Solve library only when something needs attention. Settings carries video capture (480p/720p/1080p and 24/30/60 fps), inspection, single-press starting, the flat-net preview, reward animations on or off, **Manual time input**, CSV import, and storage details. Manual entry is also in the solve library.

## Explore

- **Overview:** the best consecutive 500-solve mean and global ao5 PB always cover the active category, independently of the last-n selector. The best 500 earns a sub-time rank card in one of twelve materials, all of them the same QBo corner piece (an empty mould that fills while you build toward a title, then Clay, Stone, Bronze, Steel, Gold, Ember, Obsidian, Sapphire, Prism, Aurora, Nebula and Eclipse, in that order), and a rusty variant of each reflects current form without removing the title. The piece sways and follows the pointer; see `docs/rewards-and-rank-cards.md`. The three big numbers (global ao5 PB, mean, total solves) share one card. Mean, solve count, and the chart follow the selector. Select a calendar day for its date and solve count.
- **Timer:** keyboard and touch controls, hold-to-start or single-press starting, optional 15-second inspection, the full solve list beside the time, and automatic saving. Click Best for its solve, Mean to remember a global or last-n cutoff, and ao5/ao12 for a split inspector with chronological solves, excluded fastest/slowest entries, and the selected scramble's 3D/2D preview, playback, penalties, and note. On phones, the stats and solve list sit below the timer.
- **Timer motion:** inspection has spoken cues at 8 and 12 seconds, and a circle around the time that runs out in 15 seconds, sending out a ring every second in the last three. +2 begins at 15 seconds; at 17 the attempt saves as DNF. Every moment has its own effect: a single PB breaks through the glass the old record is behind, an average PB settles your real solves on one line, several records at once split into colours, a barrier is a water line you drop below or float back above, each of the twelve titles opens its card and turns its piece into place with a nod to its material, and a title that rusts or recovers changes on its own card. A solve under 2.5 seconds is treated as an accident and never rewarded. The "Title unlocked" popup uses the same material as the rank card it earns. Reward cards land under the OK / +2 / DNF buttons, never over them (the timer slides up if the window is short); only the big moments dim the background. A card stays until the next solve starts, you change or delete that solve, or you click it or press Esc. Scramble moves appear in sequence and the cube grows into place with an overshoot. New attempts interrupt rewards. **Settings → Reward animations** (on by default) or your device's reduced-motion setting turns all effects off and keeps the rank cards still, with the same readable cards. **Guide & shortcuts → Animation studio** previews every reward, title, rusty frame, recovery, inspection and entrance without saving solves.
- **Sub-time titles:** only start at 500 attempts. Use the arithmetic mean of exactly the last 500, with +2 included and any DNF making that window DNF. Every historical window is scanned to recover the best 500 from imports and reloads. Special thresholds are 60, 45, 30, 25, 20, 15, 12, 10, 8, 7, 6 and 5 seconds, with twelve increasing reward levels. Ordinary crossings in both directions use the category's global completed-solve mean to choose intervals: below 20s → 0.5s, below 30s → 1s, below 120s → 5s, below 600s → 20s. Above that, round mean/30 upward on a 1–2–5 scale (20, 50, 100, 200, 500…). Special titles are earned only on a new historical best crossing. Rust starts strictly above the earned threshold plus one interval from the band just below that threshold; returning within this margin clears it. Imports and edits rebuild the status without launching celebrations.
- **Trainer:** sets of algorithms drilled case by case. See **Trainer** below.
- **Blind:** blindfolded memo practice. Type the edge and corner letters for a scramble with your lettering scheme and check them. See **Blind** below.
- **Virtual solves:** select **Categories → Virtual → 3x3 Virtual**, then use **Timer**. The interactive cube starts timing on the first real move and saves when solved; inspection rotations stay untimed and are retained in its reconstruction. Overview, Solve library, Insights and solve playback work with that category normally. Its settings preserve the exploded/app cube, live preview, zoom, perspective, animation and keyboard map. Deleting and later re-adding it restores its full history. See `docs/virtual-solves.md` and `docs/cube-playground.md`.
- **Solve library:** search that filters as you type (time, scramble or note), an **All / Sub T / +2 / DNF** filter where T is any number of seconds you type or step (remembered per category and shared with Insights), a date picker with presets and a calendar, sort by solve or by time, a **By day** switch for day headings, one-line notes (the full note is in the solve dialog), quick OK / +2 / DNF, copy and delete on each row, continuous loading as you scroll, manual entry, and CSV export of what the filters show (under Manage). See `docs/solve-library.md`.
- **Insights:** your rank on top and a door into each question: Rank (what a cap on your slowest solves would do), Progress, Consistency, Session, Activity and, for the virtual cube, Turning. Points of a chart can be read with the mouse, a finger or the arrow keys, and `Esc` goes back. See `docs/insights.md`.
- **Previews** are the app's standard cube. The 3D/Top switch beside the set name turns every card into a flat algorithm-sheet diagram — the up face with the band of side stickers around it — and back.
- **Opening a case** shows it on a full cube with the playback controls, so the algorithm can be stepped through move by move or played until the cube is solved. A speed slider sets how fast a move turns, everywhere in the app. The list beside it holds every algorithm for the case; the star marks the preferred one, which is what the card shows. An algorithm added here is checked twice: the notation has to parse, and it has to solve this case — from any adjustment or any way of holding the cube — otherwise it is refused with a reason.
- **Training** starts once two or more cases are ticked, individually or by group. A round is either a number of attempts drawn at random from the selection, or a shuffled pass through every case in it. Each attempt picks one of the case's own algorithms, reverses it, and adds a random U turn before and after; it may also rewrite the whole scramble as seen from another lateral side, which is the same physical sequence in different notation. Every scramble is outer face turns only — no wide, slice or whole-cube turns — so it differs every time while the case stays the same. There is no cube during a round on a physical category — it would give the case away. On a virtual category the round runs on the virtual cube instead (see `docs/virtual-solves.md`). The timer works exactly as it does on the Timer screen, without inspection. Stopping it records the time against that case and moves to the next; Esc ends the round.
- **Per-case times** are attempts, best and mean, kept with the case and shown when it is opened.

## Blind

Memo practice for blindfolded solving, in **Blind** in the sidebar. A scramble sits above a large cube; type the edge letters and the corner letters in their two boxes (they split into pairs on their own) and press **Enter** to check. `-` marks the parity algorithm in either box and is shown as a swap icon. The check runs your memo on the scramble rather than comparing it with one answer, so any valid memo counts; a wrong one is still applied and **Your result** shows the cube it leads to, with how many pieces are off and whether parity is missing. **Show a solution** gives one correct memo. **Enter** again brings the next scramble.

- **Hold**: the scramble is applied in WCA orientation (white top, green front), then the cube is held with the cross colour from **Cube → Cross color** at the bottom. The hold button picks which colour faces you.
- **Lettering schemes**: Speffz ships with the app. The pencil opens the editor: click a sticker, type its letter and the next sticker is picked; on the 3D cube or the flat net. Each scheme stores its method (Old Pochmann, M2 / OP, 3-style), which sets the buffers. Schemes are saved in `.cubetracker.json`.
- **Letters**: the Aa switch prints the scheme on the stickers (buffers striped and faded).

How it works and how to extend it: `docs/blind.md`.

## Verification and maintenance

Tests are a diagnostic, not a routine. Run them when a change is suspected of breaking behaviour or when you are chasing a reported issue, not after every edit.

No build step or package installation is needed. Run `npm test`, or:

```text
node --test "tests/*.test.*js"
```

Tests cover 1,000 mixed scrambles against the independent cubejs model, rotation rewriting and the case algebra behind the Trainer, every preloaded PLL algorithm, move identities, CSV compatibility, penalties, trimmed averages, target windows, timer transitions, inspection boundaries and expiry, exact video start triggers, single-press starting, touch-release behavior, independent video streaming and ranges, separate files, backups, conflict detection, and restart persistence. Server tests run in an isolated temporary folder. `node tests/rewards-interface.cjs` drives every Animation studio moment, popup placement, reduced motion and the static fallback in a real browser. `node tests/video-recording-interface.cjs` exercises configurable capture, asynchronous storage, the live feed, and the looping player in a real browser with a synthetic camera.

The interface was also checked in the browser for recording, penalties, import, duplicate detection, search, reconstruction playback, and responsive layouts.

Bundled dependencies: cubejs 1.3.2 (MIT), Three.js 0.160.1 and its geometry helpers (MIT), Inter and JetBrains Mono (SIL Open Font License). Everything made by others is listed in `../THIRD_PARTY.md`. Their licenses are in `assets/vendor` (the font licenses are `inter-OFL.txt` and `jetbrains-mono-OFL.txt`). Text sizes and fonts are one set of tokens at the top of `assets/style.css`; see `docs/typography.md`. `node tests/library-interface.cjs` (solve library), `node tests/insights-interface.cjs` (Insights) and `node tests/reward-placement.cjs` (reward cards in the real timer) drive the real screens in a browser; `node tests/trainer-interface.cjs` drills a round in a real browser: preview modes, selection, algorithm validation, the preferred-algorithm star, and times surviving a reload. `node tests/cube-appearance.cjs` checks the compact average dialogs and cube styles in an isolated browser session; `node tests/scrollbars.cjs` checks the shared scrollbar (`assets/scrollbars.css`); `node tests/dialog-layout.cjs` checks the cube dialogs (column heights, transparent cube backgrounds, hidden list scrollbar, no extra captions); `node tests/env-check.cjs` checks the reflection-environment switch and its fallback (both require Playwright and Chrome).


## Manual time input

**Settings → Manual time input** swaps the timer for typing, for a stackmat or any other timer. It applies to physical categories on the Timer and in Trainer rounds; virtual categories ignore it. The digits become a field with a caret: type `1234` for 12.34, `10234` for 1:02.34 (stackmat style), or a time with a `.` or `:` as written. **Enter** saves it with the scramble on screen and brings the next one; **Backspace** deletes a digit; **Esc** clears the entry (or, with nothing typed in a Trainer round, ends it). On the Timer **+** marks +2 and **D** (or **-**) marks DNF before Enter; a DNF with no time saves as a plain DNF. Typed times use the same parser as Manual entry in the solve library (`C.typedTime` turns digits into a time, `C.parseTime` reads it) and are saved as ordinary physical solves without video.
