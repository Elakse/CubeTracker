# Trainer

The Trainer screen is one page: heading, summary strip, groups of case cards, and a floating Train bar.

## Built-in sets

New libraries include PLL, OLL, and ZBLL. To add ZBLL to an existing library, open **Manage set → Restore built-in sets** on the web or **Trainer → set picker → Edit sets → Restore built-in sets** on Android. This adds missing built-in sets with their own case stats. A deleted set stays deleted until restored.

ZBLL has 493 cases (472 across T, U, L, Pi, H, Sune and Antisune, plus the 21 PLL cases) and 1,373 algorithms. The web catalog lives in `assets/trainer.js`. Android ships the same catalog in `android/core/src/main/resources/cube/algsets.json`. The Trainer tests check that the catalogs match and replay the algorithms against the cube engine.

## Layout
- **Heading**: title on the left; on the right the algorithm-set picker and the set menu (`manage-set`, rename or delete the set).
- **Summary strip**: reuses the Solve library's `.lib-summary` / `.lib-stat` (cases, groups). On the right: the 3D / Top preview toggle (the shared `.segmented`) and a Select all button (`#trainer-select`); the count and Clear live in the Train bar.
- **Groups**: `.case-group` with a round check (selects the whole group, shows a dash when partly picked), the name and a count. No divider lines. A small + beside the count adds a case (`.case-add`, carries `data-group`); the page ends with a dashed **New group** button (`.group-add`). There is no Add button in the heading any more.
- **Cards**: name top left, round check top right (always visible), cube, then the preferred algorithm (two lines at most). Clicking the card opens the case dialog; the check only selects.
- **Train bar**: appears as soon as one case is picked (it needed two before). One case: only "Attempts" is asked. Two or more: Random draw / Every case plus the count.

## Shared pieces
- `.tool-btn`, `.segmented`: 40px controls, the same ones every screen uses (see `dialogs-and-controls.md`, Shared controls). The trainer heading's dropdown is sized to match through `body.trainer-view`.
- `.case-check`: the one round check (input stays the real control, `:has()` draws the checked / indeterminate state). Reuse it for any new multi-select.
- The `more` icon is only dots; `.icon-btn.tool-btn svg` thickens them so the button is readable.

## Case previews
Each card's 3D still fades in, one card per frame (`stillQueue`); the flat 2D cube only shows if that takes over a second. Finished stills are kept in `previewStills` across visits, keyed by everything that changes the picture; add to `stillKey()` when a new setting does.

## Training round
`.training-head`: set name, `n / total`, a thin progress meter (`#training-meter-fill`, updated with the counter), End round. The side list is "This round".

## Tests
`node tests/trainer-interface.cjs` covers selection, the one-case Train bar, the round and playback (run it on the computer with Chrome). `node tests/trainer-previews.cjs` covers 3D / Top previews.

## Virtual categories and manual input
When the active category is virtual, a round runs on the virtual cube (`virtualTrainingPage()` / `virtualTrainingSession()` in `app.js`; the shared `CTCubePlay.page` takes `actions` to replace its Scramble/Reset buttons with Retry and End round). Each attempt puts the case's scramble on the cube with `new V.Attempt(scramble, cross rotation, true)`: `holdFirst` rotates the cube into the chosen cross-down hold first, so PLL/OLL cases stay on the upper layer. The clock starts on the first move and stops when the cube is solved; the time is recorded against the case exactly as a typed or timed one (`recordTrainingResult`), the solved cube stays up for about a second, then `advanceTraining` loads the next case. Retry (key 1) puts the same scramble back through `ctx.scramble`. Nothing is saved to the virtual category's solves, and Esc ends the round.

With **Manual time input** on, a physical round takes typed times (Enter saves, Esc ends once nothing is typed). See `README.md`.
