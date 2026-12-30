// Bake the same moulds for Android's Shape loader (Gl.kt). Run from CT.
import {writeFile} from "node:fs/promises";
import {DataUtils} from "../assets/vendor/three.module.js";
import {evenMould} from "../assets/even-cubes.js";

for (const size of [2,4]) {
  const {facesByName,bodies,seat} = evenMould(size);
  // Six unique painted faces plus the ABS assembly. Pose is baked per piece.
  const vertices = [], indices = [], parts = [];
  for (const batch of [...facesByName.values(),[...bodies,seat]]) {
    const start = indices.length;
    for (const geometry of batch) {
      const {position,normal,color,uv} = geometry.attributes;
      const seen = new Map();
      for (let j = 0; j < (geometry.index?.count ?? position.count); j++) {
        const i = geometry.index?.getX(j) ?? j;
        const v = Buffer.alloc(32);
        for (let axis = 0; axis < 3; axis++) {
          v.writeFloatLE(position.getComponent(i,axis),axis*4);
          v.writeInt8(Math.round(127*normal.getComponent(i,axis)),12+axis);
          v[16+axis] = color ? Math.round(250*color.getComponent(i,axis)) : 255;
        }
        for (let k = 0; k < 6; k++) v.writeUInt16LE(DataUtils.toHalfFloat(uv.getComponent(i,k%2)),20+k*2);
        const key = v.toString("hex");
        if (!seen.has(key)) { seen.set(key,vertices.length); vertices.push(v); }
        indices.push(seen.get(key));
      }
    }
    parts.push(start,indices.length-start);
  }
  const words = values => {
    const out = Buffer.alloc(values.length * 4);
    values.forEach((v,i) => out.writeUInt32LE(v,i*4));
    return out;
  };
  const file = new URL(`../../android/app/src/main/assets/cube/speedcube-${size}.bin`,import.meta.url);
  await writeFile(file,Buffer.concat([words([parts.length/2,vertices.length,indices.length,...parts]),...vertices,words(indices)]));
  console.log(size, vertices.length, indices.length/3);
}
