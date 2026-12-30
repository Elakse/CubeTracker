# Architecture

The kinds of cube, their scrambles and ranks are in [puzzles.md](../../CT/docs/puzzles.md), and the moulds of the even ones in [even-cube-previews.md](../../CT/docs/even-cube-previews.md).

```
core/   pure Kotlin, no Android. The rules of cubing and of the library. Tested.
haptics/ the vibration engine (Tacto, in Java), copied from Uaverse. Knows nothing about cubes.
app/    the Android app: screens, drawing, storage, camera, network.
tools/  what runs on the computer: the build loop and the phone link.
```

`app` depends on `core` and `haptics`, never the other way round. If a rule can be tested without a phone, it goes in `core`.

## core (`core/src/main/kotlin/com/elakse/cube/core`)

| File | Holds |
|---|---|
| `Cube.kt`, `Alg.kt` | The cube of any size (`Board` is its places), turns, notation, setups for a case |
| `Solver.kt`, `Pocket.kt`, `ThreePhase.kt` | Solvers and random-state scrambles of the 3x3, the 2x2 and the 4x4 |
| `Model.kt` | The kinds of cube with their ranks (`Puzzle`), solve, category with its kind and cube type, algorithm set, case, library |
| `Virtual.kt` | A virtual solve: its rules, its record of moves, and which layer a finger grabs |
| `Ratchet.kt` | How a layer follows the finger: every quarter turn catches, the starting one included when a partial turn is taken back; it rests there and goes on with the finger |
| `Reading.kt` | From six photographs to a cube: colours, impossible cubes, holding still, moves in plain words |
| `Times.kt`, `Stats.kt` | Parsing and writing times; averages, records, distribution, consistency |
| `Insight.kt` | The maths of Insights, twin of the web's |
| `Records.kt` | The library as records, for the cloud (`CT/docs/library-schema.md`) |
| `Titles.kt` | Ranks and their materials, records, barriers and which effect a solve earns |
| `Piece.kt` | How a rank's piece moves: which frames show it from where, chasing the tilt, sticking when rusty, the turn of an unlock |
| `Blind.kt` | Lettering schemes, memo checking, a solution |
| `Trainer.kt` | Rounds, the built-in PLL and OLL, checking a new algorithm |
| `LibraryFile.kt`, `Json.kt`, `Csv.kt` | The web app's file formats, read as a stream |
| `Merge.kt` | How the computer's library and unsent changes combine |

These match the web app's engine. `EngineTest` checks them against results exported from it.

## app (`app/src/main/kotlin/com/elakse/cube`)

| Package | Holds |
|---|---|
| `ui` | `AppState` (tabs, open pages), `Shell` (the pager of tabs, navigation and everything that floats), `Preview` (debug routes) |
| `design` | Colours, type, icons, controls. See design.md. `Motion` and `Morph` are how things come, go and change (`CT/docs/motion.md`) |
| `data` | `Store` (the library), `Database`, `Prefs`, `Scrambles`, `Cloud` (accounts and sync, ready but not connected), `Sync` (over WiFi, temporary) |
| `cube` | The simple cube on a canvas, the realistic one in OpenGL ES 3, playback, turning by touch (`Turner`) |
| `timer` `stats` `solves` `train` `blind` `look` `settings` | One package per screen; the debug panel is in `settings`. In `timer`, `TimerLooks` is what each timer style draws and `TimerMotion` when |
| `stats` | Insights: `StatsScreen` (the front), `InsightPage` (a screen per `Topic`), `Figures` (worked out once for both), `Plots` (what they draw with), `RanksPage`. See `CT/docs/insights.md` |
| `solver` | Solve my cube: camera (`Scanner`), scan, check, guide |
| `feel` | Haptics: what happened (`Cue`), how it feels (`Voices`) and what plays it (`Feel`, `PhoneFeel`) |
| `reward` | Rank cards (`RankArt`), their pictures and colours, the tilt, the title card and the effects. `RewardStage` plays the acts, `Shaders` holds their AGSL, `RankWorlds` what each material adds to its unlock, `Rings`, `Sparks` and `Glass` what they share. `Digits` is the time itself, which the Timer lends to an effect so that it can move it, with where the finger that stopped the clock landed (`touch`) |
| `intro` | The startup animation (`IntroFilm`) and the logo it draws (`Logo.kt`) |
| `video` | Camera, files, player, and `Exporter`, which burns `Watermark` into every copy that leaves the app |

### Data

`Store` is the only owner of the library. Screens read `Store.state`, an immutable `Workspace`, and call its
functions; a change shows at once and one background thread writes it, in order, to SQLite. `History` is one
category with its derived figures. `Database` marks each row `dirty` (the computer has not seen it) and
`synced` (it has), which is all a sync needs. Preferences are separate (`Prefs`) and never synced.

### The timer

`TimerEngine` is a state machine that knows nothing about the screen. It uses the times the touch panel
reports, so a slow frame never adds to a solve. `TimerModel` turns its events into solves, accidents,
rewards and recordings. The Trainer uses the same engine with other events.

### Libraries

A library (`Category`, `History`) has a `Puzzle` and a `Kind`: `Physical`, `Phone` (this phone's virtual cube, a 3x3
only, made by `Store.builtIn` and never removed) or `Computer` (the web app's, which can be looked at and judged but not
added to). The Timer shows a different pane for each kind. Scrambles come per event from `Scrambles`: a library named 3BLD or similar also gets a random orientation. Those not used are kept for the next start, because the 4x4's solver takes seconds to be ready.

### The tabs

`AppState.tabs` is the pager's own state and the only place that knows the tab. The Timer keeps every touch, so it hands sideways drags
to the pager itself (`Slide` in `TimerTouch.kt`). A neighbour is alive while it is being dragged in: whatever a tab asks of the whole screen
(`immersed`, `darkTop`) counts only while it is the current one.

### Insights

`Figures` works everything out off the main thread for the chosen range and for as many solves just before it (`before`), which is what every
chart is compared with. Without at least half as many there is no comparison, nor with the range "all".

### The virtual cube

A `Pose` carries how each piece is held (`Stance`), so the painter draws the piece itself and not whatever sits at a place.
`turnable` turns touches into moves with the same camera the cube is drawn with (`lens`), `Turner` animates the layer,
`VirtualAttempt` keeps the time and the record. The clock starts when the finger begins the first turn and stops when it
completes the last; animations never delay it. It opens in the hold chosen in Appearance, as on the web.

### Solve my cube

`Scanner` reports nine colours a frame. `Steady` takes a side when its middle is the expected one and nothing moves.
`Reading.sort` compares each sticker with the six middles, `repair` and `straighten` use the fact that only real pieces
exist, and `CheckStop` lets the person fix the rest. `Solver` gives at most 22 turns and `GuideStop` shows them one by one.
No picture is kept.

### The ranks

`RankScene` draws one card: banner, piece, scrim. Banner and piece are sized by the card's height and pinned to its right edge
(`RankStage`); what the banner does not reach continues in its reflection, which is how it goes under the phone's clock.
`RankArt` is a scene that follows the tilt; `TitleStage` is one that turns into place.

The pictures come from `CT/assets/ranks`: the `rankPictures` task in `app/build.gradle.kts` copies them into the build, never into
the sources. `RankPictures` decodes them one at a time off the main thread into graphics memory. Stills are cached. A sheet of
frames (33 MB, 15 MB in lists) is held only by the card showing it, and in a list it is fetched once scrolling stops. A sheet
that has not been rendered leaves its piece still.

`Tilt` listens to the game rotation sensor only while a card wants it and the app is in front. `Lean` (core) takes the turn around
the phone's vertical axis from a reference that follows the hand within some seconds. `Tilt.AWAY` is the direction.

### The startup animation

`IntroFilm.draw(t)` is a port of `CT/assets/intro.js` with the same moments, without its motion blur, sized for a portrait
screen. `Intro` plays it over the app, which loads underneath, once per process (`App.greeted`). The system's own splash is
its first frame: the dark background and no icon.

### The realistic cube

`CubeEngine` owns one drawing thread and one OpenGL context for every cube on screen. `CubeView` shows the
latest `Scene` and merges requests while one is being drawn; nothing is drawn while nothing changes.
Models, blurred photographs and calibration in `assets/cube` are exported from the web app's own renderer.
If OpenGL fails, screens fall back to the simple cube.
