# Blind

Memo practice for blindfolded solving and the lettering-scheme editor. User-facing summary: `README.md` → **Blind**.

## Files

| File | Role |
| --- | --- |
| `assets/blind-core.js` | Pure engine (`window.CT_BLIND`, also `require`-able). Sticker positions, schemes, methods, holds, memo checking and tracing. No DOM. |
| `assets/blind.js` | The screen (`window.CTBlind.create(root, ctx)`): practice and editor markup, input, cube painting. Knows nothing about storage. |
| `assets/blind.css` | Screen layout. Reuses `.btn`, `.tool-btn`, `.segmented`, dropdowns, `.cube-cross-options` swatches. |
| `assets/app.js` | Wiring: `blindContext()` (the `ctx`), `seedBlindSchemes()`, `drawScramble()`, view `blind` in `render()`, `blindSchemes` in `persist()`. |
| `server.mjs` | `readBlindSchemes()` validates `blindSchemes` on save; the three files are in the allowlist (`capabilities.environments` = 9, matched in `start.ps1`). |
| `tests/blind.test.cjs` | Engine tests (part of `npm test`). |

## Model

- **Positions** are named face + index, `"U0"`..`"D8"`, using `core.js` face bases (index = row * 3 + col, as on the flat net). `POS[id]` has the face, normal, cubie and `kind` (`corner` / `edge` / `center`).
- **Order** (`ORDER.corner`, `ORDER.edge`, `LETTERED`): faces U L F R B D, each read clockwise from the top-left. This is the Speffz order, the editor's "next sticker" order, and the cycle-break preference.
- **Corner stickers** are aligned clockwise (`stickersOf`, e.g. `U8 → R0 → F2`), edges as pairs.
- **A state** is `{ position: colour }`, where a colour is the home face letter (`U` white … `B` blue). `scrambled(scramble, top, front)` applies the scramble and then the hold rotation (`ROTATIONS`, all 24).
- **A letter** swaps the buffer piece with the lettered piece so the buffer sticker lands on the lettered sticker. That is what a memo means in every method; the executing algorithms' side effects cancel in pairs.
- **Parity**: if the number of `-` marks (mod 2) does not match the edge-target count (mod 2), `check()` also applies the method's parity swap (`METHODS[x].parity`: two edges and two corners). That swap only matters for showing a wrong result; correctness does not depend on it.
- **`check()`** returns `{ solved, state, wrong: {edge, corner}, parity: {needed, written}, issues }`. Unknown letters and letters on the buffer piece are issues, skipped but reported. **`solution()`** traces one correct memo (follow the buffer; cycle-break into the first unsolved piece in `ORDER`).

## Schemes

`{ id, name, method, letters: { "U0": "A", … 48 entries }, builtin? }`, stored in `state.blindSchemes` (library manifest, beside `algSets`). Speffz is seeded on first load (`seedBlindSchemes`) and is editable like any other. Letters are one character, unique per piece type (corners and edges may share letters). `-` is reserved for parity. Preferences: `pref.blindScheme`, `blindFront`, `blindLetters`.

## Hold

The scramble is always applied in WCA orientation (white top, green front). The cube is then held with the app's cross colour (`pref.cubeCross`, Cube dialog) at the bottom, so the top is its opposite. The front is `pref.blindFront` when it fits that hold, otherwise the cross's own hold (`CUBE_CROSSES[cross].rotation`). `ctx.cross()` / `ctx.crossRotation()` supply these; `applyCubeSelection()` and the lighting studio call `blindCtl.appearanceChanged()` so a new cross, palette or model re-holds and repaints the screen (a new cross also clears the verdict).

## How to

- **Add a method preset**: add an entry to `METHODS` in `blind-core.js` (`edgeBuffer`, `cornerBuffer` as positions, `parity.edges` / `parity.corners` pairs). The server accepts any key of `METHODS`; the editor dropdown lists them automatically.
- **Per-scheme custom buffers**: the engine already honours `scheme.edgeBuffer` / `scheme.cornerBuffer` (`buffers()`); the server would need to keep those fields and the editor needs a control.
- **Another shipped scheme**: add it like `SPEFFZ` and seed it in `seedBlindSchemes()`.

## CubeScene hooks used here (`app.js`)

- `paintFacelets(colorAt)` paints any state on a solved frame (the scene is created with `"R R'"` and `fixedOrientation: true`, so the hold is already in the state).
- `setLabels(labels, marks)` prints letters (`data-letter`) and marks (`data-mark`: `selected`, `buffer`, `repeat`) on 3D stickers and net cells.
- `options.pick(positionId)` makes a tap report the sticker instead of switching to the net; `positionOf(element)` resolves 3D stickers and net cells.
- Letters on (and the editor) force the standard CSS cube; otherwise the model chosen in Cube is used. The CSS cube is enlarged with CSS `zoom` (not a scale transform) so letters stay sharp.

## Screen behaviour

- Memo boxes are real `<input>`s under a rendered display; the caret is always at the end. `Enter` checks; `Enter` again with an unchanged memo draws the next scramble. Editing the memo clears the verdict.
- Scrambles come from the timer's random-state queue (`drawScramble`) without consuming the timer's current scramble; the fallback is `C.scramble()`.
- Editor keys: a printable character sets the letter and advances; `Backspace` clears (or steps back and clears); arrows move; `Enter` saves; `Esc` cancels. Save stays disabled until all 48 stickers have letters with no repeats and the name is unique.
- In 3D the editor turns the cube (`FACE_VIEWS`) when the selected face is out of view.

The scene uses the app's main cube slot (`slot: "cube-mount"`), so entering Blind adopts the cube the Timer was using instead of building another.
