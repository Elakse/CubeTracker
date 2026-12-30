/* UI and local persistence. No build step; optional local WebGL renderer. */
(() => {
  "use strict";
  const $ = (s, r = document) => r.querySelector(s),
    $$ = (s, r = document) => [...r.querySelectorAll(s)],
    C = CT,
    V = CTVirtual;
  // Rank-card materials are decoration: without them (or without WebGL) the cards fall back to plain CSS.
  const Rank = typeof CTRank !== "undefined" ? CTRank : { layers: () => "", mount() {}, unmount() {} };
  const paths = {
    cube: "m12 3 8 4.5v9L12 21l-8-4.5v-9L12 3Zm0 9 8-4.5M12 12 4 7.5M12 12v9",
    grid: "M3 3h7v7H3zM14 3h7v7h-7zM3 14h7v7H3zM14 14h7v7h-7z",
    timer:
      "M9 2h6m-3 0v3m6 2 2-2M12 10v4l3 2M21 14a9 9 0 1 1-18 0 9 9 0 0 1 18 0Z",
    list: "M8 5h13M8 12h13M8 19h13M3 5h.01M3 12h.01M3 19h.01",
    chart: "m3 17 5-6 5 3 8-10M3 3v18h18",
    plus: "M12 5v14M5 12h14",
    upload: "M12 16V3m-5 5 5-5 5 5M4 16v5h16v-5",
    download: "M12 3v13m-5-5 5 5 5-5M4 16v5h16v-5",
    play: "m8 5 11 7-11 7V5Z",
    pause: "M8 5v14M16 5v14",
    help: "M9.1 9a3 3 0 0 1 5.8 1c0 2-3 2-3 4m.1 3h.01M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0Z",
    "arrow-up-right": "M6 18 18 6M6 6h12v12",
    arrow: "M4 12h16m-6-6 6 6-6 6",
    "trend-up": "m3 17 6-6 4 4 8-8M15 7h6v6",
    "trend-down": "m3 7 6 6 4-4 8 8M15 17h6v-6",
    chevron: "m9 5 7 7-7 7",
    left: "m15 5-7 7 7 7",
    down: "m5 9 7 7 7-7",
    reset: "M3 11a9 9 0 1 1 2 7M3 4v7h7",
    copy: "M9 9h12v12H9zM15 9V3H3v12h6",
    note: "M5 5h14v10l-5 5H5zM14 20v-5h5",
    close: "m6 6 12 12M6 18 18 6",
    search: "M21 21l-5-5M18 10a8 8 0 1 1-16 0 8 8 0 0 1 16 0Z",
    trophy:
      "M8 3h8v7a4 4 0 0 1-8 0V3Zm0 2H3v3a4 4 0 0 0 5 4m8-7h5v3a4 4 0 0 1-5 4m-4 2v6m-5 1h10",
    target:
      "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0Zm-4 0a5 5 0 1 1-10 0 5 5 0 0 1 10 0Zm-5 0h.01",
    calendar: "M3 5h18v16H3zM7 2v6M17 2v6M3 11h18",
    more: "M5 12h.01M12 12h.01M19 12h.01",
    first: "M5 5v14m13-14-9 7 9 7",
    last: "M19 5v14M6 5l9 7-9 7",
    expand: "M3 9V3h6M15 3h6v6M21 15v6h-6M9 21H3v-6",
    check: "m5 12 4 4L19 6",
    trash: "m6 6 12 12M6 18 18 6",
    user: "M20 21a8 8 0 0 0-16 0M12 12a4.5 4.5 0 1 0 0-9 4.5 4.5 0 0 0 0 9Z",
    folder: "M3 7V4h6l2 3h10v13H3V7Z",
    sun: "M12 3v2M12 19v2M3 12h2M19 12h2M5.6 5.6 7 7m10 10 1.4 1.4M5.6 18.4 7 17M17 7l1.4-1.4M16 12a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
    moon: "M20 14.5A8.5 8.5 0 0 1 9.5 4a8.5 8.5 0 1 0 10.5 10.5Z",
    palette:
      "M12 21a9 9 0 1 1 9-9c0 2.2-1.8 3.5-3.8 3.5h-1.9a1.8 1.8 0 0 0-1.3 3c.5.6.3 2.5-2 2.5ZM7.5 12.5h.01M9.6 8.2h.01M14.2 7.6h.01M17 11h.01",
    camera:
      "M15 6 17 9h4v10H3V9h4l2-3h6Zm1 8a4 4 0 1 1-8 0 4 4 0 0 1 8 0Z",
    settings:
      "M10.33 5.30L10.61 2.70L13.39 2.70L13.67 5.30L15.55 6.09L17.59 4.44L19.56 6.41L17.91 8.45L18.70 10.33L21.30 10.61L21.30 13.39L18.70 13.67L17.91 15.55L19.56 17.59L17.59 19.56L15.55 17.91L13.67 18.70L13.39 21.30L10.61 21.30L10.33 18.70L8.45 17.91L6.41 19.56L4.44 17.59L6.09 15.55L5.30 13.67L2.70 13.39L2.70 10.61L5.30 10.33L6.09 8.45L4.44 6.41L6.41 4.44L8.45 6.09ZM15 12a3 3 0 1 1-6 0 3 3 0 0 1 6 0Z",
    warning:
      "M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0ZM12 9v4m0 4h.01",
    layers: "m12 3 9 4.5-9 4.5-9-4.5L12 3Zm9 9-9 4.5L3 12m18 4.5-9 4.5-9-4.5",
    star: "m12 3.6 2.6 5.4 5.9.8-4.3 4.2 1 5.9-5.2-2.8-5.2 2.8 1-5.9L5.5 9.8l5.9-.8L12 3.6Z",
    shuffle: "M3 6h4l10 12h4M17 3l4 3-4 3M3 18h4l3-3.6M14 8.6 17 6M17 21l4-3-4-3",
    blind: "M3 10c2.2 3 5.3 4.5 9 4.5s6.8-1.5 9-4.5M6 13.2 4 16M12 14.5V18M18 13.2l2 2.8",
    type: "M3 18 7.5 6h1L13 18M4.6 14h6.8M15 12.2c.6-.8 1.6-1.2 2.7-1.2 1.8 0 3 1 3 2.9V18m0-3.2c-.7-.5-1.6-.7-2.6-.7-1.6 0-2.8.8-2.8 2s1 2 2.4 2c1.4 0 2.4-.7 3-1.6",
    train: "M6.5 6.5v11M17.5 6.5v11M3.5 9.5v5M20.5 9.5v5M6.5 12h11",
    system: "M3 5h18v11H3zM9 20h6",
    contrast: "M21 12a9 9 0 1 1-18 0 9 9 0 0 1 18 0ZM12 3v18M12 7l5.5-1M12 11h8.8M12 15h8M12 19h4",
    voice: "M11 5 6.5 9H3v6h3.5L11 19V5ZM15 9.2a4 4 0 0 1 0 5.6M18 6.5a8 8 0 0 1 0 11",
    sparkle: "M12 3c.9 5.3 3.7 8.1 9 9-5.3.9-8.1 3.7-9 9-.9-5.3-3.7-8.1-9-9 5.3-.9 8.1-3.7 9-9Z",
    tap: "M9 11.5V5a1.8 1.8 0 0 1 3.6 0v6l4.6 1a2.6 2.6 0 0 1 2 3l-.5 2.6A4.2 4.2 0 0 1 14.600 21h-1.800a4.500 4.500 0 0 1-3.500-1.700L5.500 14.600a1.600 1.600 0 0 1 2.400-2.100L9 13.500",
    mouse: "M12 3a6 6 0 0 1 6 6v6a6 6 0 0 1-12 0V9a6 6 0 0 1 6-6ZM12 7v3",
    dots: "M5 12h.01M12 12h.01M19 12h.01",
    keypad: "M5 5h.01M12 5h.01M19 5h.01M5 12h.01M12 12h.01M19 12h.01M5 19h.01M12 19h.01M19 19h.01",
    net: "M9 3h6v6h6v6h-6v6H9v-6H3V9h6V3ZM9 9h6v6H9V9Z",
    edit: "M4 20h4L19.5 8.5a2.1 2.1 0 0 0-4-4L4 16v4Zm10-14 4 4",
  };
  const icon = (name) =>
    `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.55" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${paths[name] || paths.cube}"/></svg>`;
  const esc = (s) =>
    String(s ?? "").replace(
      /[&<>"']/g,
      (ch) =>
        ({
          "&": "&amp;",
          "<": "&lt;",
          ">": "&gt;",
          '"': "&quot;",
          "'": "&#39;",
        })[ch],
    );
  const fmt = C.format;
  const uid = () => crypto.randomUUID();
  const STORE = "cubetracker.workspace.v2",
    PREF = "cubetracker.preferences.v2";
  const CUBE_PALETTES = {
    classic: { label: "Washed", detail: "Familiar and balanced", colors: Object.fromEntries(Object.entries(C.FACES).map(([f, v]) => [f, v.color])) },
    vivid: { label: "Vivid", detail: "Bright competition colors", colors: { U: "#fafcff", R: "#eb3046", F: "#16bd6b", D: "#ffdb19", L: "#ff821c", B: "#2474ef" } },
  };
  // Graphics quality trades fidelity for frame time. Only the 3D models read
  // it; the standard preview is CSS and costs the same everywhere.
  const CUBE_QUALITY = {
    low: { label: "Low", detail: "No shadows, single-density canvas. For integrated graphics and phones." },
    balanced: { label: "Balanced", detail: "Shadows and the full studio environment. The default." },
    high: { label: "High", detail: "Adds individual geometry and subtle variation to all 54 caps." },
    ultra: { label: "Ultra", detail: "Adds contact occlusion, lens aberration and grain. Wants a discrete GPU." },
    cinematic: { label: "Cinematic", detail: "Photographs it: defocus, halation, lens distortion and a film grade." },
  };
  // Model definitions never own colors: every renderer consumes the same palette.
  const CUBE_MODELS = {
    standard: { label: "Standard", detail: "Simple, crisp faces" },
    tiles: { label: "Tiles", detail: "Raised tiles · polished black plastic" },
    stickers: { label: "Stickers", detail: "Thin stickers · satin black plastic" },
    speedcube: { label: "Speedcube", detail: "Sculpted, stickerless pieces" },
    uv: { label: "UV Speedcube", detail: "The same pieces under a cured UV coat" },
    og: { label: "OG Speedcube", detail: "Classic vinyl stickers on sculpted plastic" },
  };
  // What the internals are moulded from, seen through the gaps and while a
  // layer turns. Colour only: the plastic's finish belongs to the renderer,
  // which keys CORE_FINISH off these same ids.
  // The 2x2 and the 4x4 come in two of the models. Until one is chosen for them, they follow the 3x3.
  const EVEN_MODELS = ["standard", "speedcube"];
  const evenFinish = () => pref.evenFinish ?? (pref.cubeFinish === "standard" ? "standard" : "speedcube");
  const modelsFor = (size) => (size === 3 ? Object.keys(CUBE_MODELS) : EVEN_MODELS);
  const finishFor = (size) => (size === 3 ? pref.cubeFinish : evenFinish());
  const setFinish = (size, model) => { pref[size === 3 ? "cubeFinish" : "evenFinish"] = model; };
  const CUBE_CORES = {
    white: { label: "White", swatch: "#4a4d50" },
    black: { label: "Black", swatch: "#16181b" },
    green: { label: "Green", swatch: "#1d7a45" },
  };
  // Choosing a cross fixes only which centre points down. The remaining spin
  // is deterministic but carries no user-facing meaning.
  // Pixel size of the flat-CSS cube at zoom 1, used to shrink it into a box that is too small.
  const CUBE_FIT_SIZE = 230;
  const CUBE_CROSSES = {
    U: { label: "White", rotation: "x2" },
    D: { label: "Yellow", rotation: "" },
    F: { label: "Green", rotation: "x'" },
    B: { label: "Blue", rotation: "x" },
    L: { label: "Orange", rotation: "z'" },
    R: { label: "Red", rotation: "z" },
  };
  const vectorDot = (a, b) => a.reduce((sum, value, i) => sum + value * b[i], 0);
  function rotateForCross(vector, face, inverse = false) {
    const token = CUBE_CROSSES[face]?.rotation;
    if (!token) return [...vector];
    const spec = C.moveSpec(token);
    return C.rotate(vector, spec.axis, spec.angle * (inverse ? -1 : 1)).map(C.snap);
  }
  function orientedStickers(stickers, face) {
    if (!CUBE_CROSSES[face]?.rotation) return stickers;
    return stickers.map(sticker => {
      const shown = { ...sticker };
      for (const key of ["p", "n", "right", "down"])
        shown[key] = rotateForCross(sticker[key], face);
      return shown;
    });
  }
  function orientedMoveSpec(spec, face) {
    if (!spec || !CUBE_CROSSES[face]?.rotation) return spec;
    return {
      ...spec,
      axis: rotateForCross(spec.axis, face),
      select: position => spec.select(rotateForCross(position, face, true)),
    };
  }
  function faceletsFromStickers(stickers) {
    const result = {}, size = Math.sqrt(stickers.length / 6), middle = (size - 1) / 2;
    for (const [face, basis] of Object.entries(C.FACES)) {
      result[face] = Array(size * size);
      for (const sticker of stickers)
        if (vectorDot(sticker.n, basis.n) === 1)
          result[face][(vectorDot(sticker.p, basis.down) + middle) * size + vectorDot(sticker.p, basis.right) + middle] = sticker.face;
    }
    return result;
  }
  function crossQuaternion(face) {
    const token = CUBE_CROSSES[face]?.rotation;
    if (!token) return [0, 0, 0, 1];
    const { axis, angle } = C.moveSpec(token),
      sine = Math.sin(angle / 2);
    return [axis[0] * sine, axis[1] * sine, axis[2] * sine, Math.cos(angle / 2)];
  }
  function multiplyQuaternion(a, b) {
    const [ax, ay, az, aw] = a,
      [bx, by, bz, bw] = b;
    return [
      aw * bx + ax * bw + ay * bz - az * by,
      aw * by - ax * bz + ay * bw + az * bx,
      aw * bz + ax * by - ay * bx + az * bw,
      aw * bw - ax * bx - ay * by - az * bz,
    ];
  }
  function crossTransitionSpec(from, to) {
    const start = crossQuaternion(from),
      end = crossQuaternion(to),
      inverseStart = [-start[0], -start[1], -start[2], start[3]],
      delta = multiplyQuaternion(end, inverseStart);
    if (delta[3] < 0) for (let i = 0; i < 4; i++) delta[i] *= -1;
    const length = Math.hypot(delta[0], delta[1], delta[2]);
    if (length < 1e-7) return null;
    return {
      axis: delta.slice(0, 3).map(value => value / length),
      angle: 2 * Math.atan2(length, Math.max(-1, Math.min(1, delta[3]))),
      select: () => true,
    };
  }
  // The standard preview keeps its own reset angle; all realistic 3D models
  // share the user's preferred orbit captured from the live cube preview.
  const CUBE_ORBITS = {
    standard: { pitch: -25, yaw: -34 },
    threeD: { pitch: -31.3, yaw: -43.324 },
  };
  // Where the 3D cube's reflections come from. Studio is the generated softbox
  // rig; everything else is a photograph, and none of them change the standard
  // preview. The list itself lives in environments.js, next to each entry's HDR
  // and its calibration, so a new environment appears in this selector without
  // anything here being edited.
  const CUBE_ENVIRONMENTS = Object.fromEntries(
    Object.entries(window.CT_ENVIRONMENTS.ENVIRONMENTS)
      .map(([id, { label, detail }]) => [id, { label, detail }]));
  const LIGHTING_CONTROLS = {
    exposure: { label: "Brightness", detail: "Camera exposure", group: "Lights", min: .3, max: 1.6, step: .01 },
    hemi: { label: "Ambient", detail: "Overall shadow lift", group: "Lights", min: 0, max: 2.5, step: .01 },
    key: { label: "Key light", detail: "Main warm light", group: "Lights", min: 0, max: 4, step: .01 },
    rim: { label: "Rim light", detail: "Cool edge separation", group: "Lights", min: 0, max: 3, step: .01 },
    fill: { label: "Fill light", detail: "Opens the dark side", group: "Lights", min: 0, max: 3, step: .01 },
    env: { label: "Reflections", detail: "HDR environment strength", group: "Material", min: 0, max: 2.5, step: .01 },
    gloss: { label: "Clearcoat", detail: "Top-layer reflection", group: "Material", min: 0, max: 1, step: .01 },
    glossRough: { label: "Highlight spread", detail: "Soft to sharp reflections", group: "Material", min: .03, max: .5, step: .005 },
  };

  let pref = {
      target: 10,
      window: 1000,
      inspection: false,
      inspectionVoice: false,
      timerMeanRange: "all",
      trend: "ao12",
      range: 1000,
      insightsRange: 1000,
      active: null,
      theme: "system",
      accent: "qbo",
      cubeMode: "3d",
      cubePalette: "classic",
      cubeFinish: "standard",
      evenFinish: null,
      cubeQuality: "auto",
      cubeEnvironment: "cabin",
      cubeWear: false,
      cubeFloorShadow: true,
      cubeCore: "black",
      cubeCross: "D",
      scrambleAnimation: true,
      rewardAnimations: true,
      timerStyle: "water",
      libraryGroup: true,
      targets: {},   // the time to beat, per category; Insights and the library share it
      cubeLogos: true,
      pressToStart: false,
      mouseClickStart: true,
      hideTimeWhileSolving: true,
      manualInput: false,
      videoRecording: false,
      videoRecordInspection: true,
      cameraDeviceId: "",
      videoResolution: "720",
      videoFps: 30,
      videoMaxSeconds: 0,
      trainerSet: null,
      trainerView: "3d",
      trainerSpeed: 80,
      trainerReps: 12,
      trainerMode: "random",
      blindScheme: null,
      blindFront: null,
      blindLetters: false,
      version: 2,
    },
    state = { categories: [], algSets: null, revision: 0 },
    view = "timer",
    server = false,
    serverPatches = false,   // the server can save one change at a time
    dataLocation = null,     // where the server keeps the library: { path, database }
    saveChain = Promise.resolve(),
    dirty = false,
    writeError = false,
    cacheError = false,
    saveGeneration = 0,
    deferredSaveHandle = 0,
    panelIdleHandle = 0,
    recovery = null,
    demo = null,
    libraryUI = null,        // the solve library's filters, sort and grouping (CTLibrary.defaultState)
    libraryCtl = null,       // the mounted library component, null on every other screen
    insightsCtl = null,      // the mounted insights component, null on every other screen
    blindCtl = null,         // the Blind screen (practice and scheme editor), null elsewhere
    insightsPage = "",       // the screen of Insights that is open, "" for its front
    playCtl = null,
    virtualSessions = new Map(),
    scene = null,
    drawerScene = null,
    appearanceScene = null,
    appearanceSuspendedMainCube = false,
    appearanceLoadToken = 0,
    caseLoadToken = 0,
    appearanceSuspension = Promise.resolve(),
    lightingScene = null,
    lightingState = null,
    lightingReturnView = "timer",
    lightingTab = "light",
    drawerId = null,
    averageDrawer = null,
    latestId = null,
    panelObserver = null,
    sceneIdleHandle = 0,
    panelCount = 0,
    trainerSelection = new Set(),
    trainerThumbs = [],
    trainerObserver = null,
    trainerResizeObserver = null,
    previewHost = null,
    previewCube = null,
    previewIdentity = null,
    previewFailed = false,
    previewDragging = false,
    previewPending = new Set(),
    caseDrawer = null,
    training = null,
    keepPanel = false;
  const PANEL_BATCH = 60;
  const VIDEO_RESOLUTIONS = {
    480: { label: "480p", width: 854, height: 480, bitrate: 850000 },
    720: { label: "720p", width: 1280, height: 720, bitrate: 1500000 },
    1080: { label: "1080p", width: 1920, height: 1080, bitrate: 2800000 },
  };
  const VIDEO_FPS = [24, 30, 60];
  const TIMER_RESTART_COOLDOWN_MS = 1000;
  let currentScramble = C.scramble(),
    scrambleSource = "practice",
    currentPuzzle = "3x3",
    scramblePending = false,
    scrambleWorker = null,
    scrambleRefreshing = false,
    timer = {
      phase: "idle",
      start: 0,
      raf: 0,
      hold: 0,
      inspectStart: 0,
      penalty: "",
      elapsed: 0,
      blockedRelease: false,
      restartAt: 0,
      pending: null,   // an attempt too short to save without asking
    };
  const reduced = matchMedia("(prefers-reduced-motion: reduce)").matches;
  let motion = null, recordCache = null, demoRaf = 0, demoEffect = "sub-10";
  function effects() {
    if (!motion && typeof CTEffects !== "undefined") motion = new CTEffects.Motion(pref.timerStyle);
    return motion;
  }
  function recordProfile() {
    const data = solves();
    const { ladder } = C.PUZZLES[activePuzzle()];
    if (!recordCache || recordCache.data !== data || recordCache.length !== data.length || recordCache.value?.sub.ladder !== ladder)
      recordCache = { data, length: data.length, value: typeof CTEffects !== "undefined" ? CTEffects.profile(data, ladder) : null };
    return recordCache.value;
  }
  let storedPref = {};
  try {
    storedPref = JSON.parse(localStorage.getItem(PREF) || "{}") || {};
    pref = { ...pref, ...storedPref };
  } catch {}
  if (storedPref.version !== 2) {
    // Ranges and the consistency window moved to new defaults.
    pref.range = 1000;
    pref.insightsRange = "all";
    pref.target = 10;
    pref.window = 1000;
    pref.version = 2;
  }
  if (!pref.insightsRangeV1) {
    // Insights used to start from every solve, with its own window setting. Now the range is the only
    // control, and recent form is the useful default. A range chosen on purpose is left alone.
    if (pref.insightsRange === "all") pref.insightsRange = 1000;
    pref.insightsRangeV1 = true;
  }
  pref.window = Math.max(
    5,
    Math.min(10000, Math.round(Number(pref.window) || 1000)),
  );
  pref.target = Math.max(0.01, Math.min(3600, Number(pref.target) || 10));
  if (!["all", "10000", "5000", "1000", "500", "100", "50", "12", "5"].includes(String(pref.timerMeanRange)))
    pref.timerMeanRange = "all";
  if (!["system", "light", "dark", "contrast"].includes(pref.theme))
    pref.theme = "system";
  // Two accents gave their place to others: whoever had them gets what is there now.
  pref.accent = { forest: "qbo", violet: "green" }[pref.accent] || pref.accent;
  if (!["qbo", "ocean", "green", "ember"].includes(pref.accent))
    pref.accent = "qbo";
  if (!Object.hasOwn(CUBE_PALETTES, pref.cubePalette)) pref.cubePalette = "classic";
  if (pref.cubeFinish === "realistic") pref.cubeFinish = "tiles";
  if (!Object.hasOwn(CUBE_MODELS, pref.cubeFinish)) pref.cubeFinish = "standard";
  if (!EVEN_MODELS.includes(pref.evenFinish)) pref.evenFinish = null;
  if (!Object.hasOwn(CUBE_ENVIRONMENTS, pref.cubeEnvironment)) pref.cubeEnvironment = "cabin";
  if (typeof pref.cubeWear !== "boolean") pref.cubeWear = false;
  if (typeof pref.cubeFloorShadow !== "boolean") pref.cubeFloorShadow = true;
  if (!Object.hasOwn(CUBE_CORES, pref.cubeCore)) pref.cubeCore = "black";
  if (!Object.hasOwn(CUBE_CROSSES, pref.cubeCross)) pref.cubeCross = "D";
  // A first guess, not a verdict. Machines that advertise little get the safe
  // level, and nobody is opted into the expensive ones without choosing them.
  if (!Object.hasOwn(CUBE_QUALITY, pref.cubeQuality))
    pref.cubeQuality = matchMedia("(pointer: coarse)").matches || (navigator.hardwareConcurrency || 4) <= 4 ? "low" : "balanced";
  if (typeof pref.scrambleAnimation !== "boolean") pref.scrambleAnimation = true;
  if (typeof pref.rewardAnimations !== "boolean") pref.rewardAnimations = true;
  if (!Object.hasOwn(CTTimerStyles.STYLES, pref.timerStyle)) pref.timerStyle = CTTimerStyles.DEFAULT;
  if (typeof pref.libraryGroup !== "boolean") pref.libraryGroup = true;
  if (!pref.targets || typeof pref.targets !== "object" || Array.isArray(pref.targets)) pref.targets = {};
  if (typeof pref.cubeLogos !== "boolean") pref.cubeLogos = true;
  delete pref.libraryT;
  if (typeof pref.mouseClickStart !== "boolean") pref.mouseClickStart = true;
  if (typeof pref.hideTimeWhileSolving !== "boolean") pref.hideTimeWhileSolving = true;
  if (typeof pref.manualInput !== "boolean") pref.manualInput = false;
  if (typeof pref.videoRecording !== "boolean") pref.videoRecording = false;
  if (typeof pref.videoRecordInspection !== "boolean") pref.videoRecordInspection = true;
  if (typeof pref.cameraDeviceId !== "string") pref.cameraDeviceId = "";
  if (!Object.hasOwn(VIDEO_RESOLUTIONS, String(pref.videoResolution)))
    pref.videoResolution = "720";
  pref.videoFps = Number(pref.videoFps);
  if (!VIDEO_FPS.includes(pref.videoFps)) pref.videoFps = 30;
  // 0 means "keep every recording". Anything above is a ceiling in seconds on
  // the solve itself, not on the clip.
  pref.videoMaxSeconds = Math.round(Number(pref.videoMaxSeconds));
  if (!Number.isFinite(pref.videoMaxSeconds) || pref.videoMaxSeconds < 0) pref.videoMaxSeconds = 0;
  pref.videoMaxSeconds = Math.min(3600, pref.videoMaxSeconds);
  const darkQuery = matchMedia("(prefers-color-scheme: dark)");
  function resolvedTheme() {
    return ["light", "dark", "contrast"].includes(pref.theme)
      ? pref.theme
      : darkQuery.matches
        ? "dark"
        : "light";
  }
  function applyTheme() {
    const theme = resolvedTheme(),
      dark = theme !== "light",
      root = document.documentElement;
    if (root) {
      root.dataset.theme = theme;
      root.dataset.accent = pref.accent;
    }
    if (typeof getComputedStyle === "function") {
      const palette = getComputedStyle(root);
      const mark = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 40 40"><rect width="40" height="40" rx="12" fill="${palette.getPropertyValue("--solid").trim()}"/><path d="m20 8 11 6v12l-11 6-11-6V14zm0 12 11-6M20 20 9 14m11 6v12" fill="none" stroke="${palette.getPropertyValue("--solid-fg").trim()}" stroke-width="2"/></svg>`;
      $('link[rel="icon"]')?.setAttribute("href", `data:image/svg+xml,${encodeURIComponent(mark)}`);
    }
    $("#theme-color")?.setAttribute(
      "content",
      theme === "contrast" ? "#000000" : dark ? "#0c0f0d" : "#f5f6f2",
    );
    $$('[data-theme-choice]').forEach((choice) =>
      choice.classList.toggle("active", choice.dataset.themeChoice === pref.theme),
    );
    $$('[data-accent-choice]').forEach((choice) => {
      const active = choice.dataset.accentChoice === pref.accent;
      choice.classList.toggle("active", active);
    });
  }
  darkQuery.addEventListener?.("change", () => {
    if (pref.theme === "system") applyTheme();
  });
  /* Something the whole page wears at once: the old look melts into the new one. */
  function crossFade(apply) {
    if (reduced || typeof document.startViewTransition !== "function") { apply(); return; }
    document.startViewTransition(apply).ready.catch(() => {});
  }
  // The simple cube is laid out at a fixed size; this makes it as large as its place in the Cube dialog.
  function sizeDialogCube() {
    const room = Math.min(window.innerHeight * .5, window.innerWidth * .3, 430);
    document.documentElement.style.setProperty("--look-zoom", Math.max(.8, room / 292).toFixed(3));
  }
  window.addEventListener("resize", sizeDialogCube);
  applyTheme();
  // One switch for every reward: effects, the rank cards' moving materials and the title label.
  // Off by choice (Settings) or because the device asks for reduced motion.
  const reducedMotion = matchMedia("(prefers-reduced-motion: reduce)");
  function applyRewardMotion() {
    document.documentElement.dataset.rewardMotion = pref.rewardAnimations && !reducedMotion.matches ? "on" : "off";
  }
  reducedMotion.addEventListener?.("change", applyRewardMotion);
  applyRewardMotion();
  function savePref() {
    try {
      localStorage.setItem(PREF, JSON.stringify(pref));
    } catch {}
  }
  function active() {
    return (
      demo ||
      state.categories.find((c) => c.id === pref.active) ||
      state.categories[0] ||
      null
    );
  }
  // The virtual cube stands in for the timer on the Timer screen and in a Trainer round.
  const virtualTimer = () => (view === "timer" || view === "training") && V.isVirtual(active()) && !demo;
  // Manual time input: digits are typed instead of timed (physical categories only).
  const manualEntry = { text: "", penalty: "" };
  const manualMode = () => pref.manualInput && !demo && ["timer", "training"].includes(view) && !V.isVirtual(active());
  function manualClear() {
    manualEntry.text = "";
    manualEntry.penalty = "";
  }
  function manualMarkup() {
    if (!manualEntry.text && !manualEntry.penalty) return null;
    const flag = manualEntry.penalty ? `<small class="manual-flag">${manualEntry.penalty}</small>` : "";
    return `${esc(C.typedTime(manualEntry.text || "0"))}${flag}<span class="manual-caret"></span>`;
  }
  function manualRefresh() {
    const digits = $("#timer-digits"), markup = manualMarkup();
    if (digits && markup) digits.innerHTML = markup;
  }
  function manualHint() {
    if (!manualMode()) return "";
    const keys = view === "training" ? [["Enter", "save"], ["Esc", "end round"]] : [["Enter", "save"], ["+", "+2"], ["D", "DNF"]];
    return `<div class="manual-hint" aria-hidden="true">${keys.map(([key, label]) => `<span><kbd>${key}</kbd>${label}</span>`).join("")}</div>`;
  }
  function manualKey(e) {
    if (e.ctrlKey || e.metaKey || e.altKey) return false;
    const typed = manualEntry.text, key = e.key;
    let handled = true;
    if (/^\d$/.test(key)) manualEntry.text += typed.length < (/[.:]/.test(typed) ? 9 : 6) ? key : "";
    else if (key === "." || key === ":") { if (!typed.includes(key)) manualEntry.text += key; }
    else if (key === "Backspace") manualEntry.text = typed.slice(0, -1);
    else if (key === "Escape" && (typed || manualEntry.penalty)) manualClear();
    else if (view === "timer" && key === "+") manualEntry.penalty = manualEntry.penalty === "+2" ? "" : "+2";
    else if (view === "timer" && (key === "-" || key.toLowerCase() === "d")) manualEntry.penalty = manualEntry.penalty === "DNF" ? "" : "DNF";
    else if ((key === "Enter" || e.code === "Space") && !e.target.closest?.("button:not(.timer-surface), a, select")) { if (key === "Enter" && !e.repeat) manualSave(); }
    else handled = false;
    if (!handled) return false;
    e.preventDefault();
    if (key !== "Enter" && e.code !== "Space") manualBegin();
    return true;
  }
  // The first keystroke after a save starts a fresh entry.
  function manualBegin() {
    if (timer.phase === "stopped") {
      motion?.clear();
      setTimerPhase("idle");
      if ($("#timer-result")) $("#timer-result").innerHTML = "";
    }
    const digits = $("#timer-digits"), markup = manualMarkup();
    if (digits) digits.innerHTML = markup || "0.00";
  }
  function manualSave() {
    if (!manualEntry.text && manualEntry.penalty !== "DNF") {
      toast("Type a time first.");
      return;
    }
    let time;
    try {
      time = manualEntry.text ? C.parseTime(C.typedTime(manualEntry.text)) : { rawMs: 0, penalty: "" };
    } catch (err) {
      toast(err.message, true);
      return;
    }
    const penalty = manualEntry.penalty;
    if (view === "training") {
      manualClear();
      finishTrainingAttempt(Math.floor(time.rawMs / 10) / 100);
      return;
    }
    if (scramblePending) {
      toast("Preparing scramble…");
      return;
    }
    if (!active()) {
      openCategory("Create a category to start recording.");
      return;
    }
    manualClear();
    commitPhysicalSolve(time.rawMs, penalty, false);
  }
  function virtualSession(category = active()) {
    if (!virtualSessions.has(category.id)) virtualSessions.set(category.id, new V.Attempt(C.scramble(), CUBE_CROSSES[pref.cubeCross].rotation));
    return virtualSessions.get(category.id);
  }
  function saveVirtual(categoryId, result) {
    const category = state.categories.find(c => c.id === categoryId);
    if (!V.isVirtual(category)) return;
    const solve = { ...result, id: uid(), date: new Date().toISOString(), note: "" };
    category.solves.push(solve);
    latestId = solve.id;
    persist(false, false, putSolve(solve, category));
    renderSidebar();
  }
  function addVirtualCategory() {
    let category = state.categories.find(c => V.isVirtual(c) && c.puzzle === "3x3");
    if (!category) {
      state.archivedCategories ||= [];
      const index = state.archivedCategories.findIndex(c => V.isVirtual(c) && c.puzzle === "3x3");
      category = index >= 0 ? state.archivedCategories.splice(index, 1)[0] : { id: uid(), name: "3x3 Virtual", type: "virtual", puzzle: "3x3", solves: [] };
      state.categories.push(category);
      persist();
    }
    pref.active = category.id; demo = null; latestId = null; resetLibrary(); savePref(); render();
  }
  const algSets = () => state.algSets || [];
  const activeSet = () =>
    algSets().find((set) => set.id === pref.trainerSet) || algSets()[0] || null;
  const emptyStats = () => ({
    attempts: 0,
    best: null,
    total: 0,
    last: null,
    lastDate: null,
  });
  const favouriteAlg = (entry) =>
    entry.algs.find((alg) => alg.id === entry.favoriteId) || entry.algs[0];
  const findCase = (id) => activeSet()?.cases.find((entry) => entry.id === id);
  function newCase(name, groupId, moves) {
    const algs = moves.map((text) => ({ id: uid(), moves: text }));
    return {
      id: uid(),
      name,
      groupId,
      algs,
      favoriteId: algs[0].id,
      stats: emptyStats(),
    };
  }
  // The preloaded sets are instantiated once, so ids are stable and everything
  // the user adds afterwards lives beside them. A set the user deletes stays
  // deleted; it can be brought back from the Trainer's set menu.
  function seedAlgSets() {
    if (typeof CT_TRAINER === "undefined") return false;
    if (!state.algSets) {
      state.algSets = CT_TRAINER.SETS.map(buildSeedSet);
      return true;
    }
    // Upgrade a user-created empty placeholder when a matching built-in ships.
    // This is intentionally narrower than auto-adding every missing set: a
    // built-in the user deliberately deleted must stay deleted.
    let changed = false;
    for (const seed of CT_TRAINER.SETS) {
      if (algSets().some((set) => set.builtin === seed.builtin)) continue;
      const placeholder = algSets().find(
        (set) =>
          !set.builtin &&
          !set.groups.length &&
          !set.cases.length &&
          set.name.toLowerCase() === seed.name.toLowerCase(),
      );
      if (!placeholder) continue;
      const completed = buildSeedSet(seed);
      Object.assign(placeholder, completed, { id: placeholder.id });
      changed = true;
    }
    return changed;
  }
  function buildSeedSet(seed) {
    const set = {
      id: uid(),
      name: seed.name,
      builtin: seed.builtin || null,
      groups: [],
      cases: [],
    };
    for (const group of seed.groups) {
      const created = { id: uid(), name: group.name };
      set.groups.push(created);
      for (const entry of group.cases)
        set.cases.push(newCase(entry.name, created.id, entry.algs));
    }
    return set;
  }
  function solves() {
    return active()?.solves || [];
  }
  function dated(s) {
    return s.date ? new Date(s.date) : null;
  }
  // One formatter each: building a new one per solve is what made long histories slow.
  const DAY_LABEL = new Intl.DateTimeFormat("en", { month: "short", day: "numeric" }),
    DAY_FULL = new Intl.DateTimeFormat("en", { month: "long", day: "numeric", year: "numeric" }),
    DATE_TIME = new Intl.DateTimeFormat("en", { month: "short", day: "numeric", year: "numeric", hour: "numeric", minute: "2-digit" });
  function shortDate(s) {
    const d = dated(s);
    return d ? DAY_LABEL.format(d) : "Unknown date";
  }
  function longDate(s) {
    const d = dated(s);
    return d ? DATE_TIME.format(d) : s.originalDate || "Unknown date";
  }
  // The local day of a solve never changes, so it is worked out once per solve.
  const solveDays = new WeakMap();
  function solveDay(s) {
    if (!solveDays.has(s)) {
      const d = dated(s);
      solveDays.set(s, d && Number.isFinite(d.getTime()) ? localDay(d) : null);
    }
    return solveDays.get(s);
  }
  function localDay(date) {
    return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, "0")}-${String(date.getDate()).padStart(2, "0")}`;
  }
  function currentRange() {
    return view === "insights" ? pref.insightsRange : pref.range;
  }
  function rangeSolves() {
    const a = solves(),
      r = currentRange();
    return r === "all" ? a : a.slice(-Number(r));
  }
  function meanOf(data) {
    let sum = 0,
      valid = 0;
    for (const solve of data) {
      const value = C.value(solve);
      if (!Number.isFinite(value)) continue;
      sum += value;
      valid++;
    }
    return valid ? sum / valid : null;
  }
  function toast(message, error = false, action) {
    const div = document.createElement("div");
    div.className = "toast" + (error ? " error" : "");
    const span = document.createElement("span");
    span.textContent = message;
    div.append(span);
    const dismiss = () => {
      if (!div.isConnected || div.classList.contains("is-leaving")) return;
      div.classList.add("is-leaving");
      setTimeout(() => div.remove(), 280);
    };
    if (action) {
      const b = document.createElement("button");
      b.textContent = action.label;
      b.onclick = () => {
        action.run();
        dismiss();
      };
      div.append(b);
    }
    $("#toast-region").append(div);
    const timeout = setTimeout(dismiss, 3000);
    if (action) {
      const button = div.querySelector("button");
      button?.addEventListener("click", () => clearTimeout(timeout), { once: true });
    }
  }
  function clearToasts() {
    $$(".toast", $("#toast-region")).forEach((toastElement) => {
      toastElement.classList.add("is-leaving");
      setTimeout(() => toastElement.remove(), 280);
    });
  }
  // Where solves are being saved, shown in the Solve library. A problem also marks the
  // library in the sidebar, so it is noticed from any screen.
  function storageState() {
    const connected = server || folderHandle;
    return writeError ? { label: "Save failed", detail: cacheError ? "Export a CSV to keep your times" : "Browser copy kept", warn: true }
      : { label: dirty ? "Saving…" : connected ? "Saved to folder" : "Saved in browser", detail: connected ? "Every change saves by itself" : "Connect a folder to save CSVs", warn: !connected };
  }
  function storageBadge() {
    const { label, detail, warn } = storageState();
    return `<button class="storage-state${warn ? " warn" : ""}" data-action="storage" title="${detail}"><span class="status-dot${warn ? " warn" : ""}"></span><span>${label}</span></button>`;
  }
  function storageStatus() {
    const badge = $(".storage-state");
    if (badge) badge.outerHTML = storageBadge();
    $('.nav-item[data-view="solves"]')?.classList.toggle("needs-attention", writeError);
  }
  function cache(notify = true) {
    try {
      localStorage.setItem(STORE, JSON.stringify({ ...state, dirty }));
      cacheError = false;
      return true;
    } catch {
      if (notify && !cacheError)
        toast(
          "Browser backup is full or unavailable. Export your CSV to keep a copy.",
          true,
        );
      cacheError = true;
      return false;
    }
  }
  // What the next save has to send. A change that names itself (a solve added, edited or
  // removed; the algorithm sets; the lettering schemes) travels alone. Anything else sends
  // the whole library, and so does the save after a failed one.
  const unsaved = { ops: [], whole: false };
  const putSolve = (solve, category = categoryOf(solve.id), index) =>
    category ? { op: "put", category: category.id, solve, ...(index == null ? {} : { index }) } : null;
  const dropSolve = (id, category) => ({ op: "remove", category: category.id, id });
  const setsChanged = () => ({ op: "algSets", value: state.algSets });
  const schemesChanged = () => ({ op: "blindSchemes", value: state.blindSchemes });
  function categoryOf(id) {
    return [...state.categories, ...(state.archivedCategories || [])].find((c) => c.solves.findLast((s) => s.id === id));
  }
  async function sendChanges(method, body) {
    const res = await fetch("/api/library", {
      method,
      headers: { "Content-Type": "application/json", Prefer: "return=minimal" },
      body: JSON.stringify({ revision: state.revision, ...body }),
    });
    const data = await res.json();
    if (!res.ok) throw Object.assign(new Error(data.error || "Could not save your solves."), { status: res.status });
    state.revision = data.revision;
    // Only the file names are taken from a full save: adopting the rest would undo an
    // edit made while it was in flight.
    for (const c of data.categories ? state.categories : [])
      c.file = data.categories.find((d) => d.id === c.id)?.file || c.file;
  }
  /* Takes the library as the server has it, with these changes and any still waiting on top. */
  async function rebase(ops = []) {
    const res = await fetch("/api/library"), data = await res.json();
    if (!res.ok) throw new Error(data.error || "Your solves could not be read.");
    delete data.capabilities; delete data.location;
    CTLibraryOps.applyOps(data, [...ops, ...unsaved.ops]);
    state = data;
    recordCache = null;
    if (!state.categories.some((c) => c.id === pref.active)) { pref.active = state.categories[0]?.id || null; savePref(); }
    if (!timerBusy()) render();
  }
  function persist(preserveRecordCache = false, defer = false, change = null) {
    if (!preserveRecordCache) recordCache = null;
    dirty = true;
    const generation = ++saveGeneration;
    // The local server is the durable copy. Large libraries routinely exceed
    // the browser's small storage quota, so only create the full browser copy
    // in standalone mode (or as a last-resort recovery after a server error).
    const cached = server ? true : cache();
    storageStatus();
    if (!server) {
      if (folderHandle) saveFolder();
      else {
        dirty = !cached;
        writeError = !cached;
        if (cached) cache();
        storageStatus();
      }
      return Promise.resolve();
    }
    if (change && serverPatches && !writeError) unsaved.ops.push(change);
    else unsaved.whole = true;
    const enqueue = () => {
      deferredSaveHandle = 0;
      saveChain = saveChain.then(async () => {
        const { ops, whole } = unsaved;
        if (!whole && !ops.length) return;   // an earlier save in the queue already took it
        unsaved.ops = [];
        unsaved.whole = false;
        try {
          if (whole)
            await sendChanges("PUT", {
              categories: state.categories,
              algSets: state.algSets,
              blindSchemes: state.blindSchemes || null,
              categoryTypesVersion: state.categoryTypesVersion,
              archivedCategories: state.archivedCategories || [],
            });
          else await sendChanges("PATCH", { ops }).catch(async (error) => {
            // The library moved on: another window, or another device through the cloud. A few named
            // changes can go on top of what is there now.
            if (error.status !== 409) throw error;
            await rebase(ops);
            await sendChanges("PATCH", { ops });
          });
          account?.changed();
          writeError = false;
          if (generation === saveGeneration || (!unsaved.whole && !unsaved.ops.length)) dirty = false;
          try {
            localStorage.removeItem(STORE);
          } catch {}
          storageStatus();
        } catch (e) {
          unsaved.whole = true;
          writeError = true;
          dirty = true;
          cache(false);
          storageStatus();
          toast(e.message, true);
        }
      });
    };
    if (defer) {
      if (deferredSaveHandle) {
        if (typeof cancelIdleCallback === "function") cancelIdleCallback(deferredSaveHandle);
        else clearTimeout(deferredSaveHandle);
      }
      const schedule = () => enqueue();
      deferredSaveHandle = typeof requestIdleCallback === "function"
        ? requestIdleCallback(schedule, { timeout: 1200 })
        : setTimeout(schedule, 80);
      return Promise.resolve();
    }
    enqueue();
    return saveChain;
  }
  const holds = (handle, name) => handle.getFileHandle(name).then(() => true, () => false);
  let folderHandle = null,
    folderManifestText = null,
    folderChain = Promise.resolve();
  async function readFolderManifest(handle) {
    try { return await (await handle.getFileHandle(".cubetracker.json")).getFile().then(file => file.text()); }
    catch (error) { if (error.name === "NotFoundError") return null; throw error; }
  }
  function saveFolder() {
    const generation = saveGeneration,
      metadata = structuredClone(state),
      snapshot = metadata.categories;
    folderChain = folderChain.then(async () => {
      try {
        if (await readFolderManifest(folderHandle) !== folderManifestText) throw new Error("This folder changed in another window. Reconnect before saving to protect both copies.");
        for (const c of snapshot) {
          const name =
            c.file ||
            `${c.name.replace(/[^a-zA-Z0-9-]/g, "-").slice(0, 40) || "category"}-${c.id.slice(0, 8)}.csv`;
          const handle = await folderHandle.getFileHandle(name, {
            create: true,
          });
          const writable = await handle.createWritable();
          await writable.write(C.exportCSV(c.solves));
          await writable.close();
          const live = state.categories.find((x) => x.id === c.id);
          c.file = name;
          if (live) live.file = name;
        }
        const manifestHandle = await folderHandle.getFileHandle(".cubetracker.json", { create: true });
        const manifestWriter = await manifestHandle.createWritable();
        const manifestText = JSON.stringify(metadata);
        await manifestWriter.write(manifestText);
        await manifestWriter.close();
        folderManifestText = manifestText;
        if (generation === saveGeneration) dirty = false;
        writeError = false;
        cache();
        storageStatus();
      } catch (e) {
        dirty = true;
        writeError = true;
        cache();
        storageStatus();
        toast(
          `Folder save failed: ${e.message}. Your browser copy is retained.`,
          true,
        );
      }
    });
    return folderChain;
  }
  async function connectFolder() {
    try {
      if (!window.showDirectoryPicker) {
        toast(
          "Use Start CubeTracker.cmd for automatic CSV saving, or export a CSV from the library.",
          true,
        );
        return;
      }
      const selectedFolder = await showDirectoryPicker({
        id: "cubetracker",
        mode: "readwrite",
      });
      if (await holds(selectedFolder, "library.db") || await holds(selectedFolder, "data-location.json")) throw new Error("This folder belongs to the installed app. Open Start CubeTracker.cmd there.");
      const recent = await selectedFolder.getFileHandle(".cubetracker.journal").then((h) => h.getFile()).catch(() => null);
      if (recent?.size) throw new Error("This folder has solves the launcher has not finished filing. Open Start CubeTracker.cmd there first.");
      const manifestText = await readFolderManifest(selectedFolder);
      if (manifestText) {
        const saved = JSON.parse(manifestText), current = [...state.categories, ...(state.archivedCategories || [])];
        const preservesExisting = [...(saved.categories || []), ...(saved.archivedCategories || [])].every(old => {
          const local = current.find(c => c.id === old.id);
          const records = new Map(local?.solves.map(s => [s.id, JSON.stringify(s)]));
          return local && V.typeOf(local) === V.typeOf(old) && old.solves.every(s => records.get(s.id) === JSON.stringify(s));
        });
        if (!preservesExisting) throw new Error("This folder already has a different workspace. Open its launcher to preserve its full history.");
      }
      folderHandle = selectedFolder;
      folderManifestText = manifestText;
      await persist();
      closeDialog();
      toast("Folder connected. Category CSVs will update after every change.");
    } catch (e) {
      if (e.name !== "AbortError") toast(e.message, true);
    }
  }
  function renderIcons(root = document) {
    $$("[data-icon]", root).forEach(
      (el) => (el.innerHTML = icon(el.dataset.icon)),
    );
  }
  function renderSidebar() {
    const cat = active();
    const categoryButton = c => `<button class="category-item ${cat?.id === c.id && !demo ? "active" : ""}" data-category="${esc(c.id)}" title="${esc(c.name)}"><span class="category-dot"></span><span class="category-name">${esc(c.name)}</span><span class="category-count">${c.solves.length.toLocaleString()}</span></button>`;
    const physical = state.categories.filter(c => !V.isVirtual(c)), virtual = state.categories.filter(V.isVirtual);
    $("#category-list").innerHTML = physical.map(categoryButton).join("") +
      '<div class="category-subheading">Virtual</div>' + virtual.map(categoryButton).join("") +
      (virtual.some(c => c.puzzle === "3x3") ? "" : '<button class="category-item category-restore" data-action="virtual-category" title="Add or restore 3x3 Virtual">'+icon("plus")+'3x3 Virtual</button>');
    $$("[data-view]").forEach((b) => {
      b.classList.toggle("active", b.dataset.view === view);
      b.setAttribute(
        "aria-current",
        b.dataset.view === view ? "page" : "false",
      );
    });
    $("#footer-meta").textContent = demo
      ? "Demo dataset · not saved"
      : cat
        ? `${cat.name} · ${cat.solves.length.toLocaleString()} solve${cat.solves.length === 1 ? "" : "s"}`
        : "No category";
    storageStatus();
  }
  function categorySelect() {
    const option = c => `<option value="${esc(c.id)}" data-note="${c.solves.length.toLocaleString()}"${V.isVirtual(c) ? ' data-look="virtual"' : ""} ${c.id === active()?.id ? "selected" : ""}>${esc(c.name)}</option>`,
      virtual = state.categories.filter(V.isVirtual);
    return `<select class="category-switch" data-dd="compact" aria-label="Active category" data-control="category">${virtual.map(option).join("") || '<option value="__virtual__" data-look="virtual">3x3 Virtual</option>'}${demo ? "<option>Demo dataset</option>" : !active() ? '<option value="" disabled selected>No category</option>' : ""}${state.categories.filter(c => !V.isVirtual(c)).map(option).join("")}<option value="__new__" data-look="new">New category</option></select>`;
  }
  function rangeSelect() {
    const r = String(currentRange()),
      counts =
        view === "insights" ? [50, 100, 500, 1000, 10000] : [50, 100, 500, 1000];
    return `<select class="period-select" data-dd="compact" aria-label="Solve range" data-control="range"><option value="all" ${r === "all" ? "selected" : ""}>All solves</option>${counts.map((n) => `<option value="${n}" ${r === String(n) ? "selected" : ""}>Last ${n.toLocaleString()} solves</option>`).join("")}</select>`;
  }
  /* Title and category sit together at the top left of every screen, the Timer included.
     categories = false is for screens that have no category (Trainer, Blind). */
  function heading(title, actions = "", categories = true) {
    return `<div class="page-heading"><div class="page-title${categories ? " names-category" : ""}"><h1>${title}</h1>${categories ? categorySelect() : ""}</div><div class="heading-actions">${actions}</div></div>`;
  }
  function banners() {
    return (
      (demo
        ? '<div class="banner"><span><span class="chip demo">DEMO</span> Sample data. Nothing is saved.</span><button class="btn-link" data-action="exit-demo">Exit demo ' +
          icon("close") +
          "</button></div>"
        : "") +
      (recovery
        ? '<div class="banner"><span>An unsaved browser copy was found. Download it before continuing.</span><button class="btn-link" data-action="recovery">Recover CSVs</button></div>'
        : "")
    );
  }
  function empty(
    title = "No solves yet",
    text = "Record a solve or import a CSV.",
  ) {
    return `<div class="empty-state"><strong>${title}</strong>${text}<br><button class="btn btn-dark" data-action="practice">${icon("play")}Start solving</button> <button class="btn btn-quiet" data-action="import">Import CSV</button></div>`;
  }
  function miniSpark(values) {
    const v = values.filter(Number.isFinite).slice(-25);
    if (v.length < 2) return "";
    let min = Math.min(...v),
      max = Math.max(...v);
    const pts = v
      .map(
        (x, i) =>
          `${(i / (v.length - 1)) * 75},${26 - ((x - min) / (max - min || 1)) * 22}`,
      )
      .join(" ");
    return `<svg class="metric-spark" viewBox="0 0 78 30" aria-hidden="true"><polyline points="${pts}" fill="none" style="stroke:var(--lime-mid)" stroke-width="1.6"/></svg>`;
  }
  function metrics(a) {
    const s = C.stats(a),
      status = recordProfile()?.sub,
      best = recordProfile()?.averages?.[5],
      ao5 = Number.isFinite(best) ? best : null,
      days = new Set(a.map(solveDay).filter(Boolean)).size;
    const stat = (value, label, hint, cls = "") =>
      `<div class="ov-stat${cls}"><span class="ov-label">${label}</span><b>${value}</b><small>${hint || ""}</small></div>`;
    return `<div class="metric-grid">
${rankCard(status, true)}
<div class="ov-stats">${stat(`${fmt(ao5)}${Number.isFinite(ao5) ? "<i>s</i>" : ""}`, "Global ao5 PB", "All solves · trimmed average", " best")}${stat(`${fmt(s.mean)}${Number.isFinite(s.mean) ? "<i>s</i>" : ""}`, "Mean", `${s.valid.toLocaleString()} completed · ${s.dnf} DNF`)}${stat(s.count.toLocaleString(), "Total solves", `${days} day${days === 1 ? "" : "s"}`)}</div></div>`;
  }
  // The Overview card and the studio's preview. Materials come from rank-cards.css / rank-cards.js;
  // tier 0 (not ranked yet) shows a mould that takes one pellet of clay per solve, up to 500 (--p is how full it is).
  function rankCard(status, link = false) {
    const s = status ? { ...status } : { count: solves().length, ready: false, best: Infinity, tier: 0 };
    const building = !s.ready, title = s.threshold ? `${s.rusty ? "Rusty sub" : "Sub"} ${CTEffects.timeLabel(s.threshold).replace(/s$/, "")}` : "Building your title";
    const value = building ? `${Math.min(s.count, 500)}<span class="unit">/ 500</span>` : `${fmt(s.best)}${Number.isFinite(s.best) ? '<span class="unit">s</span>' : ""}`;
    const foot = !building ? `${fmt(s.current)} now` : building ? `${500 - Math.min(s.count, 500)} ${s.count === 499 ? "solve" : "solves"} to your first title` : `Current 500 · ${fmt(s.current)}${s.rusty ? " · Shake off the rust" : s.threshold ? " · This category" : ""}`;
    return `<div class="metric rank-card${s.rusty ? " is-rusty" : ""}${link ? " is-link" : ""}"${link ? ' role="button" tabindex="0" aria-label="Show all ranks"' : ""} data-tier="${s.tier}" style="--p:${building ? Math.min(s.count, 500) / 500 : 1}">${Rank.layers()}<div class="metric-label">${s.rusty ? "A little oxidation" : "Best 500 · lifetime"}</div><div class="rank-title">${title}</div><div class="metric-value">${value}</div><div class="metric-foot">${foot}</div></div>`;
  }
  // The Overview chart, drawn at the exact size of its box so text and dots keep their shape.
  function trendChart(data, w, h) {
    const n = { ao5: 5, ao12: 12, ao100: 100 }[pref.trend] || 12,
      line = C.rolling(data, n),
      times = data.map(C.value),
      finite = times.filter(Number.isFinite),
      l = 38, r = 12, t = 12, b = 26;
    let min = Infinity, max = -Infinity;
    for (const v of finite) { if (v < min) min = v; if (v > max) max = v; }
    const axis = CTInsightsModel.niceTicks(min, max, Math.max(2, Math.min(5, Math.floor((h - t - b) / 34)))),
      x = (i) => l + (i / Math.max(1, data.length - 1)) * (w - l - r),
      y = (v) => t + (1 - (v - axis.min) / (axis.max - axis.min)) * (h - t - b),
      digits = axis.step % 1 ? 1 : 0;
    let svg = `<svg class="chart" viewBox="0 0 ${w} ${h}" width="${w}" height="${h}" role="img" aria-label="Solve times, rolling average, and trendline">`;
    for (const v of axis.ticks)
      svg += `<line class="gridline" x1="${l}" x2="${w - r}" y1="${y(v)}" y2="${y(v)}"/><text x="${l - 9}" y="${y(v) + 4}" text-anchor="end">${fmt(v, digits)}</text>`;
    // Keep the fastest and slowest solve of each step, so thinning never hides an extreme.
    const step = Math.max(1, Math.ceil(data.length / Math.max(120, w / 2))), shown = new Set([0, data.length - 1]);
    for (let i = 0; i < data.length; i += step) {
      let lo = i, hi = i;
      for (let j = i; j < Math.min(i + step, data.length); j++) {
        if (times[j] < times[lo]) lo = j;
        if (Number.isFinite(times[j]) && (!Number.isFinite(times[hi]) || times[j] > times[hi])) hi = j;
      }
      shown.add(lo).add(hi).add(i);
    }
    let dots = "";
    for (const i of shown) if (Number.isFinite(times[i])) dots += `M${x(i).toFixed(1)},${y(times[i]).toFixed(1)}h0`;
    svg += `<path class="chart-dots" d="${dots}"/>`;
    let d = "", started = false;
    line.forEach((v, i) => {
      if (v == null || !Number.isFinite(v)) { started = false; return; }
      if (started && i % step && i !== line.length - 1) return;
      d += `${started ? "L" : "M"}${x(i).toFixed(1)},${y(v).toFixed(1)}`;
      started = true;
    });
    const flat = d.split("M").filter((part) => part.includes("L")).map((part) => `<path class="chart-fall" fill="url(#chart-fall)" d="M${part}L${part.slice(part.lastIndexOf("L") + 1).split(",")[0]},${h - b}L${part.split(",")[0]},${h - b}Z"/>`).join("");
    svg += `<defs><linearGradient id="chart-fall" x1="0" x2="0" y1="0" y2="1"><stop offset="0" class="ins-stop"/><stop offset="1" class="ins-stop end"/></linearGradient></defs>${flat}<path class="chart-average" d="${d}"/>`;
    // Fitted to the solves themselves, so it shows the direction of the underlying times.
    const fit = CTInsightsModel.regression(times);
    if (fit) {
      const inside = (v) => y(Math.max(axis.min, Math.min(axis.max, v))).toFixed(1);
      svg += `<path class="chart-trend" d="M${x(fit.i0).toFixed(1)},${inside(fit.v0)}L${x(fit.i1).toFixed(1)},${inside(fit.v1)}"/>`;
    }
    const sameDay = shortDate(data[0]) === shortDate(data.at(-1)), labels = w < 380 ? 2 : 4;
    for (let i = 0; i <= labels; i++) {
      const at = Math.round((i / labels) * (data.length - 1)), day = shortDate(data[at]);
      svg += `<text x="${x(at)}" y="${h - 6}" text-anchor="${i === 0 ? "start" : i === labels ? "end" : "middle"}">${sameDay || day === "Unknown date" ? "#" + (at + 1) : day}</text>`;
    }
    return `${svg}<rect class="chart-hit" data-chart="trend" x="${l}" y="${t}" width="${w - l - r}" height="${h - t - b}" fill="transparent"/></svg>`;
  }
  let trendObserver = null;
  function mountTrend() {
    trendObserver?.disconnect();
    trendObserver = null;
    const box = $("#trend-chart");
    if (!box) return;
    const data = rangeSolves();
    if (!data.some((s) => Number.isFinite(C.value(s)))) {
      box.innerHTML = `<div class="empty-chart">${icon("chart")}<strong>${data.length ? "No completed times in this range" : "No data yet"}</strong></div>`;
      return;
    }
    let size = "";
    const paint = () => {
      const w = Math.floor(box.clientWidth), h = Math.floor(box.clientHeight), next = `${w}x${h}`;
      if (w < 80 || h < 60 || next === size) return;
      size = next;
      box.innerHTML = trendChart(data, w, h);
      bindCharts(box);
    };
    paint();
    if (typeof ResizeObserver === "function") {
      trendObserver = new ResizeObserver(() => requestAnimationFrame(paint));
      trendObserver.observe(box);
    }
  }
  function cubePanel() {
    const invalid = !scramblePending && scrambleInvalid();
    const label = scramblePending
      ? "PREPARING…"
      : invalid
        ? "PRACTICE SCRAMBLE · NOT VALID FOR RECORDS"
        : "";
    return `<section class="panel cube-panel"><div class="panel-heading"><div><h2>Scramble</h2>${label ? `<p class="cube-scramble-label${invalid ? " is-flagged" : ""}">${invalid ? icon("warning") : ""}${label}</p>` : ""}</div></div><div id="cube-mount"></div><div class="cube-bottom"><p class="scramble-mini" data-copyable>${esc(currentScramble)}</p><button class="btn btn-dark" data-action="practice">${icon("play")}Solve ${icon("arrow")}</button></div></section>`;
  }
  const activityMonths = () => (innerWidth < 600 ? 3 : innerWidth < 1050 ? 4 : 6);
  /* The calendar, a block per month, with the bubble that says how many solves a day had. Shared with Insights. */
  function monthBlocks(data, countMonths) {
    const dayCounts = new Map();
    for (const s of data) {
      const k = solveDay(s);
      if (k) dayCounts.set(k, (dayCounts.get(k) || 0) + 1);
    }
    const last = new Date();
    last.setHours(12, 0, 0, 0);
    const first = new Date(last.getFullYear(), last.getMonth() - countMonths + 1, 1, 12);
    let max = 1, activeDays = 0, total = 0;
    for (let d = new Date(first); d <= last; d.setDate(d.getDate() + 1)) {
      const n = dayCounts.get(localDay(d)) || 0;
      max = Math.max(max, n); total += n; if (n) activeDays++;
    }
    let months = "";
    for (let m = 0; m < countMonths; m++) {
      const start = new Date(first.getFullYear(), first.getMonth() + m, 1, 12);
      const offset = (start.getDay() + 6) % 7;
      const days = new Date(start.getFullYear(), start.getMonth() + 1, 0).getDate();
      let cells = "";
      for (let i = 0; i < 42; i++) {
        const day = i - offset + 1;
        if (day < 1 || day > days) { cells += '<span class="calendar-blank"></span>'; continue; }
        const date = new Date(start.getFullYear(), start.getMonth(), day, 12), n = dayCounts.get(localDay(date)) || 0;
        const future = date > last, today = localDay(date) === localDay(last);
        const dateLabel = DAY_FULL.format(date);
        const label = `${dateLabel} · ${future ? "Upcoming" : `${n.toLocaleString()} solves`}`;
        cells += `<button class="calendar-day heat-cell${future ? " future" : ""}${today ? " today" : ""}" data-level="${n && !future ? Math.max(1, Math.ceil(Math.sqrt(n / max) * 4)) : 0}" ${future ? "disabled" : ""} aria-label="${label}" data-day-info="${label}" data-day-date="${esc(dateLabel)}" data-day-count="${n}" aria-expanded="false" aria-controls="activity-day-popover" ${today ? 'aria-current="date"' : ""}><span>${day}</span></button>`;
      }
      months += `<div class="activity-month"><h3>${start.toLocaleDateString("en", { month: "short" })}${m === 0 || start.getMonth() === 0 ? `<span>${start.getFullYear()}</span>` : ""}</h3><div class="calendar-weekdays" aria-hidden="true">${["M", "T", "W", "T", "F", "S", "S"].map(x => `<span>${x}</span>`).join("")}</div><div class="month-grid">${cells}</div></div>`;
    }
    return { activeDays, total, html: `<div class="activity-months" style="--months:${countMonths}">${months}</div><div id="activity-day-popover" class="activity-popover" role="status" hidden></div>` };
  }
  function activity(data) {
    const countMonths = activityMonths(), { activeDays, total, html } = monthBlocks(data, countMonths);
    return `<section class="panel panel-pad activity-panel" data-months="${countMonths}"><div class="panel-heading"><h2 title="${activeDays} active days · ${total.toLocaleString()} solves · ${countMonths} months">Activity</h2><div class="heat-legend"><span>Less</span>${[0,1,2,3,4].map(x => `<i class="heat-cell" data-level="${x}"></i>`).join("")}<span>More</span></div></div>${html}</section>`;
  }
  /* The front page: the rank, the figures and the course of the times. What each one means is Insights' job. */
  function overview() {
    const a = rangeSolves(), all = solves(), profile = recordProfile(), pb = (n) => profile?.averages?.[n],
      today = all.filter((s) => solveDay(s) === localDay(new Date())).length,
      figure = (value, label, cls = "") => `<div class="home-figure${cls}"><b>${value}</b><span>${label}</span></div>`;
    return (
      heading("Overview", `${all.length ? "" : '<button class="btn btn-quiet" data-action="demo">Load demo data</button>'}${rangeSelect()}<button class="btn btn-dark" data-action="practice">${icon("play")}Solve</button>`) +
      `<div class="home">${rankCard(profile?.sub, true)}
      <div class="home-figures">${figure(fmt(profile?.best), "best", " best")}${figure(fmt(pb(5)), "best ao5", " best")}${figure(fmt(pb(12)), "best ao12", " best")}${figure(fmt(C.stats(a).mean), "mean")}${figure(all.length.toLocaleString(), "solves")}${figure(today.toLocaleString(), "today")}</div>
      <section class="home-trend"><div class="word-tabs" role="group" aria-label="Average shown">${["ao5", "ao12", "ao100"].map((x) => `<button class="${pref.trend === x ? "active" : ""}" data-trend="${x}">${x}</button>`).join("")}</div><div class="trend-chart" id="trend-chart"></div></section></div>`
    );
  }
  function panelStats() {
    const data = solves(),
      profile = recordProfile(),
      range = pref.timerMeanRange,
      best = Number.isFinite(profile?.best) ? profile.best : null,
      mean = range === "all" ? (profile?.valid ? profile.sum / profile.valid : null) : meanOf(data.slice(-Number(range))),
      ao5 = C.average(data, 5),
      ao12 = C.average(data, 12),
      ao5PB = Number.isFinite(profile?.averages?.[5]) ? profile.averages[5] : null,
      ao12PB = Number.isFinite(profile?.averages?.[12]) ? profile.averages[12] : null;
    return `<div class="panel-stats">${[
      ["best", fmt(best), "All-time single", best != null],
      ["mean", fmt(mean), range === "all" ? "Global · change" : `Last ${Number(range).toLocaleString()} · change`, true],
      ["ao5", fmt(ao5), `PB · ${fmt(ao5PB)}`, data.length >= 5, fmt(ao5PB)],
      ["ao12", fmt(ao12), `PB · ${fmt(ao12PB)}`, data.length >= 12, fmt(ao12PB)],
    ]
      .map(([k, v, hint, enabled, pb]) => `<button class="stat-button" data-stat="${k}" ${enabled ? "" : "disabled"} title="${hint}" aria-label="${k}: ${v}. ${hint}"><strong>${v}</strong><small>${k}${pb ? ` <em>PB ${pb}</em>` : ""}</small></button>`)
      .join("")}</div>`;
  }
  /* How good a time is among the category's own: a colour (from the accent down to grey) and the length of its bar. */
  let gradeCache = null;
  function grade(v) {
    const all = solves();
    if (!gradeCache || gradeCache.all !== all || Math.abs(gradeCache.n - all.length) > 25) {
      const sorted = all.map(C.value).filter(Number.isFinite).sort((a, b) => a - b), at = (p) => sorted[Math.min(sorted.length - 1, Math.floor(p * sorted.length))];
      gradeCache = { all, n: all.length, sorted, low: at(0) * .55 || 0, high: at(.98) || 1 };
    }
    if (!Number.isFinite(v)) return { cls: "graded g3", style: "--f:100%;--w:0" };
    const { sorted, low, high } = gradeCache;
    let a = 0, b = sorted.length;
    while (a < b) { const m = (a + b) >> 1; if (sorted[m] < v) a = m + 1; else b = m; }
    const x = sorted.length > 1 ? Math.min(1, a / (sorted.length - 1)) * 4 : 1, i = Math.min(3, Math.floor(x));
    return { cls: `graded g${i}`, style: `--f:${Math.round((x - i) * 100)}%;--w:${Math.max(.06, Math.min(1, (v - low) / (high - low || 1))).toFixed(3)}` };
  }
  function solveBadges(s) {
    return `${s.video ? `<i class="solve-video-badge" title="Video recorded">${icon("camera")}</i>` : ""}${s.invalidScramble ? `<i class="solve-warn-badge" title="Scramble not valid for records">${icon("warning")}</i>` : ""}`;
  }
  function solveFlagNote(s) {
    return s.invalidScramble ? ", flagged: scramble not valid for records" : "";
  }
  function solveRow(s, n) {
    const t = `${fmt(C.value(s))}${s.penalty === "+2" ? "+" : ""}`;
    const g = grade(C.value(s));
    return `<div class="solve-entry ${g.cls}" style="${g.style}"><button class="solve-entry-open" data-solve="${esc(s.id)}" aria-label="Solve ${n}: ${t}${s.video ? ", with video" : ""}${solveFlagNote(s)}"><span class="solve-entry-time">${t}</span><i class="time-bar"></i><span class="solve-entry-num">${solveBadges(s)}#${n}</span></button><button class="solve-entry-del" data-delete="${esc(s.id)}" tabindex="-1" aria-label="Delete solve ${n}">${icon("trash")}</button></div>`;
  }
  function solveRows(from, to) {
    const all = solves(),
      total = all.length;
    let html = "";
    for (let i = from; i < to && i < total; i++)
      html += solveRow(all[total - 1 - i], total - i);
    return html;
  }
  function refreshSolveVideoBadge(id) {
    const solve = findSolveAnywhere(id),
      button = $$('[data-solve]').find((element) => element.dataset.solve === id),
      number = solve && solves().indexOf(solve) + 1;
    if (!solve?.video || !button || number < 1) return;
    button.setAttribute("aria-label", `${button.getAttribute("aria-label") || `Solve ${number}`}, with video`);
    const label = $(".solve-entry-num", button);
    if (label)
      label.innerHTML = `${solveBadges(solve)}#${number}`;
  }
  // The scramble runs along the top in one line; the cube and the time share the row under it.
  function scrambleLine(refresh = true) {
    return `<div class="focus-top">${refresh ? scrambleWarning() : ""}<div class="focus-scramble-wrap" data-puzzle="${currentPuzzle}"><p class="focus-scramble" data-copyable>${esc(scramblePending ? "Preparing scramble…" : currentScramble)}</p>${refresh ? `<button class="icon-btn focus-scramble-refresh" data-action="new-scramble" title="New scramble" aria-label="New scramble">${icon("reset")}</button>` : ""}</div></div>`;
  }
  function focusPage() {
    const last = solves().find((x) => x.id === latestId),
      total = solves().length;
    panelCount = Math.max(PANEL_BATCH, Math.min(panelCount, total));
    return `<div class="focus-stage timer-card" data-state="${timer.phase}"><div class="focus-main"><div class="stage-corner">${categorySelect()}</div><div class="focus-row">${scrambleLine()}<div class="focus-media"><div id="cube-mount" class="focus-cube"></div><div class="live-camera" style="--camera-aspect:16 / 9"><video id="live-camera-feed" autoplay muted playsinline aria-label="Live recording preview"></video><span class="live-camera-rec"><i></i>REC</span></div></div><div class="focus-time"><button class="timer-surface" id="timer-surface" aria-label="Timer. ${pref.pressToStart ? (pref.inspection ? "Press to start inspection, press again to start the solve." : "Press to start, press again to stop.") : pref.inspection ? "Press to start inspection, then hold and release to start the solve." : "Hold space or press and hold here, then release to start."}"><span class="timer-state sr-only" id="timer-state" role="status">${last ? "SAVED" : "READY"}</span><span class="timer-digits" id="timer-digits">${last ? fmt(C.value(last)) : "0.00"}</span></button>${manualHint()}<div class="timer-result" id="timer-result">${last ? resultControls(last) : ""}</div></div></div></div><aside class="solve-panel">${panelStats()}<div class="solve-list" id="solve-list">${total ? solveRows(0, panelCount) : '<p class="solve-empty">No solves yet</p>'}<div class="solve-sentinel" id="solve-sentinel"${panelCount >= total ? " hidden" : ""}></div></div></aside></div>`;
  }
  function cancelSceneRefresh() {
    if (!sceneIdleHandle) return;
    if (typeof cancelIdleCallback === "function") cancelIdleCallback(sceneIdleHandle);
    else clearTimeout(sceneIdleHandle);
    sceneIdleHandle = 0;
  }
  function cancelPanelRefresh() {
    if (!panelIdleHandle) return;
    if (typeof cancelIdleCallback === "function") cancelIdleCallback(panelIdleHandle);
    else clearTimeout(panelIdleHandle);
    panelIdleHandle = 0;
  }
  function scheduleSceneRefresh() {
    cancelSceneRefresh();
    const refresh = () => {
      sceneIdleHandle = 0;
      if (view !== "timer" || timerBusy() || scramblePending || !$("#cube-mount")) return;
      scene?.destroy();
      scene = new CubeScene($("#cube-mount"), currentScramble, null, { size: C.sizeOf(currentPuzzle) });
      if (pref.cubeMode === "net") scene.setMode("net");
    };
    if (typeof requestIdleCallback === "function") sceneIdleHandle = requestIdleCallback(refresh, { timeout: 900 });
    else sceneIdleHandle = setTimeout(refresh, 80);
  }
  function schedulePanelRefresh() {
    cancelPanelRefresh();
    const refreshPanel = () => {
      panelIdleHandle = 0;
      if (view !== "timer") return;
      if (typeof document.createRange !== "function") return;
      $(".panel-stats")?.replaceWith(document.createRange().createContextualFragment(panelStats()));
      const list = $("#solve-list");
      if (list) {
        const current = solves(),
          total = current.length;
        panelCount = Math.max(PANEL_BATCH, Math.min(panelCount, total));
        // Reconcile the rows on screen against the solves that should be
        // there, matched by id. A recorded solve is still the cheap prepend,
        // but a deletion, an undo or any other reshuffle now rebuilds instead
        // of prepending a duplicate on top of a stale list.
        const wanted = [];
        for (let i = 0; i < panelCount && i < total; i++) wanted.push(current[total - 1 - i].id);
        const shown = $$(".solve-entry:not(.is-leaving)", list).map(
          (entry) => entry.querySelector("[data-solve]")?.dataset.solve,
        );
        const unchanged =
          shown.length === wanted.length && wanted.every((id, i) => id === shown[i]);
        const gone = shown.findIndex((id, i) => id !== wanted[i]);
        const oneGone = !unchanged && gone >= 0 && shown.length >= wanted.length && shown.slice(gone + 1).every((id, i) => id === wanted[gone + i]);
        const prependOnly =
          !unchanged &&
          shown.length > 0 &&
          wanted.length > 0 &&
          shown.length >= wanted.length - 1 &&
          shown.length <= wanted.length &&
          wanted.every((id, i) => i === 0 || id === shown[i - 1]);
        if (prependOnly) {
          list.insertAdjacentHTML("afterbegin", solveRow(current.at(-1), total));
          foldRow($(".solve-entry", list), true);
          $$(".solve-entry:not(.is-leaving)", list)
            .slice(panelCount)
            .forEach((entry) => entry.remove());
        } else if (oneGone) {
          const entry = $$(".solve-entry:not(.is-leaving)", list)[gone];
          entry.classList.add("is-leaving");   // no longer one of them: the numbers skip it while it goes
          foldRow(entry, false);
          if (wanted.length === shown.length) $$(".solve-entry:not(.is-leaving)", list).at(-1).insertAdjacentHTML("afterend", solveRow(current[total - wanted.length], total - wanted.length + 1));
        } else if (!unchanged) {
          const scroll = list.scrollTop;
          panelObserver?.disconnect();
          panelObserver = null;
          list.innerHTML = `${total ? solveRows(0, panelCount) : '<p class="solve-empty">No solves yet</p>'}<div class="solve-sentinel" id="solve-sentinel"${panelCount >= total ? " hidden" : ""}></div>`;
          list.scrollTop = Math.min(scroll, Math.max(0, list.scrollHeight - list.clientHeight));
          bindSolvePanel();
        }
        $$(".solve-entry:not(.is-leaving)", list).forEach((entry, index) => {
          entry.querySelector(".solve-entry-num").textContent = `#${total - index}`;
        });
        const sentinel = $("#solve-sentinel");
        if (sentinel) sentinel.hidden = panelCount >= total;
      }
      scheduleSceneRefresh();
    };
    panelIdleHandle = typeof requestIdleCallback === "function"
      ? requestIdleCallback(refreshPanel, { timeout: 700 })
      : setTimeout(refreshPanel, 60);
  }
  /* A row of the solve panel opens its place, or closes it behind. */
  function foldRow(row, opening) {
    if (reduced || !row?.animate) { if (!opening) row?.remove(); return; }
    const open = { height: `${row.offsetHeight}px`, opacity: 1 }, shut = { height: "0px", opacity: 0, paddingTop: 0, paddingBottom: 0 };
    row.style.overflow = "hidden";
    row.animate(opening ? [shut, open] : [open, shut], { duration: opening ? 340 : 240, easing: "cubic-bezier(.2, .8, .2, 1)" }).onfinish = () => { if (opening) row.style.overflow = ""; else row.remove(); };
  }
  function refreshTimerAfterRecord(last) {
    const card = $(".timer-card");
    if (!card) {
      render();
      return;
    }
    $("#timer-digits").textContent = fmt(C.value(last));
    $("#timer-result").innerHTML = resultControls(last);
    $$(".focus-scramble, .scramble-mini").forEach((element) => {
      element.textContent = scramblePending ? "Preparing scramble…" : currentScramble;
    });
    schedulePanelRefresh();
  }
  // The solve panel grows in batches as it scrolls: appended rows never
  // disturb the rows already on screen, so scrolling stays smooth.
  function bindSolvePanel() {
    const list = $("#solve-list"),
      sentinel = $("#solve-sentinel");
    if (
      !list ||
      !sentinel ||
      typeof IntersectionObserver === "undefined" ||
      panelCount >= solves().length
    )
      return;
    const grow = () => {
      const total = solves().length;
      if (panelCount < total) {
        const next = Math.min(total, panelCount + PANEL_BATCH);
        sentinel.insertAdjacentHTML("beforebegin", solveRows(panelCount, next));
        panelCount = next;
      }
      if (panelCount >= solves().length) {
        sentinel.hidden = true;
        panelObserver?.disconnect();
        panelObserver = null;
      } else {
        panelObserver.unobserve(sentinel);
        panelObserver.observe(sentinel);
      }
    };
    panelObserver = new IntersectionObserver(
      (entries) => {
        if (entries.some((x) => x.isIntersecting)) grow();
      },
      { root: list, rootMargin: "700px 0px" },
    );
    panelObserver.observe(sentinel);
    // Fallback for the cases where the observer is throttled.
    list.addEventListener(
      "scroll",
      () => {
        if (
          panelObserver &&
          list.scrollHeight - list.scrollTop - list.clientHeight < 700
        )
          grow();
      },
      { passive: true },
    );
    // A restored or short list can already sit at the end: top it up once.
    setTimeout(() => {
      if (
        panelObserver &&
        list.isConnected &&
        list.scrollHeight - list.scrollTop - list.clientHeight < 700
      )
        grow();
    }, 0);
  }
  // One control everywhere a penalty can be set: the timer, a solve's dialog and the library rows.
  function penaltyControl(s) {
    return `<span class="penalty-group" role="group" aria-label="Penalty">${[["", "OK"], ["+2", "+2"], ["DNF", "DNF"]].map(([value, label]) => `<button class="penalty-btn${(s.penalty || "") === value ? " active" : ""}" data-penalty="${value}" data-id="${esc(s.id)}" aria-pressed="${(s.penalty || "") === value}">${label}</button>`).join("")}</span>`;
  }
  function resultControls(s) {
    return `${penaltyControl(s)}<button class="icon-btn" data-delete="${esc(s.id)}" aria-label="Delete last solve">${icon("trash")}</button>`;
  }
  // ---- Solve library: the component lives in assets/library.js; this is its glue to the app. ----
  function libraryState() {
    if (!libraryUI) libraryUI = CTLibrary.defaultState({ group: pref.libraryGroup, T: targetTime() });
    libraryUI.T = targetTime();
    return libraryUI;
  }
  function resetLibrary() {
    libraryUI = CTLibrary.defaultState({ group: pref.libraryGroup, T: targetTime() });   // callers repaint the screen next
  }
  function libraryContext() {
    return {
      state: libraryState(),
      solves,
      value: C.value,
      format: fmt,
      average: C.average,
      dateOf: dated,
      stats: () => C.stats(solves()),
      esc,
      icon,
      badges: solveBadges,
      grade,
      open: openSolve,
      penalty: penaltyControl,
      remove: requestDeleteSolve,
      copy: (text) => copyText(text),
      reduced: () => reducedMotion.matches,
      persist: () => {
        pref.libraryGroup = libraryUI.group;
        if (libraryUI.T !== targetTime()) pref.targets[active().id] = libraryUI.T;
        savePref();
      },
    };
  }
  /* The time to beat for this category. Until one is set, the general target is used, unless nearly
     every solve is on the same side of it: a 10-second goal says nothing about 4x4 or 2x2. */
  function targetTime() {
    const own = Number(pref.targets[active().id]);
    if (own > 0) return own;
    const times = solves().slice(-1000).map(C.value).filter(Number.isFinite);
    const under = times.filter((v) => v < pref.target).length / (times.length || 1);
    if (times.length < 5 || (under > 0.03 && under < 0.97)) return pref.target;
    const typical = times.reduce((a, b) => a + b, 0) / times.length;
    return typical < 5 ? Math.max(0.5, Math.round(typical * 2) / 2) : Math.round(typical);
  }
  /* What the library is showing right now, for export. */
  function libraryItems() {
    return libraryCtl ? libraryCtl.results() : CTLibrary.select(solves(), libraryState(), libraryContext());
  }
  /* After a change to the solves: repaint the library in place if it is the screen you are on. */
  function refreshView() {
    if (view === "solves" && libraryCtl) libraryCtl.refresh();
    else render();
  }
  function library() {
    return (
      heading(
        "Solve library",
        `${storageBadge()}<button class="icon-btn tool-btn" data-action="manage" aria-label="Manage category" title="Manage">${icon("folder")}</button><button class="icon-btn tool-btn" data-action="manual" aria-label="Add a time" title="Add a time">${icon("plus")}</button>`,
      ) +
      (solves().length
        ? `<div id="library-host"></div>`
        : empty())
    );
  }
  function bindLibrary() {
    const host = $("#library-host");
    if (host) libraryCtl = CTLibrary.create(host, libraryContext());
  }
  /* What the Insights component needs from the app (see the header of insights.js). */
  function insightsContext() {
    return {
      page: () => insightsPage,
      setPage: (id) => { insightsPage = id; history.replaceState(null, "", `#insights${id ? `/${id}` : ""}`); },
      title: (name, back) => {
        const h1 = $(".page-title h1");
        h1.innerHTML = back ? `<button class="title-back" aria-label="Back to Insights">${icon("left")}<span>${name}</span></button>` : name;
        if (back) h1.firstElementChild.onclick = back;
      },
      all: solves,
      data: rangeSolves,
      status: () => recordProfile()?.sub || { count: solves().length, ready: false, best: Infinity, current: Infinity, threshold: null, tier: 0, rusty: false },
      ladder: () => C.PUZZLES[activePuzzle()].ladder,
      interval: (mean) => CTEffects.interval(mean, C.PUZZLES[activePuzzle()].ladder),
      target: targetTime,
      setTarget: (v) => { pref.targets[active().id] = v; savePref(); },
      value: C.value,
      format: fmt,
      average: C.average,
      rolling: C.rolling,
      dateOf: dated,
      dayLabel: shortDate,
      /* Only what was turned against the clock: the turns of inspection and those of the whole cube are left out. */
      replay: (s) => (s.reconstruction ? { ms: s.rawMs, at: s.reconstruction.moves.slice(s.reconstruction.inspectionCount || 0).filter((m) => !/^[xyz]/.test(m.move)).map((m) => m.atMs) } : null),
      virtual: () => V.isVirtual(active()),
      months: (list, n) => monthBlocks(list, n).html,
      rankLayers: Rank.layers,
      mountRank: Rank.mount,
      unmountRank: Rank.unmount,
      ranks,
      esc,
      icon,
      open: openSolve,
      reduced: () => reducedMotion.matches,
    };
  }
  function insights() {
    return heading("Insights", rangeSelect()) + '<div id="insights-host"></div>';
  }
  function bindInsights() {
    const host = $("#insights-host");
    if (host) insightsCtl = CTInsights.create(host, insightsContext());
  }
  // ---------------------------------------------------------------- Trainer
  // A case is whatever its algorithm solves: the cube on a card is the solved
  // cube with that algorithm run backwards, so a card can never show a case its
  // algorithm does not answer.
  function thumbRotate(v, pitch, yaw) {
    const ry = (yaw * Math.PI) / 180,
      rx = (-pitch * Math.PI) / 180,
      cy = Math.cos(ry),
      sy = Math.sin(ry),
      cx = Math.cos(rx),
      sx = Math.sin(rx),
      x = v[0] * cy + v[2] * sy,
      z = -v[0] * sy + v[2] * cy;
    return [x, v[1] * cx - z * sx, v[1] * sx + z * cx];
  }
  function drawCaseThumb(mount) {
    const state = mount._caseThumb;
    if (state?.realistic) { drawRealisticThumb(mount); return; }
    const canvas = state?.canvas;
    if (!canvas || !canvas.isConnected) return;
    const width = Math.max(1, mount.clientWidth || 160),
      height = Math.max(1, mount.clientHeight || 114),
      ratio = Math.min(devicePixelRatio || 1, 2),
      pixelWidth = Math.round(width * ratio),
      pixelHeight = Math.round(height * ratio);
    if (canvas.width !== pixelWidth || canvas.height !== pixelHeight) {
      canvas.width = pixelWidth;
      canvas.height = pixelHeight;
    }
    const ctx = canvas.getContext("2d"),
      camera = 18,
      project = (point) => {
        const p = thumbRotate(point, state.pitch, state.yaw),
          perspective = camera / (camera - p[2]);
        return { x: p[0] * perspective, y: -p[1] * perspective, z: p[2] };
      },
      same = (a, b) => a.every((value, i) => value === b[i]),
      faces = [];
    for (const face of Object.values(C.FACES)) {
      const normal = thumbRotate(face.n, state.pitch, state.yaw);
      if (normal[2] <= .001) continue;
      const faceCenter = face.n.map((value) => value * 1.51),
        faceCorner = (right, down) => faceCenter.map(
          (value, i) => value + face.right[i] * right * 1.5 + face.down[i] * down * 1.5,
        ),
        points = [faceCorner(-1, -1), faceCorner(1, -1), faceCorner(1, 1), faceCorner(-1, 1)].map(project),
        stickers = state.cube.stickers
          .filter((sticker) => same(sticker.n, face.n))
          .map((sticker) => {
            const center = sticker.p.map((value, i) => value + sticker.n[i] * .515),
              corner = (right, down) => center.map(
                (value, i) => value + sticker.right[i] * right * .425 + sticker.down[i] * down * .425,
              ),
              stickerPoints = [corner(-1, -1), corner(1, -1), corner(1, 1), corner(-1, 1)].map(project);
            return { points: stickerPoints, color: state.colors[sticker.face] };
          });
      faces.push({ points, stickers, depth: points.reduce((sum, p) => sum + p.z, 0) / 4 });
    }
    faces.sort((a, b) => a.depth - b.depth);
    const outer = faces.flatMap((face) => face.points),
      minX = Math.min(...outer.map((p) => p.x)),
      maxX = Math.max(...outer.map((p) => p.x)),
      minY = Math.min(...outer.map((p) => p.y)),
      maxY = Math.max(...outer.map((p) => p.y)),
      padding = Math.max(9, Math.min(width, height) * .085),
      fit = Math.min((width - padding * 2) / (maxX - minX), (height - padding * 2) / (maxY - minY)),
      baseScale = state.fitWidth === width && state.fitHeight === height ? state.baseScale : fit,
      scale = Math.min(baseScale, fit),
      offsetX = (width - (minX + maxX) * scale) / 2,
      offsetY = (height - (minY + maxY) * scale) / 2,
      screenPoints = (points) => points.map((p) => ({ x: offsetX + p.x * scale, y: offsetY + p.y * scale })),
      path = (points, radius = 0) => {
        const p = screenPoints(points);
        ctx.beginPath();
        if (!radius) {
          ctx.moveTo(p[0].x, p[0].y);
          for (let i = 1; i < p.length; i++) ctx.lineTo(p[i].x, p[i].y);
        } else {
          for (let i = 0; i < p.length; i++) {
            const previous = p[(i + p.length - 1) % p.length],
              current = p[i],
              next = p[(i + 1) % p.length],
              incoming = { x: current.x + (previous.x - current.x) * radius, y: current.y + (previous.y - current.y) * radius },
              outgoing = { x: current.x + (next.x - current.x) * radius, y: current.y + (next.y - current.y) * radius };
            if (!i) ctx.moveTo(incoming.x, incoming.y);
            else ctx.lineTo(incoming.x, incoming.y);
            ctx.quadraticCurveTo(current.x, current.y, outgoing.x, outgoing.y);
          }
        }
        ctx.closePath();
      },
      style = getComputedStyle(mount),
      plastic = style.getPropertyValue("--sticker-line").trim() || "#28362f",
      gloss = style.getPropertyValue("--sticker-gloss").trim() || "#ffffff19";
    state.baseScale = baseScale;
    state.fitWidth = width;
    state.fitHeight = height;
    ctx.setTransform(ratio, 0, 0, ratio, 0, 0);
    ctx.clearRect(0, 0, width, height);
    ctx.lineJoin = "round";
    for (const face of faces) {
      path(face.points);
      ctx.fillStyle = plastic;
      ctx.fill();
      for (const sticker of face.stickers) {
        path(sticker.points, .13);
        ctx.fillStyle = sticker.color;
        ctx.fill();
        ctx.lineWidth = .7;
        ctx.strokeStyle = gloss;
        ctx.stroke();
      }
    }
    canvas.dataset.pitch = state.pitch.toFixed(3);
    canvas.dataset.yaw = state.yaw.toFixed(3);
  }
  function queueCaseThumbDraw(mount) {
    const state = mount._caseThumb;
    if (!state || state.raf) return;
    state.raf = requestAnimationFrame(() => {
      state.raf = 0;
      drawCaseThumb(mount);
    });
  }
  function clearCaseThumb(mount) {
    if (mount._caseThumb?.raf) cancelAnimationFrame(mount._caseThumb.raf);
    previewPending.delete(mount);
    stillQueue.delete(mount);
    if (previewCube && previewCube.stage === mount) {
      previewCube.park();
      mount.classList.remove("hosting-live");
    }
    mount._caseThumb = null;
    mount.replaceChildren();
  }
  function bindCaseThumbOrbit(mount) {
    mount.addEventListener("pointerdown", (event) => {
      const state = mount._caseThumb;
      if (!state || mount.dataset.mode !== "3d") return;
      if (state.realistic && cubeStudio && acquirePreview()?.ready) {
        // Render the case before lending the canvas so the first frame is right.
        previewCube.setPalette(state.colors);
        previewCube.draw(state.stickers, null, 0);
        previewCube.orbit(state.pitch, state.yaw, 1);
        previewCube.adopt(mount);
        previewCube.previewSize = "";
        previewDragging = true;
        mount.classList.add("hosting-live");
      }
      mount.setPointerCapture(event.pointerId);
      state.drag = { x: event.clientX, y: event.clientY, moved: false };
      mount.classList.add("is-orbiting");
      queueCaseThumbDraw(mount);
    });
    mount.addEventListener("pointermove", (event) => {
      const state = mount._caseThumb;
      if (!state?.drag) return;
      const dx = event.clientX - state.drag.x,
        dy = event.clientY - state.drag.y;
      if (Math.hypot(dx, dy) > 2) state.drag.moved = true;
      state.yaw += dx * .55;
      state.pitch = Math.max(-85, Math.min(85, state.pitch - dy * .45));
      state.drag.x = event.clientX;
      state.drag.y = event.clientY;
      queueCaseThumbDraw(mount);
    });
    const finish = (cancelled = false) => {
      const state = mount._caseThumb;
      if (!state?.drag) return;
      if (!cancelled && state.drag.moved) mount.dataset.suppressOpen = "true";
      state.drag = null;
      mount.classList.remove("is-orbiting");
      if (state.realistic && previewCube && previewCube.stage === mount) {
        // Freeze the final frame into the card, then hand the canvas back.
        previewCube.setPalette(state.colors);
        previewCube.draw(state.stickers, null, 0);
        previewCube.orbit(state.pitch, state.yaw, 1);
        blitPreview(state, mount);
        previewCube.park();
        mount.classList.remove("hosting-live");
        previewDragging = false;
        const pending = [...previewPending];
        previewPending.clear();
        pending.forEach((el) => { if (el._caseThumb?.realistic && el.isConnected) drawRealisticThumb(el); });
      }
    };
    mount.addEventListener("pointerup", () => finish());
    mount.addEventListener("pointercancel", () => finish(true));
  }
  function caseThumb(mount, setupAlg, mode) {
    if (mount._caseThumb?.raf) cancelAnimationFrame(mount._caseThumb.raf);
    mount._caseThumb = null;
    // Hold the solved cube first, then execute the setup in that frame. Doing
    // this in the opposite order moves a white-top PLL to the bottom instead
    // of creating the same case on the newly selected upper layer.
    const cube = new C.Cube().apply([CUBE_CROSSES[pref.cubeCross].rotation, setupAlg].filter(Boolean).join(" ")),
      colors = CUBE_PALETTES[pref.cubePalette].colors;
    if (mode === "top") {
      const f = cube.facelets(),
        cell = (face, i) =>
          `<span style="background:${colors[f[face][i]]}"></span>`,
        gap = '<span class="case-gap"></span>';
      // Read as an algorithm sheet: the up face with the band of side stickers
      // around it, back at the top.
      mount.innerHTML = `<span class="case-top">${[
        gap, cell("B", 2), cell("B", 1), cell("B", 0), gap,
        cell("L", 0), cell("U", 0), cell("U", 1), cell("U", 2), cell("R", 2),
        cell("L", 1), cell("U", 3), cell("U", 4), cell("U", 5), cell("R", 1),
        cell("L", 2), cell("U", 6), cell("U", 7), cell("U", 8), cell("R", 0),
        gap, cell("F", 0), cell("F", 1), cell("F", 2), gap,
      ].join("")}</span>`;
      return;
    }
    const orbit = CUBE_ORBITS.standard;
    // Card previews are deliberately not CubeScene instances. One small 2D
    // canvas projects the cube's real sticker geometry and redraws only while
    // that card is being dragged, avoiding 54 composited DOM layers per card.
    mount.innerHTML = '<canvas class="case-canvas" aria-hidden="true"></canvas>';
    mount._caseThumb = {
      canvas: $("canvas", mount),
      cube,
      colors,
      pitch: orbit.pitch,
      yaw: orbit.yaw,
      drag: null,
      raf: 0,
    };
    drawCaseThumb(mount);
  }
  // --- Realistic Trainer previews -------------------------------------------
  // One shared cube renders every card: a still on a hidden host for cards at
  // rest, and its live canvas borrowed by the single card being dragged. A large
  // set therefore costs one WebGL context, not one per case. It is pinned to Low
  // quality and the studio room, where the extra tiers are not resolvable at card
  // size and the first frame stays synchronous.
  const PREVIEW_SLOT = "trainer-preview";
  function previewUsesRealistic() {
    return !previewFailed && pref.cubeFinish !== "standard" && pref.trainerView === "3d";
  }
  function previewStage() {
    if (previewHost?.isConnected) return previewHost;
    previewHost = document.createElement("div");
    previewHost.className = "cube-preview-host";
    previewHost.setAttribute("aria-hidden", "true");
    document.body.append(previewHost);
    return previewHost;
  }
  function acquirePreview() {
    const identity = `${pref.cubeFinish}|${pref.cubeWear ? 1 : 0}|${pref.cubeCore ?? "black"}`;
    if (previewCube && !previewCube.disposed && previewIdentity === identity) {
      if (!previewDragging) previewCube.adopt(previewStage());
      return previewCube;
    }
    previewCube = cubeStudio.acquirePreviewCube(
      PREVIEW_SLOT,
      previewStage(),
      () => { previewFailed = true; previewCube = null; repaintThumbs2D(); },
      pref.cubeFinish,
      Boolean(pref.cubeWear),
      pref.cubeCore ?? "black",
    );
    previewIdentity = identity;
    // Low's 1x buffer would blit soft on a retina display, so the shared preview
    // cube renders at the device cap instead. Nothing else about Low changes.
    const crisp = Math.min(devicePixelRatio || 1, 2);
    if (previewCube && !previewCube.disposed && previewCube.restPixelRatio !== crisp) {
      previewCube.restPixelRatio = crisp;
      previewCube.renderer.setPixelRatio(crisp);
      previewCube.resize();
    }
    return previewCube;
  }
  function caseThumb2D(mount, entry) {
    try {
      caseThumb(mount, C.setup(favouriteAlg(entry).moves), pref.trainerView);
    } catch {
      mount.textContent = "—";
    }
  }
  function renderPreviewStill(state, width, height) {
    const host = previewStage();
    if (previewCube.stage !== host) previewCube.adopt(host);
    host.style.width = `${width}px`;
    host.style.height = `${height}px`;
    if (previewCube.previewSize !== `${width}x${height}`) {
      previewCube.resize();
      previewCube.previewSize = `${width}x${height}`;
    }
    previewCube.setPalette(state.colors);
    previewCube.draw(state.stickers, null, 0);
    previewCube.orbit(state.pitch, state.yaw, 1);
  }
  function blitPreview(state, mount) {
    if (!state.canvas || !previewCube) return;
    const width = Math.max(1, mount.clientWidth || 160),
      height = Math.max(1, mount.clientHeight || 114),
      ratio = Math.min(devicePixelRatio || 1, 2),
      pixelWidth = Math.round(width * ratio),
      pixelHeight = Math.round(height * ratio);
    if (state.canvas.width !== pixelWidth || state.canvas.height !== pixelHeight) {
      state.canvas.width = pixelWidth;
      state.canvas.height = pixelHeight;
    }
    const ctx = state.canvas.getContext("2d");
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.clearRect(0, 0, pixelWidth, pixelHeight);
    ctx.drawImage(previewCube.canvas, 0, 0, pixelWidth, pixelHeight);
    state.canvas.dataset.pitch = state.pitch.toFixed(3);
    state.canvas.dataset.yaw = state.yaw.toFixed(3);
  }
  // Finished stills, kept across visits: coming back to a set shows its cubes at once and
  // needs no renderer at all until something is dragged.
  const previewStills = new Map(), STILL_LIMIT = 160;
  const STILL_ORBIT = CUBE_ORBITS.standard;
  const atRest = (state) => state.pitch === STILL_ORBIT.pitch && state.yaw === STILL_ORBIT.yaw;
  function stillKey(state, mount) {
    return [state.setup, mount.clientWidth, mount.clientHeight, devicePixelRatio, pref.cubeFinish, pref.cubeWear, pref.cubeCore, pref.cubePalette, pref.cubeCross, pref.cubeLogos, pref.cubeFloorShadow].join("|");
  }
  function drawRealisticThumb(mount) {
    const state = mount._caseThumb;
    if (!state?.realistic) return;
    if (previewCube && !previewCube.disposed && previewCube.stage === mount) {
      // This card holds the live canvas while it is being dragged.
      previewCube.setPalette(state.colors);
      previewCube.draw(state.stickers, null, 0);
      previewCube.orbit(state.pitch, state.yaw, 1);
      return;
    }
    const key = stillKey(state, mount), still = atRest(state) && previewStills.get(key);
    if (still) {
      if (state.canvas.width !== still.width || state.canvas.height !== still.height) Object.assign(state.canvas, { width: still.width, height: still.height });
      const ctx = state.canvas.getContext("2d");
      ctx.setTransform(1, 0, 0, 1, 0, 0);
      ctx.clearRect(0, 0, still.width, still.height);
      ctx.drawImage(still, 0, 0);
      return;
    }
    if (previewDragging) { previewPending.add(mount); return; }
    if (!cubeStudio || !acquirePreview()) return;
    if (!previewCube.ready) { previewCube.whenReady?.then(() => queueCaseThumbDraw(mount)); return; }
    renderPreviewStill(state, Math.max(1, mount.clientWidth || 160), Math.max(1, mount.clientHeight || 114));
    blitPreview(state, mount);
    if (!atRest(state)) return;
    const copy = document.createElement("canvas");
    copy.width = state.canvas.width;
    copy.height = state.canvas.height;
    copy.getContext("2d").drawImage(state.canvas, 0, 0);
    previewStills.set(key, copy);
    if (previewStills.size > STILL_LIMIT) previewStills.delete(previewStills.keys().next().value);
  }
  // Each card's cube fades in when its turn comes, one card per frame, so opening a large set
  // never holds up a scroll or a click. The 2D cube under it only shows if that takes a while.
  const stillQueue = new Set();
  let stillRaf = 0;
  function showStill(mount, fade) {
    const state = mount._caseThumb, flat = state.canvas;
    state.realistic = true;
    state.stickers = state.cube.stickers;
    if (fade) {
      state.canvas = flat.cloneNode();
      state.canvas.className = "case-canvas arriving";
    }
    drawRealisticThumb(mount);
    if (!fade) return;
    mount.append(state.canvas);
    setTimeout(() => { flat.remove(); state.canvas.classList.remove("arriving"); }, reduced ? 0 : 260);
  }
  async function runStillQueue() {
    if (!cubeStudio)
      try {
        cubeStudio = await import("./cube-realistic.js");
        applyCubeSwitches(cubeStudio);
      } catch {
        previewFailed = true;
      }
    if (!previewFailed) {
      const cube = acquirePreview();
      await cube?.whenReady;
      if (cube !== previewCube) { stillRaf = 0; queueStills(); return; }   // left, or the look changed
    }
    const next = () => {
      const mount = [...stillQueue].find((el) => !el._caseThumb?.drag);
      if (previewFailed && stillQueue.size) { stillQueue.clear(); repaintThumbs2D(); }
      if (!mount || previewFailed) { stillRaf = 0; if (stillQueue.size) setTimeout(queueStills, 200); return; }
      stillQueue.delete(mount);
      if (mount.isConnected && mount._caseThumb?.setup != null && !mount._caseThumb.realistic) showStill(mount, true);
      stillRaf = requestAnimationFrame(next);
    };
    stillRaf = requestAnimationFrame(next);
  }
  function queueStills() {
    if (stillRaf || !stillQueue.size) return;
    stillRaf = -1;
    runStillQueue();
  }
  function paintRealisticThumb(mount, entry) {
    caseThumb2D(mount, entry);
    const state = mount._caseThumb;
    if (!state) return;
    state.setup = C.setup(favouriteAlg(entry).moves);
    if (previewStills.has(stillKey(state, mount))) { showStill(mount, false); return; }
    state.canvas.classList.add("waiting");
    stillQueue.add(mount);
    queueStills();
  }
  function repaintThumbs2D() {
    trainerThumbs.forEach((mount) => {
      if (!mount.isConnected) return;
      const entry = findCase(mount.dataset.caseThumb);
      if (!entry) return;
      clearCaseThumb(mount);
      caseThumb2D(mount, entry);
    });
  }
  function releasePreview() {
    if (previewCube?.stage && previewCube.stage !== previewHost) previewCube.park();
    cubeStudio?.discardCube(PREVIEW_SLOT);
    previewCube = null;
    previewIdentity = null;
    previewDragging = false;
    previewPending.clear();
    previewHost?.remove();
    previewHost = null;
  }
  const groupCases = (set, groupId) =>
    groupId
      ? set.cases.filter((entry) => entry.groupId === groupId)
      : set.cases.filter(
          (entry) => !set.groups.some((group) => group.id === entry.groupId),
        );
  function trainerHeading(set) {
    const sets = algSets(),
      selector = `<select class="period-select" data-dd="compact" aria-label="Algorithm set" data-control="alg-set">${sets
        .map(
          (s) =>
            `<option value="${esc(s.id)}"${s.id === set?.id ? " selected" : ""}>${esc(s.name)}</option>`,
        )
        .join("")}<option value="__new__">+ New alg set…</option></select>`;
    return `<div class="page-heading"><div class="page-title names-category"><h1>Trainer</h1>${selector}</div><div class="heading-actions">${set ? trainerTools(set) : ""}${set ? `<button class="icon-btn tool-btn" data-action="manage-set" aria-label="Manage this set" title="Manage this set">${icon("more")}</button>` : ""}</div></div>`;
  }
  // Same summary strip as the Solve library: big numbers, small labels.
  function trainerTools(set) {
    return `<div class="segmented" role="group" aria-label="Case preview">${[["3d", "3D"], ["top", "Top"]].map(([id, label]) => `<button class="${pref.trainerView === id ? "active" : ""}" data-trainer-view="${id}" aria-pressed="${pref.trainerView === id}">${label}</button>`).join("")}</div>${selectAllButton(set)}`;
  }
  const allPicked = (set) => Boolean(set?.cases.length) && set.cases.every((entry) => trainerSelection.has(entry.id));
  function selectAllButton(set) {
    const all = allPicked(set);
    return `<button class="icon-btn tool-btn" id="trainer-select" data-action="select-all" title="Select all" aria-label="Select all"${set?.cases.length && !all ? "" : " disabled"}>${icon("check")}</button>`;
  }
  function caseCard(entry) {
    const picked = trainerSelection.has(entry.id);
    return `<article class="case-card${picked ? " picked" : ""}" data-case="${esc(entry.id)}"><label class="case-check"><input type="checkbox" data-case-check="${esc(entry.id)}"${picked ? " checked" : ""} aria-label="Select ${esc(entry.name)}">${checkMark()}</label><button class="case-open" data-case-open="${esc(entry.id)}"><span class="case-name">${esc(entry.name)}</span><span class="case-cube" data-case-thumb="${esc(entry.id)}" data-mode="${pref.trainerView}"></span><span class="case-alg">${esc(favouriteAlg(entry).moves)}</span></button></article>`;
  }
  const checkMark = () => '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="m5.5 12.5 4.2 4.2L18.5 8"/></svg>';
  const addCaseButton = (groupId) =>
    `<button class="icon-btn case-add" data-action="new-case" data-group="${esc(groupId)}" aria-label="Add a case" title="Add a case">${icon("plus")}</button>`;
  function caseGroup(group, cases) {
    const picked = cases.filter((entry) => trainerSelection.has(entry.id)).length;
    return `<section class="case-group" style="--n:${cases.length}"><div class="case-group-head"><label class="case-check"><input type="checkbox" data-group-check="${esc(group.id)}"${cases.length && picked === cases.length ? " checked" : ""} aria-label="Select every case in ${esc(group.name)}">${checkMark()}</label><h2>${esc(group.name)}</h2><span class="case-group-count">${cases.length}</span>${addCaseButton(group.id)}</div><div class="case-grid">${cases.map(caseCard).join("")}</div></section>`;
  }
  function trainBar() {
    const n = trainerSelection.size;
    return `<div class="train-bar"${n < 1 ? " hidden" : ""}><span class="train-bar-count"><strong>${n}</strong> selected</span><button class="btn btn-quiet" data-action="clear-selection">Clear</button><button class="btn btn-dark" data-action="train">${icon("play")}Train</button></div>`;
  }
  function trainer() {
    const set = activeSet();
    if (!set)
      return (
        trainerHeading(null) +
        `<div class="empty-state"><strong>No algorithm sets yet</strong>A set holds the cases you want to drill, each with the algorithms you use for it.<br><button class="btn btn-dark" data-action="new-set">${icon("plus")}New alg set</button>${typeof CT_TRAINER !== "undefined" ? ` <button class="btn btn-quiet" data-action="restore-sets">${icon("reset")}Restore built-in sets</button>` : ""}</div>`
      );
    const loose = groupCases(set, null),
      sections =
        set.groups.map((group) => caseGroup(group, groupCases(set, group.id))).join("") +
        (loose.length || !set.groups.length ? caseGroup({ id: "", name: set.groups.length ? "Ungrouped" : "Cases" }, loose) : "");
    return (
      trainerHeading(set) +
      `<div class="case-groups">${sections}</div>` +
      `<button class="group-add" data-action="new-group">${icon("plus")}New group</button>` +
      trainBar()
    );
  }
  function paintThumb(el) {
    const entry = findCase(el.dataset.caseThumb);
    if (!entry) return;
    clearCaseThumb(el);
    if (previewUsesRealistic()) {
      paintRealisticThumb(el, entry);
      return;
    }
    caseThumb2D(el, entry);
  }
  // The card behind the dialog carries the preferred algorithm and its case, so
  // starring a different one has to reach it without rebuilding the page.
  function refreshCaseCard(entry) {
    const card = $$(".case-card").find((el) => el.dataset.case === entry.id);
    if (!card) return;
    $(".case-name", card).textContent = entry.name;
    $(".case-alg", card).textContent = favouriteAlg(entry).moves;
    const thumb = $("[data-case-thumb]", card);
    if (thumb) paintThumb(thumb);
  }
  function syncGroupChecks() {
    const set = activeSet();
    if (!set) return;
    $$("[data-group-check]").forEach((box) => {
      const cases = groupCases(set, box.dataset.groupCheck || null),
        picked = cases.filter((entry) => trainerSelection.has(entry.id)).length;
      box.checked = Boolean(cases.length) && picked === cases.length;
      box.indeterminate = picked > 0 && picked < cases.length;
    });
  }
  function refreshTrainBar() {
    const bar = $(".train-bar");
    if (!bar) return;
    $("strong", bar).textContent = trainerSelection.size;
    bar.hidden = trainerSelection.size < 1;
    const set = activeSet();
    const toggle = $("#trainer-select");
    if (toggle && set) toggle.outerHTML = selectAllButton(set);
  }
  function pickCase(id, on) {
    if (on) trainerSelection.add(id);
    else trainerSelection.delete(id);
    const card = $$(".case-card").find((el) => el.dataset.case === id);
    if (card) {
      card.classList.toggle("picked", on);
      $("[data-case-check]", card).checked = on;
    }
    syncGroupChecks();
    refreshTrainBar();
  }
  function pickGroup(groupId, on) {
    const set = activeSet();
    if (!set) return;
    for (const entry of groupCases(set, groupId || null)) pickCase(entry.id, on);
  }
  // Thumbnails are drawn when they come into view: a large set stays as cheap
  // to open as a small one.
  function bindTrainer() {
    syncGroupChecks();
    trainerObserver?.disconnect();
    trainerResizeObserver?.disconnect();
    trainerThumbs = $$("[data-case-thumb]");
    trainerThumbs.forEach(bindCaseThumbOrbit);
    if (typeof ResizeObserver === "function") {
      trainerResizeObserver = new ResizeObserver((entries) => {
        for (const entry of entries) if (entry.target._caseThumb) queueCaseThumbDraw(entry.target);
      });
      trainerThumbs.forEach((el) => trainerResizeObserver.observe(el));
    }
    if (typeof IntersectionObserver !== "function") {
      trainerThumbs.forEach(paintThumb);
      return;
    }
    trainerObserver = new IntersectionObserver(
      (entries) => {
        for (const item of entries) {
          if (item.isIntersecting) {
            if (!item.target.firstElementChild) paintThumb(item.target);
          } else if (item.target.firstElementChild) clearCaseThumb(item.target);
        }
      },
      { rootMargin: "160px 0px" },
    );
    trainerThumbs.forEach((el) => trainerObserver.observe(el));
  }
  function caseStats(entry) {
    const s = entry.stats || emptyStats();
    if (!s.attempts) return "";
    return `<div class="case-stats"><div><span>Attempts</span><strong>${s.attempts}</strong></div><div><span>Best</span><strong>${fmt(s.best)}</strong></div><div><span>Mean</span><strong>${fmt(s.total / s.attempts)}</strong></div></div>`;
  }
  function openCase(id) {
    const set = activeSet(),
      entry = set?.cases.find((c) => c.id === id);
    if (!entry) return;
    caseDrawer = { setId: set.id, caseId: id, algId: favouriteAlg(entry).id };
    drawCaseDialog();
  }
  function drawCaseDialog() {
    const set = algSets().find((s) => s.id === caseDrawer?.setId),
      entry = set?.cases.find((c) => c.id === caseDrawer.caseId);
    if (!entry) {
      closeDialog();
      return;
    }
    const current =
      entry.algs.find((alg) => alg.id === caseDrawer.algId) || favouriteAlg(entry);
    caseDrawer.algId = current.id;
    const rows = entry.algs
      .map(
        (alg) =>
          `<div class="alg-row${alg.id === current.id ? " on" : ""}"><button class="alg-pick" data-alg-pick="${esc(alg.id)}" aria-pressed="${alg.id === current.id}">${esc(alg.moves)}</button><button class="icon-btn alg-star${alg.id === entry.favoriteId ? " on" : ""}" data-alg-star="${esc(alg.id)}" aria-pressed="${alg.id === entry.favoriteId}" aria-label="Preferred algorithm" title="Preferred algorithm">${icon("star")}</button>${entry.algs.length > 1 ? `<button class="icon-btn alg-remove" data-alg-delete="${esc(alg.id)}" aria-label="Remove this algorithm" title="Remove">${icon("trash")}</button>` : ""}</div>`,
      )
      .join("");
    showDialog(
      esc(entry.name),
      `<div class="case-layout"><div class="case-visual"><div id="case-cube"></div><div class="playback"><button class="icon-btn" data-cube="first" aria-label="Show the case">${icon("first")}</button><button class="icon-btn" data-cube="prev" aria-label="Previous move">${icon("left")}</button><button class="icon-btn play-btn" data-cube="play" aria-label="Play the algorithm">${icon("play")}</button><button class="icon-btn" data-cube="next" aria-label="Next move">${icon("chevron")}</button><button class="icon-btn" data-cube="last" aria-label="Show the solved cube">${icon("last")}</button></div><div id="scramble-notation" class="scramble-tokens"></div><label class="case-speed"><span>Speed</span><input type="range" min="20" max="240" step="10" value="${300 - pref.trainerSpeed}" data-control="trainer-speed" aria-label="Move speed"></label></div><div class="case-side">${caseStats(entry)}<div class="alg-list">${rows}</div><form class="alg-add" id="alg-add"><input name="moves" placeholder="Add an algorithm" autocomplete="off" spellcheck="false" maxlength="600" aria-label="Add an algorithm for this case"><button class="btn btn-quiet" type="submit">${icon("plus")}Add</button></form><p class="alg-error" id="alg-error" role="status"></p><div class="case-side-foot"><button class="icon-btn tool-btn" data-action="manage-case" aria-label="Manage this case" title="Manage this case">${icon("more")}</button></div></div></div>`,
      "case-dialog",
    );
    mountCaseCube(current.moves);
    refreshCaseCard(entry);
    $("#alg-add").onsubmit = (e) => {
      e.preventDefault();
      addAlgorithm(entry, e.target.elements.moves.value.trim());
    };
  }
  function mountCaseCube(moves) {
    const token = ++caseLoadToken,
      mount = $("#case-cube");
    if (!mount) return;
    let setup = "",
      hold = "";
    try {
      setup = C.setup(moves);
      hold = C.hold(moves);
    } catch {
      mount.innerHTML =
        '<div class="empty-state"><strong>Algorithm unavailable</strong></div>';
      return;
    }
    beginCubeLoading(mount);
    // Two frames guarantee that the modal and placeholder are visible before
    // module work, geometry construction or shader compilation begins.
    requestAnimationFrame(() => requestAnimationFrame(() => {
      setTimeout(() => {
        if (token !== caseLoadToken || !mount.isConnected || !$("#dialog").open) return;
        // The scene opens on the case and steps forward through the algorithm, so
        // the last move leaves a solved cube instead of a scrambled one.
        drawerScene = new CubeScene(
          mount,
          [hold, moves].filter(Boolean).join(" "),
          null,
          {
            setup: [CUBE_CROSSES[pref.cubeCross].rotation, setup].filter(Boolean).join(" "),
            speed: pref.trainerSpeed,
            fixedOrientation: true,
          },
        );
        drawerScene.onChange = updateNotation;
        if (pref.cubeMode === "net") drawerScene.setMode("net");
        updateNotation();
      }, 0);
    }));
  }
  function addAlgorithm(entry, moves) {
    const error = $("#alg-error");
    if (!moves) return;
    error.textContent = "";
    try {
      C.tokens(moves);
    } catch (e) {
      error.textContent = e.message;
      return;
    }
    if (entry.algs.some((alg) => alg.moves === moves)) {
      error.textContent = "This case already has that algorithm.";
      return;
    }
    if (C.solvesCase(moves, C.setup(favouriteAlg(entry).moves)) === null) {
      error.textContent = "That algorithm does not solve this case.";
      return;
    }
    const alg = { id: uid(), moves };
    entry.algs.push(alg);
    caseDrawer.algId = alg.id;
    persist(false, false, setsChanged());
    drawCaseDialog();
  }
  function removeAlgorithm(entry, algId) {
    if (entry.algs.length < 2) return;
    entry.algs = entry.algs.filter((alg) => alg.id !== algId);
    if (entry.favoriteId === algId) entry.favoriteId = entry.algs[0].id;
    if (caseDrawer.algId === algId) caseDrawer.algId = entry.favoriteId;
    persist(false, false, setsChanged());
    drawCaseDialog();
  }
  function manageCase() {
    const set = algSets().find((s) => s.id === caseDrawer?.setId),
      entry = set?.cases.find((c) => c.id === caseDrawer.caseId);
    if (!entry) return;
    const target = { setId: set.id, caseId: entry.id };
    showDialog(
      "Manage case",
      `<form id="case-manage"><div class="case-form-grid"><label class="field">Case name<input name="name" maxlength="60" value="${esc(entry.name)}" required autocomplete="off"></label>${set.groups.length ? `<label class="field">Group<select name="group">${set.groups.map((g) => `<option value="${esc(g.id)}"${g.id === entry.groupId ? " selected" : ""}>${esc(g.name)}</option>`).join("")}<option value=""${entry.groupId ? "" : " selected"}>Ungrouped</option></select></label>` : ""}</div><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="delete-case">${icon("trash")}Delete case</button><button class="btn btn-dark" type="submit">Save ${icon("arrow")}</button></div></form>`,
    );
    caseDrawer = target;
    $("#case-manage").onsubmit = (e) => {
      e.preventDefault();
      const name = e.target.elements.name.value.trim();
      if (!name) return;
      entry.name = name;
      if (e.target.elements.group) entry.groupId = e.target.elements.group.value || null;
      persist(false, false, setsChanged());
      closeDialog();
      render();
    };
  }
  function deleteCase() {
    const set = algSets().find((s) => s.id === caseDrawer?.setId),
      entry = set?.cases.find((c) => c.id === caseDrawer.caseId);
    if (!entry) return;
    set.cases = set.cases.filter((c) => c.id !== entry.id);
    trainerSelection.delete(entry.id);
    caseDrawer = null;
    persist(false, false, setsChanged());
    closeDialog();
    render();
    toast(`Deleted ${entry.name}.`);
  }
  function newSet() {
    showDialog(
      "New alg set",
      `<p>A set holds the cases you drill together — one method, one step.</p><form id="set-form"><label class="field">Set name<input name="name" maxlength="80" placeholder="Name" required autofocus autocomplete="off"></label><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="close-dialog">Cancel</button><button class="btn btn-dark" type="submit">Create set ${icon("arrow")}</button></div></form>`,
    );
    $("#set-form").onsubmit = (e) => {
      e.preventDefault();
      const name = e.target.elements.name.value.trim();
      if (!name) return;
      if (algSets().some((s) => s.name.toLowerCase() === name.toLowerCase())) {
        $("#form-error").textContent = "A set with this name already exists.";
        return;
      }
      const set = { id: uid(), name, builtin: null, groups: [], cases: [] };
      state.algSets = [...algSets(), set];
      pref.trainerSet = set.id;
      trainerSelection.clear();
      savePref();
      persist(false, false, setsChanged());
      closeDialog();
      render();
    };
  }
  function manageSet() {
    const set = activeSet();
    if (!set) return;
    const missing =
      typeof CT_TRAINER !== "undefined" &&
      CT_TRAINER.SETS.some(
        (seed) => !algSets().some((s) => s.builtin === seed.builtin),
      );
    showDialog(
      "Manage set",
      `<form id="set-rename"><label class="field">Set name<input name="name" maxlength="80" value="${esc(set.name)}" required autocomplete="off"></label><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="delete-set">${icon("trash")}Delete set</button>${missing ? `<button type="button" class="btn btn-quiet" data-action="restore-sets">${icon("reset")}Restore built-in sets</button>` : ""}<button class="btn btn-dark" type="submit">Save ${icon("arrow")}</button></div></form>`,
    );
    $("#set-rename").onsubmit = (e) => {
      e.preventDefault();
      const name = e.target.elements.name.value.trim();
      if (!name) return;
      if (
        algSets().some(
          (s) => s.id !== set.id && s.name.toLowerCase() === name.toLowerCase(),
        )
      ) {
        $("#form-error").textContent = "A set with this name already exists.";
        return;
      }
      set.name = name;
      persist(false, false, setsChanged());
      closeDialog();
      render();
    };
  }
  function confirmDeleteSet() {
    const set = activeSet();
    if (!set) return;
    showDialog(
      "Delete set",
      `<p><strong>${esc(set.name)}</strong> and its ${set.cases.length} case${set.cases.length === 1 ? "" : "s"} will be removed, along with the times recorded for them.</p><div class="dialog-actions"><button class="btn btn-quiet" data-action="close-dialog">Keep it</button><button class="btn btn-danger" data-action="confirm-delete-set">Delete set</button></div>`,
      "delete-dialog",
    );
  }
  function deleteSet() {
    const set = activeSet();
    if (!set) return;
    state.algSets = algSets().filter((s) => s.id !== set.id);
    pref.trainerSet = algSets()[0]?.id || null;
    trainerSelection.clear();
    savePref();
    persist(false, false, setsChanged());
    closeDialog();
    render();
    toast(`Deleted ${set.name}.`);
  }
  function restoreSets() {
    if (typeof CT_TRAINER === "undefined") return;
    const restored = CT_TRAINER.SETS.filter(
      (seed) => !algSets().some((s) => s.builtin === seed.builtin),
    ).map(buildSeedSet);
    if (!restored.length) return;
    state.algSets = [...algSets(), ...restored];
    pref.trainerSet = restored[0].id;
    savePref();
    persist(false, false, setsChanged());
    closeDialog();
    render();
    toast(`Restored ${restored.map((s) => s.name).join(", ")}.`);
  }
  function newGroup() {
    const set = activeSet();
    if (!set) return;
    showDialog(
      "New group",
      `<form id="group-form"><label class="field">Group name<input name="name" maxlength="80" placeholder="Name" required autofocus autocomplete="off"></label><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="close-dialog">Cancel</button><button class="btn btn-dark" type="submit">Create group ${icon("arrow")}</button></div></form>`,
    );
    $("#group-form").onsubmit = (e) => {
      e.preventDefault();
      const name = e.target.elements.name.value.trim();
      if (!name) return;
      if (set.groups.some((g) => g.name.toLowerCase() === name.toLowerCase())) {
        $("#form-error").textContent = "This set already has that group.";
        return;
      }
      set.groups.push({ id: uid(), name });
      persist(false, false, setsChanged());
      closeDialog();
      render();
    };
  }
  function newCaseDialog(groupId = "") {
    const set = activeSet();
    if (!set) return;
    const groups = set.groups;
    showDialog(
      "New case",
      `<p>The cube is scrambled with the algorithm reversed, so the case is exactly the one it solves.</p><form id="case-form"><div class="case-form-grid"><label class="field">Case name<input name="name" maxlength="60" placeholder="Name" required autofocus autocomplete="off"></label>${groups.length ? `<label class="field">Group<select name="group">${groups.map((g) => `<option value="${esc(g.id)}"${g.id === groupId ? " selected" : ""}>${esc(g.name)}</option>`).join("")}<option value="">Ungrouped</option></select></label>` : ""}</div><label class="field">Algorithm<input name="moves" placeholder="R U R' U'" required autocomplete="off" spellcheck="false" maxlength="600"></label><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="close-dialog">Cancel</button><button class="btn btn-dark" type="submit">Add case ${icon("arrow")}</button></div></form>`,
    );
    $("#case-form").onsubmit = (e) => {
      e.preventDefault();
      const fields = e.target.elements,
        name = fields.name.value.trim(),
        moves = fields.moves.value.trim(),
        error = $("#form-error");
      if (!name || !moves) return;
      try {
        C.tokens(moves);
      } catch (err) {
        error.textContent = err.message;
        return;
      }
      const key = C.caseKey(moves),
        clash = set.cases.find(
          (entry) => C.caseKey(favouriteAlg(entry).moves) === key,
        );
      if (clash) {
        error.textContent = `This set already has that case, as ${clash.name}.`;
        return;
      }
      set.cases.push(newCase(name, fields.group?.value || null, [moves]));
      persist(false, false, setsChanged());
      closeDialog();
      render();
    };
  }
  const roundLength = (mode, count) =>
    mode === "every" ? trainerSelection.size * count : count;
  function trainNote(mode, count) {
    const n = roundLength(mode, Math.max(1, count || 1));
    return `${trainerSelection.size} case${trainerSelection.size === 1 ? "" : "s"} · ${n} attempt${n === 1 ? "" : "s"}`;
  }
  function openTrainDialog() {
    if (trainerSelection.size < 1) return;
    const mode = pref.trainerMode === "every" && trainerSelection.size > 1 ? "every" : "random",
      count = mode === "every" ? 1 : pref.trainerReps;
    showDialog(
      "Train",
      `<form id="train-form"><div class="train-config">${trainerSelection.size < 2 ? "" : `<div class="segmented train-modes" role="group" aria-label="Round">${[
        ["random", "Random draw"],
        ["every", "Every case"],
      ]
        .map(
          ([id, label]) =>
            `<button type="button" class="${mode === id ? "active" : ""}" data-train-mode="${id}" aria-pressed="${mode === id}">${label}</button>`,
        )
        .join("")}</div>`}<label class="field"><span id="train-count-label">${mode === "every" ? "Times per case" : "Attempts"}</span><input name="count" type="number" min="1" max="500" step="1" inputmode="numeric" value="${count}" required></label></div><p class="train-note" id="train-note">${trainNote(mode, count)}</p><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="close-dialog">Cancel</button><button class="btn btn-dark" type="submit">${icon("play")}Start</button></div></form>`,
      "train-dialog",
    );
    const form = $("#train-form");
    form.dataset.mode = mode;
    form.onsubmit = (e) => {
      e.preventDefault();
      startRound(form.dataset.mode, Number(e.target.elements.count.value) || 1);
    };
  }
  function setTrainMode(mode) {
    const form = $("#train-form");
    if (!form) return;
    form.dataset.mode = mode;
    $$("[data-train-mode]", form).forEach((b) => {
      b.classList.toggle("active", b.dataset.trainMode === mode);
      b.setAttribute("aria-pressed", String(b.dataset.trainMode === mode));
    });
    $("#train-count-label").textContent =
      mode === "every" ? "Times per case" : "Attempts";
    const count = form.elements.count;
    count.value = mode === "every" ? 1 : pref.trainerReps;
    $("#train-note").textContent = trainNote(mode, Number(count.value));
  }
  function startRound(mode, count) {
    const set = activeSet();
    if (!set || typeof CT_TRAINER === "undefined") return;
    const ids = [...trainerSelection].filter((id) =>
        set.cases.some((entry) => entry.id === id),
      ),
      queue = CT_TRAINER.buildRound(ids, { mode, reps: count });
    if (!queue.length) return;
    pref.trainerMode = mode;
    if (mode === "random") pref.trainerReps = Math.max(1, Math.round(count));
    savePref();
    training = { setId: set.id, queue, index: 0, results: [], caseId: null, caseName: "", scramble: "" };
    if (!nextAttempt()) {
      training = null;
      return;
    }
    closeDialog(true);
    navigate("training");
  }
  // Each attempt draws one of the case's own algorithms and scrambles from it,
  // so a case with several algorithms is shown from several angles.
  function nextAttempt() {
    if (!training) return false;
    const set = algSets().find((s) => s.id === training.setId);
    while (training.index < training.queue.length) {
      const entry = set?.cases.find(
        (c) => c.id === training.queue[training.index],
      );
      if (entry) {
        const alg = entry.algs[Math.floor(Math.random() * entry.algs.length)];
        try {
          training.scramble = C.trainingScramble(alg.moves);
          training.caseId = entry.id;
          training.caseName = entry.name;
          return true;
        } catch {}
      }
      training.index++;
    }
    return false;
  }
  const trainingRows = () =>
    [...(training?.results || [])]
      .reverse()
      .map(
        (r, i) =>
          `<div class="round-row"><span>${training.results.length - i}</span><strong>${esc(r.name)}</strong><span class="time-cell">${fmt(r.seconds)}</span></div>`,
      )
      .join("") || '<p class="solve-empty">No attempts yet</p>';
  function trainingPage() {
    const total = training?.queue.length || 0,
      done = training?.results.length || 0,
      last = training?.results.at(-1);
    // No cube here on purpose: seeing the case would answer the question.
    return `<div class="focus-stage timer-card training-stage" data-state="${timer.phase}"><div class="training-head"><span class="training-set">${esc(activeSet()?.name || "Trainer")}</span><span class="training-progress" id="training-progress">${Math.min(done + 1, total)} / ${total}</span><span class="training-meter" aria-hidden="true"><i id="training-meter-fill" style="width:${total ? Math.round((done / total) * 100) : 0}%"></i></span><button class="btn btn-quiet tool-btn" data-action="end-round">End round ${icon("close")}</button></div><div class="focus-main"><div class="focus-time"><div class="focus-scramble-wrap"><p class="focus-scramble" data-copyable>${esc(training?.scramble || "")}</p></div><button class="timer-surface" id="timer-surface" aria-label="Timer. ${pref.pressToStart ? "Press to start, press again to stop." : "Hold space or press and hold here, then release to start."}"><span class="timer-state sr-only" id="timer-state" role="status">READY</span><span class="timer-digits" id="timer-digits">${last ? fmt(last.seconds) : "0.00"}</span></button>${manualHint()}</div></div><aside class="solve-panel training-panel"><h2>This round</h2><div class="round-list" id="training-list">${trainingRows()}</div></aside></div>`;
  }
  function refreshTrainingAttempt(last) {
    if (!$(".training-stage") || virtualTimer()) {
      render();
      return;
    }
    $("#timer-digits").textContent = fmt(last);
    $(".focus-scramble").textContent = training.scramble;
    $("#training-progress").textContent = `${Math.min(training.results.length + 1, training.queue.length)} / ${training.queue.length}`;
    $("#training-meter-fill").style.width = `${Math.round((training.results.length / Math.max(1, training.queue.length)) * 100)}%`;
    $("#training-list").innerHTML = trainingRows();
    revealScramble();
  }
  // measured: seconds typed in or timed by the virtual cube. Left out, the running timer is read.
  function finishTrainingAttempt(measured) {
    recordTrainingResult(measured);
    advanceTraining(training.results.at(-1).seconds);
  }
  function recordTrainingResult(measured) {
    let seconds = measured;
    if (seconds == null) {
      seconds = Math.floor((performance.now() - timer.start) / 10) / 100;
      cancelAnimationFrame(timer.raf);
    }
    const set = algSets().find((s) => s.id === training.setId),
      entry = set?.cases.find((c) => c.id === training.caseId);
    if (entry) {
      const stats = (entry.stats = entry.stats || emptyStats());
      stats.attempts++;
      stats.total += seconds;
      stats.last = seconds;
      stats.best = stats.best == null ? seconds : Math.min(stats.best, seconds);
      stats.lastDate = new Date().toISOString();
      persist(true, true, setsChanged());
    }
    training.results.push({
      caseId: training.caseId,
      name: training.caseName,
      seconds,
    });
  }
  function advanceTraining(seconds) {
    setTimerPhase("stopped");
    training.index++;
    if (nextAttempt()) refreshTrainingAttempt(seconds);
    else endRound();
  }
  // Virtual categories drill on the cube itself: the case's scramble is put on it and the
  // clock runs as on the Timer screen. The solved cube stays up for a moment before the next case.
  function virtualTrainingSession() {
    return new V.Attempt(training.scramble, CUBE_CROSSES[pref.cubeCross].rotation, true);
  }
  function virtualTrainingPage() {
    const done = training.results.length, total = training.queue.length;
    return CTCubePlay.page(icon, {
      name: `${activeSet()?.name || "Trainer"} · ${Math.min(done + 1, total)} / ${total}`,
      virtual: true,
      actions: `<button class="btn btn-quiet" data-play="scramble" title="Try this case again (1)" aria-keyshortcuts="1">${icon("reset")}Retry</button><button class="btn btn-quiet tool-btn" data-action="end-round">End round ${icon("close")}</button>`,
    });
  }
  function virtualTrainingCompleted(result) {
    const round = training;
    recordTrainingResult(Math.floor(result.rawMs / 10) / 100);
    const seconds = round.results.at(-1).seconds;
    setTimeout(() => {
      if (training === round && round.results.at(-1).seconds === seconds) advanceTraining(seconds);
    }, 900);
  }
  function endRound() {
    const results = training?.results || [];
    training = null;
    cancelAnimationFrame(timer.raf);
    setTimerPhase("idle");
    navigate("trainer");
    if (results.length) roundSummary(results);
  }
  function roundSummary(results) {
    const best = results.reduce((a, r) => Math.min(a, r.seconds), Infinity),
      mean = results.reduce((a, r) => a + r.seconds, 0) / results.length;
    showDialog(
      "Round complete",
      `<div class="case-stats"><div><span>Attempts</span><strong>${results.length}</strong></div><div><span>Best</span><strong>${fmt(best)}</strong></div><div><span>Mean</span><strong>${fmt(mean)}</strong></div></div><div class="round-list round-list-scroll">${results
        .map(
          (r, i) =>
            `<div class="round-row"><span>${i + 1}</span><strong>${esc(r.name)}</strong><span class="time-cell">${fmt(r.seconds)}</span></div>`,
        )
        .join("")}</div><div class="dialog-actions"><button class="btn btn-quiet" data-action="close-dialog">Done</button><button class="btn btn-dark" data-action="train">${icon("reset")}Again</button></div>`,
    );
  }
  // ---------- Blind ----------
  // Speffz ships with the app. It is stored like any other scheme so its method can be changed.
  function seedBlindSchemes() {
    if (Array.isArray(state.blindSchemes) && state.blindSchemes.length) return false;
    state.blindSchemes = [structuredClone(CT_BLIND.SPEFFZ)];
    return true;
  }
  // Practice scrambles come from the same random-state queue as the timer, without
  // taking the timer's current scramble.
  function drawScramble() {
    if (scrambleWorker && queueOf("3x3").length) {
      const next = queueOf("3x3").shift();
      askScrambles("3x3", QUEUE_SIZE);
      return next;
    }
    return C.scramble();
  }
  function blindContext() {
    return {
      esc, icon, uid, toast, renderIcons,
      pref: () => pref,
      savePref: (patch) => { Object.assign(pref, patch); savePref(); },
      schemes: () => state.blindSchemes || [],
      saveSchemes: (list) => { state.blindSchemes = list; persist(false, false, schemesChanged()); },
      scramble: drawScramble,
      colors: () => CUBE_PALETTES[pref.cubePalette].colors,
      cross: () => pref.cubeCross,
      crossRotation: () => CUBE_CROSSES[pref.cubeCross].rotation,
      scene: (mount, { standard, pick }) => new CubeScene(mount, "R R'", standard ? { ...pref, cubeFinish: "standard" } : null, { fixedOrientation: true, entrance: false, studio: false, pick, slot: "cube-mount" }),
      confirm: (title, text, onConfirm) => {
        showDialog(title, `<p>${text}</p><div class="dialog-actions"><button class="btn btn-quiet" data-action="close-dialog">Keep it</button><button class="btn btn-danger" id="blind-confirm">Delete</button></div>`, "delete-dialog");
        $("#blind-confirm").onclick = () => { closeDialog(); onConfirm(); };
      },
    };
  }
  let renderedView = null, renderedPlace = null, arrivingTimer = 0, fillToken = 0;
  function fillScreen(steps, later) {
    const token = ++fillToken;
    if (!later) { steps.forEach((step) => step()); return; }
    const next = () => {
      if (token !== fillToken) return;   // the screen changed meanwhile
      steps.shift()();
      if (steps.length) setTimeout(next);
    };
    requestAnimationFrame(() => setTimeout(next));
  }
  function render(preserveEffects = false) {
    dropShortSolve();
    cancelSceneRefresh();
    cancelPanelRefresh();
    if (!preserveEffects) cancelAnimationFrame(demoRaf);
    if (!timerBusy() && !preserveEffects) motion?.clear();
    if (!timerBusy()) fitScramble();
    playCtl?.destroy();
    playCtl = null;
    scene?.destroy();
    scene = null;
    lightingScene?.destroy();
    cubeStudio?.discardCube("cube-lighting-studio");
    lightingScene = null;
    panelObserver?.disconnect();
    panelObserver = null;
    libraryCtl?.destroy();
    libraryCtl = null;
    insightsCtl?.destroy();
    insightsCtl = null;
    blindCtl?.destroy();
    blindCtl = null;
    trainerObserver?.disconnect();
    trainerObserver = null;
    trainerResizeObserver?.disconnect();
    trainerResizeObserver = null;
    trainerThumbs.forEach(clearCaseThumb);
    trainerThumbs = [];
    releasePreview();
    Rank.unmount($("#main"));
    $("#chart-tooltip").hidden = true;
    const virtual = virtualTimer(),
      focused = (view === "timer" && !virtual) || view === "effects",
      inRound = view === "training",
      blind = view === "blind" && !virtual,
      immersive = focused || inRound || view === "lighting" || virtual || blind,
      scroll = keepPanel ? $("#solve-list")?.scrollTop || 0 : 0;
    if (!keepPanel) panelCount = PANEL_BATCH;
    keepPanel = false;
    $("#main").innerHTML = blind ? '<div class="blind-root" id="blind-root"></div>' : virtual && inRound ? virtualTrainingPage() : virtual ? CTCubePlay.page(icon, { name: active().name, virtual: true, categorySelect: categorySelect() }) : view === "lighting"
      ? lightingStudioPage()
      : inRound
      ? trainingPage()
      : focused
      ? view === "effects" ? effectsDemoPage() : focusPage()
      : banners() +
        `<div class="page-enter">${view === "overview" ? overview() : view === "trainer" ? trainer() : view === "solves" ? library() : insights()}</div>`;
    document.body.classList.toggle("focus-mode", immersive);
    document.body.classList.toggle("timer-view", focused || (inRound && !virtual));
    document.body.classList.toggle("lighting-mode", view === "lighting");
    document.body.classList.toggle("cube-play-view", virtual);
    document.body.classList.toggle("home-view", view === "overview");
    document.body.classList.toggle("trainer-view", view === "trainer");
    document.body.classList.toggle("blind-view", blind);
    renderSidebar();
    renderIcons();
    // Arriving at a screen shows its layout first; the heavy pieces then fill in one at a time.
    // A repaint of the screen you are already on does everything at once, so nothing blinks.
    const arriving = renderedView !== view && !focused && !inRound && typeof requestAnimationFrame === "function";
    const place = `${view}|${pref.active}`;
    if (renderedPlace !== place) {
      renderedPlace = place;
      document.body.classList.add("arriving");
      clearTimeout(arrivingTimer);
      arrivingTimer = setTimeout(() => document.body.classList.remove("arriving"), 1100);
    }
    renderedView = view;
    fillScreen([
      mountTrend,
      () => Rank.mount($("#main")),
      () => {
        if (!$("#cube-mount")) return;
        scene = new CubeScene($("#cube-mount"), currentScramble, null, { size: C.sizeOf(currentPuzzle) });
        scene.onChange = updateNotation;
        if (pref.cubeMode === "net") scene.setMode("net");
        updateNotation();
      },
      () => { if (view === "insights") bindInsights(); },
    ], arriving);
    if (view === "lighting" && lightingState && $("#cube-lighting-studio"))
      lightingScene = new CubeScene($("#cube-lighting-studio"), "R R'", lightingState);
    if (virtual) {
      const category = active(), session = inRound ? virtualTrainingSession() : virtualSession(category);
      playCtl = CTCubePlay.create($(".cube-play"), {
      cube: V.cloneCube(session.cube), session, completed: result => inRound ? virtualTrainingCompleted(result) : saveVirtual(category.id, result),
      scramble: inRound ? () => training.scramble : undefined,
      settings: () => pref.cubePlay,
      orientation: () => CUBE_CROSSES[pref.cubeCross].rotation,
      hideTime: () => pref.hideTimeWhileSolving,
      save: value => { pref.cubePlay = value; savePref(); },
      speed: () => pref.trainerSpeed,
      realistic: () => pref.cubeFinish !== "standard",
      setSpeed: value => { pref.trainerSpeed = value; savePref(); },
      esc, icon, group: settingsGroup, toggle: toggleRow, dialog: showDialog,
      scene: (mount, gameplay) => new CubeScene(mount, "R R'", { ...pref, cubeFinish: gameplay.useAppCube ? pref.cubeFinish : "standard" }, { fixedOrientation: true, entrance: false, gameplay }),
      release: (slot = "cube-play-mount") => cubeStudio?.discardCube(slot),
    });
    }
    if (blind) blindCtl = CTBlind.create($("#blind-root"), blindContext());
    attachLiveCamera();
    revealScramble();
    if (view === "effects") $("#demo-effect").value = demoEffect;
    if (focused && view !== "effects") {
      recordProfile();
      bindSolvePanel();
      if ($("#solve-list")) $("#solve-list").scrollTop = scroll;
      bindTimerSurface();
      if (manualMode()) manualRefresh();
      requestAnimationFrame(() => {
        if (view === "timer" && !$("#dialog").open)
          $("#timer-surface")?.focus({ preventScroll: true });
      });
    } else if (view === "solves") bindLibrary();
    else if (view === "trainer") bindTrainer();
    else if (inRound && !virtual) {
      bindTimerSurface();
      if (manualMode()) manualRefresh();
      requestAnimationFrame(() => {
        if (view === "training" && !$("#dialog").open)
          $("#timer-surface")?.focus({ preventScroll: true });
      });
    }
  }
  function navigate(next) {
    if (timerBusy()) return;
    motion?.clear();
    if (document.body.classList.contains("beside")) closeDialog(true);
    view = next;
    insightsPage = "";
    history.replaceState(null, "", "#" + view);
    render();
    window.scrollTo({ top: 0, behavior: "instant" });
  }
  function revealScramble() {
    if (scramblePending) return;
    $$(".focus-scramble, .scramble-mini").forEach(el => {
      const text = el.textContent;
      el.setAttribute("aria-label", text);
      el.innerHTML = text.split(/\s+/).filter(Boolean).map((move, i) => `<span class="scramble-reveal" aria-hidden="true" style="--move-delay:${Math.min(i * 27, 900)}ms">${esc(move)}</span>`).join(" ");
    });
  }

  function effectsDemoPage() {
    return `<div class="focus-stage timer-card effects-demo"><div class="focus-main"><div class="demo-heading"><span class="chip">ANIMATION STUDIO</span><span>Preview only · no solves saved</span><button class="btn btn-quiet" data-action="exit-effects">Back to timer ${icon("arrow")}</button></div><div class="focus-row">${scrambleLine(false)}<div class="focus-media"><div id="cube-mount" class="focus-cube"></div></div><div class="focus-time"><div class="timer-surface"><span class="timer-digits" id="timer-digits">9.98</span></div><p class="demo-caption">Same stage. Same effects. Try every level.</p></div></div></div><aside class="solve-panel demo-controls"><h2>The reward room</h2><p>From a hundredth shaved off to a barrier you thought was impossible.</p><label class="field">Choose a moment<select id="demo-effect" data-control="demo-effect">${CTEffects.demoGroups().map(g => `<optgroup label="${g.label}">${g.options.map(([value, label]) => `<option value="${value}">${label}</option>`).join("")}</optgroup>`).join("")}<optgroup label="Timer motion"><option value="inspection">Inspection: final seconds</option><option value="entrance">Scramble & cube entrance</option><option value="startup">Startup</option></optgroup></select></label><button class="btn btn-dark" data-action="play-effect">${icon("play")}Play effect</button><div id="demo-rank">${rankCard(CTEffects.demoEvent(demoEffect).status)}</div><p class="chart-note">The card below the controls is the one you'll earn in Overview. Turn Reward animations off in Settings, or ask your device for reduced motion, and everything here stays still.</p></aside></div>`;
  }
  function playDemoEffect() {
    if (view !== "effects") return;
    cancelAnimationFrame(demoRaf);
    demoEffect = $("#demo-effect").value;
    const event = CTEffects.demoEvent(demoEffect);
    Rank.unmount($("#demo-rank"));
    $("#demo-rank").innerHTML = rankCard(event.status);
    Rank.mount($("#demo-rank"));
    $("#timer-digits").textContent = fmt(event.time);
    if (demoEffect === "startup") { motion?.clear(); QBoIntro.play({ again: true }); return; }
    if (demoEffect === "entrance") {
      motion?.clear();
      scene?.destroy(); scene = new CubeScene($("#cube-mount"), currentScramble, null, { size: C.sizeOf(currentPuzzle) });
      if (pref.cubeMode === "net") scene.setMode("net");
      revealScramble(); return;
    }
    if (demoEffect === "inspection") {
      const since = performance.now() - 10000;
      effects().start("inspection", { since, voice: pref.inspectionVoice });
      const tick = () => {
        if (view !== "effects") return;
        const elapsed = (performance.now() - since) / 1000;
        $("#timer-digits").textContent = elapsed >= 17 ? "DNF" : elapsed >= 15 ? "+2" : String(Math.ceil(15 - elapsed));
        if (elapsed < 17) demoRaf = requestAnimationFrame(tick);
        else { effects().start("expiry"); effects().present({ skin: "muted", title: "Inspection expired", lines: ["Preview complete · no solve saved"] }); }
      };
      tick(); return;
    }
    effects().celebrate(event);
  }

  // Where one sticker sits, in the page's own 3D space. Shared so a still case
  // preview is the same cube as the interactive one, minus the scene around it.
  // The lamp over the standard cube, in the page's axes: above, a little to the left. It stays put while the cube turns.
  const CUBE_LAMP = [-.38, -.8, .46];
  const CUBE_STEP = 46, CUBE_PLANE = 69;
  function planeMatrix(right, down, normal, at) {
    const css = (v) => [v[0], -v[1], v[2]];
    return `matrix3d(${[...css(right), 0, ...css(down), 0, ...css(normal), 0, ...css(at), 1].map((v) => (Math.abs(v) < 1e-9 ? 0 : v)).join(",")})`;
  }
  // Every size fills the same space: a piece of a 4x4 is three quarters of one of a 3x3.
  function stickerMatrix(s, separation = null, size = 3) {
    const width = 3 / size, edge = (size - 1) / 2,
      step = CUBE_STEP * width + (separation ?? 0) * .52,
      plane = CUBE_PLANE + (separation ?? 0) * 1.05;
    return planeMatrix(s.right, s.down, s.n, s.p.map((v, j) => v * step + s.n[j] * (plane - edge * step))) + (width === 1 ? "" : ` scale(${width})`);
  }
  // The throbber is a 96px window over a sprite sheet; its <i> is translated
  // frame by frame. Transform animations run on the compositor, so the cube
  // keeps bouncing while the main thread is blocked importing three.js,
  // building geometry or compiling shaders.
  const CUBE_THROBBER = '<span class="cube-throbber" aria-hidden="true"><i></i></span>';
  function ensureCubeThrobber(mount) {
    let throbber = mount.querySelector(":scope > .cube-throbber");
    if (!throbber) {
      throbber = document.createElement("span");
      throbber.className = "cube-throbber";
      throbber.setAttribute("aria-hidden", "true");
      throbber.append(document.createElement("i"));
      mount.append(throbber);
    }
    return throbber;
  }
  function beginCubeLoading(mount) {
    if (!mount) return null;
    clearTimeout(mount._loadingTimer);
    mount._loadingTimer = 0;
    mount.classList.remove("cube-loading-out");
    mount.classList.add("cube-loading");
    const throbber = ensureCubeThrobber(mount);
    throbber.classList.remove("is-leaving");
    return throbber;
  }
  // Fade the throbber, then reveal the cube. A new load cancels the fade.
  function endCubeLoading(mount, onComplete) {
    if (!mount || !mount.classList.contains("cube-loading")) { onComplete?.(); return; }
    mount.classList.add("cube-loading-out");
    mount.querySelector(":scope > .cube-throbber")?.classList.add("is-leaving");
    clearTimeout(mount._loadingTimer);
    mount._loadingTimer = setTimeout(() => {
      mount._loadingTimer = 0;
      mount.classList.remove("cube-loading", "cube-loading-out");
      mount.querySelector(":scope > .cube-throbber")?.remove();
      onComplete?.();
    }, reduced ? 0 : 320);
  }
  // Yield long enough for a just-inserted throbber to reach the compositor
  // before a heavy synchronous build takes the main thread.
  function nextPaint() {
    return new Promise((resolve) => requestAnimationFrame(() => requestAnimationFrame(resolve)));
  }
  // True sticker coordinates drive both the 3D scene and the unfolded net.
  class CubeScene {
    constructor(mount, alg, appearance = null, options = {}) {
      this.mount = mount;
      this.gameplay = options.gameplay || null;
      this.pick = options.pick || null;
      this.alg = alg;
      this.appearance = appearance || pref;
      this.isStudio = options.studio ?? Boolean(appearance);
      // Only the cube beside the live timer keeps the scramble's fixed frame.
      // Every other cube is re-held so the user's preferred cross points down.
      this.fixedTimerOrientation = options.fixedOrientation ?? (mount.id === "cube-mount" && view === "timer");
      // A case scene opens on the scrambled case and steps forward through the
      // algorithm that solves it, rather than through a scramble.
      this.base = options.setup || "";
      this.moveDuration = options.speed || 72;
      this.entrance = options.entrance ?? (mount.classList.contains("focus-cube") &&
        (view === "effects" || (view === "timer" && pref.scrambleAnimation)));
      this.moves = [];
      this.index = 0;
      this.size = options.size || 3;
      this.cube = new C.Cube(this.size);
      const orbit = this.finish === "standard" ? CUBE_ORBITS.standard : CUBE_ORBITS.threeD;
      this.pitch = orbit.pitch;
      this.yaw = orbit.yaw;
      this.defaultZoom = options.zoom ?? 1;
      this.zoom = this.defaultZoom;
      this.mode = "3d";
      this.playing = false;
      this.anim = 0;
      this.disposed = false;
      this.drag = null;
      this.velocity = 0;
      this.busy = false;
      if (!alg?.trim() || alg.trim() === "N/A") {
        const preparing = scramblePending && mount.id !== "drawer-cube";
        mount.innerHTML = `<div class="empty-state cube-placeholder"><strong>${preparing ? "Preparing scramble…" : "No scramble recorded"}</strong></div>`;
        this.invalid = true;
        endCubeLoading(mount);
        return;
      }
      try {
        this.moves = C.tokens(alg);
        if (this.base) this.cube.apply(this.base);
        else if (!this.entrance) {
          this.cube.apply(alg);
          this.index = this.moves.length;
        }
      } catch (e) {
        mount.innerHTML = `<div class="empty-state"><strong>Scramble unavailable</strong>${esc(e.message)}</div>`;
        this.invalid = true;
        endCubeLoading(mount);
        return;
      }
      // innerHTML wipes any throbber the caller mounted for the loading shell;
      // keep the same node so its compositor animation never restarts.
      const pendingThrobber = mount.querySelector(":scope > .cube-throbber");
      mount.innerHTML = `<div class="cube-stage" data-mode="3d" tabindex="0" role="img" aria-label="${this.size} by ${this.size} cube, white up and green front. Drag or use arrow keys to rotate, click to switch to the flat net, Home to reset."><div class="cube-world"></div></div>`;
      if (pendingThrobber) mount.append(pendingThrobber);
      this.stage = $(".cube-stage", mount);
      // Which renderer this cube uses is known now, so the stage is marked
      // before its first paint. Deciding it only after the async renderer
      // resolved is what let the standard cube flash on screen first.
      this.slot = options.slot || mount.id || "cube-mount";
      this.realisticWanted = this.finish !== "standard";
      if (this.realisticWanted) this.stage.classList.add("cube-realistic");
      // Spawning is independent of the scramble entrance: with the scramble
      // animation off the cube still materializes, it just appears already
      // scrambled. Tying the two together is what made the focus cube pop in
      // with no spawn animation whenever the preference was off.
      this.materializes = !this.gameplay;
      this.world = $(".cube-world", mount);
      this.fit = 1;
      this.held = [];
      this.lights = [];
      if (this.world && !options.gameplay && typeof ResizeObserver === "function") {
        this.fitObserver = new ResizeObserver(() => this.refit());
        this.fitObserver.observe(this.stage);
      }
      this.elements = this.cube.stickers.map((s) => {
        const el = document.createElement("div");
        el.className = "sticker";
        el.style.setProperty("--tile", C.FACES[s.face].color);
        this.world.append(el);
        return el;
      });
      // What is seen inside while a layer turns: a dark plate on each side of each cut.
      this.cuts = Array.from({ length: 4 }, () => {
        const el = document.createElement("div");
        el.className = "cube-cut";
        el.hidden = true;
        this.world.append(el);
        return el;
      });
      this.draw();
      this.orbit();
      this.bind();
      // setAppearance() ends the loading shell when the cube is actually on the
      // stage — immediately for the standard cube, after the renderer is up for a
      // 3D one. Both kinds therefore animate in and begin their scramble at the
      // same point in their own lifecycle, which is the whole of the fix: the
      // entrance used to start on a 60ms timer regardless, so a 3D cube spent
      // its animation on an empty stage and then stuttered when the renderer
      // finally blocked the main thread.
      this.setAppearance();
    }
    // The model in use. The even sizes have their own choice, among fewer models.
    get finish() { return this.size === 3 ? this.appearance.cubeFinish : evenFinish(); }
    // The cube's first frame is on the stage: fade the loading shell out and
    // materialize the cube. A rebuild (a different model, quality or
    // environment) materializes again; palette-only changes leave it still.
    finishLoad() {
      if (this.disposed) return;
      const request = this.appearanceRequest;
      const reveal = () => {
        if (this.disposed || request !== this.appearanceRequest) return;
        const first = !this.started && !this.invalid;
        if (first) this.started = true;
        const identity = this.realisticIdentity;
        if (this.materializes && (first || identity !== this.materializedIdentity)) {
          this.materializedIdentity = identity;
          this.replayMaterialize();
        }
        if (first && this.entrance) this.startEntrance();
      };
      endCubeLoading(this.mount, reveal);
    }
    replayMaterialize() {
      const stage = this.stage;
      if (!stage) return;
      // Toggling the class is not enough: the browser can keep the same
      // animation alive and its clock keeps running during the rebuild, so the
      // cube is already back to full size by the first painted frame. Forcing
      // animation-name to `none`, reflowing, then restoring it restarts the
      // animation at the next frame instead.
      stage.classList.add("cube-materialize");
      stage.style.animation = "none";
      void stage.offsetWidth;
      stage.style.animation = "";
    }
    startEntrance() {
      const delay = reduced ? 0 : 60;
      this.entranceTimer = setTimeout(() => {
        this.entranceTimer = 0;
        if (!this.disposed) this.play();
      }, delay);
    }
    async setAppearance() {
      if (this.invalid || this.disposed) return;
      cancelAnimationFrame(this.crossAnim);
      this.crossAnim = 0;
      this.crossRequest = (this.crossRequest || 0) + 1;
      const request = this.appearanceRequest = (this.appearanceRequest || 0) + 1;
      const colors = CUBE_PALETTES[this.appearance.cubePalette].colors;
      this.elements.forEach((el, i) => { el.style.setProperty("--tile", colors[this.cube.stickers[i].face]); });
      if (this.mode === "net") this.drawNet();
      this.stage.setAttribute("aria-label", `${this.size} by ${this.size} cube. Drag or use arrow keys to rotate, click to switch to the flat net, Home to reset.`);
      this.realisticWanted = this.finish !== "standard";
      // A model, quality, environment, wear or core change rebuilds the whole
      // renderer and blocks the main thread. Only that path earns the loading
      // shell; palette or cross tweaks adopt the live cube and stay instant.
      const identity = [this.finish, this.appearance.cubeQuality, this.appearance.cubeEnvironment, this.appearance.cubeWear ? 1 : 0, this.appearance.cubeCore ?? pref.cubeCore].join("|");
      const rebuild = identity !== this.realisticIdentity || !this.realistic || this.realistic.disposed;
      this.realisticIdentity = identity;
      if (!this.realisticWanted) {
        // Only the 3D cube that is really no longer wanted is given up. One parked for the
        // carousel, or while Blind shows its lettered cube, comes back as it was.
        if (this.slot === "appearance-cube" || (this.size === 3 && pref.cubeFinish !== "standard")) cubeStudio?.releaseCube(this.slot);
        else cubeStudio?.discardCube(this.slot);
        this.realistic = null;
        this.stage.classList.remove("cube-realistic");
        this.draw();
        this.finishLoad();
        return;
      }
      // Marked before the await, not after it: in the gap while the renderer
      // loads the stage must already be hiding the standard cube, or switching
      // to a 3D model shows the standard one first.
      this.stage.classList.add("cube-realistic");
      let phase = "load";
      try {
        const studio = cubeStudio || (cubeStudio = await import("./cube-realistic.js"));
        applyCubeSwitches(studio);
        phase = "render";
        if (this.disposed || request !== this.appearanceRequest) return;
        const warm = this.slot === "appearance-cube" && studio.isAppearanceWarm(this.finish, this.appearance.cubeQuality, this.appearance.cubeEnvironment, this.appearance.cubeWear, this.appearance.cubeCore ?? pref.cubeCore);
        if (rebuild && !warm && (this.started || this.mount.classList.contains("cube-loading"))) {
          // Show the throbber and let it paint before the build blocks the
          // thread; the transform animation then rides the compositor.
          beginCubeLoading(this.mount);
          await nextPaint();
          if (this.disposed || request !== this.appearanceRequest) return;
        }
        // Quality, model and environment are baked into the renderer's targets,
        // materials and geometry, so acquireCube rebuilds when any of them
        // changes and otherwise adopts the slot's existing renderer — which is
        // what makes a new scramble cost a resize instead of a WebGL context and
        // a shader compile.
        const current = () => !this.disposed && request === this.appearanceRequest;
        this.realistic = studio.acquireCube(this.slot, this.stage, () => { if (current()) this.fallbackAppearance(); }, this.finish, this.appearance.cubeQuality, this.appearance.cubeEnvironment, this.appearance.cubeWear, this.appearance.cubeCore ?? pref.cubeCore, () => { if (current()) this.finishLoad(); });
        // The Appearance carousel parks one cube per model; build the rest in the
        // background so swiping between them only swaps canvases.
        if (this.slot === "appearance-cube" && this.size === 3) studio.prewarmAppearance(neighbourModels(this.finish), this.appearance.cubeQuality, this.appearance.cubeEnvironment, this.appearance.cubeWear, this.appearance.cubeCore ?? pref.cubeCore);
        this.realistic.setPalette(CUBE_PALETTES[this.appearance.cubePalette].colors);
        if (this.isStudio && this.appearance.values) this.realistic.setTuning(this.appearance.values);
        this.draw();
        this.orbit();
        // A new cube draws its first frame when its shaders and photograph are
        // in, not now; the spawn animation waits for that frame.
        if (this.realistic.ready) this.finishLoad();
        else beginCubeLoading(this.mount);
      } catch (error) {
        if (!this.disposed && request === this.appearanceRequest) {
          console.warn(`QBo 3D ${phase} failed:`, error);
          this.fallbackAppearance(phase);
        }
      }
    }
    fallbackAppearance(reason = "render") {
      // A lost context has already dropped the cube from its slot, so
      // discardCube alone finds nothing to destroy and the dead canvas would
      // stay on the stage in front of the standard preview.
      this.realistic?.destroy();
      cubeStudio?.discardCube(this.slot);
      this.realistic = null;
      this.realisticWanted = false;
      this.stage.classList.remove("cube-realistic");
      this.draw();
      this.finishLoad();
      const status = $("#cube-finish-status");
      if (status) status.textContent = reason === "load"
        ? "The cube could not load. Reload the app; if this continues, restart QBo."
        : "Realistic rendering is unavailable on this device. Showing the standard preview.";
    }
    draw(spec = null, fraction = 0, crossOverride = null, specAlreadyOriented = false) {
      if (this.invalid || this.disposed) return;
      this.onDraw?.(spec, fraction);
      if (this.mode === "net") {
        this.drawNet();
        return;
      }
      const cross = crossOverride ?? (this.fixedTimerOrientation ? "D" : (this.appearance.cubeCross ?? pref.cubeCross)),
        stickers = orientedStickers(this.cube.stickers, cross),
        shownSpec = specAlreadyOriented ? spec : orientedMoveSpec(spec, cross);
      if (this.realistic) {
        this.realistic.draw(stickers, shownSpec, fraction,
          this.gameplay?.useAppCube && this.gameplay.explodeAppCube ? this.gameplay.separation : null);
        return;
      }
      stickers.forEach((st, i) => {
        let s = st;
        if (shownSpec && shownSpec.select(st.p)) {
          s = { ...st };
          for (const k of ["p", "n", "right", "down"])
            s[k] = C.rotate(st[k], shownSpec.axis, shownSpec.angle * fraction);
        }
        this.elements[i].style.transform = stickerMatrix(s, this.gameplay && (!this.gameplay.useAppCube || this.gameplay.explodeAppCube) ? this.gameplay.separation : null, this.size) + (this.sharp > 1 ? ` scale(${1 / this.sharp})` : "");
        this.held[i] = s;
      });
      this.drawCuts(shownSpec, fraction);
      this.shade();
    }
    // True for the plain cube; the playground's own squares and its pulled-apart cube keep their flat look.
    get solid() { return !this.realistic && !(this.gameplay && (!this.gameplay.useAppCube || this.gameplay.explodeAppCube)); }
    drawCuts(spec, fraction) {
      let used = 0;
      if (spec && this.solid) {
        const { axis } = spec, side = Math.abs(axis[1]) > .5 ? [1, 0, 0] : [0, 1, 0],
          down = [axis[1] * side[2] - axis[2] * side[1], axis[2] * side[0] - axis[0] * side[2], axis[0] * side[1] - axis[1] * side[0]],
          step = CUBE_STEP * 3 / this.size, edge = (this.size - 1) / 2,
          moves = Array.from({ length: this.size }, (_, k) => Boolean(spec.select(axis.map((v) => v * (k - edge)))));
        for (let k = 0; k < this.size - 1; k++) if (moves[k] !== moves[k + 1]) for (const turning of [false, true]) {
          const spin = (v) => (turning ? C.rotate(v, axis, spec.angle * fraction) : v), el = this.cuts[used++];
          // A hair apart, so neither flickers through the other.
          const at = (k + .5 - edge) * step + (turning === moves[k + 1] ? .25 : -.25);
          el.hidden = false;
          el.style.transform = planeMatrix(spin(side), spin(down), axis, axis.map((v) => v * at));
        }
      }
      for (; used < this.cuts.length; used++) if (!this.cuts[used].hidden) this.cuts[used].hidden = true;
    }
    // Lights each sticker from the lamp: a whole side is one even tone.
    shade() {
      if (this.realistic || this.mode === "net" || !this.held.length) return;
      const a = this.pitch * Math.PI / 180, b = this.yaw * Math.PI / 180, [x, y, z] = CUBE_LAMP,
        y1 = y * Math.cos(a) + z * Math.sin(a), z1 = -y * Math.sin(a) + z * Math.cos(a),
        lamp = [x * Math.cos(b) - z1 * Math.sin(b), y1, x * Math.sin(b) + z1 * Math.cos(b)],
        toward = (v) => v[0] * lamp[0] - v[1] * lamp[1] + v[2] * lamp[2];
      this.held.forEach((s, i) => {
        const lit = Math.max(0, toward(s.n)).toFixed(2);
        if (this.lights[i] === lit) return;
        this.lights[i] = lit;
        this.elements[i].style.setProperty("--lit", lit);
      });
    }
    orbit() {
      if (this.gameplay && this.projection) this.realistic?.setPlaygroundView({ ...this.projection, pitch: this.pitch, yaw: this.yaw });
      else this.realistic?.orbit(this.pitch, this.yaw, this.zoom);
      if (this.world) {
        const z = this.zoom * this.fit;
        this.world.style.transform = `scale3d(${z},${z},${z}) rotateX(${this.pitch}deg) rotateY(${this.yaw}deg)`;
        this.shade();
      }
    }
    // The flat-CSS cube has a fixed pixel size. In a box too small for it (the Overview on a
    // short window, a phone) shrink it to fit, never to grow. Realistic cubes frame themselves.
    refit() {
      if (this.disposed || !this.world) return;
      const side = Math.min(this.stage.clientWidth, this.stage.clientHeight);
      if (!side) return;
      const fit = Math.min(1, side / (CUBE_FIT_SIZE * (Number.parseFloat(getComputedStyle(this.world).zoom) || 1)));
      if (Math.abs(fit - this.fit) < 0.005) return;
      this.fit = fit;
      this.orbit();
    }
    drawNet() {
      const cross = this.fixedTimerOrientation ? "D" : (this.appearance.cubeCross ?? pref.cubeCross),
        f = faceletsFromStickers(orientedStickers(this.cube.stickers, cross));
      let net = $(".cube-net", this.stage);
      if (!net) {
        net = document.createElement("div");
        net.className = "cube-net";
        net.style.setProperty("--n", this.size);
        this.stage.append(net);
      }
      const coords = {
        U: [2, 1],
        L: [1, 2],
        F: [2, 2],
        R: [3, 2],
        B: [4, 2],
        D: [2, 3],
      };
      net.innerHTML = Object.entries(coords)
        .map(
          ([face, [col, row]]) =>
            `<div class="net-face" style="grid-column:${col};grid-row:${row}" title="${face} face">${f[face].map((c, i) => `<span data-pos="${face}${i}"${this.labels?.[face + i] ? ` data-letter="${esc(this.labels[face + i])}"` : ""}${this.marks?.[face + i] ? ` data-mark="${this.marks[face + i]}"` : ""} style="background:${CUBE_PALETTES[this.appearance.cubePalette].colors[c]}"></span>`).join("")}</div>`,
        )
        .join("");
    }
    animateCross(from, to) {
      cancelAnimationFrame(this.crossAnim);
      const spec = crossTransitionSpec(from, to);
      if (!spec || reduced || this.mode === "net" || this.invalid || this.disposed) {
        this.draw();
        return;
      }
      const request = this.crossRequest = (this.crossRequest || 0) + 1,
        started = performance.now(),
        duration = 420;
      const frame = now => {
        if (this.disposed || request !== this.crossRequest) return;
        const progress = Math.min(1, (now - started) / duration),
          eased = 1 - Math.pow(1 - progress, 3);
        this.draw(spec, eased, from, true);
        if (progress < 1) this.crossAnim = requestAnimationFrame(frame);
        else {
          this.crossAnim = 0;
          this.draw();
        }
      };
      this.crossAnim = requestAnimationFrame(frame);
    }
    // Where a sticker element sits, as a position id ("U0".."D8"). Fixed-orientation scenes only.
    positionOf(target) {
      const cell = target?.closest?.("[data-pos]");
      if (cell && this.stage.contains(cell)) return cell.dataset.pos;
      const index = this.elements?.indexOf(target?.closest?.(".sticker"));
      if (index == null || index < 0) return null;
      const s = this.cube.stickers[index],
        face = Object.keys(C.FACES).find(k => vectorDot(s.n, C.FACES[k].n) === 1),
        b = C.FACES[face];
      const middle = (this.size - 1) / 2;
      return face + ((vectorDot(s.p, b.down) + middle) * this.size + vectorDot(s.p, b.right) + middle);
    }
    // Paints any state, given as the color (home face letter) at each position, on a solved frame.
    paintFacelets(colorAt) {
      if (this.invalid || this.disposed) return;
      this.cube = new C.Cube(this.size);
      for (const s of this.cube.stickers) s.face = colorAt(s.id);
      this.moves = [];
      this.index = 0;
      const colors = CUBE_PALETTES[this.appearance.cubePalette].colors;
      this.elements.forEach((el, i) => { el.style.setProperty("--tile", colors[this.cube.stickers[i].face]); });
      this.decorate();
      this.draw();
    }
    // Letters printed on stickers and marks (selected, buffer, repeated) for the Blind screen.
    setLabels(labels, marks = {}) {
      this.labels = labels;
      this.marks = marks;
      this.decorate();
    }
    decorate() {
      if (this.invalid || !this.elements) return;
      this.elements.forEach((el) => {
        const id = this.positionOf(el);
        if (this.labels?.[id]) el.dataset.letter = this.labels[id]; else delete el.dataset.letter;
        if (this.marks?.[id]) el.dataset.mark = this.marks[id]; else delete el.dataset.mark;
      });
      if (this.mode === "net") this.drawNet();
    }
    setMode(mode) {
      if (this.invalid) return;
      this.mode = mode;
      this.stage.dataset.mode = mode;
      this.world.style.display = mode === "net" ? "none" : "";
      if (mode === "net") this.drawNet();
      else {
        $(".cube-net", this.stage)?.remove();
        this.draw();
      }
    }
    // A pointer drag focuses the stage (it is keyboard-reachable), which then
    // draws a focus ring the moment the next key arrives. Hand focus back.
    releaseFocus() {
      if (view !== "timer" || $("#dialog").open) return;
      if (!this.stage.contains(document.activeElement)) return;
      requestAnimationFrame(() =>
        $("#timer-surface")?.focus({ preventScroll: true }),
      );
    }
    toggleMode() {
      const next = this.mode === "net" ? "3d" : "net";
      this.setMode(next);
      if (this === scene) {
        pref.cubeMode = next;
        savePref();
      }
    }
    beginStudioInteraction() {
      if (!this.isStudio) return;
      clearTimeout(this.interactionTimer);
      this.realistic?.setInteractionActive(true);
    }
    endStudioInteraction(delay = 90) {
      if (!this.isStudio) return;
      clearTimeout(this.interactionTimer);
      this.interactionTimer = setTimeout(() => {
        this.interactionTimer = 0;
        this.realistic?.setInteractionActive(false);
      }, delay);
    }
    bind() {
      if (this.gameplay) return; // View controls live in settings; rotations are engine moves.
      this.stage.addEventListener("pointerdown", (e) => {
        if (e.target.closest("button")) return;
        this.press = { x: e.clientX, y: e.clientY, moved: false, target: e.target };
        if (this.mode === "net") return;
        this.stage.setPointerCapture(e.pointerId);
        cancelAnimationFrame(this.inertia);
        this.beginStudioInteraction();
        this.drag = { x: e.clientX, y: e.clientY };
        this.velocity = 0;
      });
      this.stage.addEventListener("pointermove", (e) => {
        if (
          this.press &&
          Math.hypot(e.clientX - this.press.x, e.clientY - this.press.y) > 4
        )
          this.press.moved = true;
        if (!this.drag) return;
        const dx = e.clientX - this.drag.x,
          dy = e.clientY - this.drag.y;
        this.yaw += dx * 0.55;
        this.pitch = Math.max(-85, Math.min(85, this.pitch - dy * 0.45));
        this.velocity = dx * 0.55;
        this.drag = { x: e.clientX, y: e.clientY };
        if (!this.isStudio) this.orbit();
        else if (!this.studioOrbitRaf) this.studioOrbitRaf = requestAnimationFrame(() => {
          this.studioOrbitRaf = 0;
          this.orbit();
        });
      });
      const end = () => {
        const tap = this.press && !this.press.moved, pressed = this.press?.target;
        this.press = null;
        if (tap && this.pick) {
          // A picking scene (the Blind scheme editor) reports the sticker instead of switching to the net.
          const id = this.positionOf(pressed);
          if (id) this.pick(id);
        }
        this.drag = null;
        this.releaseFocus();
        if (tap && !this.isStudio && !this.pick) {
          this.toggleMode();
          return;
        }
        const tick = () => {
          if (this.disposed || reduced) {
            this.endStudioInteraction();
            return;
          }
          this.velocity *= 0.91;
          this.yaw += this.velocity;
          this.orbit();
          if (Math.abs(this.velocity) > 0.03)
            this.inertia = requestAnimationFrame(tick);
          else this.endStudioInteraction();
        };
        tick();
      };
      this.stage.addEventListener("pointerup", end);
      this.stage.addEventListener("pointercancel", () => {
        this.drag = null;
        this.press = null;
        cancelAnimationFrame(this.studioOrbitRaf);
        this.studioOrbitRaf = 0;
        this.endStudioInteraction();
        this.releaseFocus();
      });
      this.stage.addEventListener("keydown", (e) => {
        if (e.key === "Enter") {
          e.preventDefault();
          e.stopPropagation();
          this.toggleMode();
          return;
        }
        if (
          !["ArrowLeft", "ArrowRight", "ArrowUp", "ArrowDown", "Home"].includes(
            e.key,
          )
        )
          return;
        e.preventDefault();
        e.stopPropagation();
        if (e.key === "Home") {
          const orbit = this.finish === "standard" ? CUBE_ORBITS.standard : CUBE_ORBITS.threeD;
          this.pitch = orbit.pitch;
          this.yaw = orbit.yaw;
          this.zoom = this.defaultZoom;
        } else if (e.key === "ArrowLeft") this.yaw -= 15;
        else if (e.key === "ArrowRight") this.yaw += 15;
        else if (e.key === "ArrowUp")
          this.pitch = Math.max(-85, this.pitch - 15);
        else this.pitch = Math.min(85, this.pitch + 15);
        this.orbit();
      });
      if (this.isStudio) this.stage.addEventListener("wheel", (e) => {
        e.preventDefault();
        this.setZoom(this.zoom * Math.exp(-e.deltaY * .0012));
      }, { passive: false });
    }
    setZoom(value) {
      this.beginStudioInteraction();
      this.zoom = Math.max(.55, Math.min(1.8, Number(value) || 1));
      this.orbit();
      this.endStudioInteraction(120);
    }
    async step(direction) {
      if (this.invalid || this.busy || this.disposed) return;
      if (
        (direction > 0 && this.index >= this.moves.length) ||
        (direction < 0 && this.index <= 0)
      )
        return;
      this.busy = true;
      const token =
          direction > 0
            ? this.moves[this.index]
            : C.inverse(this.moves[this.index - 1]),
        spec = C.moveSpec(token, this.size),
        start = performance.now(),
        duration = reduced ? 0 : this.moveDuration;
      await new Promise((resolve) => {
        this.finishAnimation = resolve;
        const frame = () => {
          if (this.disposed) {
            resolve();
            return;
          }
          const p = duration
            ? Math.min(1, (performance.now() - start) / duration)
            : 1;
          this.draw(spec, p * p * (3 - 2 * p));
          if (p < 1) this.anim = requestAnimationFrame(frame);
          else resolve();
        };
        frame();
      });
      if (this.disposed) return;
      this.cube.move(token);
      this.index += direction;
      this.busy = false;
      this.draw();
      this.onChange?.();
    }
    seek(index) {
      if (this.invalid || this.busy) return;
      this.playing = false;
      this.index = Math.max(0, Math.min(this.moves.length, index));
      this.cube = new C.Cube(this.size).apply(
        [this.base, this.moves.slice(0, this.index).join(" ")]
          .filter(Boolean)
          .join(" "),
      );
      this.draw();
      this.onChange?.();
    }
    async play() {
      if (this.invalid) return;
      if (this.playing) {
        this.playing = false;
        this.onChange?.();
        return;
      }
      if (this.busy) return;
      if (this.index === this.moves.length) this.seek(0);
      this.playing = true;
      this.onChange?.();
      const animatedRenderer = this.realistic;
      animatedRenderer?.setAnimationActive(true);
      try {
        while (this.playing && this.index < this.moves.length && !this.disposed) {
          await this.step(1);
          if (!this.disposed && !reduced) await new Promise((r) => setTimeout(r, 8));
        }
      } finally {
        animatedRenderer?.setAnimationActive(false);
        // The moving frames are intentionally cheaper; leave the completed cube
        // as a full-resolution Cinematic still.
        if (!this.disposed) this.draw();
      }
      this.playing = false;
      this.onChange?.();
    }
    destroy() {
      this.disposed = true;
      this.playing = false;
      this.fitObserver?.disconnect();
      endCubeLoading(this.mount);
      clearTimeout(this.entranceTimer);
      cancelAnimationFrame(this.anim);
      cancelAnimationFrame(this.inertia);
      cancelAnimationFrame(this.studioOrbitRaf);
      cancelAnimationFrame(this.crossAnim);
      clearTimeout(this.interactionTimer);
      this.finishAnimation?.();
      // Parked, not destroyed: the next scene mounted in this slot adopts the
      // same renderer. The context is only given up when the model or quality
      // changes, or when the mount goes away for good (discardCube).
      if (this.realistic) cubeStudio?.releaseCube(this.slot);
      this.realistic = null;
    }
    exit() {
      if (this.invalid || this.disposed || !this.stage) return Promise.resolve();
      this.disposed = true;
      this.playing = false;
      clearTimeout(this.entranceTimer);
      cancelAnimationFrame(this.anim);
      cancelAnimationFrame(this.inertia);
      this.finishAnimation?.();
      // The cube stays on the stage for the death animation. Destroying the
      // renderer first — which is what used to happen here — pulled the canvas
      // out of the DOM before the animation had a chance to run, so a 3D cube
      // simply vanished where the standard one drops away. The stage animates
      // whatever is inside it; it just has to still be there.
      const park = () => {
        if (this.realistic) cubeStudio?.releaseCube(this.slot);
        this.realistic = null;
      };
      this.stage.classList.add("cube-death");
      if (reduced) { park(); return Promise.resolve(); }
      return new Promise((resolve) => {
        let done = false;
        const finish = (event) => {
          if (event && event.animationName !== "cube-death") return;
          if (done) return;
          done = true;
          park();
          resolve();
        };
        this.stage.addEventListener("animationend", finish, { once: true });
        setTimeout(finish, 180);
      });
    }
  }
  function updateNotation() {
    const s = drawerScene || scene;
    if (!s || s.invalid) return;
    const root = drawerScene ? $("#dialog") : document;
    const el = $("#scramble-notation", root);
    if (el)
      el.innerHTML = s.moves
        .map(
          (m, i) =>
            `<button class="${i < s.index ? "done " : ""}${i === s.index - 1 ? "current" : ""}${s.reconstructionEvents && i < s.reconstructionInspectionCount ? " insp" : ""}" data-move="${i + 1}" title="${s.reconstructionEvents ? (i < s.reconstructionInspectionCount ? "Inspection rotation" : `${(s.reconstructionEvents[i].atMs / 1000).toFixed(3)}s`) : esc(m)}" aria-label="Show cube after move ${i + 1}: ${esc(m)}">${esc(m)}</button>`,
        )
        .join("");
    const count = $("[data-replay-count]", root);
    if (count) count.textContent = `${s.index} / ${s.moves.length}`;
    const current = el?.querySelector(".current");
    if (current && el.parentElement?.classList.contains("replay-scroll")) {
      const box = el.parentElement, top = current.offsetTop;
      if (top < box.scrollTop + 8 || top + current.offsetHeight > box.scrollTop + box.clientHeight - 8)
        box.scrollTo({ top: top - box.clientHeight / 2 + current.offsetHeight / 2, behavior: "smooth" });
    }
    const play = $('[data-cube="play"]', root);
    if (play) {
      play.innerHTML = icon(s.playing ? "pause" : "play");
      play.setAttribute(
        "aria-label",
        s.playing ? "Pause playback" : s.reconstructionEvents ? "Play reconstruction" : "Play scramble",
      );
    }
  }
  function bindCharts(root = document) {
    const data = rangeSolves();
    $$("[data-chart]", root).forEach((hit) => {
      hit.addEventListener("pointermove", (e) => {
        const rect = hit.getBoundingClientRect(),
          i = Math.max(
            0,
            Math.min(
              data.length - 1,
              Math.round(
                ((e.clientX - rect.left) / rect.width) * (data.length - 1),
              ),
            ),
          ),
          s = data[i];
        if (!s) return;
        const label = `${fmt(C.value(s))}${s.penalty === "+2" ? "+" : ""} seconds`;
        const tip = $("#chart-tooltip");
        tip.innerHTML = `Solve #${solves().indexOf(s) + 1} · ${esc(shortDate(s))}<br><strong>${esc(label)}</strong><br>Click to inspect scramble`;
        tip.hidden = false;
        tip.style.left = Math.min(innerWidth - 220, e.clientX + 12) + "px";
        tip.style.top = Math.max(8, e.clientY - 80) + "px";
        hit.dataset.solveId = s.id;
      });
      hit.addEventListener(
        "pointerleave",
        () => ($("#chart-tooltip").hidden = true),
      );
      hit.addEventListener("click", () => {
        if (hit.dataset.solveId) openSolve(hit.dataset.solveId);
      });
    });
  }

  // Video is deliberately kept outside the solve JSON. Server mode streams one
  // file per solve to disk; standalone mode uses IndexedDB, whose quota is much
  // better suited to blobs than localStorage. Recording is started synchronously
  // from the timer input path after the selected camera has been warmed up.
  const videoCapture = {
    stream: null,
    streamKey: "",
    preparing: null,
    recorder: null,
    session: null,
    devices: [],
    error: "",
    startOnRelease: false,
  };
  const videoJobs = new Map(),
    videoDeleteTimers = new Map();
  let videoDbPromise = null,
    solveVideoUrl = "";

  function videoSupported() {
    return Boolean(
      globalThis.navigator?.mediaDevices?.getUserMedia &&
        globalThis.MediaRecorder,
    );
  }
  function cameraStreamLive() {
    return Boolean(
      videoCapture.stream?.getVideoTracks().some((track) => track.readyState === "live"),
    );
  }
  function captureKey() {
    return `${pref.cameraDeviceId}|${pref.videoResolution}|${pref.videoFps}`;
  }
  function cameraConstraints(useSelectedDevice = true) {
    const mode = VIDEO_RESOLUTIONS[pref.videoResolution];
    return {
      audio: false,
      video: {
        ...(useSelectedDevice && pref.cameraDeviceId
          ? { deviceId: { exact: pref.cameraDeviceId } }
          : {}),
        width: { ideal: mode.width, max: mode.width },
        height: { ideal: mode.height, max: mode.height },
        frameRate: { ideal: pref.videoFps, max: pref.videoFps },
      },
    };
  }
  function stopCameraStream() {
    videoCapture.stream?.getTracks().forEach((track) => track.stop());
    videoCapture.stream = null;
    videoCapture.streamKey = "";
    const feed = $("#live-camera-feed");
    if (feed) feed.srcObject = null;
  }
  async function listCameraDevices() {
    if (!globalThis.navigator?.mediaDevices?.enumerateDevices) return [];
    try {
      videoCapture.devices = (await navigator.mediaDevices.enumerateDevices()).filter(
        (device) => device.kind === "videoinput",
      );
    } catch {
      videoCapture.devices = [];
    }
    refreshCameraSettingsUI();
    return videoCapture.devices;
  }
  function attachLiveCamera() {
    const feed = $("#live-camera-feed");
    if (!feed || !cameraStreamLive()) return;
    if (feed.srcObject !== videoCapture.stream) feed.srcObject = videoCapture.stream;
    const settings = videoCapture.stream.getVideoTracks()[0]?.getSettings?.() || {};
    if (settings.width && settings.height)
      feed.parentElement?.style.setProperty("--camera-aspect", `${settings.width} / ${settings.height}`);
    feed.play().catch(() => {});
  }
  async function ensureCameraReady() {
    if (!pref.videoRecording) return false;
    if (!videoSupported()) {
      videoCapture.error = "Video recording is not supported by this browser.";
      refreshCameraSettingsUI();
      return false;
    }
    if (cameraStreamLive() && videoCapture.streamKey === captureKey()) {
      attachLiveCamera();
      return true;
    }
    if (videoCapture.preparing) return videoCapture.preparing;
    videoCapture.error = "";
    refreshCameraSettingsUI(true);
    videoCapture.preparing = (async () => {
      stopCameraStream();
      let stream;
      try {
        stream = await navigator.mediaDevices.getUserMedia(cameraConstraints(true));
      } catch (error) {
        // A saved device can disappear between sessions. Fall back to the
        // system default while retaining the requested resolution and fps.
        if (pref.cameraDeviceId && ["NotFoundError", "OverconstrainedError"].includes(error?.name)) {
          pref.cameraDeviceId = "";
          savePref();
          stream = await navigator.mediaDevices.getUserMedia(cameraConstraints(false));
        } else throw error;
      }
      if (!pref.videoRecording) {
        stream.getTracks().forEach((track) => track.stop());
        return false;
      }
      videoCapture.stream = stream;
      const track = stream.getVideoTracks()[0],
        settings = track?.getSettings?.() || {};
      if (!pref.cameraDeviceId && settings.deviceId) {
        pref.cameraDeviceId = settings.deviceId;
        savePref();
      }
      videoCapture.streamKey = captureKey();
      track?.addEventListener?.("ended", () => {
        if (videoCapture.stream !== stream) return;
        videoCapture.error = "The selected camera disconnected.";
        discardVideoRecording();
        stopCameraStream();
        refreshCameraSettingsUI();
      });
      attachLiveCamera();
      await listCameraDevices();
      return true;
    })()
      .catch((error) => {
        stopCameraStream();
        videoCapture.error =
          error?.name === "NotAllowedError"
            ? "Camera access was denied. Allow it in the browser, then try again."
            : `Could not open the camera${error?.message ? `: ${error.message}` : "."}`;
        refreshCameraSettingsUI();
        return false;
      })
      .finally(() => {
        videoCapture.preparing = null;
        refreshCameraSettingsUI();
      });
    return videoCapture.preparing;
  }
  function cameraReadyForAttempt() {
    if (!pref.videoRecording) return true;
    if (cameraStreamLive() && videoSupported()) return true;
    ensureCameraReady();
    toast(
      videoCapture.error || "Camera is getting ready. Try again in a moment.",
      Boolean(videoCapture.error),
    );
    return false;
  }
  function preferredVideoType() {
    const supported = globalThis.MediaRecorder?.isTypeSupported?.bind(globalThis.MediaRecorder);
    if (!supported) return "";
    return [
      "video/webm;codecs=vp8",
      "video/webm",
      "video/mp4;codecs=avc1.42E01E",
      "video/mp4",
    ].find((type) => supported(type)) || "";
  }
  function startVideoRecording() {
    if (!pref.videoRecording || videoCapture.recorder?.state === "recording") return false;
    if (!cameraStreamLive()) return false;
    try {
      const mode = VIDEO_RESOLUTIONS[pref.videoResolution],
        type = preferredVideoType(),
        trackSettings = videoCapture.stream.getVideoTracks()[0]?.getSettings?.() || {},
        bits = Math.round(mode.bitrate * ((trackSettings.frameRate || pref.videoFps) >= 50 ? 1.35 : 1)),
        recorder = new MediaRecorder(videoCapture.stream, {
          ...(type ? { mimeType: type } : {}),
          videoBitsPerSecond: bits,
        }),
        session = {
          recorder,
          chunks: [],
          mimeType: recorder.mimeType || type || "video/webm",
          width: trackSettings.width || mode.width,
          height: trackSettings.height || mode.height,
          fps: trackSettings.frameRate || pref.videoFps,
          solve: null,
          discard: false,
        };
      videoCapture.recorder = recorder;
      videoCapture.session = session;
      videoCapture.startOnRelease = false;
      recorder.addEventListener("dataavailable", (event) => {
        if (event.data?.size) session.chunks.push(event.data);
      });
      recorder.addEventListener("error", () => {
        videoCapture.error = "The camera stopped recording unexpectedly.";
      });
      recorder.addEventListener("stop", () => finalizeVideoSession(session));
      recorder.start(1000);
      document.body.classList.add?.("recording-video");
      attachLiveCamera();
      refreshCameraSettingsUI();
      return true;
    } catch (error) {
      videoCapture.error = `Could not start recording${error?.message ? `: ${error.message}` : "."}`;
      refreshCameraSettingsUI();
      toast(videoCapture.error, true);
      return false;
    }
  }
  const VIDEO_TAIL_MS = 1000;
  // The threshold judges the solve, not the clip: a slow attempt is dropped and
  // still saved as a solve without video. DNFs are always kept — they are the
  // ones worth watching back.
  function overVideoThreshold(solve) {
    const limit = Number(pref.videoMaxSeconds) || 0;
    if (!limit || !solve || solve.penalty === "DNF") return false;
    return solve.rawMs > limit * 1000;
  }
  function stopVideoRecording(solve = null, discard = false) {
    videoCapture.startOnRelease = false;
    const recorder = videoCapture.recorder,
      session = videoCapture.session;
    document.body.classList.remove?.("recording-video");
    if (!recorder || !session) return;
    session.solve = solve;
    session.discard = discard || !solve || overVideoThreshold(solve);
    videoCapture.recorder = null;
    videoCapture.session = null;
    const stopNow = () => {
      try {
        if (recorder.state !== "inactive") recorder.stop();
        else finalizeVideoSession(session);
      } catch {
        session.discard = true;
        finalizeVideoSession(session);
      }
    };
    if (session.discard) stopNow();
    else setTimeout(stopNow, VIDEO_TAIL_MS);
    refreshCameraSettingsUI();
  }
  function discardVideoRecording() {
    stopVideoRecording(null, true);
  }
  function openVideoDb() {
    if (videoDbPromise) return videoDbPromise;
    videoDbPromise = new Promise((resolve, reject) => {
      if (!globalThis.indexedDB) {
        reject(new Error("Browser video storage is unavailable."));
        return;
      }
      const request = indexedDB.open("cubetracker.videos.v1", 1);
      request.onupgradeneeded = () => request.result.createObjectStore("videos");
      request.onsuccess = () => resolve(request.result);
      request.onerror = () => reject(request.error || new Error("Could not open video storage."));
    });
    return videoDbPromise;
  }
  async function browserVideoRequest(mode, id, blob) {
    const db = await openVideoDb();
    return new Promise((resolve, reject) => {
      const tx = db.transaction("videos", mode === "get" ? "readonly" : "readwrite"),
        store = tx.objectStore("videos"),
        request = mode === "put" ? store.put(blob, id) : mode === "delete" ? store.delete(id) : store.get(id);
      request.onerror = () => reject(request.error || new Error("Video storage failed."));
      if (mode === "get") request.onsuccess = () => resolve(request.result || null);
      else tx.oncomplete = () => resolve();
      tx.onerror = () => reject(tx.error || new Error("Video storage failed."));
    });
  }
  function enqueueVideoJob(id, work) {
    const previous = videoJobs.get(id) || Promise.resolve(),
      job = previous.catch(() => {}).then(work);
    videoJobs.set(id, job);
    job.then(
      () => { if (videoJobs.get(id) === job) videoJobs.delete(id); },
      () => { if (videoJobs.get(id) === job) videoJobs.delete(id); },
    );
    return job;
  }
  async function storeSolveVideo(id, blob) {
    if (server) {
      const response = await fetch(`/api/videos/${encodeURIComponent(id)}`, {
        method: "PUT",
        headers: { "Content-Type": blob.type || "video/webm" },
        body: blob,
      });
      const result = await response.json();
      if (!response.ok)
        throw new Error(
          response.status === 405
            ? "The local saver is still running an older QBo version. Close and reopen QBo, then record the solve again."
            : result.error || "Could not save the video.",
        );
      return result;
    }
    await browserVideoRequest("put", id, blob);
    globalThis.navigator?.storage?.persist?.().catch?.(() => {});
    return { size: blob.size, mimeType: blob.type || "video/webm" };
  }
  async function removeStoredVideo(id) {
    if (server) {
      const response = await fetch(`/api/videos/${encodeURIComponent(id)}`, { method: "DELETE" });
      if (!response.ok && response.status !== 404) throw new Error("Could not delete the video.");
      return;
    }
    await browserVideoRequest("delete", id);
  }
  function findSolveAnywhere(id) {
    for (const category of state.categories) {
      const solve = category.solves.find((item) => item.id === id);
      if (solve) return solve;
    }
    return null;
  }
  // A recording whose file is gone: drop the pointer so the solve simply reads
  // as a solve without video instead of one with a broken player.
  function forgetSolveVideo(id) {
    const solve = findSolveAnywhere(id);
    if (!solve?.video) return;
    delete solve.video;
    persist(true, true, putSolve(solve));
    for (const badge of document.querySelectorAll(`[data-solve="${CSS.escape(id)}"] .solve-video-badge`))
      badge.remove();
  }
  function finalizeVideoSession(session) {
    if (session._finalized) return;
    session._finalized = true;
    if (session.discard || !session.solve) return;
    const blob = new Blob(session.chunks, { type: session.mimeType });
    session.chunks.length = 0;
    if (!blob.size) return;
    const id = session.solve.id;
    enqueueVideoJob(id, async () => {
      try {
        const saved = await storeSolveVideo(id, blob),
          solve = findSolveAnywhere(id);
        if (!solve) {
          await removeStoredVideo(id);
          return;
        }
        solve.video = {
          mimeType: saved.mimeType || blob.type || "video/webm",
          size: saved.size || blob.size,
          width: session.width,
          height: session.height,
          fps: session.fps,
        };
        persist(true, true, putSolve(solve));
        refreshSolveVideoBadge(id);
        if (drawerId === id) mountSolveVideo(solve);
      } catch (error) {
        toast(error?.message || "The solve was saved, but its video could not be stored.", true);
      }
    });
  }
  function scheduleVideoDeletion(id) {
    clearTimeout(videoDeleteTimers.get(id));
    videoDeleteTimers.set(id, setTimeout(() => {
      videoDeleteTimers.delete(id);
      enqueueVideoJob(id, () => removeStoredVideo(id).catch(() => {}));
    }, 4000));
  }
  function cancelVideoDeletion(id) {
    clearTimeout(videoDeleteTimers.get(id));
    videoDeleteTimers.delete(id);
  }
  function disposeSolveVideoUrl() {
    exporting?.abort();
    if (!solveVideoUrl) return;
    URL.revokeObjectURL(solveVideoUrl);
    solveVideoUrl = "";
  }
  async function mountSolveVideo(solve) {
    const player = $("#solve-video");
    if (!player || !solve?.video) return;
    disposeSolveVideoUrl();
    try {
      if (server) {
        const head = await fetch(`/api/videos/${encodeURIComponent(solve.id)}`, { method: "HEAD" });
        if (head.status === 404) {
          forgetSolveVideo(solve.id);
          throw new Error("The video file is gone. This solve now counts as one without video.");
        }
        player.src = `/api/videos/${encodeURIComponent(solve.id)}`;
      } else {
        const blob = await browserVideoRequest("get", solve.id);
        if (!blob) {
          forgetSolveVideo(solve.id);
          throw new Error("The video file is gone. This solve now counts as one without video.");
        }
        if (!player.isConnected) throw new Error("This recording is unavailable.");
        solveVideoUrl = URL.createObjectURL(blob);
        player.src = solveVideoUrl;
      }
      const toggle = () => {
        if (player.paused) player.play().catch(() => {});
        else player.pause();
      };
      // Hold the left button to watch at half speed; a plain click still toggles.
      let holdTimer = 0,
        slowed = false;
      const stopSlow = () => {
        clearTimeout(holdTimer);
        holdTimer = 0;
        if (!slowed) return;
        player.playbackRate = 1;
        player.parentElement?.classList.remove("slow-motion");
      };
      player.addEventListener("pointerdown", (event) => {
        if (event.button !== 0) return;
        slowed = false;
        clearTimeout(holdTimer);
        holdTimer = setTimeout(() => {
          slowed = true;
          player.playbackRate = 0.5;
          player.parentElement?.classList.add("slow-motion");
          if (player.paused) player.play().catch(() => {});
        }, 250);
      });
      for (const type of ["pointerup", "pointercancel", "pointerleave"])
        player.addEventListener(type, stopSlow);
      player.addEventListener("click", (event) => {
        if (slowed) {
          slowed = false;
          event.preventDefault();
          return;
        }
        toggle();
      });
      player.addEventListener("keydown", (event) => {
        if (!["Enter", " "].includes(event.key)) return;
        event.preventDefault();
        toggle();
      });
      player.addEventListener("play", () => player.parentElement?.classList.remove("paused"));
      player.addEventListener("pause", () => player.parentElement?.classList.add("paused"));
      player.addEventListener("error", () => {
        const status = $(".solve-video-status", player.parentElement);
        if (status) status.textContent = "Video unavailable";
      });
      player.play().catch(() => player.parentElement?.classList.add("paused"));
    } catch (error) {
      const status = $(".solve-video-status", player.parentElement);
      if (status) status.textContent = error?.message || "Video unavailable";
    }
  }
  // The recording as a file, with its time and the logo in the picture (video-export.js), named after its solve:
  // "QBo 9.41 2026-12-30.mp4". There is no way to take it out of the app without them.
  let exporting = null;
  async function exportSolveVideo() {
    const solve = findSolveAnywhere(drawerId), player = $("#solve-video"), button = $(".solve-video-export");
    if (exporting) { exporting.abort(); return; }
    if (!solve?.video || !player?.src) return;
    const job = exporting = new AbortController(), time = fmt(C.value(solve)), day = solve.date ? ` ${new Date(solve.date).toLocaleDateString("sv-SE")}` : "";
    const tell = (part) => { button.style.setProperty("--done", part); button.title = button.ariaLabel = `Exporting, ${Math.round(part * 100)} %. Press to cancel.`; };
    button.classList.add("is-working"); tell(0);
    try {
      const { blob, extension } = await CTVideoExport.burn(player.src, { time, progress: tell, signal: job.signal });
      saveFile(`QBo ${time.replace(":", "m")}${day}.${extension}`, blob);
    } catch (error) {
      if (error.name !== "AbortError") toast(error?.message || "The video could not be exported.", true);
    } finally {
      exporting = null; button.classList.remove("is-working"); button.title = button.ariaLabel = "Export video";
    }
  }
  function refreshCameraSettingsUI(preparing = false) {
    const section = $(".camera-settings"),
      enabled = $("[data-control='video-recording']"),
      device = $("[data-control='camera-device']"),
      resolution = $("[data-control='video-resolution']"),
      fps = $("[data-control='video-fps']"),
      maxSeconds = $("[data-control='video-max-seconds']"),
      recordInspection = $("[data-control='video-record-inspection']"),
      status = $("#camera-status");
    if (!section) return;
    if (enabled) enabled.checked = pref.videoRecording;
    section.classList.toggle("enabled", pref.videoRecording);
    for (const field of [device, resolution, fps]) if (field) field.disabled = !pref.videoRecording || preparing;
    if (recordInspection) {
      recordInspection.checked = pref.videoRecordInspection;
      recordInspection.disabled = !pref.videoRecording;
    }
    if (maxSeconds) {
      maxSeconds.disabled = !pref.videoRecording;
      if (document.activeElement !== maxSeconds) maxSeconds.value = pref.videoMaxSeconds || "";
    }
    if (resolution) resolution.value = pref.videoResolution;
    if (fps) fps.value = String(pref.videoFps);
    if (device) {
      const devices = videoCapture.devices,
        selectedPresent = devices.some((item) => item.deviceId === pref.cameraDeviceId);
      device.innerHTML = devices.length
        ? devices.map((item, index) => `<option value="${esc(item.deviceId)}"${item.deviceId === pref.cameraDeviceId ? " selected" : ""}>${esc(item.label || `Camera ${index + 1}`)}</option>`).join("")
        : `<option value="">${pref.videoRecording ? "Detecting cameras…" : "Enable recording first"}</option>`;
      if (!selectedPresent && pref.cameraDeviceId)
        device.insertAdjacentHTML("afterbegin", `<option value="${esc(pref.cameraDeviceId)}" selected>Selected camera</option>`);
    }
    if (!status) return;
    status.classList.toggle("error", Boolean(videoCapture.error));
    if (!videoSupported()) status.textContent = "This browser cannot record video.";
    else if (!pref.videoRecording) status.textContent = "Camera stays off until recording is enabled.";
    else if (preparing || videoCapture.preparing) status.textContent = "Opening camera…";
    else if (videoCapture.error) status.textContent = videoCapture.error;
    else if (cameraStreamLive()) {
      const actual = videoCapture.stream.getVideoTracks()[0]?.getSettings?.() || {};
      status.textContent = `${actual.width || "—"}×${actual.height || "—"} · ${Math.round(actual.frameRate || pref.videoFps)} fps · ready`;
    } else status.textContent = "Camera is not ready.";
  }

  // Timing uses a monotonic clock. Pointer and keyboard share one state machine.
  function timerBusy() {
    return ["holding", "ready", "running", "inspection"].includes(timer.phase);
  }
  function setTimerPhase(phase) {
    const previous = timer.phase;
    timer.phase = phase;
    if (phase === "stopped")
      timer.restartAt = performance.now() + TIMER_RESTART_COOLDOWN_MS;
    if (phase === "inspection" || phase === "running") clearToasts();
    if (phase === "inspection" && !["inspection", "holding", "ready"].includes(previous))
      effects()?.start("inspection", { since: timer.inspectStart, voice: pref.inspectionVoice });
    else if (phase === "inspection" && motion?.mode !== "inspection")
      effects()?.start("inspection", { since: timer.inspectStart, voice: pref.inspectionVoice });
    else if (phase === "running") effects()?.start("start");
    else if (phase === "idle" || (phase === "holding" && previous === "stopped")) motion?.clear();
    $(".timer-card")?.setAttribute("data-state", phase);
    document.body.classList.toggle("timing", phase === "running");
    document.body.classList.toggle(
      "solving",
      ["inspection", "ready", "running"].includes(phase) ||
        (phase === "holding" && timer.priorPhase === "inspection"),
    );
    const label = $("#timer-state");
    if (label)
      label.textContent =
        {
          idle: "READY",
          holding: "HOLD",
          ready: "RELEASE",
          running: "",
          inspection: "INSPECTION",
          stopped: "SAVED",
        }[phase] || "";
  }
  function beginHold() {
    if (!["timer", "training"].includes(view) || virtualTimer() || manualMode() || $("#dialog").open) return;
    const drilling = view === "training";
    if (!drilling && scramblePending) {
      toast("Preparing scramble…");
      return;
    }
    if (timer.phase === "running") {
      finishSolve();
      timer.blockedRelease = true;
      return;
    }
    if (timer.phase === "stopped" && performance.now() < timer.restartAt) return;
    if (timer.phase === "holding" || timer.phase === "ready") return;
    if (!drilling && (!active() || demo)) {
      openCategory("Create a category to start recording.");
      return;
    }
    if (!drilling && !cameraReadyForAttempt()) return;
    dropShortSolve();
    if (["idle", "stopped"].includes(timer.phase)) {
      if (!drilling) recordProfile();
      motion?.clear();
    }
    // Inspection is never used while drilling: the scramble already names the
    // case, so there is nothing to inspect.
    if (!drilling && pref.inspection && (timer.phase === "idle" || timer.phase === "stopped")) {
      // With "Record inspection" off the clip begins with the solve itself,
      // not with the inspection countdown.
      if (pref.videoRecordInspection) startVideoRecording();
      timer.inspectStart = performance.now();
      timer.penalty = "";
      setTimerPhase("inspection");
      inspectionTick();
      return;
    }
    timer.priorPhase = timer.phase;
    if (pref.pressToStart) {
      // One press starts the attempt; the next key press stops it.
      setTimerPhase("ready");
      releaseHold();
      timer.blockedRelease = true;
      if (!drilling && pref.videoRecording && (!pref.inspection || !pref.videoRecordInspection))
        videoCapture.startOnRelease = true;
      return;
    }
    if (!drilling && (!pref.inspection || !pref.videoRecordInspection))
      startVideoRecording();
    setTimerPhase("holding");
    timer.hold = setTimeout(() => setTimerPhase("ready"), 350);
  }
  function releaseHold() {
    if (timer.blockedRelease) {
      timer.blockedRelease = false;
      if (videoCapture.startOnRelease) startVideoRecording();
      return;
    }
    clearTimeout(timer.hold);
    if (timer.phase === "holding") {
      if (timer.priorPhase !== "inspection" || !pref.videoRecordInspection)
        discardVideoRecording();
      setTimerPhase(timer.priorPhase === "inspection" ? "inspection" : "idle");
      return;
    }
    if (timer.phase !== "ready") return;
    if (view !== "training" && pref.inspection && timer.priorPhase !== "inspection") {
      timer.inspectStart = performance.now();
      timer.penalty = "";
      setTimerPhase("inspection");
      inspectionTick();
      return;
    }
    if (timer.priorPhase === "inspection") {
      const seconds = (performance.now() - timer.inspectStart) / 1000;
      timer.penalty = seconds >= 17 ? "DNF" : seconds >= 15 ? "+2" : "";
    } else timer.penalty = "";
    timer.start = performance.now();
    cancelAnimationFrame(timer.raf);
    setTimerPhase("running");
    if ($("#timer-result")) $("#timer-result").innerHTML = "";
    if ($("#timer-instruction"))
      $("#timer-instruction").textContent = "Any key to stop";
    tick();
  }
  // Shown in place of the running time when "Hide time" is on.
  const HIDDEN_TIME = "···";
  function tick() {
    if (timer.phase !== "running") return;
    timer.elapsed = performance.now() - timer.start;
    $("#timer-digits").textContent = pref.hideTimeWhileSolving ? HIDDEN_TIME : fmt(timer.elapsed / 1000);
    timer.raf = requestAnimationFrame(tick);
  }
  function inspectionTick() {
    if (
      !["inspection", "holding", "ready"].includes(timer.phase) ||
      (timer.phase !== "inspection" && timer.priorPhase !== "inspection")
    )
      return;
    const seconds = (performance.now() - timer.inspectStart) / 1000;
    if (seconds >= 17) {
      inspectionDNF();
      return;
    }
    $("#timer-digits").textContent =
      seconds >= 15 ? "+2" : String(Math.ceil(15 - seconds));
    if ($("#timer-instruction"))
      $("#timer-instruction").textContent = "Hold space, release to start";
    timer.raf = requestAnimationFrame(inspectionTick);
  }
  // Inspection past 17 seconds is a DNF: record it and be ready for the next
  // attempt, rather than leaving the timer waiting for a key.
  function inspectionDNF() {
    if (V.isVirtual(active())) return;
    const before = recordProfile();
    cancelAnimationFrame(timer.raf);
    clearTimeout(timer.hold);
    timer.blockedRelease = false;
    timer.penalty = "";
    const s = {
      id: uid(),
      rawMs: 0,
      penalty: "DNF",
      scramble: currentScramble,
      invalidScramble: scrambleInvalid(),
      source: "physical",
      date: new Date().toISOString(),
      note: "",
    };
    stopVideoRecording(s);
    active().solves.push(s);
    const after = before && typeof CTEffects !== "undefined"
      ? CTEffects.appendProfile(before, solves(), s)
      : null;
    if (after) recordCache = { data: solves(), length: solves().length, value: after };
    latestId = s.id;
    setTimerPhase("stopped");
    persist(true, true, putSolve(s, active()));
    takeScramble();
    refreshTimerAfterRecord(s);
    effects()?.start("expiry");
    if (before && typeof CTEffects !== "undefined") {
      const event = achieved(before, after || recordProfile());
      if (event.rusty) effects()?.celebrate(event);
    }
    toast("Inspection ran out. Saved as DNF.");
  }
  // What the last solve earned, measured against what its cube allows.
  const achieved = (before, after) => ({ ...CTEffects.achievements(before, solves(), after), fastest: C.PUZZLES[activePuzzle()].fastest });
  function finishSolve() {
    if (timer.phase !== "running") return;
    if (view === "training") {
      finishTrainingAttempt();
      return;
    }
    if (V.isVirtual(active())) return;
    const rawMs = Math.floor((performance.now() - timer.start) / 10) * 10;
    cancelAnimationFrame(timer.raf);
    if (typeof CTEffects !== "undefined" && rawMs < accidentLimit()) holdShortSolve(rawMs);
    else commitPhysicalSolve(rawMs, timer.penalty, true);
  }
  // A stop this early is nearly always a slipped finger, and one such time would become the
  // personal best. It is measured against the category, so a real 2-second 2x2 is never asked about.
  function accidentLimit() {
    const mean = solves().length >= 5 ? C.stats(solves().slice(-100)).mean : null;
    return Number.isFinite(mean) && mean > 0 ? Math.min(2500, mean * 350) : 1000;
  }
  // Nothing is saved and the scramble is kept until you say so; starting again discards it.
  function holdShortSolve(rawMs) {
    timer.pending = { rawMs, penalty: timer.penalty };
    if (videoCapture.recorder?.state === "recording") videoCapture.recorder.pause();
    setTimerPhase("stopped");
    $("#timer-digits").textContent = fmt(rawMs / 1000);
    $("#timer-result").innerHTML = '<span class="short-solve" role="status">Not saved. Was that a real solve?</span><button class="btn btn-quiet" data-action="drop-short">Discard</button><button class="btn btn-quiet" data-action="keep-short">Keep</button>';
    effects()?.celebrate({ ...CTEffects.demoEvent("accident"), time: rawMs / 1000 });   // the joke card
  }
  function keepShortSolve() {
    const { rawMs, penalty } = timer.pending;
    timer.pending = null;
    commitPhysicalSolve(rawMs, penalty, true);
  }
  function dropShortSolve() {
    if (!timer.pending) return false;
    timer.pending = null;
    motion?.clear();
    discardVideoRecording();
    if (timer.phase === "stopped") setTimerPhase("idle");
    if ($("#timer-digits")) $("#timer-digits").textContent = "0.00";
    if ($("#timer-result")) $("#timer-result").innerHTML = "";
    return true;
  }
  // Saves one physical attempt; timed is false when the time was typed in.
  function commitPhysicalSolve(rawMs, penalty, timed) {
    const before = recordProfile();
    const s = {
      id: uid(),
      rawMs,
      penalty,
      scramble: currentScramble,
      invalidScramble: scrambleInvalid(),
      source: "physical",
      date: new Date().toISOString(),
      note: "",
    };
    if (timed) stopVideoRecording(s);
    active().solves.push(s);
    const after = before && typeof CTEffects !== "undefined"
      ? CTEffects.appendProfile(before, solves(), s)
      : null;
    if (after) recordCache = { data: solves(), length: solves().length, value: after };
    latestId = s.id;
    setTimerPhase("stopped");
    persist(true, true, putSolve(s, active()));
    takeScramble();
    refreshTimerAfterRecord(s);
    if (before && typeof CTEffects !== "undefined") {
      const event = achieved(before, after || recordProfile());
      effects()?.celebrate(event);
    } else effects()?.start("stop");
  }
  function cancelTimer() {
    motion?.clear();
    clearTimeout(timer.hold);
    cancelAnimationFrame(timer.raf);
    timer.blockedRelease = false;
    discardVideoRecording();
    setTimerPhase("idle");
    if (view === "timer" || view === "training") render();
  }
  /* Holds or stops with a finger or a mouse: the effect of the stop begins where it landed. */
  function pressTimer({ clientX: x, clientY: y }) {
    const fx = effects();
    if (fx) fx.touch = { x, y };
    beginHold();
    if (fx) fx.touch = null;
  }
  /* While the clock runs the whole page stops it, as any key does. */
  document.addEventListener("pointerdown", (e) => {
    if (e.button !== 0 || timer.phase !== "running" || virtualTimer() || !["timer", "training"].includes(view) || e.target.closest?.("#timer-surface, dialog")) return;
    e.preventDefault();
    e.stopPropagation();
    timer.pointerActive = true;
    pressTimer(e);
  }, true);
  function bindTimerSurface() {
    const el = $("#timer-surface");
    el.addEventListener("pointerdown", (e) => {
      if (e.button !== 0) return;
      if (e.pointerType === "mouse" && !pref.mouseClickStart && timer.phase !== "running") return;
      e.preventDefault();
      el.setPointerCapture(e.pointerId);
      timer.pointerActive = true;
      pressTimer(e);
    });
    el.addEventListener("pointercancel", () => {
      timer.pointerActive = false;
      timer.blockedRelease = false;
      if (["holding", "ready"].includes(timer.phase)) {
        clearTimeout(timer.hold);
        if (timer.priorPhase !== "inspection" || !pref.videoRecordInspection)
        discardVideoRecording();
        setTimerPhase(
          timer.priorPhase === "inspection" ? "inspection" : "idle",
        );
      }
    });
    el.addEventListener("click", (e) => e.preventDefault());
  }
  function editable(el) {
    return el?.closest('input,textarea,select,[contenteditable="true"]');
  }
  document.addEventListener("keydown", (e) => {
    if ($("#dialog").open || (timer.phase !== "running" && editable(e.target)))
      return;
    if (virtualTimer()) {
      if (view === "training" && e.key === "Escape" && !e.repeat && !editable(e.target)) endRound();
      return;
    }
    if (manualMode() && !editable(e.target) && manualKey(e)) return;
    if (e.key === "Escape" && $(".activity-popover:not([hidden])")) {
      closeActivityPopover();
      return;
    }
    if (e.key === "Escape" && dropShortSolve()) return;
    if (e.key === "Escape" && motion?.showing) {   // a reward card is up: Esc closes it first
      e.preventDefault();
      motion.dismissAnnouncement();
      return;
    }
    if (view === "effects") {
      if (e.key === "Escape") { e.preventDefault(); navigate("timer"); }
      return;
    }
    if (view === "lighting" && e.key === "Escape") {
      e.preventDefault();
      if ($(".studio-confirm:not([hidden])")) toggleStudioConfirmation(false);
      else exitLightingStudio();
      return;
    }
    const rankLink = e.target.closest?.(".rank-card.is-link");
    if (rankLink && (e.key === "Enter" || e.code === "Space")) {
      e.preventDefault();
      ranks();
      return;
    }
    const solveRow = e.target.closest?.("tr[data-solve]");
    if (
      solveRow &&
      (e.key === "Enter" || e.code === "Space") &&
      !timerBusy()
    ) {
      e.preventDefault();
      openSolve(solveRow.dataset.solve);
      return;
    }
    if (
      e.key === "Enter" &&
      ["timer", "training"].includes(view) &&
      e.target.id === "timer-surface" &&
      timer.phase !== "running" &&
      !e.repeat
    ) {
      e.preventDefault();
      beginHold();
      if (timer.phase === "holding") {
        clearTimeout(timer.hold);
        setTimerPhase("ready");
        releaseHold();
      }
      return;
    }
    if (
      timer.phase === "running" &&
      !e.repeat &&
      !["Shift", "Control", "Alt", "Meta", "Tab"].includes(e.key)
    ) {
      e.preventDefault();
      if (e.key === "Escape") {
        cancelTimer();
        toast("Solve cancelled.");
      } else {
        finishSolve();
        timer.blockedRelease = true;
      }
      return;
    }
    if (
      e.code === "Space" &&
      ["timer", "training"].includes(view) &&
      !e.target.closest("button:not(.timer-surface)")
    ) {
      e.preventDefault();
      if (!e.repeat) beginHold();
      return;
    }
    if (e.code === "Space" && ["timer", "training"].includes(view) && e.target === document.body) {
      e.preventDefault();
      if (!e.repeat) beginHold();
      return;
    }
    if (e.key === "Escape" && timerBusy()) {
      cancelTimer();
      return;
    }
    if (e.key === "Escape" && view === "training") {
      endRound();
      return;
    }
    if (!timerBusy() && !e.ctrlKey && !e.metaKey && !e.altKey) {
      if (e.key.toLowerCase() === "t") {
        e.preventDefault();
        navigate("timer");
      } else if (e.key.toLowerCase() === "n" && view === "timer") {
        newScramble();
      } else if (e.key === "?") {
        help();
      }
    }
  });
  document.addEventListener("pointerup", () => {
    if (timer.pointerActive) {
      timer.pointerActive = false;
      releaseHold();
    }
  });
  document.addEventListener("keyup", (e) => {
    if (e.code === "Space") {
      if (
        timer.phase === "holding" ||
        timer.phase === "ready" ||
        timer.blockedRelease
      ) {
        e.preventDefault();
        releaseHold();
      }
    } else if (timer.blockedRelease) releaseHold();
  });
  window.addEventListener("blur", () => {
    if (timer.phase === "holding" || timer.phase === "ready") {
      clearTimeout(timer.hold);
      if (timer.priorPhase !== "inspection" || !pref.videoRecordInspection)
        discardVideoRecording();
      setTimerPhase(timer.priorPhase === "inspection" ? "inspection" : "idle");
    }
  });
  document.addEventListener("visibilitychange", () => {
    if (
      document.hidden &&
      (timer.phase === "holding" || timer.phase === "ready")
    ) {
      clearTimeout(timer.hold);
      if (timer.priorPhase !== "inspection" || !pref.videoRecordInspection)
        discardVideoRecording();
      setTimerPhase(timer.priorPhase === "inspection" ? "inspection" : "idle");
    }
  });
  window.addEventListener("beforeunload", (e) => {
    if (dirty || timerBusy()) {
      e.preventDefault();
      e.returnValue = "";
    }
  });
  let resizeTimer;
  window.addEventListener("resize", () => {
    clearTimeout(resizeTimer);
    // Layouts, charts and cubes follow their own boxes. Only the number of months in Activity
    // depends on the window, so nothing typed or selected on a page is ever thrown away.
    resizeTimer = setTimeout(() => {
      const panel = $(".activity-panel");
      if (panel && Number(panel.dataset.months) !== activityMonths()) panel.outerHTML = activity(solves());
    }, 180);
  });
  // The random-move fallback produces a valid scramble text but not a random
  // state, so solves made with it can never count as valid records.
  function scrambleInvalid() {
    return scrambleSource === "practice";
  }
  function scrambleWarning(className = "") {
    if (scramblePending || !scrambleInvalid()) return "";
    return `<p class="scramble-warning${className ? ` ${className}` : ""}" role="status">${icon("warning")}<span>Random-state generator unavailable. This scramble is not valid for records and the solve will be saved flagged.</span></p>`;
  }
  // A blindfolded category adds a random orientation to the scramble; leaving it takes it off again.
  const activePuzzle = () => (V.isVirtual(active()) || !Object.hasOwn(C.PUZZLES, active()?.puzzle) ? "3x3" : active().puzzle);
  const withoutTurns = (scramble) => scramble.split(" ").filter((move) => !/^[RFU]w/.test(move)).join(" ");
  let fitted = null;   // the scramble as it was left, so it is only decided once
  function fitScramble() {
    if (activePuzzle() !== currentPuzzle) {
      // Another cube: the scramble on the page was not used, so it waits for the next time.
      if (currentScramble && scrambleSource === "random-state") queueOf(currentPuzzle).unshift(currentPuzzle === "3x3" ? withoutTurns(currentScramble) : currentScramble);
      takeScramble();
      return;
    }
    if (currentPuzzle !== "3x3") return;
    const blind = C.isBlindfolded(active()?.name) && !V.isVirtual(active());
    if (!currentScramble || (fitted?.scramble === currentScramble && fitted.blind === blind)) return;
    const plain = withoutTurns(currentScramble);
    currentScramble = blind ? [plain, C.orientationTurns()].filter(Boolean).join(" ") : plain;
    fitted = { scramble: currentScramble, blind };
  }
  // Scrambles ready to use, and how many are being made, for each kind of cube.
  const scrambleQueues = {}, scramblesAsked = {}, queueOf = (puzzle) => (scrambleQueues[puzzle] ||= []);
  // The kinds slow to start leave some for the next session, each under its own key.
  const RESERVES = { "3x3": "cubetracker.scrambles.v1", "4x4": "cubetracker.scrambles.4x4" }, RESERVE_SIZE = 3, QUEUE_SIZE = 2;
  // The 4x4 takes about a second each: it works apart, so nothing else waits for it.
  let bigWorker = null, listenTo = null;
  function workerFor(puzzle) {
    if (puzzle !== "4x4") return scrambleWorker;
    if (!bigWorker) listenTo(bigWorker = new Worker("assets/scramble-worker.js"));
    return bigWorker;
  }
  function askScrambles(puzzle, wanted) {
    for (let have = queueOf(puzzle).length + (scramblesAsked[puzzle] || 0); have < wanted; have++) {
      scramblesAsked[puzzle] = (scramblesAsked[puzzle] || 0) + 1;
      workerFor(puzzle).postMessage({ puzzle });
    }
  }
  const randomTurnScramble = () => (currentPuzzle === "3x3" ? C.scramble() : C.randomTurns(C.sizeOf(currentPuzzle)));
  function takeScramble() {
    currentPuzzle = activePuzzle();
    scramblePending = false;
    if (scrambleWorker) {
      currentScramble = queueOf(currentPuzzle).shift() || "";
      scramblePending = !currentScramble;
      if (currentScramble) scrambleSource = "random-state";
      askScrambles(currentPuzzle, QUEUE_SIZE + (scramblePending ? 1 : 0));
    } else {
      currentScramble = randomTurnScramble();
      scrambleSource = "practice";
    }
    fitScramble();
  }
  // The random-state generator needs a couple of seconds to start. Each session leaves a few
  // verified scrambles behind for the next one, which takes them all, so none is used twice.
  let scrambleReserves = {};
  function keepReserve(puzzle, unused = []) {
    const left = [...(scrambleReserves[puzzle] || []), ...unused].slice(0, RESERVE_SIZE);
    if (left.length) try { localStorage.setItem(RESERVES[puzzle], JSON.stringify(left)); } catch {}
  }
  // Scrambles still waiting when the page closes were never shown, so they are good for next time.
  window.addEventListener("pagehide", () => scrambleWorker && Object.keys(RESERVES).forEach((puzzle) => keepReserve(puzzle, queueOf(puzzle))));
  function takeReserve(puzzle) {
    try {
      const saved = JSON.parse(localStorage.getItem(RESERVES[puzzle]) || "[]");
      localStorage.removeItem(RESERVES[puzzle]);
      return Array.isArray(saved) ? saved.filter((alg) => { try { return typeof alg === "string" && C.tokens(alg).length > 0; } catch { return false; } }) : [];
    } catch {
      return [];
    }
  }
  function startScrambler() {
    if (!location.protocol.startsWith("http") || typeof Worker === "undefined")
      return;
    try {
      scrambleWorker = new Worker("assets/scramble-worker.js");
      for (const puzzle in RESERVES) queueOf(puzzle).push(...takeReserve(puzzle));
      scrambleReserves = {};
      currentScramble = queueOf("3x3").shift() || "";
      scramblePending = !currentScramble;
      if (currentScramble) scrambleSource = "random-state";
      const fallback = () => {
        scrambleWorker?.terminate();
        bigWorker?.terminate();
        scrambleWorker = bigWorker = null;
        for (const puzzle in scrambleQueues) scrambleQueues[puzzle] = [];
        if (scramblePending) {
          scramblePending = false;
          currentScramble = randomTurnScramble();
          scrambleSource = "practice";
          if (!virtualTimer()) render(true);
        }
        toast(
          "Using random-move practice scrambles. The random-state generator is unavailable.",
          true,
        );
      };
      const receive = (e) => {
        if (e.data.error) {
          fallback();
          return;
        }
        const { puzzle } = e.data, queue = queueOf(puzzle);
        scramblesAsked[puzzle]--;
        if (scramblePending && puzzle === currentPuzzle) {
          currentScramble = e.data.algorithm;
          scrambleSource = "random-state";
          scramblePending = false;
          fitScramble();
          showScramble();
        } else if (queue.length < QUEUE_SIZE) queue.push(e.data.algorithm);
        else if (RESERVES[puzzle] && (scrambleReserves[puzzle] ||= []).length < RESERVE_SIZE) {
          scrambleReserves[puzzle].push(e.data.algorithm);
          keepReserve(puzzle);
        }
      };
      listenTo = (worker) => { worker.onerror = fallback; worker.onmessage = receive; };
      listenTo(scrambleWorker);
      // One to show, the queue, and the reserve for next time.
      askScrambles("3x3", 1 + QUEUE_SIZE + RESERVE_SIZE);
    } catch {
      scrambleWorker = null;
      scramblePending = false;
      currentScramble = C.scramble();
    }
  }
  // A scramble that was still being prepared has arrived: put it on whatever is waiting for it.
  function showScramble() {
    if (!$("#cube-mount") && !$(".focus-scramble, .scramble-mini")) return;
    if (!virtualTimer()) render(true);
  }
  function newScramble() {
    if (timerBusy() || scrambleRefreshing) return;
    scrambleRefreshing = true;
    const oldScene = view === "timer" ? scene : null;
    const replace = () => {
      if (scene !== oldScene || view !== "timer") {
        scrambleRefreshing = false;
        return;
      }
      takeScramble();
      render();
      scrambleRefreshing = false;
      $("#timer-surface")?.focus({ preventScroll: true });
    };
    if (oldScene?.stage) oldScene.exit().then(replace);
    else replace();
  }
  function penalty(id, value) {
    const s = solves().find((x) => x.id === id);
    if (!s) return;
    s.penalty = value;
    recordCache = null;
    motion?.clear();
    if (!demo) persist(false, false, putSolve(s, active()));
    const inDrawer = drawerId;
    const inAverage = averageDrawer;
    keepPanel = true;
    refreshView();
    if (inAverage) openAverage(inAverage.n, id);
    else if (inDrawer) openSolve(id);
  }
  function deleteSolve(id) {
    recordCache = null;
    motion?.clear();
    const cat = active(),
      idx = cat.solves.findIndex((x) => x.id === id);
    if (idx < 0) return;
    const wasLatest = latestId === id;
    const [s] = cat.solves.splice(idx, 1);
    scheduleVideoDeletion(s.id);
    if (wasLatest) latestId = null;
    if (!demo) persist(false, true, dropSolve(s.id, cat));
    closeDialog();
    keepPanel = true;
    if (view === "timer" && $(".timer-card")) {
      const last = solves().find((item) => item.id === latestId);
      $("#timer-digits").textContent = last ? fmt(C.value(last)) : "0.00";
      $("#timer-result").innerHTML = last ? resultControls(last) : "";
      schedulePanelRefresh();
    } else refreshView();
    toast("Solve removed.", false, {
      label: "Undo",
      run: () => {
        cancelVideoDeletion(s.id);
        cat.solves.splice(Math.min(idx, cat.solves.length), 0, s);
        if (wasLatest) latestId = s.id;
        if (!demo) persist(false, true, putSolve(s, cat, Math.min(idx, cat.solves.length - 1)));
        keepPanel = true;
        if (view === "timer" && $(".timer-card")) {
          const restored = solves().find((item) => item.id === latestId);
          $("#timer-digits").textContent = restored ? fmt(C.value(restored)) : "0.00";
          $("#timer-result").innerHTML = restored ? resultControls(restored) : "";
          schedulePanelRefresh();
        } else refreshView();
      },
    });
  }

  function requestDeleteSolve(id) {
    const solve = solves().find((item) => item.id === id);
    if (!solve) return;
    if (C.value(solve) < 2) {
      deleteSolve(id);
      return;
    }
    const number = solves().indexOf(solve) + 1;
    const time = `${fmt(C.value(solve))}${solve.penalty === "+2" ? "+" : ""}`;
    showDialog(
      `Delete solve #${number}?`,
      `<div class="delete-confirm-time">${esc(time)}</div><div class="dialog-actions"><button class="btn btn-quiet" data-action="close-dialog">NO</button><button class="btn btn-danger" data-action="confirm-delete-solve" data-id="${esc(id)}">Yes</button></div>`,
      "delete-dialog",
    );
  }

  // The renderer module, once loaded. Held here so the scene lifecycle can
  // park and discard slots without repeating the dynamic import, and so the
  // idle warm-up below has somewhere to put it.
  let cubeStudio = null;
  let cubeWarming = 0;
  // Whether this build carries emblems at all is decided in marks.js, the switch for a release.
  const LOGOS_AVAILABLE = typeof CT_MARKS !== "undefined" && CT_MARKS.available;
  // Settings every cube on screen shares, parked ones included.
  function applyCubeSwitches(studio) {
    studio.setFloorShadow(pref.cubeFloorShadow);
    studio.setLogos(LOGOS_AVAILABLE && pref.cubeLogos);
  }
  // The models one step away in the Appearance carousel: the only ones worth building early.
  function neighbourModels(model) {
    const models = Object.keys(CUBE_MODELS), at = models.indexOf(model);
    return [models[(at + 1) % models.length], models[(at + models.length - 1) % models.length]].filter((m) => m !== "standard" && m !== model);
  }
  // Prepare the chosen cube while the browser is idle: the renderer module, its textures, the
  // environment photograph and the geometry. Without this the first cube pays for all of it
  // while it is trying to animate. It waits out a timer attempt rather than competing with it.
  function warmOverview() {
    recordProfile();
    solves().forEach(solveDay);
  }
  function warmCubeStudio() {
    if (cubeWarming) return;
    const run = () => {
      cubeWarming = 0;
      if (timerBusy()) {
        cubeWarming = setTimeout(run, 2000);
        return;
      }
      (cubeStudio ? Promise.resolve(cubeStudio) : import("./cube-realistic.js")).then(studio => {
        cubeStudio = studio;
        applyCubeSwitches(studio);
        warmOverview();
        const finish = finishFor(C.sizeOf(currentPuzzle));
        if (finish !== "standard") return studio.warmModel(finish, pref.cubeQuality, pref.cubeEnvironment, pref.cubeWear);
      }).catch(() => {});
    };
    if (typeof requestIdleCallback === "function") cubeWarming = requestIdleCallback(run, { timeout: 1500 });
    else cubeWarming = setTimeout(run, 200);
  }

  let dialogCloseTimer = 0,
    cubeApplyTimer = 0;
  let keepScenes = false;
  function showDialog(title, body, cls = "") {
    playCtl?.closeSettings();
    motion?.clear();
    disposeSolveVideoUrl();
    averageDrawer = null;
    clearTimeout(dialogCloseTimer);
    clearTimeout(cubeApplyTimer);
    drawerScene?.destroy();
    appearanceScene?.destroy();
    lightingScene?.destroy();
    // These mounts are rebuilt with the dialog body, so their renderers have no
    // stage to come back to. Park would leak a context per dialog open.
    cubeStudio?.discardCube("drawer-cube");
    cubeStudio?.discardCube("case-cube");
    cubeStudio?.discardCube("appearance-cube");
    cubeStudio?.discardCube("cube-lighting-studio");
    appearanceScene = null;
    lightingScene = null;
    drawerScene = null;
    drawerId = null;
    $("#dialog").className = cls;
    $("#dialog-content").innerHTML =
      `<div class="dialog-head"><h2 id="dialog-title">${title}</h2><button class="icon-btn" data-action="close-dialog" aria-label="Close dialog">${icon("close")}</button></div><div class="dialog-body">${body}</div>`;
    const beside = view === "solves" && cls.startsWith("solve-detail") && innerWidth > 1100, dialog = $("#dialog");
    if (dialog.open && dialog.classList.contains("docked") !== beside && document.body.classList.contains("beside") !== beside) { keepScenes = true; dialog.close(); }
    document.body.classList.toggle("beside", beside);
    if (beside) dialog.classList.add("docked");
    if (!dialog.open) beside ? dialog.show() : dialog.showModal();
    // showModal focuses the first control, which is the close button; hand focus to
    // the dialog itself so it isn't ringed on every open. Fields with autofocus keep it.
    if (document.activeElement === $(".dialog-head .icon-btn", $("#dialog"))) $("#dialog").focus({ preventScroll: true });
  }
  function closeDialog(immediate = false) {
    const dialog = $("#dialog");
    if (!dialog.open || dialog.classList.contains("closing")) return;
    if (immediate || reduced) {
      dialog.close();
      return;
    }
    dialog.classList.add("closing");
    dialogCloseTimer = setTimeout(() => {
      if (dialog.open) dialog.close();
    }, 190);
  }
  document.addEventListener("keydown", (e) => { if (e.key === "Escape" && document.body.classList.contains("beside") && !window.Dropdown?.closeOpen()) closeDialog(); });
  $("#dialog").addEventListener("close", () => {
    if (keepScenes) { keepScenes = false; return; }   // one dialog took the place of another
    document.body.classList.remove("beside");
    $$(".lib-row.is-open").forEach((row) => row.classList.remove("is-open"));
    const wasAppearance = $("#dialog").classList.contains("appearance-dialog"),
      closingAppearanceScene = wasAppearance ? appearanceScene : null;
    if (wasAppearance) appearanceLoadToken++;
    averageDrawer = null;
    caseDrawer = null;
    disposeSolveVideoUrl();
    clearTimeout(dialogCloseTimer);
    clearTimeout(cubeApplyTimer);
    $("#dialog").classList.remove("closing");
    Rank.unmount($("#dialog"));
    drawerScene?.destroy();
    closingAppearanceScene?.destroy();
    if (!wasAppearance) appearanceScene?.destroy();
    if (view !== "lighting") lightingScene?.destroy();
    cubeStudio?.discardCube("drawer-cube");
    cubeStudio?.discardCube("case-cube");
    const appearanceCleanup = wasAppearance
      ? new Promise(resolve => requestAnimationFrame(() => {
          cubeStudio?.discardCube("appearance-cube");
          resolve();
        }))
      : (cubeStudio?.discardCube("appearance-cube"), Promise.resolve());
    if (view !== "lighting") cubeStudio?.discardCube("cube-lighting-studio");
    appearanceScene = null;
    if (view !== "lighting") {
      lightingScene = null;
      lightingState = null;
    }
    drawerScene = null;
    drawerId = null;
    restoreMainCubeAfterAppearance(appearanceCleanup);
    if (view === "timer") $("#timer-surface")?.focus({ preventScroll: true });
    if (view === "solves") libraryCtl?.refresh();   // a note or penalty may have changed in the dialog
  });
  $("#dialog").addEventListener("cancel", (e) => {
    e.preventDefault();
    if ($(".studio-confirm:not([hidden])")) {
      toggleStudioConfirmation(false);
      return;
    }
    if (window.FloatingPopover?.closeOpen()) return;
    if (window.Dropdown?.closeOpen()) return;
    closeDialog();
  });
  $("#dialog").addEventListener("click", (e) => {
    if (e.target !== e.currentTarget) return;
    const box = e.currentTarget.getBoundingClientRect();
    if (
      e.clientX < box.left ||
      e.clientX > box.right ||
      e.clientY < box.top ||
      e.clientY > box.bottom
    )
      closeDialog();
  });
  // Which cube a category is for: a drawing of its face for each kind.
  function puzzlePicker(chosen) {
    const face = (size) => { const cell = 24 / size; return `<svg viewBox="0 0 24 24" aria-hidden="true">${Array.from({ length: size * size }, (_, i) => `<rect x="${(i % size) * cell + .7}" y="${Math.floor(i / size) * cell + .7}" width="${cell - 1.4}" height="${cell - 1.4}" rx="${cell * .22}"/>`).join("")}</svg>`; };
    return `<div class="puzzle-picker" role="radiogroup" aria-label="Cube">${Object.entries(C.PUZZLES).map(([id, { size }]) => `<label><input type="radio" name="puzzle" value="${id}"${id === chosen ? " checked" : ""}>${face(size)}<span>${size}×${size}</span></label>`).join("")}</div>`;
  }
  // A 3x3 is what a category is when nothing is said, here and in the files.
  const setPuzzle = (category, puzzle) => { if (puzzle && puzzle !== "3x3") category.puzzle = puzzle; else delete category.puzzle; };
  function openCategory(message = "") {
    const taken = (name) => state.categories.some((c) => c.name.toLowerCase() === name.toLowerCase()),
      first = ["3x3", ...Object.keys(C.PUZZLES)].find((id) => !taken(id)) ?? "3x3";
    showDialog(
      "New category",
      `${message ? `<p>${esc(message)}</p>` : ""}<form id="category-form">${puzzlePicker(first)}<label class="field">Name<input name="name" maxlength="80" placeholder="${first}" autofocus autocomplete="off"></label><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="close-dialog">Cancel</button><button class="btn btn-dark" type="submit">Create category ${icon("arrow")}</button></div></form>`,
    );
    // Left empty, the category is called after its cube.
    $("#category-form").onchange = ({ target }) => { if (target.name === "puzzle") $("#category-form").elements.name.placeholder = target.value; };
    $("#category-form").onsubmit = (e) => {
      e.preventDefault();
      const puzzle = e.target.elements.puzzle.value, name = e.target.elements.name.value.trim() || puzzle;
      if (taken(name)) {
        $("#form-error").textContent =
          "A category with this name already exists.";
        return;
      }
      const c = { id: uid(), name, type: "physical", solves: [] };
      setPuzzle(c, puzzle);
      state.categories.push(c);
      pref.active = c.id;
      demo = null;
      latestId = null;
      savePref();
      persist();
      closeDialog();
      render();
      toast(`Created ${name}.`);
    };
  }
  const download = (name, text) => saveFile(name, new Blob([text], { type: "text/csv;charset=utf-8" }));
  function saveFile(name, blob) {
    const url = URL.createObjectURL(blob),
      a = document.createElement("a");
    a.href = url;
    a.download = name;
    document.body.append(a);
    a.click();
    a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 30000);
  }
  function exportCurrent() {
    const c = active();
    if (!c?.solves.length) {
      toast("Record or import some solves first.");
      return;
    }
    const items = view === "solves" ? libraryItems() : c.solves;
    const set = new Set(items.map((s) => s.id));
    const selected = c.solves.filter((s) => set.has(s.id));
    download(
      (c.name.replace(/[^a-zA-Z0-9_-]/g, "-") || "solves") + ".csv",
      C.exportCSV(selected),
    );
    toast(`Exported ${selected.length} solves.`);
  }
  $("#file-input").addEventListener("change", async (e) => {
    const file = e.target.files[0];
    e.target.value = "";
    if (!file) return;
    try {
      if (file.size > 50 * 1024 * 1024)
        throw new Error(
          "Please split CSV files larger than 50 MB before importing.",
        );
      const result = C.parseCSV(await file.text());
      result.solves.forEach(V.validateReconstruction);
      const incomingVirtual = result.solves.some(solve => solve.source === "virtual");
      showDialog(
        "Import CSV",
        `<p><strong>${result.solves.length.toLocaleString()} solves</strong> found in ${esc(file.name)}.</p>${result.missingDates || result.unsupported ? `<p class="inline-warning">${result.missingDates ? `${result.missingDates} solve(s) have unknown dates and will be excluded from calendar views. ` : ""}${result.unsupported ? `${result.unsupported} scramble(s) use unsupported notation; their original text will be kept.` : ""}</p>` : ""}<form id="import-form"><label class="field">Import into<select name="destination"><option value="new">Create a new category</option>${state.categories.map((c) => `<option value="${esc(c.id)}">Append to ${esc(c.name)}</option>`).join("")}</select></label><label class="field" id="import-name-label">New category name<input name="name" maxlength="80" value="${esc(file.name.replace(/\.csv$/i, ""))}" required></label><p class="chart-note">Existing solves are kept. Exact matches on date, time, penalty, and scramble are skipped when appending.</p><div class="error-text" id="form-error"></div><div class="dialog-actions"><button class="btn btn-quiet" type="button" data-action="close-dialog">Cancel</button><button class="btn btn-dark" type="submit">Import solves ${icon("arrow")}</button></div></form>`,
      );
      $("#import-form").elements.destination.onchange = (e) => {
        $("#import-name-label").hidden = e.target.value !== "new";
        $("#import-form").elements.name.required = e.target.value === "new";
      };
      $("#import-form").onsubmit = (e) => {
        e.preventDefault();
        const dest = e.target.elements.destination.value,
          name = e.target.elements.name.value.trim();
        let cat;
        if (dest === "new") {
          if (incomingVirtual) { $("#form-error").textContent = "Choose 3x3 Virtual to keep virtual solves in their own category."; return; }
          if (!name) return;
          if (
            state.categories.some(
              (c) => c.name.toLowerCase() === name.toLowerCase(),
            )
          ) {
            $("#form-error").textContent =
              "Use a different name or append to the existing category.";
            return;
          }
          cat = { id: uid(), name, type: "physical", solves: [] };
          setPuzzle(cat, C.puzzleNamed(name));
          state.categories.push(cat);
        } else cat = state.categories.find((c) => c.id === dest);
        if (!cat || (incomingVirtual && !V.isVirtual(cat))) { $("#form-error").textContent = "Choose a virtual category for these solves."; return; }
        const key = (s) =>
            JSON.stringify([
              s.date || s.originalDate,
              s.rawMs,
              s.penalty,
              s.scramble,
            ]),
          seen = new Set(cat.solves.map(key));
        let skipped = 0;
        for (const s of result.solves) {
          if (dest !== "new" && seen.has(key(s))) {
            skipped++;
            continue;
          }
          if (V.isVirtual(cat)) s.source = "virtual";
          cat.solves.push(s);
          seen.add(key(s));
        }
        cat.solves.sort((a, b) =>
          a.date && b.date ? Date.parse(a.date) - Date.parse(b.date) : 0,
        );
        pref.active = cat.id;
        demo = null;
        latestId = null;
        savePref();
        persist();
        closeDialog();
        navigate("overview");
        toast(
          `Imported ${result.solves.length - skipped} solves${skipped ? `; skipped ${skipped} exact duplicates` : ""}.`,
        );
      };
    } catch (err) {
      toast(err.message, true);
    }
  });
  function manual() {
    if (!active() || demo) {
      openCategory("Create a category for your times first.");
      return;
    }
    showDialog(
      "Add a solve",
      `<p>Use seconds or minutes:seconds. A trailing + means the two-second penalty is already included.</p><form id="manual-form"><label class="field">Time<input name="time" placeholder="12.34, 1:02.50, 14.34+, or DNF" required autofocus></label><label class="field">Scramble<textarea name="scramble" rows="3" data-copyable>${esc(currentScramble)}</textarea></label><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="btn btn-quiet" data-action="close-dialog">Cancel</button><button type="submit" class="btn btn-dark">Save solve</button></div></form>`,
    );
    $("#manual-form").onsubmit = (e) => {
      e.preventDefault();
      try {
        const time = C.parseTime(e.target.elements.time.value),
          alg = e.target.elements.scramble.value.trim();
        C.tokens(alg);
        const before = recordProfile();
        const s = {
          id: uid(),
          ...time,
          source: V.typeOf(active()),
          scramble: alg,
          date: new Date().toISOString(),
          note: "",
        };
        active().solves.push(s);
        latestId = s.id;
        persist(false, false, putSolve(s, active()));
        takeScramble();
        closeDialog(true);
        render();
        if (before && typeof CTEffects !== "undefined") effects()?.celebrate(achieved(before, recordProfile()));
        else toast("Solve recorded.");
      } catch (err) {
        $("#form-error").textContent = err.message;
      }
    };
  }
  // The dialog for a virtual solve: cube and playback on the left; time, scramble and
  // the replay list on the right. The list has a fixed height and scrolls without a
  // visible bar, since a solve can be hundreds of moves.
  // Every solve reads the same way, whatever it was recorded with: the cube on the left; time,
  // date, penalty, scramble (or replay) and note down the right.
  function solveDetailBody(s, { reconstruction, playback, videoPane }) {
    const replay = reconstruction && V.isVirtual(active()),
      timed = reconstruction ? reconstruction.moves.length - reconstruction.inspectionCount : 0,
      copy = (action, label) => `<button class="icon-btn copy-inline" data-action="${action}" aria-label="${label}">${icon("copy")}</button>`,
      moves = '<div id="scramble-notation" class="scramble-tokens"></div>',
      speed = `<output class="replay-count" data-replay-count></output><label class="case-speed"><span>Speed</span><input type="range" min="20" max="240" step="10" value="${300 - pref.trainerSpeed}" data-control="trainer-speed" aria-label="Move speed"></label>`,
      block = (title, body, extra = "") => `<section class="detail-block"><h3 class="group-label">${title}${extra}</h3>${body}</section>`,
      facts = reconstruction ? `<span class="replay-facts">${timed.toLocaleString()} moves${s.rawMs > 0 ? ` · ${(timed / (s.rawMs / 1000)).toFixed(2)} tps` : ""}</span>` : "";
    return `<div class="detail-grid${videoPane ? " has-video" : ""}"><div class="detail-visuals">${videoPane}<div class="detail-cube"><div id="drawer-cube"></div>${playback}${replay ? speed : ""}</div></div><div class="detail-side"><div class="detail-head"><div class="detail-time ${grade(C.value(s)).cls}" style="${grade(C.value(s)).style}">${fmt(C.value(s))}${s.penalty === "+2" ? "+" : ""}</div><div class="detail-actions">${resultControls(s)}</div><div class="detail-meta"><span>${esc(longDate(s))}</span><span>${esc(active().name)}</span></div>${s.invalidScramble ? `<p class="scramble-warning detail-warning" role="status">${icon("warning")}<span>This scramble is not valid for records. The solve is flagged.</span></p>` : ""}</div>${reconstruction
      ? block("Scramble", `<p class="detail-scramble" data-copyable>${esc(s.scramble)}</p>`) + block("Reconstruction", replay ? `<div class="replay-scroll">${moves}</div>` : moves, facts + copy("copy-reconstruction", "Copy reconstruction"))
      : block("Scramble", moves, copy("copy", "Copy scramble"))}<label class="field">Note<textarea class="detail-note" id="solve-note" maxlength="2000" rows="2" placeholder="Add a note"></textarea></label></div></div>`;
  }
  function openSolve(id) {
    if (timerBusy()) return;
    const s = solves().find((x) => x.id === id);
    if (!s) return;
    $("#chart-tooltip").hidden = true;
    const i = solves().indexOf(s),
      reconstruction = s.reconstruction?.moves?.length ? s.reconstruction : null,
      hasVideo = Boolean(s.video),
      videoWidth = Math.max(1, Number(s.video?.width) || 16),
      videoHeight = Math.max(1, Number(s.video?.height) || 9),
      videoPane = hasVideo
        ? `<div class="solve-video-frame" style="--video-aspect:${videoWidth} / ${videoHeight}"><video id="solve-video" autoplay loop muted playsinline preload="metadata" disablepictureinpicture disableremoteplayback oncontextmenu="return false" controlslist="nodownload nofullscreen noremoteplayback noplaybackrate" tabindex="0" aria-label="Solve recording. Click to pause or play, hold to play at half speed."></video><button class="solve-video-export" data-action="export-video" aria-label="Export video" title="Export video">${icon("download")}</button><span class="solve-video-hint">Click to pause · hold for 0.5×</span><span class="solve-video-status">Paused</span></div>`
        : "";
    const playback = `<div class="playback"><button class="icon-btn" data-cube="first" aria-label="${reconstruction ? "Show starting scramble" : "Show solved cube"}">${icon("first")}</button><button class="icon-btn" data-cube="prev" aria-label="Previous move">${icon("left")}</button><button class="icon-btn play-btn" data-cube="play" aria-label="${reconstruction ? "Play reconstruction" : "Play scramble"}">${icon("play")}</button><button class="icon-btn" data-cube="next" aria-label="Next move">${icon("chevron")}</button><button class="icon-btn" data-cube="last" aria-label="${reconstruction ? "Show solved cube" : "Show full scramble"}">${icon("last")}</button></div>`;
    showDialog(
      `Solve #${i + 1}`,
      solveDetailBody(s, { reconstruction, playback, videoPane }),
      `solve-detail${reconstruction && V.isVirtual(active()) ? " virtual-solve" : ""}${hasVideo ? " solve-detail-video" : ""}`,
    );
    drawerId = id;
    $$(".lib-row").forEach((row) => row.classList.toggle("is-open", row.dataset.id === id));
    $("#solve-note").value = s.note || "";
    drawerScene = reconstruction
      ? new CubeScene($("#drawer-cube"), reconstruction.moves.map(event => event.move).join(" "), null, { setup: [s.scramble, reconstruction.orientation].filter(Boolean).join(" "), fixedOrientation: true, speed: pref.trainerSpeed })
      : new CubeScene($("#drawer-cube"), s.scramble, null, { size: C.sizeOf(active().puzzle) });
    drawerScene.reconstructionEvents = reconstruction?.moves;
    drawerScene.reconstructionInspectionCount = reconstruction?.inspectionCount || 0;
    if (pref.cubeMode === "net") drawerScene.setMode("net");
    drawerScene.onChange = updateNotation;
    if (drawerScene.invalid)
      $("#scramble-notation", $("#dialog")).textContent = s.scramble;
    else updateNotation();
    if (hasVideo) mountSolveVideo(s);
    $("#solve-note").addEventListener("change", (e) => {
      s.note = e.target.value;
      if (!demo) persist(false, false, putSolve(s));
    });
  }
  function openAverage(n, selectedId) {
    if (timerBusy()) return;
    const all = solves(), items = all.slice(-n);
    if (items.length < n) return;
    const selected = items.find(s => s.id === selectedId) || items[0];
    const scroll = $(".average-solves")?.scrollTop || 0;
    const scrollLeft = $(".average-solves")?.scrollLeft || 0;
    openSolve(selected.id);
    averageDrawer = { n };
    const sorted = items.map((s, i) => ({ s, i })).sort((a, b) => C.value(a.s) - C.value(b.s) || a.i - b.i);
    const best = sorted[0].i, worst = sorted.at(-1).i;
    const dialog = $("#dialog"), body = $(".dialog-body", dialog), details = $(".detail-grid", body);
    dialog.classList.add("average-detail", `average-${n}`);
    $("#dialog-title").textContent = `Average of ${n}`;
    const layout = document.createElement("div"); layout.className = "average-layout";
    const list = document.createElement("section"); list.className = "average-summary";
    list.innerHTML = `<div class="average-total"><span>Latest ao${n}</span><strong>${fmt(C.average(items, n))}<small>s</small></strong></div><div class="average-solves" aria-label="Solves in this average">${items.map((s, i) => `<button class="average-solve ${s.id === selected.id ? "selected" : ""} ${i === best || i === worst ? "excluded" : ""}" data-average-solve="${esc(s.id)}" aria-pressed="${s.id === selected.id}"><span class="average-index">${String(i + 1).padStart(2, "0")}</span><strong>${fmt(C.value(s))}${s.penalty === "+2" ? "+" : ""}</strong><span class="average-status">${i === best ? "Best · excluded" : i === worst ? "Worst · excluded" : `Solve #${all.length - n + i + 1}`}</span></button>`).join("")}</div>`;
    const right = document.createElement("section"); right.className = "average-selected";
    right.innerHTML = `<div class="average-selected-heading"><span>Solve #${all.indexOf(selected) + 1}</span></div>`;
    right.append(details); layout.append(list, right); body.append(layout);
    $(".average-solves").scrollTop = scroll;
    $(".average-solves").scrollLeft = scrollLeft;
  }
  function openMean() {
    if (timerBusy()) return;
    const data = pref.timerMeanRange === "all" ? solves() : solves().slice(-Number(pref.timerMeanRange)), stats = C.stats(data);
    const stops = [5, 12, 50, 100, 500, 1000, 5000, 10000, "all"], total = solves().length, at = stops.findIndex((n) => String(n) === String(pref.timerMeanRange)),
      short = (n) => (n === "all" ? "all" : n >= 1000 ? `${n / 1000}k` : n);
    showDialog("Mean", `<b class="mean-figure">${fmt(stats.mean)}</b><p class="mean-say">${pref.timerMeanRange === "all" ? `all ${total.toLocaleString()} solves` : `last ${Math.min(total, Number(pref.timerMeanRange)).toLocaleString()} solves`}${stats.dnf ? ` · ${stats.dnf} DNF left out` : ""}</p><div class="mean-stops" role="group" aria-label="Solves in the mean" style="--n:${stops.length};--at:${at}">${stops.map((n, i) => `<button data-mean="${n}" class="${i < at ? "under" : ""}" aria-pressed="${i === at}"${n !== "all" && n > total ? " disabled" : ""}><i></i><span>${short(n)}</span></button>`).join("")}</div>`, "mean-dialog");
  }
  // Shared building blocks for settings-style dialogs. The checkbox stays a real
  // <input data-control>, so the existing change handlers keep working; CSS draws it
  // as a switch.
  function toggleRow(control, checked, title, hint = "", cls = "", disabled = false) {
    const glyph = { inspection: "timer", "inspection-voice": "voice", "reward-animations": "sparkle", "press-start": "tap", "mouse-click-start": "mouse", "hide-time": "dots", "manual-input": "keypad", "scramble-animation": "reset", "cube-net": "net", "video-recording": "camera" }[control];
    return `<label class="toggle-row${cls ? ` ${cls}` : ""}">${glyph ? `<i class="toggle-glyph">${icon(glyph)}</i>` : ""}<span class="toggle-text"><strong>${title}</strong>${hint ? `<small>${hint}</small>` : ""}</span><input type="checkbox" role="switch" data-control="${control}"${checked ? " checked" : ""}${disabled ? " disabled" : ""}></label>`;
  }
  // Cube colour pickers are shared by Appearance (data-cube-*) and the Lighting
  // studio (data-studio-*); `prefix` picks which handlers answer the clicks.
  function paletteChoices(prefix, current) {
    return `<div class="cube-palette-options" role="group" aria-label="Cube colors">${Object.entries(CUBE_PALETTES).map(([value, p]) => `<button class="cube-palette-choice" data-${prefix}-palette="${value}" aria-pressed="${current === value}"><span class="cube-color-swatches" aria-hidden="true">${["U", "D", "F", "B", "L", "R"].map(f => `<i style="background:${p.colors[f]}"></i>`).join("")}</span><strong>${p.label}</strong></button>`).join("")}</div>`;
  }
  function coreChoices(prefix, current) {
    return `<div class="cube-core-options" role="group" aria-label="Core color">${Object.entries(CUBE_CORES).map(([value, c]) => `<button data-${prefix}-core="${value}" aria-label="${c.label} core" title="${c.label} core" aria-pressed="${current === value}"><i style="background:${c.swatch}"></i></button>`).join("")}</div>`;
  }
  function crossChoices(prefix, current, palette) {
    return `<div class="cube-cross-options" role="group" aria-label="Preferred cross color">${Object.entries(CUBE_CROSSES).map(([face, item]) => `<button data-${prefix}-cross="${face}" aria-label="${item.label}" title="${item.label}" aria-pressed="${current === face}"><i style="background:${CUBE_PALETTES[palette].colors[face]}"></i></button>`).join("")}</div>`;
  }
  function linkTile(action, iconName, title, hint) {
    return `<button class="link-tile" data-action="${action}">${icon(iconName)}<span><strong>${title}</strong><small>${hint}</small></span></button>`;
  }
  function cubeSelect(control, label, table, current, disabled = false) {
    return `<div class="cube-setting"><h3 class="group-label">${label}</h3><select data-control="${control}" aria-label="${label}"${disabled ? " disabled" : ""}>${Object.entries(table).map(([value, item]) => `<option value="${value}"${value === current ? " selected" : ""}>${item.label}</option>`).join("")}</select></div>`;
  }
  function settingsGroup(label, content, cls = "") {
    return `<section class="settings-group${cls ? ` ${cls}` : ""}"><h3 class="group-label">${label}</h3>${content}</section>`;
  }
  function timerStyleChoices() {
    return `<div class="timer-styles" role="group" aria-label="Timer effects">${Object.entries(CTTimerStyles.STYLES).map(([id, style]) => `<button data-timer-style="${id}" aria-pressed="${pref.timerStyle === id}"><svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true"><path d="${style.icon}"/></svg><span>${style.label}</span></button>`).join("")}</div>`;
  }
  function chooseTimerStyle(id) {
    pref.timerStyle = id;
    if (motion) motion.style = id;
    savePref();
    $$("[data-timer-style]").forEach((button) => button.setAttribute("aria-pressed", String(button.dataset.timerStyle === id)));
  }
  let settingsSection = "look";
  function showSettingsSection(id) {
    settingsSection = id;
    $$("[data-settings-section]").forEach((b) => b.setAttribute("aria-current", String(b.dataset.settingsSection === id)));
    $$("[data-pane]").forEach((pane) => (pane.hidden = pane.dataset.pane !== id));
  }
  function settings() {
    const rows = (list) => `<div class="settings-rows">${list.map((row) => toggleRow(...row)).join("")}</div>`,
      part = (label, content) => `<div class="settings-part">${label ? `<h4>${label}</h4>` : ""}${content}</div>`,
      video = `<div class="camera-settings${pref.videoRecording ? " enabled" : ""}">${toggleRow("video-recording", pref.videoRecording, "Video", "Save a clip of every timed attempt. No audio.")}<div class="camera-options"><label class="field">Camera<select data-control="camera-device"><option value="">Detecting cameras…</option></select></label><div class="camera-setting-grid"><label class="field">Resolution<select data-control="video-resolution" id="camera-resolution">${Object.entries(VIDEO_RESOLUTIONS).map(([value, mode]) => `<option value="${value}"${pref.videoResolution === value ? " selected" : ""}>${mode.label}</option>`).join("")}</select></label><label class="field">Frame rate<select data-control="video-fps">${VIDEO_FPS.map((value) => `<option value="${value}"${pref.videoFps === value ? " selected" : ""}>${value} fps</option>`).join("")}</select></label><label class="field">Keep under (s)<input type="number" data-control="video-max-seconds" min="0" max="3600" step="1" inputmode="numeric" placeholder="No limit" value="${pref.videoMaxSeconds || ""}"></label></div><p class="field-hint">Leave “Keep under” empty to keep every clip. With a number, only faster solves keep their video; DNFs always do.</p>${toggleRow("video-record-inspection", pref.videoRecordInspection, "Record inspection")}<p class="camera-status" id="camera-status" role="status"></p></div></div>`,
      themes = [["system", "System", "system"], ["light", "Light", "sun"], ["dark", "Dark", "moon"], ["contrast", "High contrast", "contrast"]],
      accents = [["qbo", "QBo"], ["ocean", "Ocean"], ["green", "Green"], ["ember", "Ember"]],
      look = part("Theme", `<div class="theme-options" role="group" aria-label="Theme">${themes.map(([value, label, glyph]) => `<button class="${pref.theme === value ? "active" : ""}" data-theme-choice="${value}" aria-label="${label}" title="${label}">${icon(glyph)}</button>`).join("")}</div>`)
        + part("Colour", `<div class="accent-options">${accents.map(([value, label]) => `<button class="accent-choice ${pref.accent === value ? "active" : ""}" data-accent-choice="${value}" aria-label="${label}" title="${label}"><i class="accent-swatch"></i>${icon("check")}</button>`).join("")}</div>`)
        + part("Timer effect", timerStyleChoices())
        + part("", rows([["reward-animations", pref.rewardAnimations, "Celebrations", "Effects for records, titles and rust, and the rank pieces that turn."]])),
      timing = part("Starting", rows([
          ["press-start", pref.pressToStart, "Press to start", "Skip the 350 ms hold: one press starts, the next stops."],
          ["mouse-click-start", pref.mouseClickStart, "Mouse click", "Off means only the keyboard and touch can start an attempt."],
          ["manual-input", pref.manualInput, "Manual input", "Type the time instead of timing it, for a stackmat. Physical categories only."]]))
        + part("Inspection", rows([
          ["inspection", pref.inspection, "15 seconds", "Press once to start it. +2 at 15 s, DNF at 17 s."],
          ["inspection-voice", pref.inspectionVoice, "Voice", "Hear “8 seconds” and “12 seconds” while you inspect."]]))
        + part("While solving", rows([["hide-time", pref.hideTimeWhileSolving, "Hide time", "Dots instead of the running time. The result appears when you stop."]])),
      scramble = part("", rows([
          ["scramble-animation", pref.scrambleAnimation, "Scramble animation", "Show the cube solved, then turn through the scramble."],
          ["cube-net", pref.cubeMode === "net", "Flat net", "Open the scramble unfolded instead of in 3D."]]))
        + part("", linkTile("appearance", "cube", "Choose your cube", "")),
      data = part("", `<div class="settings-links">${linkTile("import", "upload", "Import CSV", "")}${linkTile("storage", "folder", "Storage and backups", "")}${account?.available() ? linkTile("account", "user", account.signedIn() ? "Account" : "Sync", "") : ""}</div>`),
      sections = [["look", "palette", "Look", look], ["timer", "timer", "Timer", timing], ["scramble", "cube", "Scramble", scramble], ["video", "camera", "Video", part("", video)], ["data", "folder", "Data", data], ["guide", "help", "Guide", guide()]];
    if (!sections.some(([id]) => id === settingsSection)) settingsSection = "look";
    showDialog(
      "Settings",
      `<nav class="settings-nav" aria-label="Settings sections">${sections.map(([id, glyph, name]) => `<button data-settings-section="${id}" aria-current="${id === settingsSection}">${icon(glyph)}<span>${name}</span></button>`).join("")}</nav><div class="settings-panes">${sections.map(([id, , name, html]) => `<section data-pane="${id}" aria-label="${name}"${id === settingsSection ? "" : " hidden"}>${html}</section>`).join("")}</div>`,
      "settings-dialog",
    );
    refreshCameraSettingsUI();
    listCameraDevices();
    if (pref.videoRecording) ensureCameraReady();
  }
  function suspendMainCubeForAppearance() {
    const mount = $("#cube-mount");
    appearanceSuspendedMainCube = Boolean(mount && scene);
    if (!appearanceSuspendedMainCube) return Promise.resolve();
    const leavingScene = scene;
    scene = null;
    // Start the existing exit motion and yield immediately. Resource disposal
    // happens only after the dialog has had a chance to paint its shell.
    return leavingScene.exit().then(() => new Promise(resolve => requestAnimationFrame(() => {
      cubeStudio?.discardCube("cube-mount");
      if (mount.isConnected && !scene) mount.replaceChildren();
      resolve();
    })));
  }
  function restoreMainCubeAfterAppearance(cleanup = Promise.resolve()) {
    if (!appearanceSuspendedMainCube) return;
    appearanceSuspendedMainCube = false;
    const mount = $("#cube-mount");
    if (!mount || scene || view === "lighting") return;
    beginCubeLoading(mount);
    // Closing the modal reveals the page first. Only on the following paint do
    // we dispose the modal cube and build the returning one.
    requestAnimationFrame(() => {
      Promise.all([appearanceSuspension, cleanup]).then(() => setTimeout(() => {
        if (!mount.isConnected || scene || view === "lighting") return;
        scene = new CubeScene(mount, currentScramble, null, { size: C.sizeOf(currentPuzzle), entrance: false });
        scene.onChange = updateNotation;
        if (pref.cubeMode === "net") scene.setMode("net");
        updateNotation();
      }, 0));
    });
  }
  let previewSize = 3;
  function previewHeader() {
    const finish = finishFor(previewSize), models = modelsFor(previewSize);
    $(".cube-carousel").dataset.model = finish;
    $("#cube-model-name").textContent = CUBE_MODELS[finish].label;
    $(".cube-carousel-dots").innerHTML = models.map(key =>
      `<i data-cube-dot="${key}" class="${key === finish ? "on" : ""}"></i>`).join("");
    $$("[data-preview-size]").forEach((b) => {
      const on = Number(b.dataset.previewSize) === previewSize;
      b.classList.toggle("active", on);
      b.setAttribute("aria-pressed", String(on));
    });
    $(".cube-studio-launch").hidden = previewSize !== 3;
  }
  function selectPreview(size) {
    clearTimeout(cubeApplyTimer);
    previewSize = size;
    appearanceScene?.destroy();
    appearanceScene = null;
    previewHeader();
    loadAppearanceCube();
  }
  function loadAppearanceCube() {
    const token = ++appearanceLoadToken,
      mount = $("#appearance-cube");
    if (!mount) return;
    beginCubeLoading(mount);
    // Two frames guarantee that the modal and placeholder are visible before
    // module work, geometry construction or shader compilation begins.
    requestAnimationFrame(() => requestAnimationFrame(() => {
      appearanceSuspension.then(() => setTimeout(() => {
        if (token !== appearanceLoadToken || !mount.isConnected || !$("#dialog").open) return;
        appearanceScene = new CubeScene(mount, "R R'", null, { zoom: .8, size: previewSize });
        if (appearanceScene.finish === "standard") {
          appearanceScene.yaw = -42;
          appearanceScene.orbit();
        }
      }, 0));
    }));
  }
  function appearance() {
    previewSize = C.sizeOf(currentPuzzle);
    sizeDialogCube();
    appearanceSuspension = suspendMainCubeForAppearance();
    const crossSetting = `<div class="cube-cross-setting"><h3 class="group-label">Cross color</h3>${crossChoices("cube", pref.cubeCross, pref.cubePalette)}</div>`,
      model = CUBE_MODELS[finishFor(previewSize)];
    // Only the cube: theme and colour live in Settings.
    showDialog(
      "Cube",
      `<div class="appearance-layout"><div class="appearance-cube-pane"><div class="cube-workspace"><div class="cube-preview-column"><div class="word-tabs preview-sizes" role="group" aria-label="Cube size">${[2, 3, 4].map((n) => `<button data-preview-size="${n}" aria-label="${n} by ${n}">${n}×${n}</button>`).join("")}</div><div class="cube-carousel" role="region" aria-roledescription="carousel" aria-label="Cube models" data-model="${pref.cubeFinish}"><div class="cube-carousel-frame"><div class="cube-carousel-track"><div id="appearance-cube"></div><div class="cube-carousel-caption"><strong id="cube-model-name">${model.label}</strong></div></div><button class="cube-nav cube-nav-prev" data-cube-step="-1" aria-label="Previous cube">${icon("left")}</button><button class="cube-nav cube-nav-next" data-cube-step="1" aria-label="Next cube">${icon("chevron")}</button></div><div class="cube-carousel-dots" aria-hidden="true">${Object.keys(CUBE_MODELS).map(value => `<i data-cube-dot="${value}"${value === pref.cubeFinish ? ` class="on"` : ""}></i>`).join("")}</div></div>${crossSetting}</div><div class="cube-controls"><div class="cube-setting cube-color-setting"><h3 class="group-label">Cube colors</h3>${paletteChoices("cube", pref.cubePalette)}</div><div class="cube-setting cube-core-setting"><h3 class="group-label">Core</h3><div class="cube-core-row">${coreChoices("cube", pref.cubeCore)}${toggleRow("cube-floor-shadow", pref.cubeFloorShadow, "Floor shadow", "", "cube-floor-shadow-toggle")}</div></div><div class="cube-setting cube-wear-setting">${toggleRow("cube-wear", pref.cubeWear, "Surface wear")}${LOGOS_AVAILABLE ? toggleRow("cube-logos", pref.cubeLogos, "Cube logos") : ""}</div><div class="cube-settings-row">${cubeSelect("cube-quality", "Graphics quality", CUBE_QUALITY, pref.cubeQuality)}${cubeSelect("cube-environment", "Environment", CUBE_ENVIRONMENTS, pref.cubeEnvironment)}</div><button class="btn btn-quiet cube-studio-launch" data-action="lighting-studio">${icon("expand")}Lighting studio</button></div></div></div></div><p id="cube-finish-status" class="cube-finish-status" role="status"></p>`,
      "appearance-dialog",
    );
    previewHeader();
    loadAppearanceCube();
  }
  const tuningText = (key, value) => Number(value).toFixed(key === "glossRough" ? 3 : 2);
  function lightingControl(key, value) {
    const control = LIGHTING_CONTROLS[key];
    return `<label class="tune" title="${control.detail}"><span class="tune-name">${control.label}</span><output data-lighting-output="${key}">${tuningText(key, value)}</output><input type="range" min="${control.min}" max="${control.max}" step="${control.step}" value="${value}" data-lighting-control="${key}" aria-label="${control.label}"><small class="tune-detail">${control.detail}</small></label>`;
  }
  async function lightingStudio(next = null) {
    const opening = view !== "lighting";
    let loadingPaint = Promise.resolve();
    if (opening) {
      lightingReturnView = view;
      // Enter the studio's loading state before importing or preparing WebGL.
      // Keeping it for a few frames makes the animation perceptible even when
      // the module is already warm in the browser cache.
      appearanceSuspendedMainCube = false;
      closeDialog(true);
      lightingState = null;
      navigate("lighting");
      loadingPaint = new Promise(resolve => requestAnimationFrame(() => setTimeout(resolve)));
    }
    try {
      const studioModule = cubeStudio ? Promise.resolve(cubeStudio) : import("./cube-realistic.js");
      const [loadedStudio] = await Promise.all([studioModule, loadingPaint]);
      cubeStudio ||= loadedStudio;
      cubeStudio.setFloorShadow(pref.cubeFloorShadow);
    } catch {
      if (opening) navigate(lightingReturnView);
      toast("The lighting studio could not load on this device.", true);
      return;
    }
    const model = next?.cubeFinish ?? pref.cubeFinish,
      environment = next?.cubeEnvironment ?? pref.cubeEnvironment,
      tuningModel = model === "standard" ? "tiles" : model,
      contextChanged = !lightingState || lightingState.cubeFinish !== model || lightingState.cubeEnvironment !== environment,
      tuning = contextChanged ? cubeStudio.cubeTuning(tuningModel, environment) : lightingState.values;
    lightingState = {
      cubeFinish: model,
      cubeEnvironment: environment,
      cubePalette: next?.cubePalette ?? lightingState?.cubePalette ?? pref.cubePalette,
      cubeQuality: next?.cubeQuality ?? lightingState?.cubeQuality ?? pref.cubeQuality,
      cubeWear: next?.cubeWear ?? lightingState?.cubeWear ?? pref.cubeWear,
      cubeCore: next?.cubeCore ?? lightingState?.cubeCore ?? pref.cubeCore,
      cubeCross: next?.cubeCross ?? lightingState?.cubeCross ?? pref.cubeCross,
      values: Object.fromEntries(Object.keys(LIGHTING_CONTROLS).map(key => [key, tuning[key]])),
    };
    navigate("lighting");
  }
  function lightingStudioPage() {
    if (!lightingState) return `<div class="lighting-loading" role="status">${CUBE_THROBBER}Opening lighting studio…</div>`;
    const model = lightingState.cubeFinish,
      environment = lightingState.cubeEnvironment,
      realistic = model !== "standard",
      tabs = [["light", "Light"], ["cube", "Cube"]],
      light = realistic
        ? `<div class="studio-scroll scroll-fade"><div class="tune-head"><span>${CUBE_MODELS[model].label} in ${CUBE_ENVIRONMENTS[environment].label}</span><button class="btn-link" data-action="studio-reset-tuning">${icon("reset")}Reset</button></div>${["Lights", "Material"].map(group => settingsGroup(group, Object.entries(lightingState.values).filter(([key]) => LIGHTING_CONTROLS[key].group === group).map(([key, value]) => lightingControl(key, value)).join(""))).join("")}</div><footer class="studio-footer"><p id="lighting-save-status" class="lighting-save-status" role="status">${server ? "Ready to save this calibration." : "Use the local launcher to save."}</p><button class="btn btn-dark" data-action="studio-confirm-open"${server ? "" : " disabled"}>Hardcode calibration</button></footer>`
        : `<div class="studio-empty"><p>Lighting is tuned per realistic model.</p><button class="btn btn-quiet" data-action="studio-use-realistic">Switch to Tiles</button></div>`,
      cube = `<div class="studio-scroll scroll-fade"><div class="studio-selects">${cubeSelect("studio-model", "Model", CUBE_MODELS, model)}${cubeSelect("studio-environment", "Environment", CUBE_ENVIRONMENTS, environment, !realistic)}${cubeSelect("studio-quality", "Graphics quality", CUBE_QUALITY, lightingState.cubeQuality, !realistic)}</div><div class="cube-setting"><h3 class="group-label">Cube colors</h3>${paletteChoices("studio", lightingState.cubePalette)}</div><div class="cube-setting"><h3 class="group-label">Core<span class="group-value" data-core-name>${CUBE_CORES[lightingState.cubeCore].label}</span></h3>${coreChoices("studio", lightingState.cubeCore)}</div><div class="cube-setting"><h3 class="group-label">Cross color</h3>${crossChoices("studio", lightingState.cubeCross, lightingState.cubePalette)}</div>${toggleRow("studio-wear", lightingState.cubeWear, "Surface wear", "Preview scratches and handling marks", "", !realistic)}</div>`;
    return `<div class="lighting-screen"><section class="lighting-canvas"><button class="studio-back" data-action="studio-exit" aria-label="Back to Cube">${icon("left")}Cube</button><div id="cube-lighting-studio" class="lighting-cube"></div><p class="studio-hint">Drag to rotate · scroll to zoom</p></section><aside class="lighting-panel"><header class="lighting-panel-title"><h1>Lighting studio</h1></header><div class="segmented tabs studio-tabs" role="tablist" aria-label="Studio panels">${tabs.map(([id, label]) => `<button role="tab" class="${lightingTab === id ? "active" : ""}" aria-selected="${lightingTab === id}" data-studio-tab="${id}">${label}</button>`).join("")}</div><div class="studio-pane" role="tabpanel" data-studio-pane="light"${lightingTab === "light" ? "" : " hidden"}>${light}</div><div class="studio-pane" role="tabpanel" data-studio-pane="cube"${lightingTab === "cube" ? "" : " hidden"}>${cube}</div></aside><div class="studio-confirm" role="dialog" aria-modal="true" aria-labelledby="studio-confirm-title" hidden><div><span class="studio-confirm-icon">${icon("settings")}</span><h3 id="studio-confirm-title">Hardcode this calibration?</h3><p>This writes the current light and material values into <strong>${CUBE_ENVIRONMENTS[environment].label}</strong> for <strong>${CUBE_MODELS[model].label}</strong>.</p><div class="dialog-actions"><button class="btn btn-quiet" data-action="studio-confirm-cancel">Cancel</button><button class="btn btn-dark" data-action="studio-confirm-save">Yes, hardcode values</button></div></div></div></div>`;
  }
  function exitLightingStudio() {
    const destination = ["overview", "timer", "solves", "insights"].includes(lightingReturnView) ? lightingReturnView : "timer";
    lightingState = null;
    navigate(destination);
    appearance();
  }
  function applyLightingControls() {
    if (!lightingState) return;
    lightingScene?.beginStudioInteraction();
    lightingScene?.realistic?.setTuning(lightingState.values);
    lightingScene?.endStudioInteraction(140);
    for (const [key, value] of Object.entries(lightingState.values)) {
      const input = $(`[data-lighting-control="${key}"]`),
        output = $(`[data-lighting-output="${key}"]`);
      if (input) input.value = value;
      if (output) output.textContent = tuningText(key, value);
    }
  }
  function toggleStudioConfirmation(open) {
    const confirmation = $(".studio-confirm");
    if (!confirmation) return;
    confirmation.hidden = !open;
    if (open) $('[data-action="studio-confirm-cancel"]', confirmation)?.focus();
    else $('[data-action="studio-confirm-open"]')?.focus();
  }
  async function saveLightingCalibration() {
    if (!lightingState) return;
    const button = $('[data-action="studio-confirm-save"]'),
      status = $("#lighting-save-status");
    button.disabled = true;
    button.textContent = "Saving…";
    try {
      const response = await fetch("/api/environment-tuning", {
        method: "PUT",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          environment: lightingState.cubeEnvironment,
          model: lightingState.cubeFinish,
          values: lightingState.values,
        }),
      });
      const result = await response.json();
      if (!response.ok) throw new Error(result.error || "Could not save calibration.");
      const tuning = window.CT_ENVIRONMENTS.TUNING;
      tuning[result.environment] ||= {};
      tuning[result.environment][result.model] = { ...result.values };
      toggleStudioConfirmation(false);
      status.textContent = `Hardcoded for ${CUBE_ENVIRONMENTS[result.environment].label} · ${CUBE_MODELS[result.model].label}.`;
      toast("Lighting calibration hardcoded.");
    } catch (error) {
      status.textContent = error.message;
      status.classList.add("error");
      toggleStudioConfirmation(false);
    } finally {
      button.disabled = false;
      button.textContent = "Yes, hardcode values";
    }
  }
  // The lightweight half: captions, dots, pressed states and the saved
  // preference. Carousel steps call this immediately; the cube rebuild is
  // debounced behind it.
  function updateCubeSelectionUI() {
    savePref();
    const carousel = $(".cube-carousel");
    if (carousel) carousel.dataset.model = finishFor(previewSize);
    $$("[data-cube-palette]").forEach(el => el.setAttribute("aria-pressed", String(el.dataset.cubePalette === pref.cubePalette)));
    if ($('[data-control="cube-quality"]')) $('[data-control="cube-quality"]').value = pref.cubeQuality;
    if ($('[data-control="cube-environment"]')) $('[data-control="cube-environment"]').value = pref.cubeEnvironment;
    if ($('[data-control="cube-wear"]')) $('[data-control="cube-wear"]').checked = pref.cubeWear;
    $$("[data-cube-core]").forEach(el => el.setAttribute("aria-pressed", String(el.dataset.cubeCore === pref.cubeCore)));
    $$("[data-core-name]").forEach(el => (el.textContent = CUBE_CORES[pref.cubeCore].label));
    $$("[data-cube-cross]").forEach(el => {
      el.setAttribute("aria-pressed", String(el.dataset.cubeCross === pref.cubeCross));
      const swatch = $("i", el);
      if (swatch) swatch.style.background = CUBE_PALETTES[pref.cubePalette].colors[el.dataset.cubeCross];
    });
    $$("[data-cube-dot]").forEach(el => el.classList.toggle("on", el.dataset.cubeDot === finishFor(previewSize)));
    if ($("#cube-model-name")) {
      $("#cube-model-name").textContent = CUBE_MODELS[finishFor(previewSize)].label;
      $("#cube-finish-status").textContent = "";
    }
  }
  // Apply the selected settings after carousel input settles, or immediately
  // when a setting control changes.
  function applyCubeSelection(crossFrom = null) {
    playCtl?.refresh();
    updateCubeSelectionUI();
    scene?.setAppearance();
    drawerScene?.setAppearance();
    if (crossFrom && crossFrom !== pref.cubeCross) appearanceScene?.animateCross(crossFrom, pref.cubeCross);
    else appearanceScene?.setAppearance();
    trainerThumbs.forEach(el => { if (el.firstElementChild) paintThumb(el); });
    blindCtl?.appearanceChanged(Boolean(crossFrom && crossFrom !== pref.cubeCross));
    warmCubeStudio();
  }
  // Navigation always responds immediately. Coalesce rapid presses before
  // preparing the selected model; the loading shell stays still throughout.
  function stepCubeModel(direction) {
    const models = modelsFor(previewSize);
    setFinish(previewSize, models[(models.indexOf(finishFor(previewSize)) + direction + models.length) % models.length]);
    updateCubeSelectionUI();
    const mount = $("#appearance-cube");
    if (!mount) return;
    clearTimeout(cubeApplyTimer);
    // Invalidate callbacks now, including an environment fetch or reveal from
    // the previous model that may finish during the debounce window.
    if (appearanceScene) {
      appearanceScene.appearanceRequest++;
      appearanceScene.materializedIdentity = null;
    }
    // A model that is already built and parked swaps in at once: no loading
    // shell, no debounce. Only a cold model needs the shell and the pause.
    const finish = finishFor(previewSize), warm = finish === "standard" || cubeStudio?.isAppearanceWarm(finish, pref.cubeQuality, pref.cubeEnvironment, pref.cubeWear, pref.cubeCore);
    if (!warm) beginCubeLoading(mount);
    cubeApplyTimer = setTimeout(() => {
      cubeApplyTimer = 0;
      if (mount.isConnected && $("#dialog").open) applyCubeSelection();
    }, warm ? 0 : 120);
  }
  function manage() {
    const c = active();
    if (!c || demo) {
      openCategory();
      return;
    }
    const shown = view === "solves" ? libraryItems().length : c.solves.length;
    showDialog(
      "Category",
      `<form id="manage-form">${V.isVirtual(c) ? "" : puzzlePicker(activePuzzle())}<label class="field">Category name<input name="name" value="${esc(c.name)}" maxlength="80" required></label><p class="spacer file-status">${c.solves.length.toLocaleString()} solves<br>CSV: <code>${esc(c.file || "Assigned when saved to a folder")}</code></p><p>Renaming keeps the existing filename.</p><div class="error-text" id="form-error"></div><div class="dialog-actions"><button type="button" class="icon-btn danger-btn" data-action="delete-category" aria-label="Delete category" title="Delete category">${icon("trash")}</button><span class="dialog-spacer"></span><button type="button" class="btn btn-quiet" data-action="export">${icon("download")}${shown < c.solves.length ? `Export ${shown.toLocaleString()} shown` : "Export CSV"}</button><button type="submit" class="btn btn-dark">Save</button></div></form>`,
    );
    $("#manage-form").onsubmit = (e) => {
      e.preventDefault();
      const name = e.target.elements.name.value.trim();
      if (!name) return;
      if (
        state.categories.some(
          (x) => x.id !== c.id && x.name.toLowerCase() === name.toLowerCase(),
        )
      ) {
        $("#form-error").textContent = "That category name is already in use.";
        return;
      }
      c.name = name;
      if (!V.isVirtual(c)) setPuzzle(c, e.target.elements.puzzle.value);
      persist();
      closeDialog();
      render();
    };
  }
  function confirmDeleteCategory() {
    const c = active();
    if (!c || demo) return;
    showDialog(
      "Delete category",
      `<p>Delete <strong>${esc(c.name)}</strong> and its ${c.solves.length.toLocaleString()} solve${c.solves.length === 1 ? "" : "s"} from this workspace?</p><p>${V.isVirtual(c) ? "Its complete history, including reconstructions, is kept. Add 3x3 Virtual again to restore it." : c.file ? `<code>${esc(c.file)}</code> stays in your folder, so you can import it again later.` : "Nothing has been written to a folder for this category yet."}</p><div class="dialog-actions"><button class="btn btn-quiet" data-action="close-dialog">Cancel</button><button class="btn btn-danger" data-action="confirm-delete-category">${icon("trash")}Delete category</button></div>`,
    );
  }
  function deleteCategory() {
    const c = active();
    if (!c || demo) return;
    const idx = state.categories.findIndex((x) => x.id === c.id);
    if (idx < 0) return;
    const [removed] = state.categories.splice(idx, 1);
    if (V.isVirtual(removed)) {
      state.archivedCategories ||= [];
      state.archivedCategories.push(removed);
      virtualSessions.delete(removed.id);
    } else removed.solves.forEach((solve) => scheduleVideoDeletion(solve.id));
    pref.active = state.categories[Math.min(idx, state.categories.length - 1)]?.id || null;
    latestId = null;
    resetLibrary();
    savePref();
    persist();
    closeDialog();
    render();
    toast(`${removed.name} removed.`, false, {
      label: "Undo",
      run: () => {
        if (state.categories.some(c => c.id === removed.id)) return;
        if (V.isVirtual(removed) && state.categories.some(c => V.isVirtual(c) && c.puzzle === removed.puzzle)) {
          toast("A virtual category is already active. Its history was kept.");
          return;
        }
        state.archivedCategories = (state.archivedCategories || []).filter(c => c.id !== removed.id);
        removed.solves.forEach((solve) => cancelVideoDeletion(solve.id));
        state.categories.splice(Math.min(idx, state.categories.length), 0, removed);
        pref.active = removed.id;
        savePref();
        persist();
        render();
      },
    });
  }
  function storage() {
    const recorded = state.categories.flatMap((category) => category.solves).filter((solve) => solve.video),
      videoBytes = recorded.reduce((sum, solve) => sum + (Number(solve.video?.size) || 0), 0),
      size = videoBytes >= 2 ** 30 ? `${(videoBytes / 2 ** 30).toFixed(1)} GB` : videoBytes >= 2 ** 20 ? `${(videoBytes / 2 ** 20).toFixed(1)} MB` : `${Math.round(videoBytes / 1024)} KB`,
      row = (name, detail) => `<div><strong>${name}</strong><br>${detail}</div>`;
    showDialog(
      "Storage",
      `${server
        ? `<p>Every change is saved right away. Your data lives in</p><p class="data-path" data-copyable><code>${esc(dataLocation?.database || "the app’s folder")}</code></p>`
        : "<p>Solves are kept in this browser. For automatic CSV files beside the HTML, open Start CubeTracker.cmd, or connect a folder below in a supported browser.</p>"}<div class="file-list">${state.categories.map((c) => row(esc(c.name), `${esc(c.file || "No folder file yet")} · ${c.solves.length.toLocaleString()} solves`)).join("") || "<div>No categories yet.</div>"}${recorded.length ? row("Video recordings", `${recorded.length.toLocaleString()} clips · ${size} · ${server ? "videos folder" : "browser video storage"}`) : ""}</div><p class="chart-note">A backup holds every solve, note, algorithm and setting in one file, for this app or the phone.${server ? " One is also made each day in the backups folder." : ""} Recordings stay where they are.</p>${!server ? '<p class="chart-note">Video recordings stay in this browser’s own storage. Reconnect the folder after reopening the page.</p>' : ""}<div class="dialog-actions">${!server ? '<button class="btn btn-dark" data-action="connect-folder">Connect a folder</button>' : ""}${writeError ? '<button class="btn btn-dark" data-action="retry-save">Retry save</button>' : ""}<button class="btn btn-dark" data-action="backup">Back up</button><button class="btn btn-quiet" data-action="restore">Restore</button><button class="btn btn-quiet" data-action="export">Export CSV</button></div>`,
    );
  }
  /* The account appears only when this installation has a cloud (account.js). */
  const account = typeof CTAccount === "undefined" ? null : CTAccount.create({
    esc, icon, toast,
    show(title, html) { showDialog(title, html, "account-dialog"); return $("#dialog-content"); },
    close: () => closeDialog(),
    idle: () => !timerBusy() && !dirty && !$("#dialog").open,
    refresh: () => rebase(),
  });
  async function backUp() {
    try { saveFile(CTBackup.name(), await CTBackup.pack(state, pref)); toast("Backup saved in your downloads."); }
    catch (error) { toast(error.message, true); }
  }
  $("#backup-input").addEventListener("change", async (e) => {
    const file = e.target.files[0];
    e.target.value = "";
    if (!file) return;
    try {
      const library = await CTBackup.unpack(file), { solves: found, categories } = CTBackup.count(library);
      showDialog(
        "Restore",
        `<p><strong>${found.toLocaleString()} solves</strong> in ${categories} ${categories === 1 ? "category" : "categories"}${library.made ? `, backed up ${esc(new Date(library.made).toLocaleDateString(undefined, { dateStyle: "long" }))}` : ""}.</p><p class="chart-note">Adding keeps everything you have and brings what is missing. Replacing leaves exactly what is in the file${server ? "; a copy of what you have now goes to the backups folder first" : ""}.</p><div class="error-text" id="form-error"></div><div class="dialog-actions"><button class="btn btn-quiet" data-restore="replace">Replace everything</button><button class="btn btn-dark" data-restore="add">Add what is missing</button></div>`,
      );
      for (const button of $$("[data-restore]")) button.onclick = () => restore(library, button.dataset.restore).catch((error) => { $("#form-error").textContent = error.message; });
    } catch (error) { toast(error.message, true); }
  });
  async function restore(library, how) {
    if (server) {
      const res = await fetch("/api/backup", { method: "POST" });
      if (!res.ok) throw new Error("Your current solves could not be copied first, so nothing was changed.");
    }
    demo = null;
    let added = 0;
    if (how === "add") added = CTBackup.add(state, library, uid);
    else CTBackup.replace(state, library, uid);
    V.initialize(state, uid);
    if (how === "replace" && library.settings) for (const key of Object.keys(pref)) if (key in library.settings && !["cameraDeviceId", "active"].includes(key)) pref[key] = library.settings[key];
    if (!state.categories.some((c) => c.id === pref.active)) pref.active = state.categories[0]?.id || null;
    latestId = null;
    savePref();
    await persist();
    if (writeError) return;   // persist() already said why, and keeps a copy
    if (how === "replace") { window.location.reload(); return; }
    closeDialog();
    render();
    toast(added ? `Added ${added.toLocaleString()} solves.` : "Everything in that backup was already here.");
  }
  // Every rank as its normal card, lowest first, so the progression reads top to bottom. Rusty variants are left out on purpose.
  // Just the title on each card; the rank you hold is bigger and carries the trophy.
  function ranks() {
    const level = recordProfile()?.sub?.tier || 0;
    const steps = C.PUZZLES[activePuzzle()].ladder.map((n, i) => {
      const here = i + 1 === level;
      return `<div class="metric rank-card${here ? " is-here" : ""}" data-tier="${i + 1}"${here ? ' aria-current="true"' : ""} >${Rank.layers()}<div class="rank-title">Sub <b>${CTEffects.timeLabel(n)}</b></div></div>`;
    }).join("");
    showDialog("Ranks", `<div class="ranks-scroll">${steps}</div>`, "ranks-dialog");
    Rank.mount($("#dialog"));
    $(".ranks-scroll .is-here")?.scrollIntoView({ block: "center" });
  }
  function guide() {
    const keys = [["Space", "Hold, release to start"], ["Any key", "Stop"], ["Enter", "Start at once"], ["Esc", "Cancel"], ["N", "Next scramble"], ["T", "Timer"], ["/", "Search the library"], ["?", "This guide"]],
      tips = [["Cube", "Drag to turn it, click to unfold it."], ["Averages", "The fastest and slowest 5% are dropped. +2 counts, a DNF stays in."], ["Titles", "Your best 500 solves in a row set your rank. It rusts when you slow down and shines again when you are back."]];
    return `<div class="help-keys">${keys.map(([key, what]) => `<div><kbd>${key}</kbd><span>${what}</span></div>`).join("")}</div><dl class="help-tips">${tips.map(([name, text]) => `<div><dt>${name}</dt><dd>${text}</dd></div>`).join("")}</dl><button class="btn btn-quiet" data-action="effects-demo">${icon("play")}Animation studio</button>`;
  }
  function help() {
    settingsSection = "guide";
    settings();
  }
  function loadDemo() {
    let seed = 714;
    const rand = () => {
      seed = (seed * 16807) % 2147483647;
      return (seed - 1) / 2147483646;
    };
    const data = [],
      now = Date.now();
    for (let i = 0; i < 280; i++) {
      const ms =
        (Math.round(
          (19 -
            (i / 280) * 5 +
            (rand() - 0.5) * 7 +
            (rand() < 0.05 ? rand() * 8 : 0)) *
            100,
        ) /
          100) *
        1000;
      data.push({
        id: "demo-" + i,
        rawMs: Math.round(ms),
        penalty: rand() < 0.025 ? "DNF" : "",
        scramble: C.scramble(),
        date: new Date(now - (279 - i) * 1000 * 3600 * 11).toISOString(),
      });
    }
    demo = { id: "demo", name: "Demo practice", solves: data };
    render();
  }
  async function copyScramble() {
    await copyText(
      drawerId ? solves().find((s) => s.id === drawerId)?.scramble : currentScramble,
    );
  }
  async function copyText(text) {
    if (!text) return;
    try {
      await navigator.clipboard.writeText(text);
      toast("Scramble copied.");
    } catch {
      showDialog(
        "Copy scramble",
        `<textarea style="width:100%" rows="4" readonly data-copyable>${esc(text)}</textarea>`,
      );
      $("textarea", $("#dialog")).select();
    }
  }
  function selectionInside(element) {
    const selection = window.getSelection?.();
    return Boolean(
      selection &&
        !selection.isCollapsed &&
        (element.contains(selection.anchorNode) ||
          element.contains(selection.focusNode)),
    );
  }
  function closeActivityPopover(panel = document) {
    const popover = $(".activity-popover", panel);
    if (popover) {
      popover.hidden = true;
      popover.removeAttribute("aria-label");
    }
    $$(".calendar-day.is-selected", panel).forEach((day) => {
      day.classList.remove("is-selected");
      day.setAttribute("aria-expanded", "false");
    });
  }
  function positionActivityPopover(anchor, popover, panel) {
    const rect = anchor.getBoundingClientRect();
    const panelRect = panel.getBoundingClientRect();
    const originX = panelRect.left + panel.clientLeft;
    const originY = panelRect.top + panel.clientTop;
    const margin = 8;
    const gap = 8;
    const left = Math.min(
      Math.max(margin, rect.left - originX + rect.width / 2 - popover.offsetWidth / 2),
      panel.clientWidth - popover.offsetWidth - margin,
    );
    let top = rect.bottom - originY + gap;
    let placement = "below";
    if (top + popover.offsetHeight > panel.clientHeight - margin && rect.top - originY - popover.offsetHeight - gap >= margin) {
      top = rect.top - originY - popover.offsetHeight - gap;
      placement = "above";
    }
    popover.style.left = `${left}px`;
    popover.style.top = `${top}px`;
    popover.dataset.placement = placement;
    popover.style.setProperty("--anchor-x", `${rect.left - originX + rect.width / 2 - left}px`);
  }
  document.addEventListener("click", async (e) => {
    const b = e.target.closest("button,a.brand");
    const activityPanel = e.target.closest(".activity-panel");
    if (!e.target.closest(".calendar-day") && !e.target.closest(".activity-popover"))
      closeActivityPopover(activityPanel || document);
    const row = e.target.closest("tr[data-solve]");
    if (row && !b) {
      if (!selectionInside(row)) openSolve(row.dataset.solve);
      return;
    }
    if (!b && e.target.closest(".rank-card.is-link")) {
      ranks();
      return;
    }
    if (!b || b.disabled) return;
    if (b.dataset.timerStyle) {
      chooseTimerStyle(b.dataset.timerStyle);
      return;
    }
    if (timerBusy() && !b.closest(".timer-surface")) return;
    if (b.matches("[data-copyable]") && selectionInside(b)) return;
    if (b.matches("a.brand")) {
      e.preventDefault();
      navigate("overview");
      return;
    }
    if (b.dataset.view) {
      navigate(b.dataset.view);
      b.blur();
      return;
    }
    if (b.dataset.category) {
      pref.active = b.dataset.category;
      demo = null;
      latestId = null;
      resetLibrary();
      savePref();
      render();
      return;
    }
    if (b.dataset.solve) {
      openSolve(b.dataset.solve);
      return;
    }
    if (b.dataset.stat) {
      if (b.dataset.stat === "mean") openMean();
      else if (b.dataset.stat === "best") {
        const best = solves().reduce((a, s) => Number.isFinite(C.value(s)) && (!a || C.value(s) < C.value(a)) ? s : a, null);
        if (best) openSolve(best.id);
      } else openAverage(b.dataset.stat === "ao5" ? 5 : 12);
      return;
    }
    if (b.dataset.averageSolve && averageDrawer) {
      const n = averageDrawer.n;
      openAverage(n, b.dataset.averageSolve);
      $(`[data-average-solve="${b.dataset.averageSolve}"]`)?.focus({ preventScroll: true });
      return;
    }
    if (b.dataset.dayInfo) {
      const panel = b.closest(".activity-panel"), popover = $(".activity-popover", panel);
      if (!panel || !popover) return;
      const wasOpen = b.classList.contains("is-selected") && !popover.hidden;
      closeActivityPopover(panel);
      if (wasOpen) return;
      const count = Number(b.dataset.dayCount) || 0;
      b.classList.add("is-selected");
      b.setAttribute("aria-expanded", "true");
      popover.innerHTML = `<strong>${count.toLocaleString()} ${count === 1 ? "solve" : "solves"}</strong><span>${esc(b.dataset.dayDate)}</span>`;
      popover.setAttribute("aria-label", b.dataset.dayInfo);
      const landing = getComputedStyle(popover).display === "none";
      popover.classList.toggle("is-landing", landing);
      popover.hidden = false;
      positionActivityPopover(b, popover, panel);
      if (landing) { void popover.offsetWidth; popover.classList.remove("is-landing"); }
      return;
    }
    if (b.hasAttribute("data-penalty")) {
      penalty(b.dataset.id, b.dataset.penalty);
      return;
    }
    if (b.dataset.delete) {
      requestDeleteSolve(b.dataset.delete);
      return;
    }
    if (b.dataset.trend) {
      pref.trend = b.dataset.trend;
      savePref();
      $$("[data-trend]").forEach((x) =>
        x.classList.toggle("active", x.dataset.trend === pref.trend),
      );
      if ($("#trend-name")) $("#trend-name").textContent = pref.trend;
      mountTrend();
      return;
    }
    if (b.dataset.previewSize) {
      const size = Number(b.dataset.previewSize);
      if (size !== previewSize) selectPreview(size);
      return;
    }
    if (b.dataset.cubeStep) {
      stepCubeModel(Number(b.dataset.cubeStep));
      return;
    }
    if (b.dataset.cubePalette || b.dataset.cubeFinish || b.dataset.cubeCore || b.dataset.cubeCross) {
      const previousCross = pref.cubeCross;
      if (Object.hasOwn(CUBE_PALETTES, b.dataset.cubePalette ?? "")) pref.cubePalette = b.dataset.cubePalette;
      if (Object.hasOwn(CUBE_CORES, b.dataset.cubeCore ?? "")) pref.cubeCore = b.dataset.cubeCore;
      if (Object.hasOwn(CUBE_CROSSES, b.dataset.cubeCross ?? "")) pref.cubeCross = b.dataset.cubeCross;
      if (Object.hasOwn(CUBE_MODELS, b.dataset.cubeFinish ?? "")) pref.cubeFinish = b.dataset.cubeFinish;
      applyCubeSelection(b.dataset.cubeCross ? previousCross : null);
      return;
    }
    if (b.dataset.studioTab) {
      lightingTab = b.dataset.studioTab;
      $$("[data-studio-tab]").forEach(tab => {
        const active = tab.dataset.studioTab === lightingTab;
        tab.classList.toggle("active", active);
        tab.setAttribute("aria-selected", String(active));
      });
      $$("[data-studio-pane]").forEach(pane => (pane.hidden = pane.dataset.studioPane !== lightingTab));
      return;
    }
    if (b.dataset.studioPalette && lightingState && Object.hasOwn(CUBE_PALETTES, b.dataset.studioPalette)) {
      lightingState.cubePalette = pref.cubePalette = b.dataset.studioPalette;
      savePref();
      $$('[data-studio-palette]').forEach(el => el.setAttribute("aria-pressed", String(el.dataset.studioPalette === pref.cubePalette)));
      $$('[data-studio-cross]').forEach(el => {
        const swatch = $("i", el);
        if (swatch) swatch.style.background = CUBE_PALETTES[pref.cubePalette].colors[el.dataset.studioCross];
      });
      lightingScene?.setAppearance();
      return;
    }
    if (b.dataset.studioCore && lightingState && Object.hasOwn(CUBE_CORES, b.dataset.studioCore)) {
      lightingState.cubeCore = pref.cubeCore = b.dataset.studioCore;
      savePref();
      $$('[data-studio-core]').forEach(el => el.setAttribute("aria-pressed", String(el.dataset.studioCore === pref.cubeCore)));
      $$("[data-core-name]").forEach(el => (el.textContent = CUBE_CORES[pref.cubeCore].label));
      lightingScene?.setAppearance();
      return;
    }
    if (b.dataset.studioCross && lightingState && Object.hasOwn(CUBE_CROSSES, b.dataset.studioCross)) {
      const previousCross = lightingState.cubeCross;
      lightingState.cubeCross = pref.cubeCross = b.dataset.studioCross;
      savePref();
      $$('[data-studio-cross]').forEach(el => el.setAttribute("aria-pressed", String(el.dataset.studioCross === pref.cubeCross)));
      lightingScene?.animateCross(previousCross, lightingState.cubeCross);
      blindCtl?.appearanceChanged(previousCross !== pref.cubeCross);
      return;
    }
    if (b.dataset.settingsSection) {
      showSettingsSection(b.dataset.settingsSection);
      return;
    }
    if (b.dataset.mean) {
      pref.timerMeanRange = b.dataset.mean;
      savePref();
      keepPanel = true;
      render();
      openMean();
      return;
    }
    if (b.dataset.themeChoice) {
      pref.theme = b.dataset.themeChoice;
      savePref();
      crossFade(applyTheme);
      return;
    }
    if (b.dataset.accentChoice) {
      pref.accent = b.dataset.accentChoice;
      savePref();
      crossFade(applyTheme);
      return;
    }
    if (b.dataset.trainerView) {
      pref.trainerView = b.dataset.trainerView;
      savePref();
      $$('[data-trainer-view]').forEach((button) => {
        const active = button.dataset.trainerView === pref.trainerView;
        button.classList.toggle("active", active);
        button.setAttribute("aria-pressed", String(active));
      });
      trainerThumbs.forEach((thumb) => {
        thumb.dataset.mode = pref.trainerView;
        if (thumb.firstElementChild) paintThumb(thumb);
      });
      return;
    }
    if (b.dataset.caseOpen) {
      const thumb = $("[data-case-thumb]", b);
      if (thumb?.dataset.suppressOpen === "true") {
        delete thumb.dataset.suppressOpen;
        return;
      }
      openCase(b.dataset.caseOpen);
      return;
    }
    if (b.dataset.trainMode) {
      setTrainMode(b.dataset.trainMode);
      return;
    }
    if (caseDrawer && (b.dataset.algPick || b.dataset.algStar || b.dataset.algDelete)) {
      const set = algSets().find((x) => x.id === caseDrawer.setId),
        entry = set?.cases.find((c) => c.id === caseDrawer.caseId);
      if (!entry) return;
      if (b.dataset.algDelete) removeAlgorithm(entry, b.dataset.algDelete);
      else {
        const algId = b.dataset.algPick || b.dataset.algStar;
        if (b.dataset.algStar) {
          entry.favoriteId = algId;
          persist(false, false, setsChanged());
        }
        caseDrawer.algId = algId;
        drawCaseDialog();
      }
      return;
    }
    if (b.dataset.cube) {
      const s = drawerScene || scene;
      if (!s) return;
      if (b.dataset.cube === "first") s.seek(0);
      else if (b.dataset.cube === "last") s.seek(s.moves.length);
      else if (b.dataset.cube === "play") s.play();
      else {
        s.playing = false;
        await s.step(b.dataset.cube === "next" ? 1 : -1);
      }
      return;
    }
    if (b.dataset.move) {
      (drawerScene || scene)?.seek(+b.dataset.move);
      return;
    }
    switch (b.dataset.action) {
      case "practice":
        navigate("timer");
        if (demo || !active()) openCategory();
        break;
      case "category":
        if (timerBusy()) { e.target.value = active()?.id || ""; return; }
        openCategory();
        break;
      case "import":
        $("#file-input").click();
        break;
      case "export":
        exportCurrent();
        break;
      case "manual":
        manual();
        break;
      case "new-scramble":
        newScramble();
        break;
      case "keep-short":
        keepShortSolve();
        break;
      case "drop-short":
        dropShortSolve();
        break;
      case "copy":
        copyScramble();
        break;
      case "account":
        account.open();
        break;
      case "backup":
        backUp();
        break;
      case "restore":
        $("#backup-input").click();
        break;
      case "export-video":
        exportSolveVideo();
        break;
      case "copy-reconstruction":
        copyText(solves().find(s => s.id === drawerId)?.reconstruction?.moves.map(event => event.move).join(" ") || "");
        break;
      case "close-dialog":
        closeDialog();
        break;
      case "help":
        help();
        break;
      case "effects-demo":
        closeDialog(true);
        navigate("effects");
        break;
      case "exit-effects":
        navigate("timer");
        break;
      case "play-effect":
        playDemoEffect();
        break;
      case "manage":
        manage();
        break;
      case "new-set":
        newSet();
        break;
      case "manage-set":
        manageSet();
        break;
      case "manage-case":
        manageCase();
        break;
      case "delete-case":
        deleteCase();
        break;
      case "delete-set":
        confirmDeleteSet();
        break;
      case "confirm-delete-set":
        deleteSet();
        break;
      case "restore-sets":
        restoreSets();
        break;
      case "new-group":
        newGroup();
        break;
      case "new-case":
        newCaseDialog(b.dataset.group || "");
        break;
      case "clear-selection":
        trainerSelection.clear();
        render();
        break;
      case "select-all":
        for (const entry of activeSet()?.cases || []) trainerSelection.add(entry.id);
        render();
        break;
      case "train":
        openTrainDialog();
        break;
      case "end-round":
        endRound();
        break;
      case "delete-category":
        confirmDeleteCategory();
        break;
      case "confirm-delete-category":
        deleteCategory();
        break;
      case "confirm-delete-solve":
        deleteSolve(b.dataset.id);
        break;
      case "storage":
        storage();
        break;
      case "connect-folder":
        await connectFolder();
        break;
      case "retry-save":
        await persist();
        if (!writeError) closeDialog();
        break;
      case "virtual-category":
        addVirtualCategory();
        break;
      case "settings":
        settings();
        break;
      case "appearance":
        appearance();
        break;
      case "lighting-studio":
        await lightingStudio();
        break;
      case "studio-exit":
        exitLightingStudio();
        break;
      case "studio-use-realistic":
        if (lightingState) {
          pref.cubeFinish = "tiles";
          savePref();
          await lightingStudio({ ...lightingState, cubeFinish: "tiles" });
        }
        break;
      case "studio-reset-tuning": {
        if (!lightingState) break;
        const defaults = cubeStudio.cubeTuning(lightingState.cubeFinish, lightingState.cubeEnvironment, true);
        lightingState.values = Object.fromEntries(Object.keys(LIGHTING_CONTROLS).map(key => [key, defaults[key]]));
        applyLightingControls();
        $("#lighting-save-status").textContent = "Renderer defaults restored in the preview. Hardcode to keep them.";
        break;
      }
      case "studio-confirm-open":
        toggleStudioConfirmation(true);
        break;
      case "studio-confirm-cancel":
        toggleStudioConfirmation(false);
        break;
      case "studio-confirm-save":
        await saveLightingCalibration();
        break;
      case "theme":
        pref.theme = resolvedTheme() === "dark" ? "light" : "dark";
        savePref();
        crossFade(applyTheme);
        break;
      case "demo":
        loadDemo();
        break;
      case "exit-demo":
        demo = null;
        render();
        break;
      case "recovery":
        showDialog(
          "Recover files",
          `<p>These files contain the unsaved copy from your previous session. Download each, then import into a new category to compare and recover.</p><div class="file-list">${recovery.categories.map((c, i) => `<div>${esc(c.name)} · ${c.solves.length} solves <button class="btn-link" data-recover="${i}">Download CSV</button></div>`).join("")}</div>`,
        );
        $$("[data-recover]").forEach(
          (b) =>
            (b.onclick = () => {
              const c = recovery.categories[+b.dataset.recover];
              download(c.name + "-recovered.csv", C.exportCSV(c.solves));
            }),
        );
        break;
    }
  });
  function isCopyableTarget(target) {
    const element = target?.nodeType === 1 ? target : target?.parentElement;
    return Boolean(element?.closest?.("[data-copyable]"));
  }
  document.addEventListener("contextmenu", (e) => {
    if (!isCopyableTarget(e.target)) e.preventDefault();
  });
  document.addEventListener("selectstart", (e) => {
    if (!isCopyableTarget(e.target)) e.preventDefault();
  });
  document.addEventListener("dragstart", (e) => e.preventDefault());
  document.addEventListener("change", async (e) => {
    if (e.target.dataset.caseCheck) {
      pickCase(e.target.dataset.caseCheck, e.target.checked);
      return;
    }
    if (e.target.dataset.groupCheck !== undefined) {
      pickGroup(e.target.dataset.groupCheck, e.target.checked);
      return;
    }
    const key = e.target.dataset.control;
    if (!key || timerBusy()) return;
    switch (key) {
      case "studio-environment":
        if (lightingState && Object.hasOwn(CUBE_ENVIRONMENTS, e.target.value)) {
          pref.cubeEnvironment = e.target.value;
          savePref();
          await lightingStudio({ ...lightingState, cubeEnvironment: e.target.value });
        }
        return;
      case "studio-model":
        if (lightingState && Object.hasOwn(CUBE_MODELS, e.target.value)) {
          pref.cubeFinish = e.target.value;
          savePref();
          await lightingStudio({ ...lightingState, cubeFinish: e.target.value });
        }
        return;
      case "studio-quality":
        if (lightingState && Object.hasOwn(CUBE_QUALITY, e.target.value)) {
          pref.cubeQuality = e.target.value;
          savePref();
          await lightingStudio({ ...lightingState, cubeQuality: e.target.value });
        }
        return;
      case "studio-wear":
        if (lightingState) {
          pref.cubeWear = e.target.checked;
          savePref();
          await lightingStudio({ ...lightingState, cubeWear: e.target.checked });
        }
        return;
      case "cube-quality":
      case "cube-environment": {
        const [table, field] = key === "cube-quality" ? [CUBE_QUALITY, "cubeQuality"] : [CUBE_ENVIRONMENTS, "cubeEnvironment"];
        if (Object.hasOwn(table, e.target.value)) {
          pref[field] = e.target.value;
          applyCubeSelection();
        }
        return;
      }
      case "cube-logos":
        pref.cubeLogos = e.target.checked;
        savePref();
        cubeStudio?.setLogos(pref.cubeLogos);
        if (view === "trainer") trainerThumbs.forEach(paintThumb);
        return;
      case "cube-floor-shadow":
        pref.cubeFloorShadow = e.target.checked;
        savePref();
        cubeStudio?.setFloorShadow(pref.cubeFloorShadow);
        return;
      case "cube-wear":
        pref.cubeWear = e.target.checked;
        applyCubeSelection();
        return;
      case "video-record-inspection":
        pref.videoRecordInspection = e.target.checked;
        savePref();
        return;
      case "video-recording":
        pref.videoRecording = e.target.checked;
        videoCapture.error = "";
        savePref();
        if (pref.videoRecording) await ensureCameraReady();
        else {
          discardVideoRecording();
          stopCameraStream();
          refreshCameraSettingsUI();
        }
        return;
      case "camera-device":
        pref.cameraDeviceId = e.target.value;
        videoCapture.error = "";
        savePref();
        refreshCameraSettingsUI(true);
        await ensureCameraReady();
        return;
      case "video-resolution":
        if (!Object.hasOwn(VIDEO_RESOLUTIONS, e.target.value)) return;
        pref.videoResolution = e.target.value;
        videoCapture.error = "";
        savePref();
        refreshCameraSettingsUI(true);
        await ensureCameraReady();
        return;
      case "video-max-seconds": {
        const seconds = Math.round(Number(e.target.value));
        pref.videoMaxSeconds = Number.isFinite(seconds) && seconds > 0 ? Math.min(3600, seconds) : 0;
        e.target.value = pref.videoMaxSeconds || "";
        savePref();
        return;
      }
      case "video-fps":
        if (!VIDEO_FPS.includes(Number(e.target.value))) return;
        pref.videoFps = Number(e.target.value);
        videoCapture.error = "";
        savePref();
        refreshCameraSettingsUI(true);
        await ensureCameraReady();
        return;
      case "demo-effect":
        playDemoEffect();
        return;
      case "alg-set":
        if (e.target.value === "__virtual__") { addVirtualCategory(); return; }
        if (e.target.value === "__new__") {
          e.target.value = activeSet()?.id || "";
          newSet();
          return;
        }
        pref.trainerSet = e.target.value;
        trainerSelection.clear();
        break;
      case "range":
        if (view === "insights") {
          pref.insightsRange = e.target.value;
          savePref();
          insightsCtl?.update();
          return;
        }
        pref.range = e.target.value;
        document.body.classList.add("changing");
        setTimeout(() => document.body.classList.remove("changing"), 700);
        break;
      case "category":
        if (e.target.value === "__new__") {
          render();
          openCategory();
          return;
        }
        pref.active = e.target.value;
        demo = null;
        latestId = null;
        resetLibrary();
        break;
      case "target": {
        const v = +e.target.value;
        if (!Number.isFinite(v) || v <= 0 || v > 3600) {
          toast("Choose a target above 0 and up to 3,600 seconds.", true);
          e.target.value = targetTime();
          return;
        }
        pref.targets[active().id] = v;
        break;
      }
      case "window": {
        const v = +e.target.value;
        if (!Number.isInteger(v) || v < 5 || v > 10000) {
          toast("Choose a window from 5 to 10,000 solves.", true);
          e.target.value = pref.window;
          return;
        }
        pref.window = v;
        break;
      }
      case "inspection":
        pref.inspection = e.target.checked;
        break;
      case "inspection-voice":
        pref.inspectionVoice = e.target.checked;
        break;
      case "scramble-animation":
        pref.scrambleAnimation = e.target.checked;
        break;
      case "reward-animations":
        pref.rewardAnimations = e.target.checked;
        applyRewardMotion();
        break;
      case "timer-mean":
        pref.timerMeanRange = e.target.value;
        savePref();
        keepPanel = true;
        render();
        openMean();
        return;
      case "cube-net":
        pref.cubeMode = e.target.checked ? "net" : "3d";
        break;
      case "press-start":
        pref.pressToStart = e.target.checked;
        break;
      case "mouse-click-start":
        pref.mouseClickStart = e.target.checked;
        break;
      case "hide-time":
        pref.hideTimeWhileSolving = e.target.checked;
        break;
      case "manual-input":
        pref.manualInput = e.target.checked;
        manualClear();
        break;
    }
    savePref();
    render();
  });
  document.addEventListener("input", (e) => {
    if (e.target.dataset.control === "trainer-speed") {
      // The slider reads left to right as slower to faster; the scene works in
      // milliseconds per move, so the two run opposite ways.
      pref.trainerSpeed = 300 - Number(e.target.value);
      savePref();
      if (drawerScene) drawerScene.moveDuration = pref.trainerSpeed;
      return;
    }
    if (e.target.name === "count" && $("#train-form")) {
      $("#train-note").textContent = trainNote(
        $("#train-form").dataset.mode,
        Number(e.target.value),
      );
      return;
    }
    const lightingKey = e.target.dataset.lightingControl;
    if (lightingKey && lightingState && LIGHTING_CONTROLS[lightingKey]) {
      lightingState.values[lightingKey] = Number(e.target.value);
      applyLightingControls();
      const status = $("#lighting-save-status");
      if (status) {
        status.classList.remove("error");
        status.textContent = "Preview changed. Hardcode when this frame feels right.";
      }
      return;
    }
  });
  // The page came from the local server, so that server has the library. Slow or busy is not
  // the same as missing: keep asking, and say so, instead of opening an empty app. Only a
  // server without the endpoint (a plain static host) means browser storage.
  async function loadLibrary(onWait) {
    const slow = setTimeout(() => onWait("Still opening your solves…"), 4000);
    try {
      for (let attempt = 0; ; attempt++) {
        try {
          const res = await fetch("/api/library", { signal: AbortSignal.timeout?.(60000) });
          if (res.status === 404) return null;
          const data = await res.json();
          if (res.ok && data.version === 1 && Array.isArray(data.categories)) return data;
          onWait(data.error || "Your solves could not be read. Trying again…");
        } catch {
          onWait("QBo’s local server is not answering. Trying again…");
        }
        await new Promise((resolve) => setTimeout(resolve, Math.min(5000, 400 * 2 ** attempt)));
      }
    } finally {
      clearTimeout(slow);
    }
  }
  async function init() {
    renderIcons();
    $("#main").innerHTML = `<div class="loading" role="status">${CUBE_THROBBER}<span id="loading-text"></span></div>`;
    startScrambler();
    let cached;
    try {
      cached = JSON.parse(localStorage.getItem(STORE) || "null");
      if (cached?.categories) state = cached;
    } catch {}
    if (location.protocol.startsWith("http")) {
      const data = await loadLibrary((text) => { const el = $("#loading-text"); if (el) el.textContent = text; });
      if (data) {
        server = true;
        serverPatches = Boolean(data.capabilities?.patch);
        dataLocation = data.location || null;
        delete data.capabilities;
        delete data.location;
        account?.start();
        // Solves that only this browser has (an old session opened without its server).
        const known = new Set([...data.categories, ...(data.archivedCategories || [])].flatMap((c) => c.solves.map((s) => s.id)));
        const strays = (cached?.categories || []).some((c) => c.solves?.some((s) => !known.has(s.id)));
        if (cached?.dirty && cached.revision === data.revision) {
          state = cached;
          persist();
        } else {
          if (cached?.dirty || strays) {
            recovery = cached;
            try {
              localStorage.setItem(STORE + ".recovery", JSON.stringify(cached));
            } catch {}
          }
          state = data;
        }
      }
    }
    if (!recovery)
      try {
        recovery = JSON.parse(
          localStorage.getItem(STORE + ".recovery") || "null",
        );
      } catch {}
    if (!state.categories.some((c) => c.id === pref.active))
      pref.active = state.categories[0]?.id || null;
    const [initial, inner = ""] = location.hash.slice(1).split("/");
    if (initial === "insights") insightsPage = inner;
    if (
      ["overview", "timer", "trainer", "blind", "solves", "insights", "effects"].includes(
        initial,
      )
    )
      view = initial;
    const migratedCategories = V.initialize(state, uid);
    if (initial === "play") {
      view = "timer";
      pref.active = state.categories.find(V.isVirtual)?.id || pref.active;
      history.replaceState(null, "", "#timer");
    }
    if (!pref.active) pref.active = state.categories[0]?.id || null;
    const seeded = [seedAlgSets(), seedBlindSchemes()].some(Boolean);
    if (seeded || migratedCategories) persist();
    savePref();
    render();
    warmCubeStudio();
    globalThis.navigator?.mediaDevices?.addEventListener?.("devicechange", () => {
      listCameraDevices();
      if (pref.videoRecording && !cameraStreamLive()) ensureCameraReady();
    });
    if (pref.videoRecording) ensureCameraReady();
  }
  init();
})();
