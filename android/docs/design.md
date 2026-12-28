# Design rules

The approved design is the reference: big figures, almost no words, one thumb.

- **Text only when an icon would be a riddle.** No headings above sections, no helper sentences. Two exceptions: the groups of the Trainer carry their name,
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
- **A time wears the colour of how good it is** among its library (`palette.grade`), green to red, whatever the accent.
- **Any accent works**: `dyed` builds the palette from one colour and keeps it readable. Beside a red or orange accent, "go" stays green.
- **The Timer's scramble is always white up, green in front.** Everything else follows the hold chosen in Appearance.
- **Never resize a realistic cube frame by frame**: scale its layer instead (`steady` in `AppearancePage.kt`).
- **A rank is an object.** Its card is a picture with the words at its left; nothing else is drawn on it. The phone's tilt turns the piece.
- **What happens to a rank happens inside its card**, never on the whole screen, and the time stays in view.
- **What comes out of a time spreads in rings.** Never a rectangle or a frame around it.
- Motion is a spring or under 300 ms, and `LocalMotion` turns decoration off.

Check every screen in dark and light and at 360 × 800 dp as well as on a large phone (`screen` in build.md).
