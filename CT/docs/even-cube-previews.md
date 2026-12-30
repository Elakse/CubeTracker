# 2×2 and 4×4 appearance previews

On the web open **Cube** in the rail (Appearance on Android), select a size, then use the arrows on desktop or the dots or swipe on Android. The two even sizes offer Standard and Speedcube. Size and sample finish are local to that dialog. The 3×3 finish and all solve groups retain their identities. Palette, core and lighting preferences remain global. These samples are solved and can be rotated as a whole. Timer puzzles, layer turns, flat nets, training and replay still use the 3×3 engine.

## Shape and materials

- [GAN 251 photo](https://www.atoutcubes.com/48987-medium_default/gan-251-m-pro-2x2.jpg) informed the large inward corner radius, small outer radius and exposed seat of the 2×2.
- [MoYu AoSu photo](https://www.atoutcubes.com/18148-thickbox_default/moyu-aosu-wr-m.jpg) informed the wider outer tracks and tighter interior openings on the 4×4. The widths are visual estimates in scene units.
- `CT/assets/piece-mould.js` provides the same deterministic rest poses, per-cap scratch offsets and tint generator, and closed shell clipping used by the 3×3. The seed stays fixed. Translation scales with piece pitch. The 4×4 uses 90% of the base translation and tilt (±0.54° per axis versus ±0.6° on the 2×2).
- `CT/assets/even-cubes.js` builds six distinct faces from the cuts and shoulder profiles, plus 8 or 56 individual recessed bodies and a central seat. Each piece intersects its underside contours with a clearance of .006 in scene units. The resulting shell, all its caps and any emblem share the same local transform. The 4×4 has eight corners, 24 wings and 24 centres. The bodies approximate visible plastic. Hidden mechanical parts are outside the preview.
- `CT/assets/app.js` builds Standard from the existing lit CSS stickers. `CT/assets/cube-realistic.js` binds the existing Speedcube face and shell materials and parks the original meshes. The logo follows a white piece.
- Android sources under `android/app/src/main/kotlin/com/elakse/cube/` use `look/AppearancePage.kt` for selection, `cube/CubePicture.kt` for routing, `cube/FlatCube.kt` for Standard and `cube/CubePainter.kt` for OpenGL. The mobile shader uses the normal Speedcube cap and body passes. Its native renderer has no emblem pass.

## Updating the models

From CT, run `node tools/export-even-cubes.mjs` after changing the moulds. Commit both generated `android/app/src/main/assets/cube/speedcube-{2,4}.bin` files with the source. Each Shape has seven indexed parts in U, R, F, D, L, B order followed by the complete ABS assembly. Rest transforms, tints and texture coordinates are baked. The cap colour scale of 250 is paired with the 255/250 gain in CubePainter to preserve highlights above unity. Cross changes rotate the assembly as a unit. The byte layout belongs to Android's `cube/Gl.kt`.

Run `node --test tests/even-cubes.test.mjs tests/core.test.cjs tests/virtual.test.cjs tests/server.test.mjs` and `node tests/even-appearance.cjs`. Set CT_SHOTS to a folder for screenshots. The browser fixture uses an in-memory library. From android, run `.\gradlew.bat :app:assembleDebug`. On a disposable emulator, open the debug route `appearance`, compare both sizes and both finishes, then return to 3×3.
