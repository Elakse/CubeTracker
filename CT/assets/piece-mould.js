// Moulding details shared by the live 3x3 and the even-size samples.
import * as T from "./vendor/three.module.js";

export function restPoses(offset = .009, tilt = .6) {
  let seed = 20260907;
  const next = () => { seed = (1664525 * seed + 1013904223) >>> 0; return seed / 2147483648 - 1; };
  const radians = tilt * Math.PI / 180;
  return () => ({
    offset: new T.Vector3(next() * offset, next() * offset, next() * offset),
    rotation: new T.Quaternion().setFromEuler(new T.Euler(next() * radians, next() * radians, next() * radians)),
  });
}

export function capVariants(count = 54) {
  // One entry per cap: its texture offset and tiny moulding-colour variation.
  // Deterministic, so a cube looks the same every time it is built.
  let seed = 991;
  const next = () => { seed = (1664525 * seed + 1013904223) >>> 0; return seed / 4294967296; };
  return Array.from({ length: count }, (_, index) => {
    const shift = [next(), next()];
    const tint = [1 + (next() - .5) * .035, 1 + (next() - .5) * .035, 1 + (next() - .5) * .035];
    // Unique film outlines without changing the scratch/tint random sequence.
    const chip = index;
    return { shift, tint, chip, cell: index % 9 };
  });
}

export const dot = (a, b) => a[0]*b[0] + a[1]*b[1] + a[2]*b[2];
const cross = (a, b) => [a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0]];
const unit = a => { const length = Math.hypot(...a); return a.map(v => v / length); };

// Clip each wall by all other half-spaces. Positions are local to the piece.
export function clippedBody(planes) {
  const positions = [], normals = [], uvs = [], indices = [];
  for (const plane of planes) {
    const n = plane.n;
    const reference = Math.abs(n[2]) < .9 ? [0, 0, 1] : [0, 1, 0];
    const u = unit(cross(reference, n)), v = cross(n, u);
    let polygon = [[-2,-2],[2,-2],[2,2],[-2,2]].map(([x,y]) => n.map((value, axis) => value * plane.d + u[axis]*x + v[axis]*y));
    for (const other of planes) {
      if (other === plane) continue;
      const clipped = [];
      for (let i = 0; i < polygon.length; i++) {
        const a = polygon[i], b = polygon[(i+1) % polygon.length];
        const da = dot(other.n, a) - other.d, db = dot(other.n, b) - other.d;
        if (da <= 1e-9) clipped.push(a);
        if ((da < -1e-9 && db > 1e-9) || (da > 1e-9 && db < -1e-9)) {
          const t = da / (da-db);
          clipped.push(a.map((value, axis) => value + (b[axis]-value)*t));
        }
      }
      polygon = clipped;
      if (polygon.length < 3) break;
    }
    if (polygon.length < 3) continue;
    const start = positions.length / 3;
    // A genuine 2D surface parameterization: both wall direction and depth
    // vary, so normal-map scratches never collapse into stretched streaks.
    for (const point of polygon) {
      positions.push(...point);
      normals.push(...n);
      uvs.push(dot(point, u)/.9 + .5, dot(point, v)/.9 + .5);
    }
    for (let i = 1; i < polygon.length-1; i++) {
      const a = polygon[i].map((value, axis) => value-polygon[0][axis]);
      const b = polygon[i+1].map((value, axis) => value-polygon[0][axis]);
      if (Math.hypot(...cross(a,b)) > 1e-7) indices.push(start, start+i, start+i+1);
    }
  }
  // Smooth only the shallow contour facets. The cap/side and intersecting
  // prism boundaries retain their hard normals and their exact right angles.
  const coincident = new Map();
  for (let i = 0; i < positions.length; i += 3) {
    const key = positions.slice(i, i+3).map(value => Math.round(value * 1e7)).join(",");
    if (!coincident.has(key)) coincident.set(key, []);
    coincident.get(key).push(i);
  }
  const flatNormals = normals.slice();
  for (const vertices of coincident.values()) for (const i of vertices) {
    const normal = flatNormals.slice(i, i+3), sum = [0,0,0];
    for (const j of vertices) {
      const adjacent = flatNormals.slice(j, j+3);
      if (dot(normal, adjacent) > .97) for (let axis = 0; axis < 3; axis++) sum[axis] += adjacent[axis];
    }
    const smooth = unit(sum);
    for (let axis = 0; axis < 3; axis++) normals[i+axis] = smooth[axis];
  }
  const geometry = new T.BufferGeometry();
  geometry.setAttribute("position", new T.Float32BufferAttribute(positions, 3));
  geometry.setAttribute("normal", new T.Float32BufferAttribute(normals, 3));
  geometry.setAttribute("uv", new T.Float32BufferAttribute(uvs, 2));
  geometry.setIndex(indices);
  return geometry;
}
