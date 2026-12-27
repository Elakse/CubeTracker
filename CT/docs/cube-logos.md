# Cube logos

The emblem on the white centre of the Speedcube, UV and OG models and of the sticker model.

- **Your switch:** Appearance → Cube logos (`pref.cubeLogos`). It applies to every cube at once, Trainer cards included, without rebuilding anything.
- **Release switch:** `available: false` in `assets/marks.js`. The setting disappears, no cube draws an emblem, and the server stops handing out the image files. Set this before shipping, and leave the image files out of the package.
- **Replacing them (a parody set, say):** put the new images in `assets/` and change the file names in `MODELS` in `assets/marks.js`. Nothing else knows about them.

The emblem belongs to the white centre *sticker*, not to a position, so it stays on white however the cube is held or turned (Blind paints states on a fixed frame, which used to leave it on another colour). `setupCenterMark()` in `cube-realistic.js` draws it.
