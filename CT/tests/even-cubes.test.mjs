import { test } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { evenMould, evenParts } from "../assets/even-cubes.js";


import { Vector3 } from "../assets/vendor/three.module.js";

function checkShell({ body, transform, caps }) {
  const { position, normal, uv } = body.attributes;
  const inv = transform.clone().invert();
  const point = i => new Vector3().fromBufferAttribute(position, i);
  const vertices = Array.from({ length: position.count }, (_, i) => point(i).applyMatrix4(inv));
  for (let j = 0; j < body.index.count; j += 3) {
    const [a,b,c] = body.index.array.subarray(j,j+3);
    const area = (uv.getX(b)-uv.getX(a))*(uv.getY(c)-uv.getY(a)) - (uv.getY(b)-uv.getY(a))*(uv.getX(c)-uv.getX(a));
    assert.ok(Math.abs(area) > 1e-12, "wear UVs span every wall");
    const outward = point(b).sub(point(a)).cross(point(c).sub(point(a)));
    assert.ok(outward.dot(new Vector3().fromBufferAttribute(normal,a)) > 0, "outward shell");
  }
  for (const cap of caps) {
    const ring = Array.from({length: cap.perimeter}, (_, i) =>
      new Vector3().fromBufferAttribute(cap.geo.attributes.position,i).applyMatrix4(inv));
    for (let i = 0; i < ring.length; i++) {
      const a = ring[i], b = ring[(i+1) % ring.length];
      const n = b.clone().sub(a).cross(cap.normal).normalize();
      const clearance = n.dot(a) - Math.max(...vertices.map(v => v.dot(n)));
      assert.ok(clearance > .0059, "body fits the cap's underside");
    }
  }
}

for (const size of [2, 4]) test(`Speedcube ${size} mould and Android shape`, async () => {
  const {facesByName, bodies, seat, pieces} = evenMould(size);
  const caps = [...facesByName.values()].flat();
  assert.equal(caps.length, 6 * size ** 2);
  assert.equal(bodies.length, size ** 3 - (size - 2) ** 3);
  const groups = [0, 0, 0, 0];
  for (const piece of pieces.values()) {
    groups[piece.caps.length]++;
    assert.ok(piece.pose.offset.length() > 0 && piece.pose.rotation.w < 1);
    checkShell(piece);
    const surfaces = [piece.body,...piece.caps.map(c => c.geo)];
    surfaces.forEach(g => g.computeBoundingBox());
    piece.bounds = surfaces.map(g => g.boundingBox).reduce((all, b) => all.union(b), piece.body.boundingBox.clone());
  }
  for (const piece of pieces.values()) for (let axis = 0; axis < 3; axis++) {
    const next = [...piece.grid];
    next[axis]++;
    const other = pieces.get(next.join(","));
    if (other) assert.ok(other.bounds.min.getComponent(axis) > piece.bounds.max.getComponent(axis), "adjacent pieces clear");
  }
  assert.deepEqual(groups, size === 2 ? [0,0,0,8] : [0,24,24,8]);
  for (const g of [...caps, ...bodies, seat]) {
    for (const attr of Object.values(g.attributes)) assert.ok(attr.array.every(Number.isFinite));
  }
  for (const attribute of ["uv","color"]) {
    const keys = caps.map(g => g.attributes[attribute].array.slice(-2).join(","));
    assert.equal(new Set(keys).size, caps.length);
  }
  const bytes = await readFile(new URL(`../../android/app/src/main/assets/cube/speedcube-${size}.bin`,import.meta.url));
  const parts = evenParts(size), count = 6 * size ** 2 + size ** 3 - (size - 2) ** 3 + 1;
  assert.equal(parts.length, count);
  const words = Array.from({length:3+2*count},(_,i)=>bytes.readUInt32LE(4*i));
  assert.equal(words[0],count);
  let cursor = 0;
  for (const [i, part] of parts.entries()) {
    const n = part.index?.count ?? part.attributes.position.count;
    assert.deepEqual(words.slice(3+2*i,5+2*i), [cursor,n]);
    cursor += n;
  }
  assert.equal(words[2],cursor);
  assert.equal(bytes.length,12 + 8*count + 32*words[1] + 4*words[2]);
});
