import * as T from "./vendor/three.module.js";
import { capVariants, clippedBody, dot, restPoses } from "./piece-mould.js";

// A whole cube spans three scene units. The inner tracks on the AoSu are narrower.
const moulds = {
  2: { cuts: [-1.5, 0, 1.5], gap: .021, inside: .344, rim: .069, bevel: .032, depth: .128 },
  4: { cuts: [-1.5, -.696, 0, .696, 1.5], gap: .018, inside: .146, rim: .044, bevel: .021, depth: .053, jitter: .9 },
};

// One injection-moulded cap, in the front face's frame. The outside shoulder
// recedes at 45 degrees to meet the other colour on a wing or corner.
function cap(mould, col, row, { shift, tint }) {
  const { cuts, gap, inside, rim, bevel, depth } = mould;
  const last = cuts.length - 2;
  const positions = [], colors = [], uv = [], triangles = [];
  const steps = 10, perimeter = 4 * (steps + 1);
  const profile = [[-depth, .009, .55], [-depth * .68, .002, .66], [-bevel, 0, .9]];
  for (let i = 1; i <= 6; i++) {
    const a = i * Math.PI / 12;
    profile.push([bevel * (Math.sin(a) - 1), bevel * (1 - Math.cos(a)), .9 + .1 * Math.sin(a)]);
  }
  // A narrow flat ring keeps the face normal independent from the shoulder.
  profile.push([0, bevel + .012, 1]);
  for (const [ring, [z, inset, shade]] of profile.entries()) {
    for (const [corner, [sx, sy]] of [[1,1],[-1,1],[-1,-1],[1,-1]].entries()) {
      const xEdge = col === (sx > 0 ? last : 0);
      const yEdge = row === (sy > 0 ? 0 : last);
      const outer = Number(xEdge) + Number(yEdge);
      const radius = Math.max(.006, (outer === 2 ? rim : outer ? rim * 1.55 : inside) - inset);
      const cut = edge => edge ? Math.max(-z, .56 * bevel) + inset * .45 + .002 : inset + gap / 2;
      const cx = cuts[col + Number(sx > 0)] - sx * (radius + cut(xEdge));
      const cy = -cuts[row + Number(sy < 0)] - sy * (radius + cut(yEdge));
      for (let i = 0; i <= steps; i++) {
        const a = (corner + i / steps) * Math.PI / 2;
        const x = cx + radius * Math.cos(a), y = cy + radius * Math.sin(a);
        const v = positions.length / 3;
        positions.push(x, y, 1.5 + z);
        colors.push(...tint.map(channel => channel * shade));
        uv.push(x / .9 + .5 + shift[0], y / .9 + .5 + shift[1]);
        if (ring) {
          const next = ring * perimeter + (v + 1) % perimeter;
          triangles.push(v - perimeter, next - perimeter, v, next - perimeter, next, v);
        }
      }
    }
  }
  const top = positions.length / 3 - perimeter;
  const cx = (cuts[col] + cuts[col + 1]) / 2, cy = -(cuts[row] + cuts[row + 1]) / 2;
  const centre = top + perimeter;
  positions.push(cx, cy, 1.5);
  colors.push(...tint);
  uv.push(cx / .9 + .5 + shift[0], cy / .9 + .5 + shift[1]);
  for (let i = 0; i < perimeter; i++) triangles.push(centre, top + i, top + (i + 1) % perimeter);
  const geo = new T.BufferGeometry();
  geo.setAttribute("position", new T.Float32BufferAttribute(positions, 3));
  geo.setAttribute("color", new T.Float32BufferAttribute(colors, 3));
  geo.setAttribute("uv", new T.Float32BufferAttribute(uv, 2));
  geo.setIndex(triangles);
  geo.computeVertexNormals();
  return { geo, perimeter };
}


// Order matches Android Face.entries. Each basis maps a front cap into its own face.
const faces = [
  ["U", [1,0,0], [0,0,-1]], ["R", [0,0,-1], [0,1,0]],
  ["F", [1,0,0], [0,1,0]], ["D", [1,0,0], [0,0,1]],
  ["L", [0,0,1], [0,1,0]], ["B", [-1,0,0], [0,1,0]],
];

function shell(piece, cuts, depth) {
  const planes = [];
  function wall(n, d) {
    const parallel = planes.find(p => dot(p.n, n) > 1 - 1e-10);
    if (parallel) parallel.d = Math.min(parallel.d, d);
    else planes.push({ n, d });
  }
  // Close the hidden backs. Each exposed side seats just inside its cap.
  piece.grid.forEach((lane, axis) => {
    for (const sign of [-1, 1]) {
      const n = [0, 0, 0];
      n[axis] = sign;
      const boundary = cuts[lane + Number(sign > 0)];
      wall(n, sign * (boundary - piece.pivot[axis]) - (Math.abs(boundary) === 1.5 ? depth * .94 : .014));
    }
  });
  // The first ring is the actual underside of the cap. Intersect the outlines
  // from all three colours of a corner, two of a wing, or one of a centre.
  for (const { geo, perimeter, normal } of piece.caps) {
    const points = Array.from({ length: perimeter }, (_, i) =>
      new T.Vector3().fromBufferAttribute(geo.attributes.position, i));
    for (let i = 0; i < perimeter; i++) {
      const a = points[i], b = points[(i + 1) % perimeter];
      const n = b.clone().sub(a).cross(normal).normalize();
      wall(n.toArray(), n.dot(a) - .006);
    }
  }
  return clippedBody(planes);
}

export function evenMould(size) {
  const mould = moulds[size];
  if (!mould) throw new RangeError("Unsupported preview size");
  const { cuts } = mould;
  const pieces = new Map(), facesByName = new Map();
  const variants = capVariants(6 * size * size);
  const jitter = mould.jitter ?? 1;
  const nextPose = restPoses(.009 * 3 / size * jitter, .6 * jitter);
  const mid = (size - 1) / 2;
  let index = 0, logo;
  for (const [name, right, up] of faces) {
    const x = new T.Vector3(...right), y = new T.Vector3(...up);
    const normal = x.clone().cross(y);
    const frame = new T.Matrix4().makeBasis(x, y, normal);
    const group = [];
    facesByName.set(name, group);
    for (let row = 0; row < size; row++) for (let col = 0; col < size; col++) {
      const grid = normal.toArray().map((n, axis) =>
        mid + n * mid + right[axis] * (col - mid) + up[axis] * (mid - row));
      const key = grid.join(",");
      if (!pieces.has(key)) {
        const pivot = grid.map(i => (cuts[i] + cuts[i + 1]) / 2);
        pieces.set(key, { grid, pivot, sticker: index, caps: [], pose: nextPose() });
      }
      const piece = pieces.get(key);
      const { geo, perimeter } = cap(mould, col, row, variants[index++]);
      geo.applyMatrix4(frame).translate(...piece.pivot.map(v => -v));
      piece.caps.push({ geo, perimeter, normal });
      group.push(geo);
      if (name === "U" && col === size / 2 && row === size / 2 - 1) logo = piece;
    }
  }
  const bodies = [];
  for (const piece of pieces.values()) {
    const body = shell(piece, cuts, mould.depth);
    // The same scratch map is sampled at a different origin on each shell.
    const uv = body.attributes.uv, shift = variants[bodies.length].shift;
    for (let i = 0; i < uv.count; i++) uv.setXY(i, uv.getX(i) + shift[0], uv.getY(i) + shift[1]);
    const { offset, rotation } = piece.pose;
    const centre = new T.Vector3(...piece.pivot).add(offset);
    const transform = new T.Matrix4().makeRotationFromQuaternion(rotation).setPosition(centre);
    piece.transform = transform;
    piece.body = body.applyMatrix4(transform);
    bodies.push(body);
    for (const {geo} of piece.caps) geo.applyMatrix4(transform);
  }
  const logoFrame = logo.transform.clone().multiply(new T.Matrix4().makeTranslation(0, 1.501 - logo.pivot[1], 0));
  const seat = new T.SphereGeometry(1.31, 32, 20);
  return { facesByName, bodies, seat, pieces, logoFrame, logoPiece: logo };
}

/* The parts of the Android shape, in the order its painter expects (Board and CubePainter.kt): a cap for each
   sticker, a body for each piece by its place (x, then y, then z), and the core. Each is where it rests when solved. */
export function evenParts(size) {
  const { facesByName, pieces, seat } = evenMould(size);
  const inOrder = [...pieces.values()].sort((a, b) => a.grid[0] - b.grid[0] || a.grid[1] - b.grid[1] || a.grid[2] - b.grid[2]);
  return [...[...facesByName.values()].flat(), ...inOrder.map((piece) => piece.body), seat];
}
