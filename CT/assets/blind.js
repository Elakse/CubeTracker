/* Blind screen: memo practice on a scrambled cube, and the lettering-scheme editor.
   The engine is blind-core.js; the app passes everything else in through `ctx`
   (cube scenes, persistence, scrambles), so this file knows nothing about storage. */
(function () {
  "use strict";
  const B = window.CT_BLIND;
  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => [...r.querySelectorAll(s)];
  const COLOR_NAMES = { U: "White", D: "Yellow", F: "Green", B: "Blue", R: "Red", L: "Orange" };
  const OPPOSITE = { U: "D", D: "U", F: "B", B: "F", R: "L", L: "R" };
  const PARITY_ICON = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M7 4 3 8l4 4M3 8h13M17 12l4 4-4 4M21 16H8"/></svg>';
  // Where the 3D editor turns the cube so a face is in view (standard orbit for U, F, R).
  const FACE_VIEWS = { U: [-25, -34], F: [-25, -34], R: [-25, -34], L: [-25, 56], B: [-25, -124], D: [28, -34] };
  const KIND_LABEL = { edge: "Edges", corner: "Corners" };

  /** The stickers of a piece read from one of them, e.g. "UFR" with the first face highlighted. */
  function pieceName(id) {
    return B.stickersOf(id).map(s => B.POS[s].face).join("");
  }
  const blankLetters = () => Object.fromEntries(B.LETTERED.map(id => [id, ""]));

  function create(root, ctx) {
    const { esc, icon } = ctx;
    let scene = null, resizeObserver = null, popover = null, orbitAnim = 0, disposed = false;
    const ui = {
      mode: "practice",
      scramble: ctx.scramble(),
      memo: { edge: "", corner: "" },
      result: null,
      solution: null,
      showing: "scramble",
      checkedMemo: null,
      session: { done: 0, correct: 0 },
      draft: null,
      selected: null,
      editView: "3d",
    };

    const pref = () => ctx.pref();
    const schemes = () => ctx.schemes();
    const scheme = () => schemes().find(s => s.id === pref().blindScheme) || schemes()[0];
    // The bottom colour is the app's cross colour (Appearance); only the front is chosen here.
    // Without a saved front, the cross's own hold decides it, as on every other cube in the app.
    const hold = () => {
      const cross = ctx.cross(), top = OPPOSITE[cross], saved = pref().blindFront;
      const front = saved && saved !== top && saved !== cross ? saved : B.stateFrom(ctx.crossRotation()).F4;
      return { top, front, cross };
    };
    const lettersOn = () => ui.mode === "edit" || pref().blindLetters;

    // ---------- markup ----------
    function holdButton() {
      const colors = ctx.colors(), { top, front } = hold();
      return `<button class="tool-btn blind-hold" data-blind="hold" aria-haspopup="true" aria-expanded="false" title="How you hold the cube: ${COLOR_NAMES[top]} top, ${COLOR_NAMES[front]} front"><span class="hold-glyph"><i style="background:${colors[top]}"></i><i style="background:${colors[front]}"></i></span><span class="hold-text">${COLOR_NAMES[top]} · ${COLOR_NAMES[front]}</span></button>`;
    }
    function holdPanel() {
      const colors = ctx.colors(), { top, front, cross } = hold();
      const fronts = Object.keys(COLOR_NAMES).filter(f => f !== top && f !== cross);
      return `<div class="hold-row"><span>Front</span><div class="cube-cross-options">${fronts.map(f => `<button data-blind="front" data-face="${f}" aria-pressed="${f === front}" title="${COLOR_NAMES[f]}"><i style="background:${colors[f]}"></i></button>`).join("")}</div></div><p class="hold-note"><i style="background:${colors[cross]}"></i>${COLOR_NAMES[cross]} cross, from Appearance</p>`;
    }
    function schemeSelect() {
      return `<select data-dd="compact" data-blind-control="scheme" aria-label="Lettering scheme">${schemes().map(s => `<option value="${esc(s.id)}"${s.id === scheme()?.id ? " selected" : ""}>${esc(s.name)}</option>`).join("")}<option value="__new__">+ New scheme…</option></select>`;
    }
    function memoField(kind) {
      return `<label class="memo-field" data-kind="${kind}"><span class="memo-head"><svg class="memo-kind" viewBox="0 0 15 15" aria-label="${KIND_LABEL[kind]}">${[0,1,2].flatMap(y => [0,1,2].map(x => `<rect x="${x*5+.4}" y="${y*5+.4}" width="4.2" height="4.2" rx="1.2" class="${(x+y)%2 === (kind === "edge" ? 1 : 0) && !(x===1&&y===1) ? "on" : ""}"/>`)).join("")}</svg><b data-count="${kind}"></b></span><span class="memo-display" data-display="${kind}"></span><input class="memo-input" data-memo="${kind}" autocomplete="off" autocapitalize="characters" spellcheck="false" aria-label="${KIND_LABEL[kind]} memo, type letters and - for parity" value="${esc(ui.memo[kind])}"></label>`;
    }
    function practiceMarkup() {
      const s = scheme();
      return `<div class="blind-shell" data-mode="practice">
        <header class="blind-top">
          <div class="blind-tools start">${schemeSelect()}${holdButton()}<div class="hold-panel">${holdPanel()}</div></div>
          <button class="blind-scramble" data-blind="new" title="New scramble">${esc(ui.scramble)}<span class="blind-refresh">${icon("reset")}</span></button>
          <div class="blind-tools end"><button class="tool-btn icon-btn" data-blind="letters" aria-pressed="${!!pref().blindLetters}" title="Show letters on the cube">${icon("type")}</button><button class="tool-btn icon-btn" data-blind="edit" title="Edit ${esc(s?.name || "scheme")}">${icon("edit")}</button></div>
        </header>
        <div class="blind-stage"><div id="blind-cube" class="blind-cube"></div><div class="blind-view-switch segmented" role="group" aria-label="Cube shows" hidden><button data-blind="show" data-show="scramble">Scramble</button><button data-blind="show" data-show="result">Your result</button></div></div>
        <div class="blind-dock">
          <div class="blind-verdict" aria-live="polite"></div>
          <div class="memo-row">${memoField("edge")}${memoField("corner")}<button class="btn btn-dark blind-check" data-blind="check" aria-label="Check" title="Check · Enter">${icon("check")}</button></div>
          <div class="blind-foot"><span class="blind-session"></span><span class="blind-method">${esc(B.method(s).label)} · <kbd>-</kbd> marks parity · <kbd>Enter</kbd> checks</span></div>
        </div>
      </div>`;
    }
    function editMarkup() {
      const d = ui.draft;
      return `<div class="blind-shell" data-mode="edit">
        <div class="blind-stage edit-stage"><div id="blind-cube" class="blind-cube"></div>
          <div class="segmented blind-edit-view" role="group" aria-label="Cube view"><button data-blind="edit-view" data-v="3d" class="${ui.editView === "3d" ? "active" : ""}">3D</button><button data-blind="edit-view" data-v="net" class="${ui.editView === "net" ? "active" : ""}">Net</button></div>
          <input class="edit-input" aria-label="Letter for the selected sticker" autocomplete="off" autocapitalize="characters" spellcheck="false">
        </div>
        <aside class="blind-inspector">
          <input class="scheme-name" data-blind-field="name" value="${esc(d.name)}" maxlength="60" placeholder="Scheme name" aria-label="Scheme name">
          <div class="cube-setting"><h3 class="group-label">Method</h3><select data-blind-control="method" aria-label="Method">${Object.entries(B.METHODS).map(([id, m]) => `<option value="${id}"${id === d.method ? " selected" : ""}>${m.label} — ${m.detail}</option>`).join("")}</select></div>
          <div class="edit-focus"></div>
          <p class="edit-hint">Click a sticker and type its letter; the next sticker is picked for you. <kbd>←</kbd> <kbd>→</kbd> move, <kbd>Backspace</kbd> clears.</p>
          <div class="edit-progress"></div>
          <div class="edit-problems"></div>
          <div class="edit-tools"><button class="btn btn-quiet" data-blind="fill-speffz">${icon("layers")}Fill from Speffz</button><button class="btn btn-quiet" data-blind="clear-letters">${icon("reset")}Clear</button>${d.id && schemes().length > 1 ? `<button class="btn btn-quiet" data-blind="delete-scheme">${icon("trash")}Delete</button>` : ""}</div>
          <div class="edit-actions"><button class="btn btn-quiet" data-blind="cancel-edit">Cancel</button><button class="btn btn-dark" data-blind="save-scheme">Save scheme${icon("arrow")}</button></div>
        </aside>
      </div>`;
    }

    // ---------- cube ----------
    function mountCube() {
      orbitAnimStop();
      scene?.destroy();
      const mount = $("#blind-cube", root);
      const standard = lettersOn();
      scene = ctx.scene(mount, { standard, pick: ui.mode === "edit" ? select : null });
      if (scene.invalid) return;
      if (ui.mode === "edit" && ui.editView === "net") scene.setMode("net");
      paint();
      fit();
    }
    function fit() {
      if (!scene || scene.invalid || scene.realistic || !scene.world) return;
      const box = $("#blind-cube", root).getBoundingClientRect(), side = Math.min(box.width, box.height);
      if (!side) return;
      // CSS zoom lays the stickers out at their final size, so letters stay crisp
      // (a scale transform would magnify a 44px raster).
      scene.world.style.zoom = Math.max(.7, Math.min(2.3, side / 300)).toFixed(3);
      scene.refit();
      scene.orbit();
    }
    function stateShown() {
      if (ui.mode === "edit") return B.scrambled("", hold().top, hold().front);
      if (ui.result && ui.showing === "result") return ui.result.state;
      return B.scrambled(ui.scramble, hold().top, hold().front);
    }
    function paint() {
      if (!scene || scene.invalid) return;
      const state = stateShown();
      scene.paintFacelets(id => state[id]);
      decorate();
    }
    function decorate() {
      if (!scene || scene.invalid) return;
      if (!lettersOn()) { scene.setLabels(null); return; }
      const source = ui.mode === "edit" ? ui.draft : scheme(), marks = {}, buffers = B.buffers(source);
      if (ui.mode === "edit") for (const id of B.validateScheme(ui.draft).duplicates) marks[id] = "repeat";
      for (const id of [...B.stickersOf(buffers.edge), ...B.stickersOf(buffers.corner)]) marks[id] ||= "buffer";
      if (ui.mode === "edit" && ui.selected) marks[ui.selected] = "selected";
      const labels = {};
      for (const id of B.LETTERED) labels[id] = B.normalizeLetter(source.letters[id]) || (ui.mode === "edit" ? "·" : "");
      scene.setLabels(labels, marks);
    }

    // ---------- practice ----------
    function renderMemo(kind) {
      const display = $(`[data-display="${kind}"]`, root);
      if (!display) return;
      const map = new Set(B.ORDER[kind].map(id => B.normalizeLetter(scheme().letters[id])).filter(Boolean));
      const groups = B.pairs(ui.memo[kind]);
      // Only the group being typed animates; the rest stay still on every keystroke.
      display.innerHTML = groups.map((g, i) => g.parity
        ? `<span class="memo-parity${i === groups.length - 1 ? " fresh" : ""}" title="Parity algorithm">${PARITY_ICON}</span>`
        : `<span class="memo-pair${i === groups.length - 1 ? " fresh" : ""}">${[...g.letters].map(ch => map.has(ch) ? esc(ch) : `<em title="Not in this scheme">${esc(ch)}</em>`).join("")}</span>`).join("")
        + '<i class="memo-caret"></i>' + (groups.length ? "" : `<span class="memo-hint">${kind === "edge" ? "edges" : "corners"}</span>`);
      const targets = B.tokenize(ui.memo[kind]).filter(t => t !== B.PARITY).length;
      $(`[data-count="${kind}"]`, root).textContent = targets ? targets : "";
    }
    function renderVerdict() {
      const box = $(".blind-verdict", root), sw = $(".blind-view-switch", root);
      if (!box) return;
      $$(".blind-view-switch button", root).forEach(b => b.classList.toggle("active", b.dataset.show === ui.showing));
      sw.hidden = !ui.result;
      root.querySelector(".blind-shell").dataset.verdict = ui.result ? (ui.result.solved ? "solved" : "wrong") : "";
      if (!ui.result) { box.innerHTML = ""; return; }
      const r = ui.result, parts = [];
      if (r.issues.length) parts.push(esc(r.issues[0]));
      else {
        if (r.wrong.edge) parts.push(`${r.wrong.edge} edge${r.wrong.edge === 1 ? "" : "s"}`);
        if (r.wrong.corner) parts.push(`${r.wrong.corner} corner${r.wrong.corner === 1 ? "" : "s"}`);
        if (parts.length) parts[parts.length - 1] += " off";
        if (r.parity.needed !== r.parity.written) parts.push(r.parity.needed ? "parity missing" : "parity not needed");
      }
      const solution = ui.solution
        ? `<span class="blind-solution"><small>A solution</small><span class="memo-display">${groupsHtml(ui.solution.edges)}</span><span class="memo-display">${groupsHtml(ui.solution.corners)}</span></span>`
        : `<button class="btn-link" data-blind="solution">Show a solution</button>`;
      box.innerHTML = r.solved
        ? `<strong class="verdict-ok">${icon("check")}Solved</strong><span>Enter for the next scramble</span>`
        : `<strong class="verdict-bad">${icon("close")}Not solved</strong><span>${parts.join(" · ")}</span>${solution}`;
    }
    function groupsHtml(text) {
      return B.pairs(text).map(g => g.parity ? `<span class="memo-parity">${PARITY_ICON}</span>` : `<span class="memo-pair">${esc(g.letters)}</span>`).join("") || '<span class="memo-hint">none</span>';
    }
    function renderSession() {
      const el = $(".blind-session", root);
      if (el) el.innerHTML = ui.session.done ? `<b>${ui.session.correct}</b> / ${ui.session.done} solved this session` : "";
    }
    function check() {
      const key = ui.memo.edge + "|" + ui.memo.corner;
      if (ui.result && ui.checkedMemo === key) { next(); return; }
      const { top, front } = hold();
      ui.result = B.check({ scramble: ui.scramble, top, front, scheme: scheme(), edges: ui.memo.edge, corners: ui.memo.corner });
      ui.checkedMemo = key;
      ui.solution = null;
      ui.session.done++;
      if (ui.result.solved) ui.session.correct++;
      ui.showing = "result";
      paint();
      renderVerdict();
      renderSession();
      const stage = $(".blind-stage", root);
      stage.classList.remove("verdict-pulse");
      void stage.offsetWidth;
      stage.classList.add("verdict-pulse");
    }
    function next() {
      ui.scramble = ctx.scramble();
      ui.memo = { edge: "", corner: "" };
      ui.result = ui.solution = ui.checkedMemo = null;
      ui.showing = "scramble";
      render();
      $('[data-memo="edge"]', root)?.focus();
    }
    function invalidateResult() {
      if (!ui.result) return;
      ui.result = ui.solution = ui.checkedMemo = null;
      ui.showing = "scramble";
      paint();
      renderVerdict();
    }

    // ---------- editor ----------
    function startEdit(source) {
      ui.draft = source
        ? { id: source.id, name: source.name, builtin: source.builtin || null, method: source.method || "op", letters: { ...blankLetters(), ...source.letters } }
        : { id: null, name: "", method: scheme()?.method || "op", letters: blankLetters() };
      ui.mode = "edit";
      ui.selected = B.LETTERED.find(id => !B.normalizeLetter(ui.draft.letters[id])) || B.LETTERED[0];
      render();
      focusEditor();
    }
    function focusEditor() { requestAnimationFrame(() => $(".edit-input", root)?.focus({ preventScroll: true })); }
    function select(id) {
      if (!B.LETTERED.includes(id)) return;
      ui.selected = id;
      decorate();
      renderInspector();
      showFace(B.POS[id].face);
      focusEditor();
    }
    function step(delta) {
      const i = B.LETTERED.indexOf(ui.selected);
      select(B.LETTERED[(i + delta + B.LETTERED.length) % B.LETTERED.length]);
    }
    function setLetter(letter) {
      if (!ui.selected) return;
      ui.draft.letters[ui.selected] = letter;
    }
    // Turns the 3D cube so the selected sticker's face is visible, unless it already is.
    function showFace(face) {
      if (!scene || scene.mode === "net" || scene.realistic) return;
      const rad = Math.PI / 180, n = { U: [0, -1, 0], D: [0, 1, 0], F: [0, 0, 1], B: [0, 0, -1], R: [1, 0, 0], L: [-1, 0, 0] }[face];
      const facing = (pitch, yaw) => {
        const z1 = -n[0] * Math.sin(yaw * rad) + n[2] * Math.cos(yaw * rad);
        return n[1] * Math.sin(pitch * rad) + z1 * Math.cos(pitch * rad);
      };
      if (facing(scene.pitch, scene.yaw) > .3) return;
      const [pitch, yawBase] = FACE_VIEWS[face];
      let yaw = yawBase;
      while (yaw - scene.yaw > 180) yaw -= 360;
      while (yaw - scene.yaw < -180) yaw += 360;
      tweenOrbit(pitch, yaw);
    }
    function orbitAnimStop() { cancelAnimationFrame(orbitAnim); orbitAnim = 0; }
    function tweenOrbit(pitch, yaw) {
      orbitAnimStop();
      const from = { pitch: scene.pitch, yaw: scene.yaw }, start = performance.now(), duration = matchMedia("(prefers-reduced-motion: reduce)").matches ? 0 : 420;
      const frame = now => {
        if (disposed || !scene) return;
        const t = duration ? Math.min(1, (now - start) / duration) : 1, e = 1 - Math.pow(1 - t, 3);
        scene.pitch = from.pitch + (pitch - from.pitch) * e;
        scene.yaw = from.yaw + (yaw - from.yaw) * e;
        scene.orbit();
        if (t < 1) orbitAnim = requestAnimationFrame(frame);
      };
      orbitAnim = requestAnimationFrame(frame);
    }
    function renderInspector() {
      const d = ui.draft, v = B.validateScheme(d);
      const focus = $(".edit-focus", root);
      if (focus && ui.selected) {
        const name = pieceName(ui.selected), letter = B.normalizeLetter(d.letters[ui.selected]);
        const buffers = B.buffers(d), isBuffer = B.samePiece(ui.selected, buffers.edge) || B.samePiece(ui.selected, buffers.corner);
        focus.innerHTML = `<div class="focus-letter${letter ? "" : " empty"}${v.duplicates.includes(ui.selected) ? " repeat" : ""}">${letter ? esc(letter) : "?"}</div><div class="focus-where"><strong><b>${name[0]}</b>${name.slice(1)}</strong><span>${B.kindOf(ui.selected) === "edge" ? "Edge" : "Corner"} sticker${isBuffer ? " · buffer" : ""}</span></div>`;
      }
      const total = kind => B.ORDER[kind].length, filled = kind => total(kind) - v.missing[kind];
      $(".edit-progress", root).innerHTML = ["corner", "edge"].map(kind => `<div class="edit-meter"><span>${KIND_LABEL[kind]}</span><b>${filled(kind)}<small>/${total(kind)}</small></b><i style="--p:${filled(kind) / total(kind)}"></i></div>`).join("");
      $(".edit-problems", root).innerHTML = v.duplicates.length ? `<p>${icon("warning")}Repeated letters are marked on the cube.</p>` : "";
      const save = $('[data-blind="save-scheme"]', root);
      if (save) save.disabled = !v.ok || !$(".scheme-name", root)?.value.trim();
    }
    function saveScheme() {
      const d = ui.draft, name = $(".scheme-name", root).value.trim();
      if (!name || !B.validateScheme(d).ok) return;
      if (schemes().some(s => s.id !== d.id && s.name.toLowerCase() === name.toLowerCase())) { ctx.toast("A scheme with this name already exists.", true); return; }
      const letters = Object.fromEntries(B.LETTERED.map(id => [id, B.normalizeLetter(d.letters[id])]));
      const saved = { id: d.id || ctx.uid(), name, method: d.method, letters, ...(d.builtin ? { builtin: d.builtin } : {}) };
      const list = schemes().some(s => s.id === saved.id) ? schemes().map(s => s.id === saved.id ? saved : s) : [...schemes(), saved];
      ctx.saveSchemes(list);
      ctx.savePref({ blindScheme: saved.id });
      ctx.toast(`${name} saved.`);
      leaveEdit();
    }
    function deleteScheme() {
      const d = ui.draft;
      if (!d?.id || schemes().length < 2) return;
      ctx.confirm(`Delete ${esc(d.name)}?`, "Its letters are removed from this workspace.", () => {
        ctx.saveSchemes(schemes().filter(s => s.id !== d.id));
        if (pref().blindScheme === d.id) ctx.savePref({ blindScheme: schemes()[0]?.id });
        leaveEdit();
      });
    }
    function leaveEdit() {
      ui.mode = "practice";
      ui.draft = ui.selected = null;
      invalidateResultSilently();
      render();
    }
    function invalidateResultSilently() { ui.result = ui.solution = ui.checkedMemo = null; ui.showing = "scramble"; }

    // ---------- render & events ----------
    function render() {
      orbitAnimStop();
      popover?.destroy();
      popover = null;
      root.innerHTML = ui.mode === "edit" ? editMarkup() : practiceMarkup();
      ctx.renderIcons?.(root);
      mountCube();
      if (ui.mode === "edit") { renderInspector(); return; }
      renderMemo("edge");
      renderMemo("corner");
      renderVerdict();
      renderSession();
      const anchor = $('[data-blind="hold"]', root), panel = $(".hold-panel", root);
      popover = window.FloatingPopover.create({ anchor, panel, restoreFocus: true });
    }
    function onClick(e) {
      const b = e.target.closest("[data-blind]");
      if (!b || !root.contains(b)) return;
      switch (b.dataset.blind) {
        case "new": next(); break;
        case "check": check(); break;
        case "letters": ctx.savePref({ blindLetters: !pref().blindLetters }); b.setAttribute("aria-pressed", String(!!pref().blindLetters)); mountCube(); break;
        case "hold": popover?.toggle(); break;
        case "front": {
          ctx.savePref({ blindFront: b.dataset.face });
          invalidateResultSilently();
          render();
          $('[data-blind="hold"]', root)?.focus();
          break;
        }
        case "show": ui.showing = b.dataset.show; paint(); renderVerdict(); break;
        case "solution": { const { top, front } = hold(); ui.solution = B.solution({ scramble: ui.scramble, top, front, scheme: scheme() }); renderVerdict(); break; }
        case "edit": startEdit(scheme()); break;
        case "edit-view":
          ui.editView = b.dataset.v;
          $$('[data-blind="edit-view"]', root).forEach(x => x.classList.toggle("active", x === b));
          scene?.setMode(ui.editView);
          if (ui.editView === "3d") fit();
          focusEditor();
          break;
        case "fill-speffz": ui.draft.letters = { ...B.speffzLetters() }; decorate(); renderInspector(); focusEditor(); break;
        case "clear-letters": ui.draft.letters = blankLetters(); select(B.LETTERED[0]); break;
        case "cancel-edit": leaveEdit(); break;
        case "save-scheme": saveScheme(); break;
        case "delete-scheme": deleteScheme(); break;
      }
    }
    function onChange(e) {
      const control = e.target.dataset.blindControl;
      if (control === "scheme") {
        if (e.target.value === "__new__") { e.target.value = scheme().id; startEdit(null); return; }
        ctx.savePref({ blindScheme: e.target.value });
        invalidateResultSilently();
        render();
      } else if (control === "method") {
        ui.draft.method = e.target.value;
        decorate();
        renderInspector();
        focusEditor();
      }
    }
    function onInput(e) {
      if (e.target.matches("[data-memo]")) {
        const kind = e.target.dataset.memo, clean = e.target.value.toUpperCase().replace(/\s+/g, "");
        if (clean !== e.target.value) e.target.value = clean;
        ui.memo[kind] = clean;
        renderMemo(kind);
        invalidateResult();
      } else if (e.target.matches(".scheme-name")) {
        ui.draft.name = e.target.value;
        renderInspector();
      } else if (e.target.matches(".edit-input")) {
        const typed = B.normalizeLetter(e.target.value.slice(-1));
        e.target.value = "";
        if (!typed || typed === B.PARITY) return;
        setLetter(typed);
        step(1);
      }
    }
    function onKey(e) {
      if (e.target.matches("[data-memo]")) {
        const input = e.target;
        if (e.key === "Enter") { e.preventDefault(); check(); }
        else if (["ArrowLeft", "Home"].includes(e.key)) e.preventDefault();
        requestAnimationFrame(() => input.setSelectionRange(input.value.length, input.value.length));
        return;
      }
      if (ui.mode !== "edit") return;
      if (e.key === "Escape" && !e.defaultPrevented) { e.preventDefault(); leaveEdit(); return; }
      if (!e.target.matches(".edit-input")) return;
      if (e.key === "Backspace") {
        e.preventDefault();
        if (B.normalizeLetter(ui.draft.letters[ui.selected])) { setLetter(""); decorate(); renderInspector(); }
        else { step(-1); setLetter(""); decorate(); renderInspector(); }
      } else if (e.key === "ArrowRight" || e.key === "ArrowDown") { e.preventDefault(); step(1); }
      else if (e.key === "ArrowLeft" || e.key === "ArrowUp") { e.preventDefault(); step(-1); }
      else if (e.key === "Enter") { e.preventDefault(); saveScheme(); }
    }
    root.addEventListener("click", onClick);
    root.addEventListener("change", onChange);
    root.addEventListener("input", onInput);
    root.addEventListener("keydown", onKey);
    if (typeof ResizeObserver === "function") {
      resizeObserver = new ResizeObserver(() => fit());
      resizeObserver.observe(root);
    }
    render();
    requestAnimationFrame(() => $('[data-memo="edge"]', root)?.focus({ preventScroll: true }));

    return {
      get editing() { return ui.mode === "edit"; },
      refresh() { render(); },
      // Appearance changed (palette, model or cross colour): rebuild the cube; a new cross re-holds it.
      appearanceChanged(crossChanged = false) {
        if (crossChanged) invalidateResultSilently();
        render();
      },
      destroy() {
        disposed = true;
        orbitAnimStop();
        popover?.destroy();
        resizeObserver?.disconnect();
        scene?.destroy();
        scene = null;
        ctx.release?.();
        root.removeEventListener("click", onClick);
        root.removeEventListener("change", onChange);
        root.removeEventListener("input", onInput);
        root.removeEventListener("keydown", onKey);
      },
    };
  }
  window.CTBlind = { create };
})();
