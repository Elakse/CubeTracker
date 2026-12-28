# Architecture

```
core/   pure Kotlin, no Android. The rules of cubing and of the library. Tested.
app/    the Android app: screens, drawing, storage, camera, network.
tools/  what runs on the computer: the build loop and the phone link.
```

`app` depends on `core`, never the other way round. If a rule can be tested without a phone, it goes in `core`.

## core (`core/src/main/kotlin/com/elakse/cube/core`)

| File | Holds |
|---|---|
| `Cube.kt`, `Alg.kt` | The cube, turns, notation, setups for a case |
| `Solver.kt` | Two-phase solver; random-state scrambles |
| `Model.kt` | Solve, category with its kind and cube type, algorithm set, case, library |
| `Virtual.kt` | A virtual solve: its rules, its record of moves, and which layer a finger grabs |
| `Reading.kt` | From six photographs to a cube: colours, impossible cubes, holding still, moves in plain words |
| `Times.kt`, `Stats.kt` | Parsing and writing times; averages, records, distribution, consistency |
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
| `ui` | `AppState` (tab, open pages), `Shell` (navigation and everything that floats), `Preview` (debug routes) |
| `design` | Colours, type, icons, controls. See design.md |
| `data` | `Store` (the library), `Database`, `Prefs`, `Scrambles`, `Sync` |
| `cube` | The simple cube on a canvas, the realistic one in OpenGL ES 3, playback, turning by touch (`Turner`) |
| `timer` `stats` `solves` `train` `blind` `look` `settings` | One package per screen; the debug panel is in `settings` |
| `solver` | Solve my cube: camera (`Scanner`), scan, check, guide |
| `reward` | Rank cards (`RankArt`), their pictures and colours, the tilt, the title card and the effects |
| `intro` | The startup animation |
| `video` | Camera, files, player |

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

A library (`Category`, `History`) has a `Puzzle` and a `Kind`: `Physical`, `Phone` (this phone's virtual cube, one per
puzzle, made by `Store.builtIn` and never removed) or `Computer` (the web app's, which can be looked at and judged but not
added to). The Timer shows a different pane for each kind. Scrambles come per puzzle from `Scrambles`.

### The virtual cube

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
