const { test } = require("node:test"), assert = require("node:assert/strict");
const B = require("../assets/backup.js");
let n = 0; const id = () => `new-${++n}`;
const solve = (id, minute, over) => ({ id, rawMs: 9000, penalty: "", scramble: "R", date: minute == null ? null : new Date(Date.UTC(2026, 0, 1, 0, minute)).toISOString(), ...over });
const state = () => ({ version: 1, revision: 7, categories: [{ id: "a", name: "3x3", type: "physical", solves: [solve("1", 1), solve("3", 3, { note: "mine" })] }], algSets: [], blindSchemes: null, archivedCategories: [] });

test("a backup brings back everything, notes and real DNF times included", async () => {
  const from = state(); from.categories[0].solves.push(solve("9", 9, { penalty: "DNF", rawMs: 12345, note: "pop" }));
  const library = await B.unpack(await B.pack(from, { theme: "dark" })), to = state();
  B.replace(to, library, id);
  assert.deepEqual(to.categories, from.categories);
  assert.equal(to.revision, 7, "the revision belongs to this library, not to the file");
  assert.deepEqual(library.settings, { theme: "dark" });
});
test("adding keeps what is here and puts the rest where its date says", () => {
  const to = state();
  const added = B.add(to, { version: 1, categories: [{ id: "other", name: "3X3", solves: [solve("0", 0), solve("2", 2), solve("3", 3, { note: "theirs" })] }, { id: "o", name: "OH", solves: [solve("x", 1)] }, { id: "e", name: "Empty", solves: [] }] }, id);
  assert.equal(added, 3);
  assert.deepEqual(to.categories.map((c) => [c.name, c.solves.map((s) => s.id)]), [["3x3", ["0", "1", "2", "3"]], ["OH", ["x"]]]);
  assert.equal(to.categories[0].solves[3].note, "mine");
});
test("the phone's own virtual solves are kept apart from the computer's", () => {
  const to = state(); to.categories.push({ id: "v", name: "3x3 Virtual", type: "virtual", puzzle: "3x3", solves: [solve("v1", 1, { source: "virtual" })] });
  B.add(to, { version: 1, categories: [{ id: "p", name: "Virtual", type: "virtual", device: "phone", puzzle: "3x3", solves: [solve("p1", 1)] }] }, id);
  assert.deepEqual([to.categories.length, to.archivedCategories.length, to.archivedCategories[0].solves[0].source], [2, 1, "virtual"]);
});
test("anything else is refused with a clear reason", async () => {
  await assert.rejects(B.unpack(new Blob(["Index,Time"])), /not a QBo file/);
  await assert.rejects(B.unpack(new Blob(['{"version":2,"categories":[]}'])), /newer version/);
  await assert.rejects(B.unpack(new Blob(['{"version":1}'])), /not a QBo backup/);
});
