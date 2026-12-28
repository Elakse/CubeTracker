/* The GPU stage the reward effects are played on: one transparent WebGL canvas over the page, and nothing else.
   It knows how to fill it with a shader, how to draw pictures, cells and sparks on it, and how to turn a DOM text into a
   texture that sits exactly where the page draws it. It knows nothing about records or ranks (that is reward-fx.js and
   reward-ranks.js).
   Coordinates are CSS pixels, y down, in every JS call. Colours leave the shaders premultiplied; alpha 0 means "add light".
     CTStage.create(document) → null without WebGL 2, or
       { gl, W, H, show(), hide(), clear(), into(…), lighten(), program(name, fragment, vertex?), prepare(…), fill(program, uniforms), cells(…), sparks(…),
         picture(url), text(element, string), release(), drop() } */
(function (root) {
  "use strict";
  const NOISE = `
float hash(vec2 p){p=fract(p*vec2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
vec2 hash2(vec2 p){float n=hash(p);return vec2(n,hash(p+n+17.3));}
float noise(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*f*(f*(f*6.-15.)+10.);return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);}
float fbm(vec2 p){float s=0.,a=.5;mat2 m=mat2(.8,.6,-.6,.8)*2.03;for(int i=0;i<5;i++){s+=a*noise(p);p=m*p;a*=.5;}return s;}
float sm(float a,float b,float x){return smoothstep(a,b,x);}
vec3 bb(float h){return clamp(vec3(1.75*h,1.45*h*h-.12,1.35*h*h*h-.32),0.,1.6);}   /* hot metal: black, red, orange, straw, white */
vec3 rainbow(float t){vec3 c=vec3(exp(-pow((t-.10)/.25,2.))+.42*exp(-pow((t-1.)/.13,2.)),.95*exp(-pow((t-.44)/.22,2.)),1.1*exp(-pow((t-.80)/.23,2.)));return c/max(c.r,max(c.g,c.b));}   /* 0 red … 1 violet, as light */
`;
  const HEAD = `#version 300 es
precision highp float; out vec4 o; in vec2 v; uniform vec2 uRes; uniform float uT;
#define SRC(c,a) vec4((c)*(a),a)
${NOISE}`;
  /* v: CSS pixels, y down */
  const FULL = `#version 300 es
uniform vec2 uRes; out vec2 v; void main(){vec2 q=vec2(gl_VertexID&1,gl_VertexID>>1)*2.;v=vec2(q.x,1.-q.y)*uRes;gl_Position=vec4(q*2.-1.,0,1);}`;
  /* Cells cut from a rectangle, each a rigid body in space. aC: centre; aR: four random numbers; aE: 1 at the centre, 0 at the cut. */
  const CELLS = `#version 300 es
precision highp float; layout(location=0) in vec2 aP; layout(location=1) in vec2 aC; layout(location=2) in vec4 aR; layout(location=3) in float aE;
uniform vec2 uRes; uniform vec4 uBox; uniform float uT; out vec2 v,q; out vec3 n; out vec4 r; out float e,depth;
mat3 turn(vec3 a){vec3 s=sin(a),c=cos(a);return mat3(c.y*c.z,c.y*s.z,-s.y, s.x*s.y*c.z-c.x*s.z,s.x*s.y*s.z+c.x*c.z,s.x*c.y, c.x*s.y*c.z+s.x*s.z,c.x*s.y*s.z-s.x*c.z,c.x*c.y);}
/* where a cell is: fills in its offset (px, z towards you) and its turn (radians) */
void move(vec2 c,vec4 r,out vec3 at,out vec3 spin);
void main(){vec2 c=(aC-.5)*uBox.zw,p=(aP-aC)*uBox.zw;vec3 at,spin;move(c,aR,at,spin);mat3 m=turn(spin);vec3 w=vec3(c,0)+at+m*vec3(p,0);float k=900./max(60.,900.-w.z);vec2 s=uBox.xy+uBox.zw*.5+w.xy*k;
q=aP;n=m*vec3(0,0,1);r=aR;e=aE;depth=w.z;v=s;gl_Position=vec4(s/uRes*vec2(2,-2)+vec2(-1,1),0,1);}
`;
  /* Sparks fly on their own: launch and life go to the card once, the flight is worked out there. */
  const SPARKS = `#version 300 es
precision highp float; layout(location=0) in vec4 aA; layout(location=1) in vec4 aB; layout(location=2) in vec4 aD;
uniform vec2 uRes; uniform float uT,uStretch; out vec2 q; out vec2 h;
void main(){float t=(uT-aB.x)/aB.y;vec2 c=vec2(gl_VertexID&1,gl_VertexID>>1)*2.-1.;if(t<0.||t>1.){gl_Position=vec4(9);return;}
float s=uT-aB.x,k=max(.001,aB.w),d=exp(-k*s);vec2 p=aA.xy+aA.zw*(1.-d)/k+vec2(sin(s*aD.z+aD.w*6.3)*aD.y,.5*aD.x*s*s),u=aA.zw*d+vec2(cos(s*aD.z+aD.w*6.3)*aD.y*aD.z,aD.x*s);
float L=length(u),z=aB.z;vec2 a=L>1.?u/L:vec2(1,0);vec2 w=a*c.x*(z+L*uStretch)+vec2(-a.y,a.x)*c.y*z;q=c;h=vec2(t,aD.w);gl_Position=vec4((p+w)/uRes*vec2(2,-2)+vec2(-1,1),0,1);}`;

  function create(doc) {
    const canvas = doc.createElement("canvas"); canvas.className = "reward-stage"; canvas.hidden = true; canvas.setAttribute("aria-hidden", "true");
    const gl = canvas.getContext("webgl2", { alpha: true, premultipliedAlpha: true, antialias: true, powerPreference: "high-performance" });
    if (!gl) return null;
    doc.body.append(canvas);
    const programs = new Map(), pictures = new Map(), empty = gl.createVertexArray(), scratch = doc.createElement("canvas");
    let lost = false; canvas.addEventListener("webglcontextlost", () => { lost = true; });
    const stage = { gl, canvas, W: 0, H: 0, get lost() { return lost; } }, parallel = gl.getExtension("KHR_parallel_shader_compile");
    let quality = 1;

    function size() {
      const scale = Math.min(root.devicePixelRatio || 1, 1.5) * quality, w = Math.round(innerWidth * scale), h = Math.round(innerHeight * scale);
      stage.W = innerWidth; stage.H = innerHeight;
      if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; }
      gl.viewport(0, 0, w, h);
    }
    stage.show = () => { size(); canvas.hidden = false; stage.clear(); };
    /* Too much for this graphics card: draw fewer pixels from now on. */
    stage.lighten = () => { if (quality < .6) return; quality *= .72; size(); };
    /* Draws on a w × h corner of the canvas instead of the page, and copies it to a 2D canvas: for light inside a card. */
    stage.into = (ctx, w, h, draw) => {
      const page = [stage.W, stage.H], k = Math.min(1, canvas.width / ctx.canvas.width, canvas.height / ctx.canvas.height), W = Math.round(ctx.canvas.width * k), H = Math.round(ctx.canvas.height * k);
      canvas.hidden = true; stage.W = w; stage.H = h; gl.viewport(0, canvas.height - H, W, H); draw(); gl.viewport(0, 0, canvas.width, canvas.height); [stage.W, stage.H] = page;
      ctx.clearRect(0, 0, ctx.canvas.width, ctx.canvas.height); ctx.drawImage(canvas, 0, 0, W, H, 0, 0, ctx.canvas.width, ctx.canvas.height);
    };
    stage.hide = () => { canvas.hidden = true; };
    stage.clear = () => { gl.clearColor(0, 0, 0, 0); gl.clear(gl.COLOR_BUFFER_BIT); gl.enable(gl.BLEND); gl.blendFunc(gl.ONE, gl.ONE_MINUS_SRC_ALPHA); };

    /* ── shaders ── compiled once, by name. The first use waits for the compiler; prepare() does not. */
    const shader = (type, source) => { const s = gl.createShader(type); gl.shaderSource(s, source); gl.compileShader(s); return s; };
    stage.prepare = async (name, fragment, vertex = FULL) => {
      let p = programs.get(name);
      if (!p) {
        const id = gl.createProgram(), parts = [shader(gl.VERTEX_SHADER, vertex), shader(gl.FRAGMENT_SHADER, fragment.startsWith("#version") ? fragment : HEAD + fragment)];
        for (const s of parts) gl.attachShader(id, s); gl.linkProgram(id); programs.set(name, p = { id, parts, at: new Map(), checked: false });
      }
      while (parallel && !lost && !gl.getProgramParameter(p.id, parallel.COMPLETION_STATUS_KHR)) await new Promise(r => setTimeout(r, 12));
      return check(p);
    };
    function check(p) {
      if (p.checked || lost) return p;
      if (!gl.getProgramParameter(p.id, gl.LINK_STATUS)) throw new Error(p.parts.map(s => gl.getShaderInfoLog(s)).join("") + gl.getProgramInfoLog(p.id));
      p.parts.forEach(s => gl.deleteShader(s)); p.checked = true; return p;
    }
    stage.program = (name, fragment, vertex) => { stage.prepare(name, fragment, vertex).catch(() => {}); return check(programs.get(name)); };
    /* numbers, vectors and textures, told apart by their shape */
    function use(p, values) {
      gl.useProgram(p.id); let unit = 0;
      for (const [name, value] of Object.entries({ uRes: [stage.W, stage.H], ...values })) {
        if (!p.at.has(name)) p.at.set(name, gl.getUniformLocation(p.id, name));
        const at = p.at.get(name);
        if (at == null || value == null) continue;
        if (typeof value === "number") gl.uniform1f(at, value);
        else if (value.tex) { gl.activeTexture(gl.TEXTURE0 + unit); gl.bindTexture(gl.TEXTURE_2D, value.tex); gl.uniform1i(at, unit++); }
        else if (Array.isArray(value[0])) gl[`uniform${value[0].length}fv`](at, value.flat());
        else gl[`uniform${value.length}fv`](at, value);
      }
    }
    stage.fill = (p, values) => { use(p, values); gl.bindVertexArray(empty); gl.drawArrays(gl.TRIANGLES, 0, 3); };

    /* ── buffers that live for one effect ── */
    let owned = [];
    function buffer(data, layout, stride, divisor = 0) {
      const vao = gl.createVertexArray(), vbo = gl.createBuffer(); gl.bindVertexArray(vao); gl.bindBuffer(gl.ARRAY_BUFFER, vbo); gl.bufferData(gl.ARRAY_BUFFER, new Float32Array(data), gl.STATIC_DRAW);
      let at = 0; layout.forEach((n, i) => { gl.enableVertexAttribArray(i); gl.vertexAttribPointer(i, n, gl.FLOAT, false, stride * 4, at * 4); gl.vertexAttribDivisor(i, divisor); at += n; });
      gl.bindVertexArray(null); owned.push(() => { gl.deleteVertexArray(vao); gl.deleteBuffer(vbo); });
      return vao;
    }
    /* Cuts a w × h rectangle into cells around the given points (0…1 each). Returns something draw() can draw. */
    stage.cells = (points, w, h) => {
      const data = [];
      points.forEach(([x, y], i) => {
        let poly = [[0, 0], [1, 0], [1, 1], [0, 1]];
        points.forEach(([X, Y], j) => {
          if (i === j || !poly.length) return;
          const nx = (X - x) * w * w, ny = (Y - y) * h * h, d = nx * (X + x) / 2 + ny * (Y + y) / 2, side = p => p[0] * nx + p[1] * ny - d, next = [];
          poly.forEach((a, k) => { const b = poly[(k + 1) % poly.length], sa = side(a), sb = side(b); if (sa <= 0) next.push(a); if (sa < 0 !== sb < 0) { const t = sa / (sa - sb); next.push([a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t]); } });
          poly = next;
        });
        if (poly.length < 3) return;
        const cx = poly.reduce((s, p) => s + p[0], 0) / poly.length, cy = poly.reduce((s, p) => s + p[1], 0) / poly.length, r = [Math.random(), Math.random(), Math.random(), Math.random()];
        poly.forEach((a, k) => { const b = poly[(k + 1) % poly.length]; for (const [p, e] of [[[cx, cy], 1], [a, 0], [b, 0]]) data.push(...p, cx, cy, ...r, e); });
      });
      const vao = buffer(data, [2, 2, 4, 1], 9), count = data.length / 9;
      return { draw(p, values) { use(p, values); gl.bindVertexArray(vao); gl.drawArrays(gl.TRIANGLES, 0, count); } };
    };
    const cellShaders = (move, fragment) => [`#version 300 es
precision highp float; out vec4 o; in vec2 v,q; in vec3 n; in vec4 r; in float e,depth; uniform vec2 uRes; uniform float uT; uniform vec4 uBox;
${NOISE}${fragment}`, CELLS + move];
    stage.cellProgram = (name, move, fragment) => stage.program(name, ...cellShaders(move, fragment));
    stage.prepareCells = (name, move, fragment) => stage.prepare(name, ...cellShaders(move, fragment));
    /* list: { x, y, vx, vy, at, life, size, drag, g, sway, rate } in px and seconds. draw(t, { cold, hot, stretch, solid }) */
    const sparkProgram = () => stage.program("sparks", `#version 300 es
precision highp float; in vec2 q; in vec2 h; out vec4 o; uniform vec3 uCold,uHot; uniform float uSolid,uGain;
void main(){float d=length(q),a=smoothstep(1.,.0,d);a=mix(a*a,smoothstep(1.,.7,d),uSolid)*smoothstep(0.,.06,h.x)*pow(1.-h.x,.9);vec3 c=mix(uHot,uCold,smoothstep(.0,.8,h.x+h.y*.35-.15));o=vec4(c*a*uGain,a*uSolid);}`, SPARKS);
    stage.sparks = list => {
      const data = list.flatMap(p => [p.x, p.y, p.vx || 0, p.vy || 0, p.at || 0, p.life || 1, p.size || 1.5, p.drag || 0, p.g || 0, p.sway || 0, p.rate || 0, Math.random()]);
      const vao = buffer(data, [4, 4, 4], 12, 1);
      return { draw(t, { cold, hot, stretch = .016, solid = 0, gain = 1 }) { use(sparkProgram(), { uT: t, uStretch: stretch, uCold: cold, uHot: hot, uSolid: solid, uGain: gain }); gl.bindVertexArray(vao); gl.drawArraysInstanced(gl.TRIANGLE_STRIP, 0, 4, list.length); } };
    };

    /* ── textures ── */
    function texture(source, mips) {
      const tex = gl.createTexture(); gl.bindTexture(gl.TEXTURE_2D, tex); gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL, true); gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGBA, gl.RGBA, gl.UNSIGNED_BYTE, source);
      gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE); gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, mips ? gl.LINEAR_MIPMAP_LINEAR : gl.LINEAR);
      if (mips) gl.generateMipmap(gl.TEXTURE_2D);
      return tex;
    }
    /* A picture from assets/, promised. It stays until drop(); a missing one resolves to null. */
    stage.picture = (url, mips = false) => {
      if (!pictures.has(url)) pictures.set(url, (async () => {
        const img = new Image(); img.src = url;
        try { await img.decode(); } catch { return null; }
        return pictures.has(url) ? { tex: texture(img, mips), w: img.naturalWidth, h: img.naturalHeight } : null;
      })());
      return pictures.get(url);
    };
    /* The text of an element, letter by letter where the page puts it. Red green blue: its ink; alpha: the shape.
       box: where the texture belongs on screen, with room around it. Pass a string of your own to set other words in the same type. */
    stage.text = (el, words, pad = 48) => {
      const cs = getComputedStyle(el), r = el.getBoundingClientRect(), scale = Math.min(root.devicePixelRatio || 1, 1.5) * 1.5, ctx = scratch.getContext("2d"), font = `${cs.fontWeight} ${cs.fontSize} ${cs.fontFamily}`;
      const own = words == null || words === el.textContent, letters = [];
      if (own) { const range = doc.createRange(), walk = doc.createTreeWalker(el, 4); for (let node; (node = walk.nextNode());) for (let i = 0; i < node.length; i++) { range.setStart(node, i); range.setEnd(node, i + 1); const b = range.getBoundingClientRect(); letters.push([node.data[i], b.left + b.width / 2]); } }
      ctx.font = font; ctx.letterSpacing = own ? "0px" : cs.letterSpacing;
      const width = own ? r.width : ctx.measureText(words).width, box = [own ? r.left - pad : r.left + r.width / 2 - width / 2 - pad, r.top - pad, width + pad * 2, r.height + pad * 2];
      scratch.width = Math.ceil(box[2] * scale); scratch.height = Math.ceil(box[3] * scale); ctx.scale(scale, scale); ctx.font = font; ctx.fillStyle = cs.color; ctx.textBaseline = "alphabetic";
      const m = ctx.measureText("0"), base = pad + r.height / 2 + (m.fontBoundingBoxAscent - m.fontBoundingBoxDescent) / 2;
      if (own) { ctx.textAlign = "center"; for (const [ch, x] of letters) ctx.fillText(ch, x - box[0], base); }
      else { ctx.letterSpacing = cs.letterSpacing; ctx.textAlign = "left"; ctx.fillText(words, pad, base); }
      const tex = texture(scratch, true); owned.push(() => gl.deleteTexture(tex));
      return { tex, box, w: scratch.width, h: scratch.height };
    };
    /* the end of an effect: its buffers go now; its pictures too, unless another moment is about to need them */
    stage.release = () => { owned.forEach(f => f()); owned = []; };
    stage.drop = () => { for (const [url, wait] of pictures) { pictures.delete(url); wait.then(p => p && gl.deleteTexture(p.tex)); } };
    return stage;
  }
  root.CTStage = { create };
})(globalThis);
