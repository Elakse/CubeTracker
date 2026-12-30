# 2×2, 3×3 and 4×4

A category is for one kind of cube: `category.puzzle`, `"2x2"` or `"4x4"`; nothing means a 3×3. It is chosen when the category is made and can be changed in Manage. Timer, scramble, cube, net, solve dialogs and imports follow it. The Trainer, Blind and the virtual cube are always a 3×3, and so are the sizes of the ranks (Sub 60 to Sub 5), which are the same for every cube.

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
- **4×4:** forty random turns (`C.randomTurns`), like most timers. The WCA asks for a random state here, which needs a solver this app does not have. They are not flagged.

## Adding a size

Its entry in `PUZZLES`; its turns in `RANDOM_TURNS` or a generator in `scramble-worker.js`; its mould in `even-cubes.js` for Speedcube. Standard, the net and the pickers need nothing.

## The phone

Android still knows the 3×3 only: it lists these categories and their times, draws a 3×3 and calls them 3×3 when it syncs back. `kindOfCube` in `data-store.mjs` keeps the kind chosen here.

Checks: `node --test tests/puzzles.test.cjs` and `node tests/puzzles-interface.cjs`.
