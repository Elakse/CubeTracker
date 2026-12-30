# 2×2, 3×3 and 4×4

A category is for one kind of cube: `category.puzzle`, `"2x2"` or `"4x4"`; nothing means a 3×3. It is chosen when the category is made and can be changed in Manage. Timer, scramble, cube, net, solve dialogs and imports follow it. The Trainer, Blind and the virtual cube are always a 3×3.

| Piece | Where |
| --- | --- |
| The kinds, their size and the time under which a solve is a slip | `PUZZLES`, `sizeOf`, `puzzleNamed` in `assets/core.js` |
| Engine | `new C.Cube(size)`; coordinates are centred, so the even sizes use halves (`C.snap`). `Rw` turns two layers; `M E S` exist on the 3×3 only |
| Cube on screen | `CubeScene` with `{ size }`; `stickerMatrix(s, separation, size)` for Standard, `showEven` / `drawEven` in `cube-realistic.js` for Speedcube (moulds in [even-cube-previews.md](even-cube-previews.md)) |
| Model of the even sizes | `pref.evenFinish`, Standard or Speedcube; until chosen it follows the 3×3's |
| Scrambles in use | `currentPuzzle`, `takeScramble()`, one queue per kind (`queueOf`, `askScrambles`) in `app.js`. Changing category keeps the unused scramble for later |

## Scrambles

- **3×3:** random state, cubejs.
- **2×2:** random state, `assets/scramble-2x2.js`: every one of the 3,674,160 states equally likely, except those solvable in under four turns; always eleven turns.
- **4×4:** random state, `assets/vendor/threephase.js`: a translation of Chen Shuang's solver, the one behind the official scrambles, with cubejs for the last part. Any state, 44 to 48 turns, about a second each after two seconds of tables. It has a worker of its own, and leaves some ready for the next session.

Without a worker (the page opened as a file) every kind falls back to random turns (`C.randomTurns`), and those solves are flagged.

## Ranks

Each kind has its own twelve times, `PUZZLES[kind].ladder`. The 3×3's are the usual ones; the others are the times that are about as hard, taken from how the official averages of everyone in the WCA are spread ([percentiles of January 2023](https://www.speedsolving.com/threads/cubing-time-standards-updated-for-2023.88696/)) and rounded to the marks people aim for:

| About the fastest | 3×3 | 2×2 | 4×4 |
| --- | --- | --- | --- |
| | 60 | 15 | 2:00 |
| 75% | 45 | 12 | 1:30 |
| 50% | 30 | 8 | 1:10 |
| 40% | 25 | 7 | 1:00 |
| 25% | 20 | 6 | 50 |
| 15% | 15 | 5 | 45 |
| 5% | 12 | 4 | 40 |
| 2% | 10 | 3 | 35 |
| under 1% | 8, 7, 6, 5 | 2.5, 2, 1.75, 1.5 | 30, 27, 25, 22 |

The last four are above what the percentiles tell apart; they follow the best averages of each cube. A rank is earned with a mean of 500 solves, so it is a little harder than one average at a competition.

## Adding a size

Its entry in `PUZZLES`, ranks included; its turns in `RANDOM_TURNS` or a generator in `scramble-worker.js`; its mould in `even-cubes.js` for Speedcube. Standard, the net and the pickers need nothing.

## The phone

Android does the same from version 1.6, with the same kinds, ladders and solvers written in Kotlin (`Puzzle`, `Pocket`, `ThreePhase` in `android/core`): a change to a ladder or a scramble goes in both places. An older phone calls every library a 3×3 when it syncs back; `kindOfCube` in `data-store.mjs` keeps the kind chosen here.

Checks: `node --test tests/puzzles.test.cjs` and `node tests/puzzles-interface.cjs`.
