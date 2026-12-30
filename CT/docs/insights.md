# Insights

A front with the rank and a door into one screen per question. The same six exist on the phone.

| Screen | Answers | Main figure |
| --- | --- | --- |
| Rank | What is missing to shine again, or for the next rank | The mean of the last 500 if no solve had gone over a cap you drag. A DNF counts as the cap |
| Progress | Am I better than before? | The mean, its difference with as many solves before, a rolling average, and each average now and at its best with the date |
| Consistency | How even am I? | Between which times eight of every ten solves fall, the spread before as a line, and the share under the goal |
| Session | When in a session am I fastest? | The stretch of ten solves furthest under the session's own mean, and the last sessions |
| Activity | How much do I practise? | Solves in 4 weeks, a calendar per month whose days open a bubble, mean by weekday, last weeks |
| Turning | Where does the time go? Virtual cube only | Turns a second, the share of time paused, turns and pauses a solve |

## Where

| Part | Web | Phone |
| --- | --- | --- |
| Maths, the same on both | `assets/insights-model.js` | `core/Insight.kt`, `core/Stats.kt` |
| Figures of the open library | `figures()` in `assets/insights.js` | `stats/Figures.kt` |
| Front | `front()` | `stats/StatsScreen.kt` |
| Screens | `SCREENS` | `stats/InsightPage.kt`, drawn with `stats/Plots.kt` |
| Glue | `insightsContext()` in `app.js`; the address is `#insights/<id>` | `Page.Insight(topic)` |

A change in the maths goes in both, with its test in both (`tests/insights.test.cjs`, `InsightTest.kt`).

## Decisions

- **Range:** the menu (or the bar, on the phone) says how many solves are looked at. Rank always uses the last 500 and Activity the calendar, so there it hides.
- **Session:** an hour without solving starts another. Only those of 30 solves or more say where the best stretch is, and each stretch leans on its neighbours.
- **Pause:** 600 ms or more between two turns. Turns of the whole cube and those of inspection do not count.
- **Weekday:** needs 20 solves to have a mean.
- **DNF in the last 500:** the rank has no mean until it is out; the front says how many there are.
- **Goal:** `pref.targets[category]`, shared with the library's Sub T.

## Adding a screen

Web: an entry in `SCREENS` with `tile` (its figure and small drawing), `view` (markup) and `bind` (charts, through `kit.box`, which gives
resizing, reading by mouse, finger and arrows, and the bubble). Phone: a `Topic`, its drawing in `Mini` and its screen in `InsightPage`.
Give the main drawing the same place in both and the small one turns into it by itself.

`tests/insights-interface.cjs` runs all of it in a browser.
