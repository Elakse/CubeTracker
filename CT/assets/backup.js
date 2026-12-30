/* The whole library as one file (window.CTBackup): solves with their notes, real DNF times and moves, algorithm sets,
   lettering schemes and settings. A .qbo file is compressed JSON; the phone reads and writes the same one.
   Recordings are files of their own and are not inside.

     name(now)                         the file's name
     pack(state, settings, now)        -> Promise<Blob>
     unpack(blob)                      -> Promise<library>, or an error a person can read
     count(library)                    -> { solves, categories }
     add(state, library, id)           what is missing here is added, nothing here changes -> how many solves came
     replace(state, library, id)       the library becomes the one in the file
   `state` is the page's library object; add and replace change it in place. */
(function (root) {
  "use strict";
  const V = root.CTVirtual || require("./virtual.js");
  const FIELDS = ["categories", "algSets", "blindSchemes", "categoryTypesVersion", "archivedCategories"];
  const through = (blob, stream) => new Response(blob.stream().pipeThrough(stream)).blob();
  const every = (library) => [...library.categories, ...(library.archivedCategories || [])];
  /* Libraries written elsewhere may leave out what this app always has. */
  const tidy = (category, id) => {
    const type = category.type || "physical", virtual = type === "virtual";
    return { id: category.id || id(), name: category.name, type, ...(category.puzzle && (virtual || category.puzzle !== "3x3") ? { puzzle: category.puzzle } : virtual ? { puzzle: "3x3" } : {}),
      ...(category.device ? { device: category.device } : {}), solves: category.solves.map((solve) => ({ ...solve, id: solve.id || id(), ...(virtual ? { source: "virtual" } : {}) })) };
  };
  /* This app shows one virtual library per cube; any other is kept, out of sight. */
  function shelve(state) {
    const seen = new Set();
    state.archivedCategories ||= [];
    state.categories = state.categories.filter((category) => {
      if (!V.isVirtual(category)) return true;
      if (!seen.has(category.puzzle)) { seen.add(category.puzzle); return true; }
      state.archivedCategories.push(category);
      return false;
    });
  }
  const api = {
    name: (now = new Date()) => `QBo backup ${now.toLocaleDateString("sv-SE")}.qbo`,
    async pack(state, settings, now = new Date()) {
      const library = { app: "QBo", version: 1, made: now.toISOString(), ...Object.fromEntries(FIELDS.map((key) => [key, state[key] ?? null])), archivedCategories: state.archivedCategories || [], settings };
      return through(new Blob([JSON.stringify(library)]), new CompressionStream("gzip"));
    },
    async unpack(blob) {
      const [a, b] = new Uint8Array(await blob.slice(0, 2).arrayBuffer());
      let library;
      try { library = JSON.parse(await (a === 0x1f && b === 0x8b ? await through(blob, new DecompressionStream("gzip")) : blob).text()); }
      catch { throw new Error("This backup is damaged or is not a QBo file."); }
      if (library?.version > 1) throw new Error("This backup was made by a newer version of QBo.");
      if (!Array.isArray(library?.categories) || !every(library).every((category) => typeof category?.name === "string" && Array.isArray(category.solves))) throw new Error("This file is not a QBo backup.");
      return library;
    },
    count: (library) => ({ solves: every(library).reduce((sum, category) => sum + category.solves.length, 0), categories: every(library).filter((category) => category.solves.length).length }),
    add(state, library, id) {
      let added = 0;
      for (const [list, archived] of [[library.categories, false], [library.archivedCategories || [], true]])
        for (const incoming of list.map((category) => tidy(category, id))) {
          const same = (category) => V.typeOf(category) === V.typeOf(incoming) && (category.device || "") === (incoming.device || "");
          const home = every(state).find((category) => category.id === incoming.id && same(category)) || every(state).find((category) => same(category) && category.name.toLowerCase() === incoming.name.toLowerCase());
          if (!home) {
            if (!incoming.solves.length) continue;
            if (every(state).some((category) => category.id === incoming.id)) incoming.id = id();
            (archived ? (state.archivedCategories ||= []) : state.categories).push(incoming);
            added += incoming.solves.length;
            continue;
          }
          const known = new Set(home.solves.map((solve) => solve.id)), fresh = incoming.solves.filter((solve) => !known.has(solve.id));
          if (!fresh.length) continue;
          home.solves = merge(home.solves, fresh);
          added += fresh.length;
        }
      if (!state.algSets?.length && library.algSets) state.algSets = library.algSets;
      if (!state.blindSchemes?.length && library.blindSchemes) state.blindSchemes = library.blindSchemes;
      shelve(state);
      return added;
    },
    replace(state, library, id) {
      state.categories = library.categories.map((category) => tidy(category, id));
      state.archivedCategories = (library.archivedCategories || []).map((category) => tidy(category, id));
      state.algSets = library.algSets ?? null;
      state.blindSchemes = library.blindSchemes ?? null;
      state.categoryTypesVersion = library.categoryTypesVersion || 0;
      shelve(state);
    },
  };
  /* Both lists keep their own order; between them, the dates decide. Undated solves stay beside the one before them. */
  function merge(mine, theirs) {
    const dated = (list) => { let last = -Infinity; return list.map((solve) => { const at = Date.parse(solve.date); return { solve, at: last = Number.isFinite(at) ? Math.max(at, last) : last }; }); };
    const a = dated(mine), b = dated(theirs), out = [];
    let i = 0, j = 0;
    while (i < a.length || j < b.length) out.push((j >= b.length || (i < a.length && a[i].at <= b[j].at) ? a[i++] : b[j++]).solve);
    return out;
  }
  root.CTBackup = api;
  if (typeof module !== "undefined") module.exports = api;
})(globalThis);
