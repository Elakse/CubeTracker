# The look of the app

`assets/look.css` is loaded last. The base sheets hold structure; this one holds the rules shared with the phone app. Change a colour, radius or motion here, not in a base sheet.

| Rule | How |
| --- | --- |
| Greys lean to the accent | First block of `look.css`, one line per theme and accent, from the phone's `calm` formula (`design/Theme.kt`). High contrast keeps pure black. |
| Nothing is outlined, controls are filled | `--fill`, `--fill-hover`; radii `--r-control` 16, `--r-inner` 12, `--r-big` 30 |
| One spring for presses, one curve for moves | `--spring`, `--soft-move` |
| A time says how good it is | `grade(value)` in `app.js` returns classes `graded g0`–`g3` and `--f` (blend inside the grade) and `--w` (bar length); the bar is `<i class="time-bar">` |
| A choice between a few words | `.word-tabs` with `.active` on one button: Overview's averages, the size in Cube |
| The category is the title | `.names-category` in the heading, `categorySelect()`; `data-look` and `data-note` on an `<option>` give a dropdown row its style and count |
| Section icons are the phone's | `icons` in `app.js`; the name shown on hover is `data-name` in `CTU.html` |
| Dialogs in high contrast | Black on black, set apart by a soft light around them |

## Places that were measured

- **Timer:** the time and the scramble keep the exact places and sizes of `style.css`; do not move them from `look.css`. Only the cube is recentred, between the rail and the scramble.
- **Insights:** a screen is the window and never scrolls on a desktop. Chart heights come from `room()` in `insights.js`.
- **Solve and average dialogs** are sized by the details at the right; only the list of an average scrolls.
- **Virtual cube:** separate stickers are laid out `--k` times larger and drawn back down (`target.sharp`), so they stay sharp.

Check with `node tests/cube-sizes.cjs`, `node tests/dialog-layout.cjs` and `node tests/navigation-rail.cjs`.
