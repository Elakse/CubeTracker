// Random-state scrambles off the UI thread, by the WCA's rules: every state equally likely (4b3), chosen with
// a cryptographic source, and none that is solved or one turn away from it (4b3b).
// Kociemba two-phase solving is cubejs, MIT licensed.
importScripts("core.js", "vendor/cube.js", "vendor/solve.js");
// cubejs shuffles with Math.random; here, and only here, that draws from the system's secure source.
Math.random = CT.secureRandom;
Cube.initSolver();
const SOLVED = new Cube().asString(), TURNS = [..."URFDLB"].flatMap((face) => [face, `${face}2`, `${face}'`]);
const tooClose = (cube) => cube.asString() === SOLVED || TURNS.some((turn) => cube.clone().move(turn).asString() === SOLVED);
self.onmessage = () => {
  try {
    let target;
    do target = Cube.random(); while (tooClose(target));
    const algorithm = Cube.inverse(target.solve());
    // Verify the generated sequence reconstructs the exact chosen random state.
    if (new Cube().move(algorithm).asString() !== target.asString()) throw new Error("Scramble verification failed.");
    self.postMessage({ algorithm });
  } catch (e) {
    self.postMessage({ error: e.message });
  }
};
