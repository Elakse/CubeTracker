/* The emblem printed on the white centre of the 3D cubes. This is the only place that names
   the artwork: the app's switch, the renderer and the server all read it.

   `available` is the release switch. Set it to false and the app ships without any emblem:
   nothing is drawn, the option disappears from Appearance and the server refuses the files,
   so the images can be left out of the package altogether.

   To swap the artwork (a parody, your own logo), add the PNG to assets/ and point the
   entry at it. Fields: file (transparent PNG in assets/), width and height (in pieces),
   roll (degrees), ink ("own" keeps the PNG's colours, "palette" follows the blue sticker,
   or a hex number such as 0x0d73b8). */
(function (root) {
  "use strict";
  const GAN = { file: "gan-logo.png", width: .78, height: .78, roll: 0, ink: "palette" };
  const api = {
    available: true,
    MODELS: {
      speedcube: GAN,
      uv: GAN,
      og: { ...GAN, ink: 0x0d73b8 },
      stickers: { file: "rubiks-logo.png", width: .88, height: .464, roll: -45, ink: "own" },
    },
    /* The emblem for a cube model, or null when it has none. */
    forModel(model) { return api.available ? api.MODELS[model] || null : null; },
    /* Files the server may hand out. */
    files() { return api.available ? [...new Set(Object.values(api.MODELS).map((mark) => mark.file))] : []; },
  };
  root.CT_MARKS = api;
  if (typeof module !== "undefined") module.exports = api;
})(globalThis);
