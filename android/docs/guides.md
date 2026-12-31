# How to…

**Add a setting.** A field in `Settings` (`data/Prefs.kt`) with its line in `read` and `write`; then a `Switch` in
`SWITCHES` (`settings/SettingsPage.kt`).

**Add a full screen.** A `Page` in `ui/AppState.kt`, its line in `PageHost` (`ui/Shell.kt`), and a route in
`ui/Preview.kt` so it can be photographed. Open it with `LocalState.current.open(...)`.

**Give a control something to do** with a lambda, `{ save() }`, never `::save` when `save` is a function inside a composable: such references count as
equal even when what they capture has changed, so the control goes on using the first one. That left the ✓ of a new library dead.

**Add an icon.** An entry in `Glyph` (`design/Icons.kt`): an SVG path on a 24-unit grid, drawn as a 1.9 stroke.

**Change or add a rank.** Thresholds are the `ladder` of each `Puzzle` (`core/Model.kt`), equal to the web's, and materials `MATERIAL`, in the same order, in `core/Titles.kt`; the colours of
its words are a line in `DYES` (`reward/RankLook.kt`), copied from `CT/assets/rank-cards.css`. What it adds when it unlocks is in `reward/RankWorlds.kt`, after `CT/assets/reward-ranks.js`. Its pictures are rendered by the
web project (`CT/tools/ranks/README.md`) and named after the material. Look at it with the routes `stats-<level>`,
`stats-<level>-rusty`, `ranks-<level>` and `reward-unlock-<level>`.

**Bring new rank pictures.** Nothing to change: build again and they are in.

**Change the startup animation.** Its moments are named at the end of `intro/IntroFilm.kt`; `intro-<milliseconds>` photographs any
of them. Keep it equal to `CT/assets/intro.js`.

**Add an effect.** A value in `Effect` (`core/Titles.kt`), when it happens in `Titles.reward`, how long it lasts
and what it draws, an `Act` in `reward/RewardStage.kt` (or `TitleStage.kt` if it belongs on a rank card), and a sample in `reward/Samples.kt` (route `reward-<name>`),
and its icon in `EFFECTS` (`settings/DebugPage.kt`).

**Add a timer style.** A name in `TimerStyle` (`data/Prefs.kt`) and an object in `timer/TimerLooks.kt` with what it draws at the inspection, the start and the expiry; what it leaves out is Water's. Its stop is an `Act` chosen in `Act.stop` (`reward/RewardStage.kt`), like `reward/Compass.kt` and `reward/Cloth.kt`, which share `reward/Touched.kt`. The running time may be hidden: draw nothing that depends on it. See each moment from the debug panel, under Timer; the stop is Ripple, under Effects.

**Add a debug tool.** A line in `TOOLS` (`settings/DebugPage.kt`) with its name and content.

**Add a kind of cube.** An entry in `Puzzle` (`core/Model.kt`) and its scrambles in `data/Scrambles.kt`; the type choice
appears on its own, and the engine, the simple cube and the net take any size (`Pose.size` goes up to 4). Speedcube needs its mould, exported from the web. The virtual cube, `Solver`, `Reading`, the Trainer
and Blind are for a 3x3 only. Do the same on the web (`CT/docs/puzzles.md`), which ignores types it does not know. See it with `stats-<level>-4x4`.

**Change an accent.** `Accent` (`data/Prefs.kt`) and its colour in `tinted` (`design/Theme.kt`). A stored name that
disappears needs a line in `Prefs.accent`.

**Add a cube model.** Export its shape and calibration from the web renderer to `assets/cube` in the same layout,
then add it to `Model` (`data/Prefs.kt`) and its surface to `CubePainter`.

**Add a photograph for reflections.** `assets/cube/env-<id>.bin` (128 px cube map, six blur levels, packed
11-11-10 floats) and its entry in `assets/cube/lights.json`. The picker reads that file.

**Change what is saved for a solve.** `Solve` (`core/Model.kt`), `LibraryFile`, a new version in `Database`
(`onUpgrade`), and `Merge.same` if both devices share it.

**Add a haptic cue.** An entry in `feel/Cue.kt` and its phrase in `feel/Voices.kt` (`underway` if it belongs to a turn not yet completed: Settings can silence those); play it with `LocalFeel.current.play(...)`.
Controls made with `press` already have one (`cue =`). Never call Android's vibrator from a screen.

**Tune how the cube turns.** The constants of `core/Ratchet.kt`, in quarters of finger movement; `RatchetTest` says what must hold.
