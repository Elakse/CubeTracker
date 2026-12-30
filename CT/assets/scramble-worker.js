// Random-state scrambles off the UI thread, by the WCA's rules: every state equally likely (4b3), chosen with
// a cryptographic source, and none that is solved or one turn away from it (4b3b).
// Kociemba two-phase solving is cubejs, MIT licensed. The 2x2 and the 4x4 have their own solvers.
importScripts("core.js", "scramble-2x2.js", "vendor/cube.js", "vendor/solve.js");
// cubejs shuffles with Math.random; here, and only here, that draws from the system's secure source.
Math.random = CT.secureRandom;
Cube.initSolver();
const SOLVED = new Cube().asString(), TURNS = [..."URFDLB"].flatMap((face) => [face, `${face}2`, `${face}'`]);
const tooClose = (cube) => cube.asString() === SOLVED || TURNS.some((turn) => cube.clone().move(turn).asString() === SOLVED);
function threeByThree() {
  let target;
  do target = Cube.random(); while (tooClose(target));
  const algorithm = Cube.inverse(target.solve());
  // Verify the generated sequence reconstructs the exact chosen random state.
  if (new Cube().move(algorithm).asString() !== target.asString()) throw new Error("Scramble verification failed.");
  return algorithm;
}
// The 4x4's solver builds its tables the first time, a second or two; the page gives it a worker of its own.
function fourByFour() {
  if (!self.ThreePhase) importScripts("vendor/threephase.js");
  const cube = ThreePhase.randomCube(CT.secureRandom);
  return CT.collapse(ThreePhase.scrambleFor(cube, (stickers) => Cube.fromString(stickers).solve()));
}
const GENERATORS = { "2x2": () => CT2x2.scramble(CT.secureRandom), "3x3": threeByThree, "4x4": fourByFour };
self.onmessage = (event) => {
  const puzzle = event?.data?.puzzle ?? "3x3";
  try {
    const algorithm = GENERATORS[puzzle]();
    self.postMessage({ puzzle, algorithm });
  } catch (e) {
    self.postMessage({ puzzle, error: e.message });
  }
};
