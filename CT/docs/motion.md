# Motion

Nothing appears, disappears or jumps from one frame to the next. Reduced motion turns all of it off.

| When | Web | Phone (`design/Motion.kt`, `design/Morph.kt`) |
| --- | --- | --- |
| Shown and hidden | The `hidden` attribute, and the selector in the first lists of `assets/motion.css` | `Reveal`, or `Unfold` when it makes its own room |
| Put in by the app | The second list of `motion.css` | `Modifier.arrive(place)` |
| One thing turns into another | `crossFade()` in `app.js` for the whole page | `Swap(state)` |
| From one screen into the next | `go()` in `insights.js` (view transitions, name `ins-hero`) | `Modifier.morph(key)` in both screens |
| A figure changes | `kit.number` | `Figure` in `stats/Plots.kt` |
| A row comes or goes | `foldRow()` in `app.js`, `library.js` | `Modifier.animateItem()` |

Rules: what leaves goes faster than what arrives; a bubble grows from what it speaks about and glides to the next; what is
leaving goes on saying what it said; a timer in use never waits for an animation.
