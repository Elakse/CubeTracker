# The 2×2 and 4×4 moulds

How they are used is in [puzzles.md](puzzles.md). The two even sizes offer Standard and Speedcube and share that choice; the 3×3 keeps its own. Palette, core and lighting are shared by every size.

## Shape and materials

- [GAN 251 photo](https://www.atoutcubes.com/48987-medium_default/gan-251-m-pro-2x2.jpg) informed the large inward corner radius, small outer radius and exposed seat of the 2×2.
- [MoYu AoSu photo](https://www.atoutcubes.com/18148-thickbox_default/moyu-aosu-wr-m.jpg) informed the wider outer tracks and tighter interior openings on the 4×4. The widths are visual estimates in scene units.
- `CT/assets/piece-mould.js` provides the same deterministic rest poses, per-cap scratch offsets and tint generator, and closed shell clipping used by the 3×3. The seed stays fixed. Translation scales with piece pitch. The 4×4 uses 90% of the base translation and tilt (±0.54° per axis versus ±0.6° on the 2×2).
- `CT/assets/even-cubes.js` builds six distinct faces from the cuts and shoulder profiles, plus 8 or 56 individual recessed bodies and a central seat. Each piece intersects its underside contours with a clearance of .006 in scene units. The resulting shell, all its caps and any emblem share the same local transform. The 4×4 has eight corners, 24 wings and 24 centres. The bodies approximate visible plastic. Hidden mechanical parts are outside the preview.
- On the web, Standard comes from the same CSS stickers as the 3×3 (`stickerMatrix`), and `CT/assets/cube-realistic.js` gives each piece the Speedcube materials and turns it about the centre (`drawEven`). The logo follows a white piece.
- Android sources under `android/app/src/main/kotlin/com/elakse/cube/` use `look/AppearancePage.kt` for selection, `cube/CubePicture.kt` for routing, `cube/FlatCube.kt` for Standard and `cube/CubePainter.kt` for OpenGL. The mobile shader uses the normal Speedcube cap and body passes. Its native renderer has no emblem pass.

## Updating the models

From CT, run `node tools/export-even-cubes.mjs` after changing the moulds. Commit both generated `android/app/src/main/assets/cube/speedcube-{2,4}.bin` files with the source. `evenParts` in `even-cubes.js` gives the order of its parts, which `cube/CubePainter.kt` follows: a cap for each sticker (U, R, F, D, L, B, by rows), a body for each piece by its place (x, then y, then z), and the core. Each piece is turned about the centre of the cube from where it rests when solved. Rest transforms, tints and texture coordinates are baked. The cap colour scale of 250 is paired with the 255/250 gain in CubePainter to preserve highlights above unity. The byte layout belongs to Android's `cube/Gl.kt`.

Run `node --test tests/even-cubes.test.mjs tests/core.test.cjs tests/virtual.test.cjs tests/server.test.mjs` and `node tests/even-appearance.cjs`. Set CT_SHOTS to a folder for screenshots. The browser fixture uses an in-memory library. From android, run `.\gradlew.bat :app:assembleDebug`. On a disposable emulator, open the debug route `appearance`, compare both sizes and both finishes, then return to 3×3.
