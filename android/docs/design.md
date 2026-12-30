# Design rules

The approved design is the reference: big figures, almost no words, one thumb.

- **Text only when an icon would be a riddle.** No headings above sections, no helper sentences. Three exceptions: Insights says in one line how each figure compares with before, the groups of the Trainer carry their name,
  and Solve my cube explains itself in full sentences, because it is for people who know nothing about cubes.
- **Nothing in boxes inside boxes.** Sections are separated by space (`Grid.section`), not by cards.
- **The thumb decides.** Each tab keeps its one row of controls in `ThumbBar`, just above the navigation.
- **Full width.** Charts and the rank on Stats go edge to edge; words keep the 24 dp margin (`Grid.margin`).
- **Things keep their place.** Rows that come and go (penalties, for example) reserve their space.
- **Figures line up**: all text goes through `Label`, which uses tabular numbers.
- **Removing needs no question**, because `AppState.undo` brings it back for six seconds.
- **Moves and scrambles are a grid** of equal cells (`columns()` picks how many), never wrapped text.
- **Colours by role** from `palette`; never a literal colour, except the cube's stickers, full-screen effects, the startup animation and
  rank cards, whose words take their colours from `RankLook`.
- **A time wears the colour of how good it is** among its library (`palette.grade`), from the accent down to grey: one hue, so it stays quiet.
- **Any accent works**: `dyed` builds the palette from one colour and keeps it readable. Beside a red or orange accent, "go" stays green.
- **The Timer's scramble is always white up, green in front.** Everything else follows the hold chosen in Appearance.
- **Never resize a realistic cube frame by frame**: scale its layer instead (`steady` in `AppearancePage.kt`).
- **A rank is an object.** Its card is a picture with the words at its left; nothing else is drawn on it. The phone's tilt turns the piece.
- **What happens to a rank happens inside its card**, never on the whole screen, and the time stays in view.
- **What comes out of a time spreads in rings.** Never a rectangle or a frame around it.
- **A chart answers "am I better than before?"** It has a scale, dates and the period before as a dashed line or an outline, and it is
  scaled to what changes, not to every solve. Tap it, or hold and slide, to read a moment.
- **A sideways swipe belongs to the tabs** (Timer, Solves, Insights, Train). Only the scramble, the cubes and sliders keep their own, so nothing else may use one: a solve
  is chosen by holding it, dragging on chooses more, and removing always asks first (`solves/Selection.kt`).
- **A piece keeps its flaws.** Its tiny offset, shape and wear travel with it (`Cube.stances`); nothing may change on the frame a turn ends.
- **The simple cube** is dark pieces with flat stickers, one even colour per side, under one lamp that stays put (`FlatCube.kt`; the web's twin is `.sticker` and `CubeScene.shade`).
- Motion is a spring or under 300 ms, and `LocalMotion` turns decoration off.

Check every screen in dark and light and at 360 × 800 dp as well as on a large phone (`screen` in build.md).
- **The Timer's cube** is dragged to look around and tapped for the flat net; held still, it starts the timer (`TimerTouch.kt`).
- **The startup animation is only the name**: the Q, then "Bo", and the Q becoming the piece. Nothing before it, and time to look at the finished logo.
- **The Timer starts from anywhere above the navigation**, figures included; the navigation only navigates. A new
  scramble is a tap on it (a sideways swipe works too). The cube sits halfway between the scramble and the time.
- **The default accent is the logo's pink**; Ocean, Green and a custom one follow. The same first three are on the web.
- **Haptics follow what is seen**: a cue plays when the movement arrives, not when the finger lands, and lasts as long.
- **The logo** is pink `#FF0059` with ink `#121212`; its shape is in `res/drawable/icon_front.xml` and `intro/Logo.kt`.
- **A running time always has two decimals** (`Times.running`), zeros included.
- **Reward effects follow the web's** (`CT/docs/rewards-and-rank-cards.md`): the number is the subject, one idea per effect. Start, ordinary stop and inspection are Android's own and stay as they are.
- **A note can be written from the list**: the icon at the end of a row, faint while empty (`solves/NoteSheet.kt`).
- **The virtual cube keeps the navigation until its clock starts**; its drags are always its own (`AppState.steady`).
- **Nothing changes from one frame to the next**: use `Swap`, `Reveal`, `Unfold`, `arrive` or `morph` instead of a bare `if` around something visible.
