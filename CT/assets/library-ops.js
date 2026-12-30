/* What a saved change does to a library (window.CTLibraryOps). The page and the server run this same code:
   { op: "put", category, solve, index? }   adds a solve, or replaces the one with that id
   { op: "remove", category, id }
   { op: "algSets", value }  { op: "blindSchemes", value } */
(function (root) {
  "use strict";
  const allCategories = (library) => [...library.categories, ...(library.archivedCategories || [])];
  /* Applies validated operations in place, and says what it did to each solve so it can be written down. */
  function applyOps(library, ops) {
    const done = [];
    for (const change of ops) {
      if (change.op === "algSets" || change.op === "blindSchemes") { library[change.op] = change.value; done.push({ doc: change.op }); continue; }
      const category = allCategories(library).find((entry) => entry.id === change.category);
      if (!category) throw new Error("That category is not saved yet.");
      const id = change.op === "put" ? change.solve.id : change.id;
      // Recent solves change most, so look from the end.
      const at = category.solves.findLastIndex((solve) => solve.id === id);
      if (change.op === "remove") { if (at >= 0) { category.solves.splice(at, 1); done.push({ category, gone: id }); } continue; }
      if (at >= 0) category.solves[at] = change.solve;
      else if (Number.isInteger(change.index)) category.solves.splice(Math.max(0, Math.min(category.solves.length, change.index)), 0, change.solve);
      else category.solves.push(change.solve);
      done.push({ category, solve: change.solve, added: at < 0 });
    }
    return done;
  }
  const api = { allCategories, applyOps };
  root.CTLibraryOps = api;
  if (typeof module !== "undefined") module.exports = api;
})(globalThis);
