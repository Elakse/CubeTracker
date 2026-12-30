# Rewards and rank cards

Two systems share one set of materials: the **rank card** (Overview, Animation studio side panel, "Title unlocked" popup) and the **reward effects** (the full-screen moments after a solve). Effects are chosen by pure code (`plan()`) and painted by a separate engine.

## Files

| File | Job |
| --- | --- |
| `assets/timer-effects.js` | `CTEffects`: record/title logic, `plan(event, rng)` (which effect and which card text), `demoGroups()` / `demoEvent(id)` for the Animation studio, `Motion` (label DOM, card placement, inspection and entrance motion). No drawing. |
| `assets/reward-fx.js` | `CTRewardFX.create(host)`: one function per moment (`stop`, `slip`, `heavy`, `glass`, `level`, `spectrum`, `dive`, `surface`, `unlock`, `weather`, `restore`) and per motion of the timer itself (`start`, `inspection`, `expiry`), and the clock they share. |
| `assets/reward-ranks.js` | `CTRankWorlds`: what each of the twelve materials adds when its card opens (a few lines each), and which frame shows which side of the piece. |
| `assets/reward-stage.js` | `CTStage`: the WebGL canvas. Fills, cells (glass, rubble, gold leaf), sparks, pictures, and text as a texture exactly where the page draws it. Knows nothing about records or ranks. |
| `assets/ranks/` | The pictures. Per rank: `<id>.webp` (piece), `<id>-banner.webp` (what it lies on), both again with `-rusty`, `<id>-sway.webp` (35 frames of its front, six a row), `<id>-turn.webp` (30 more, the way round behind: together one full turn) and `<id>-rusty-sway.webp` (13 frames, five a row). `mould-banner`, `mould-full` and `mould-order` are the card before the first title. |
| `assets/rank-cards.css` | The stage: where banner and piece sit, one line of colours per level, the rusty ones, and level 0. |
| `assets/rank-cards.js` | `CTRank`: motion, and the pellets of level 0. Turns the piece only as far as the pointer travels over its card; it stays where it was left. |
| `assets/intro.js` | `QBoIntro`: the startup animation. Not part of the rewards, but it lives in the Animation studio too. |
| `assets/style.css` (`.timer-achievement`) | Reward label/modal layout, the lift of the timer block, and the `html[data-reward-motion]` switch. |

## How an event flows

1. `app.js` builds an event (`records`, `special`, `barrier`, `rusty`, `recovered`, `worst`, `status`, `time`).
2. `CTEffects.plan(event)` returns `{ id, card, data }`. Solves under `MIN_REWARD_SOLVE` (2.5 s) always return `slip`, whatever else happened.
3. `Motion.celebrate` runs `CTRewardFX.play(plan)` for effects, or just `present(card)` when motion is off.
4. `present(card)` makes the label. With `card.tier` it becomes a rank card (same CSS as Overview); otherwise it is a plain card whose big number is gold, amber, green or neutral.

## The idea

Every rank is the **same object**, the QBo corner piece, made of something better. It begins with what the ground gives, goes through fire and crystal, and ends in the sky (Alejo's order, 2026-12-28), so it can be read without the numbers:

| Level | Title | Piece | Where it belongs | Rusty | What it adds when it unlocks |
| --- | --- | --- | --- | --- | --- |
| 0 | not ranked yet | a plaster mould of the piece that takes one pellet of clay per solve, full at 500 | | | none |
| 1 | Sub 60 | `clay` | ground | dried and cracked | lands soft and squashes |
| 2 | Sub 45 | `stone` | ground | overgrown with moss | lands hard, chips fly |
| 3 | Sub 30 | `bronze` | ground | verdigris | arrives glowing and cools |
| 4 | Sub 25 | `steel` | ground: brushed like a watch dial | rust from the edges in, pits, a dull film | sparks, then a glint |
| 5 | Sub 20 | `gold` | ground | rubbed through to the red clay on the edges, crazed | gold dust, then a glint |
| 6 | Sub 15 | `ember` | fire: lava with a cold crust | the fire is nearly out | a dead coal that catches |
| 7 | Sub 12 | `obsidian` | fire: the same lava, cooled to glass | ash settled in the breaks | a light is drawn across it |
| 8 | Sub 10 | `sapphire` | crystal | clouded, dusty | throws moving light on the ground |
| 9 | Sub 8 | `prism` | crystal: it splits light | frosted, no colour | its rainbow sweeps the wall |
| 10 | Sub 7 | `aurora` | sky | grey | a curtain passes over the banner |
| 11 | Sub 6 | `nebula` | sky: gas and stars | the gas has gone dark | the gas stirs and the stars twinkle |
| 12 | Sub 5 | `eclipse` | sky: it blocks the light | the corona dies down | the corona flares |

Level = index in the ladder of its cube + 1 (`C.PUZZLES[kind].ladder`; `SPECIAL` is the 3x3's), and it is also `data-tier` on a card. `CTRank.RANKS` maps it to the material id, and `CTRankWorlds.WORLDS` has its small addition to the unlock under that id.

Each piece lies on a **banner** from its own world, whose pattern spreads out from the piece: potter's rings, a quarry face, hammered copper, turned rings in blued steel, crimson silk, cold ash lit only by the ember, shock rings in struck glass, a brilliant cut, a rainbow on a white wall, the sky as cloth, drifting gas, rings in orbit. The piece's shadow or light on it is real, and it arrives with the piece: `<id>-empty.webp` is the same banner without it, and during an unlock the difference between the two is laid on, wide and vague while the piece is on its way and exact when it is home.

**Before the first title** the card counts in clay, the first rank's own material. `mould-order.webp` is a lossless map: each pixel says which pellet it belongs to (`red + 256 * green`, 1 to 500), so `fill()` in `rank-cards.js` shows exactly as many pellets as there are solves. When the count goes up while the app is open, the new pellets drop in. `node tests/unranked-card.cjs` counts them.

Rules that keep it one family: the piece rests square to you, foot at the bottom right, so it reads as a Q (it is also the logo, `assets/logo/`); the banner supports the piece and goes quiet behind the words (`.rk.scrim`); a rusty piece moves as if it had seized up: it holds still until the pull is strong enough, then gives a little, all at once (`STUCK` and `SLIP` in `rank-cards.js`).

## The moments

| Moment | Effect | What you see |
| --- | --- | --- |
| Ordinary solve | `stop` | one ring on water closes on the time, under a second |
| Under 2.5 s | `slip` | the number loses a screw and hangs crooked |
| Slowest solve | `heavy` | the number is too heavy for its shelf |
| Single record | `glass` | the old record is behind glass; the new one comes through it, and the shock runs out in rings |
| Average record | `level` | the real solves behind it: best and worst step out, the rest settle on one line, under the old one |
| Several records | `spectrum` | one time taken apart into colours, one per record |
| Under a barrier | `dive` | the number drops below a water line that carries the barrier's name |
| Back above it | `surface` | the same water, the other way |
| New title | `unlock` | the card opens and the piece turns once into place, with a small nod to its material; all of it stays inside the card |
| Title rusts / recovers | `weather` / `restore` | the card itself is eaten away, or swept clean |

House rules: the number is the subject. One idea per effect. The more often a moment happens, the shorter it is. No flashes for their own sake, no shaking screen. Nothing square around the number: what comes from it spreads in rings, like a stone in water (`S.water`).

The timer's own motions have styles, chosen in Settings (`assets/timer-styles.js`): Seconds and Thread draw the inspection their way, the start and the stop. Both stops are one wave that leaves the finger and crosses the page once: in Seconds the marks it passes turn to look at it, in Thread it lifts the threads of a cloth. A stop receives `from`, where the page was pressed, or null with the keyboard, which counts as the foot of the page. While the clock runs a press anywhere stops it. Styles must work with the running time hidden. What a style leaves out is Water's, the default. Water uses the same rings: at the start they run outward; during inspection a circle runs out in 15 seconds, drops a ring every second from 12, and is whole and red after 15. `Motion` in `timer-effects.js` only decides which one plays, and owns the voice and the written warning.

## The startup animation

`assets/intro.js`, about four seconds, on pink from the first frame: the Q on its own, it moves over and "Bo" comes out from behind it, the Q closes into the piece, the finished logo stays for more than a second, and the face of the piece is a window through which we go into the app. The Android app has the same one (`android/.../intro/IntroFilm.kt`): change both.

It is one pure function, `QBoIntro.draw(ctx, width, height, seconds)`; the moments are named in `TIMES`. It plays once per session, any key or click skips it, and it stays away when Reward animations is off, when the system asks for reduced motion, and in automated tests (`navigator.webdriver`). `QBoIntro.play({ again: true })` replays it: the Animation studio's "Startup".

## The ranks dialog

Clicking (or pressing Enter on) the Overview rank card opens `ranks()` in `app.js`: all twelve normal cards stacked, Sub 60 first, at the Overview card's 2.3 : 1 proportion and with only their number. Rusty variants are never shown. The rank you hold (`.is-here`) wears a ring; every piece turns only while the pointer moves over its card. The list has no scrollbar (soft fades at both ends instead) and opens scrolled to the current rank. `Rank.mount` runs on the dialog and `Rank.unmount` on its `close` event. The card is only a link on Overview (`rankCard(status, true)` adds `.is-link`). `node tests/ranks-dialog.cjs` covers it (Chrome and Playwright).

## Where a card goes, how long it stays

- **Under the lowest control.** `Motion.place()` puts the card directly under the OK / +2 / DNF row (or under the time when there are no buttons), never over them. It lives in the free area: right of the navigation, left of the solve panel on wide screens, above the solve list on phones.
- **The timer makes room.** If the window is too short for the card to fit under the buttons, the whole timer block (`.focus-row`) slides up by exactly the missing amount through the CSS variable `--reward-lift`. It slides back when the card goes. If even that is not enough the gap shrinks, never the buttons.
- **Quiet cards stay.** There is no timeout. A card (quiet or big) closes when: the next solve starts, the solve it describes is changed or deleted, you click it, you press Esc, or you leave the timer. `Motion.showing` tells the app whether one is up (Esc checks it first).
- **Only big moments dim.** Cards with `modal: true` (titles, records, multi-records, averages) dim and blur the background with `.timer-achievement-shade`. The time and the buttons have a higher z-index than the dimming, so they stay sharp. Quiet cards never dim anything.
- `tests/reward-placement.cjs` drives this in the real timer.

## Motion off

`html[data-reward-motion="off"]` is set when the **Reward animations** preference is off or the device asks for reduced motion. It stops canvas effects and every card animation. Cards still appear, still readable, just still. Any new moving thing must be disabled under that attribute, not under a separate media query.

## Adding an effect

1. Return the new id from `plan()` in `timer-effects.js`, with the data the effect needs.
2. Write `FX.<id>(data)` in `reward-fx.js`. `S.scene(draw, seconds, { gpu })` draws every frame, `S.at(seconds, fn)` waits, `S.move()` animates the live digits, `S.water()` spreads rings around the number, `S.word()` puts a word on the page, `S.card(data.card)` shows the card, and `onCard()` draws inside a rank card, under its words. If it needs a shader, create it first and then call `S.go()`, so the clock starts when the shader is ready. When `S.gpu` is null (no WebGL 2) go straight to the card.
3. Add its studio option in `demoGroups()` / `demoEvent()`, and the id to `tests/effects.test.cjs`.

## Adding a rank, or changing one

1. The pictures: describe the material in `tools/ranks/looks.py` or `looks_light.py`, its banner in `banners.py`, and render them (see `tools/ranks/README.md`).
2. Its colours: a `.rank-card[data-tier="N"]` line and its `.is-rusty` line in `rank-cards.css`.
3. Its id in `RANKS` (`rank-cards.js`), and an entry in `WORLDS` (`reward-ranks.js`; it can be empty). For a new level also extend the ladder of every cube in `core.js` and `TITLES` in `timer-effects.js`.

`tests/effects.test.cjs` fails if any of these is missing. The server serves `/assets/ranks/*.webp` by pattern, so new pictures need no change there.

## Performance

A card at rest is a picture. Only a moving one holds a sheet in memory, three at most, and they are dropped when the card leaves the page. Nothing runs behind a dialog, in a hidden tab, or with **Reward animations** off.

The effects' canvas is made on the first effect that needs it and is hidden, with its textures freed, when nothing plays. It lowers its own resolution if frames come slowly. What happens inside a card waits for its pictures and shaders, with the piece hidden; after three seconds it gives up and the card is simply complete.
