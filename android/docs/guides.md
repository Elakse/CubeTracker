# How to…

**Add a setting.** A field in `Settings` (`data/Prefs.kt`) with its line in `read` and `write`; then a `Switch` in
`SWITCHES` (`settings/SettingsPage.kt`).

**Add a full screen.** A `Page` in `ui/AppState.kt`, its line in `PageHost` (`ui/Shell.kt`), and a route in
`ui/Preview.kt` so it can be photographed. Open it with `LocalState.current.open(...)`.

**Add an icon.** An entry in `Glyph` (`design/Icons.kt`): an SVG path on a 24-unit grid, drawn as a 1.9 stroke.

**Change or add a rank.** Thresholds are `LADDER` and materials `MATERIAL`, in the same order, in `core/Titles.kt`; the colours of
its words are a line in `DYES` (`reward/RankLook.kt`), copied from `CT/assets/rank-cards.css`. Its pictures are rendered by the
web project (`CT/tools/ranks/README.md`) and named after the material. Look at it with the routes `stats-<level>`,
`stats-<level>-rusty`, `ranks-<level>` and `reward-unlock-<level>`.

**Bring new rank pictures.** Nothing to change: build again and they are in.

**Change the startup animation.** Its moments are named at the end of `intro/IntroFilm.kt`; `intro-<milliseconds>` photographs any
of them. Keep it equal to `CT/assets/intro.js`.

**Add an effect.** A value in `Effect` (`core/Titles.kt`), when it happens in `Titles.reward`, how long it lasts
and what it draws in `reward/RewardStage.kt` (or `TitleStage.kt` if it belongs on a rank card), and a sample in `reward/Samples.kt` (route `reward-<name>`),
and its icon in `EFFECTS` (`settings/DebugPage.kt`).

**Add a debug tool.** A line in `TOOLS` (`settings/DebugPage.kt`) with its name and content.

**Add a kind of cube.** An entry in `Puzzle` (`core/Model.kt`) and its scrambles in `data/Scrambles.kt`; the type choice
and its virtual library appear on their own. `Cube`, `Turn`, `Solver`, `Reading` and the renderers still assume a 3x3 and
have to be generalized for it. The web app ignores types it does not know on ordinary libraries.

**Change an accent.** `Accent` (`data/Prefs.kt`) and its colour in `tinted` (`design/Theme.kt`). A stored name that
disappears needs a line in `Prefs.accent`.

**Add a cube model.** Export its shape and calibration from the web renderer to `assets/cube` in the same layout,
then add it to `Model` (`data/Prefs.kt`) and its surface to `CubePainter`.

**Add a photograph for reflections.** `assets/cube/env-<id>.bin` (128 px cube map, six blur levels, packed
11-11-10 floats) and its entry in `assets/cube/lights.json`. The picker reads that file.

**Change what is saved for a solve.** `Solve` (`core/Model.kt`), `LibraryFile`, a new version in `Database`
(`onUpgrade`), and `Merge.same` if both devices share it.
