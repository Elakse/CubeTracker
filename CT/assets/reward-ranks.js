/* What each rank adds when its card opens: the piece turns once into place, and its material shows itself for a moment.
   Quick and inside the card: bronze arrives hot and cools, a light runs over the obsidian, embers rise. One entry per rank:
     drop      how it lands: { h } falls that many piece sizes and squashes by { soft }   (default: it just turns in)
     sparks(P) { list, look } for CTStage.sparks, P = { x, y, s }: centre and size of the piece in px
     glsl      any of  vec4 body(vec4 c, vec2 q)   the piece, premultiplied, as it should look now
                       vec3 light(vec2 p)          light added over the card
   In the shaders p is measured in piece sizes from its centre, q is the place in the piece's picture (0…1), both y down, and uT is
   seconds since the piece began to turn. It is home after TURN seconds; everything here should be over by LAST. */
(function (root) {
  "use strict";
  const TURN = 1.25, LAST = 2.1, rand = (a, b) => a + Math.random() * (b - a), many = (n, f) => Array.from({ length: n }, (_, i) => f(i)), TAU = Math.PI * 2;
  const HEAD = `
uniform sampler2D uFront,uBack,uStill,uMould,uEmpty,uBanner; uniform vec4 uA,uB,uPiece; uniform vec2 uSide,uStretch; uniform float uMix,uShow,uHome,uNear;
bool off(vec2 q){return q.x<0.||q.y<0.||q.x>1.||q.y>1.;}
vec4 frame(vec2 q){if(off(q))return vec4(0);if(uHome>.5)return texture(uStill,q);vec4 a=uSide.x<.5?textureLod(uFront,uA.xy+q*uA.zw,0.):textureLod(uBack,uA.xy+q*uA.zw,0.),b=uSide.y<.5?textureLod(uFront,uB.xy+q*uB.zw,0.):textureLod(uBack,uB.xy+q*uB.zw,0.);return mix(a,b,uMix);}
float around(vec2 p,float soft){vec2 q=p+.5;return off(q)?0.:textureLod(uMould,q,soft).a;}   /* the outline of the piece at rest, gone soft: for glows */
/* The banner, with the piece's shadow and light on it as far as the piece has come: uNear 0 far away … 1 home. What the piece
   does to the banner is the difference between the two pictures: shadow darkens, light adds. On its way in that is larger, out of
   place and out of focus. */
vec3 lin(vec3 c){return pow(c,vec3(2.2));}
vec3 ground(){vec2 at=v/uRes;if(uNear>=1.)return texture(uBanner,at).rgb;float far=1.-uNear,soft=far*6.;vec2 c=(uPiece.xy+vec2(.04,.10)*uPiece.z)/uRes,k=(at-c)/(1.+.55*far)+c-vec2(.10,.16)*far*uPiece.z/uRes;
vec3 lit=lin(textureLod(uBanner,k,soft).rgb),bare=lin(textureLod(uEmpty,k,soft).rgb),e=lin(texture(uEmpty,at).rgb);float w=smoothstep(0.,.85,uNear);
return pow(clamp(e*mix(vec3(1),min(lit/max(bare,1e-4),1.),w)+max(lit-bare,0.)*w,0.,1.),vec3(1./2.2));}
float beat(float at,float fall){return uT<at?0.:exp(-(uT-at)/fall);}
`;
  const BODY = "vec4 body(vec4 c,vec2 q){return c;}\n", LIGHT = "vec3 light(vec2 p){return vec3(0);}\n";
  const MAIN = `
void main(){vec2 p=(v-uPiece.xy)/uPiece.z,q=(v-uPiece.xy-vec2(0,uPiece.w))/uPiece.z/uStretch+.5;vec4 c=body(frame(q),q)*uShow;vec3 l=max(light(p),0.);o=vec4(ground()*(1.-c.a)+c.rgb+l,1.);}`;
  const chips = (cold, hot, at) => P => ({ list: many(22, i => { const d = i % 2 ? 1 : -1; return { x: P.x + d * P.s * rand(.05, .28), y: P.y + P.s * .27, vx: d * rand(20, 150), vy: -rand(20, 130), at: at + rand(0, .05), life: rand(.35, .75), size: rand(.8, 2.4), drag: 1, g: 620 }; }), look: { cold, hot, stretch: 0, solid: 1 } });

  const WORLDS = {
    clay: { drop: { h: .5, soft: .16 }, sparks: chips([.55, .30, .18], [.80, .50, .32], .42) },
    stone: { drop: { h: .6, soft: .02 }, sparks: chips([.36, .42, .38], [.70, .76, .70], .42) },
    bronze: { glsl: `vec4 body(vec4 c,vec2 q){float h=clamp(1.02-uT*.72+.20*(fbm(q*5.)-.5),0.,1.);vec3 m=c.rgb/max(c.a,.02);return vec4(mix(m,bb(.30+.50*h)*(.55+.7*m),smoothstep(.08,.65,h))*c.a,c.a);}
vec3 light(vec2 p){return vec3(1.,.36,.08)*exp(-uT*1.7)*(around(p,6.)*.45+around(p,4.8)*.25);}` },
    steel: { sparks: P => ({ list: many(46, () => ({ x: P.x + rand(-.22, .16) * P.s, y: P.y + rand(-.24, .2) * P.s, vx: rand(-260, 120), vy: -rand(20, 260), at: rand(.05, .8), life: rand(.25, .6), size: rand(.6, 1.2), g: 620, drag: .5 })), look: { cold: [.4, .6, 1], hot: [1, 1, 1], stretch: .022, gain: 1.3 } }),
      glsl: `vec4 body(vec4 c,vec2 q){float s=(q.x+q.y*.5)-mix(-.3,1.8,smoothstep(.75,1.7,uT));c.rgb+=c.a*vec3(.9,.95,1.)*exp(-s*s*90.)*.55;return c;}` },
    gold: { sparks: P => ({ list: many(40, () => ({ x: P.x + rand(-.9, .45) * P.s, y: P.y + rand(-.6, .3) * P.s, vx: rand(-12, 12), vy: rand(6, 34), at: rand(.1, 1.1), life: rand(.7, 1.3), size: rand(.7, 1.9), sway: 9, rate: rand(1.5, 3) })), look: { cold: [.8, .42, .06], hot: [1, .88, .55], stretch: 0, gain: 1.4 } }),
      glsl: `vec4 body(vec4 c,vec2 q){float s=(q.x+q.y*.6)-mix(-.4,1.9,smoothstep(.7,1.75,uT));c.rgb+=c.a*vec3(1.,.82,.45)*exp(-s*s*50.)*.6;return c;}` },
    ember: { sparks: P => ({ list: many(70, () => ({ x: P.x + rand(-.32, .3) * P.s, y: P.y + rand(-.05, .32) * P.s, vx: rand(-16, 12), vy: -rand(24, 120), at: rand(.35, 1.3), life: rand(.5, .8), size: rand(.6, 1.6), sway: rand(3, 10), rate: rand(1, 2.6), drag: .2 })), look: { cold: [.9, .14, .01], hot: [1, .72, .28], stretch: .012, gain: 1.7 } }),
      glsl: `vec4 body(vec4 c,vec2 q){float hot=sm(.10,.42,c.r-c.b*1.15),g=sm(.0,.9,uT)+.55*beat(.95,.35);return vec4(c.rgb*mix(1.,g,hot),c.a);}
vec3 light(vec2 p){return vec3(1.,.30,.05)*(around(p,6.)*.7+around(p,5.)*.3)*beat(.95,.4)*.6*sm(.9,1.05,uT);}` },
    obsidian: { glsl: `vec4 body(vec4 c,vec2 q){float s=(q.x*.8+q.y*.6)-mix(-.45,1.9,smoothstep(.45,1.7,uT));c.rgb*=1.+3.2*exp(-s*s*34.);return c;}` },
    sapphire: { glsl: `float net(vec2 p,float t){vec2 i=p;float c=1.;for(int n=0;n<4;n++){float u=t*(1.-3.5/float(n+1));i=p+vec2(cos(u-i.x)+sin(u+i.y),sin(u-i.y)+cos(u+i.x));c+=1./length(vec2(p.x/(sin(i.x+u)/.005),p.y/(cos(i.y+u)/.005)));}c=1.17-pow(c/4.,1.4);return pow(abs(c),8.);}
vec3 light(vec2 p){float r=length(p),f=uT*1.9;return vec3(.35,.45,1.)*min(net(p*6.5-250.,uT*1.5+4.),1.4)*exp(-r*1.5)*sm(f,f-.7,r)*sm(2.1,1.1,uT)*.7;}` },
    prism: { glsl: `vec4 body(vec4 c,vec2 q){c.rgb+=c.a*.35*beat(.95,.3);return c;}
vec3 light(vec2 p){vec2 d=p-vec2(-.2,0.);float a=atan(d.y,-d.x),r=length(d),t=.5+(a-mix(.9,.0,smoothstep(.5,1.6,uT)))/.55;float on=sm(0.,.12,t)*sm(1.,.88,t)*step(d.x,0.);return (rainbow(clamp(t,0.,1.))-.55)*on*sm(.05,.4,r)*exp(-r*.45)*sm(.35,.7,uT)*sm(2.1,1.35,uT)*.75;}` },
    aurora: { glsl: `vec3 light(vec2 p){float x=p.x*1.3+uT*.25,w=fbm(vec2(x,2.)),u=.35+.5*(w-.5)-p.y;float ray=.35+.65*noise(vec2(x*13.+w*9.,uT));float a=sm(-.03,.06,u)*exp(-u*2.1)*ray*sm(0.,.5,uT)*sm(2.1,1.,uT)*sm(-3.2,-1.4,p.x+uT*1.2);return mix(vec3(.08,1.,.56),vec3(.35,.25,1.),sm(.05,.9,u))*a*.55;}` },
    nebula: { glsl: `vec4 body(vec4 c,vec2 q){c.rgb*=1.+.55*beat(.95,.4);return c;}
vec3 light(vec2 p){float r=length(p),a=atan(p.y,p.x)+1.4*exp(-r*.6)+uT*.25;vec2 z=vec2(cos(a),sin(a))*r;float g=fbm(z*2.1+3.),f=sm(.42,.85,g)*exp(-r*.85)*sm(.1,.4,r);vec2 s=floor(v/2.);float st=step(.9985,hash(s))*(.5+.5*sin(uT*9.+hash(s+3.)*40.));return (mix(vec3(.55,.12,.75),vec3(1.,.42,.35),g)*f*.9+vec3(1.,.95,.9)*st*exp(-r*.5))*sm(.1,.7,uT)*sm(2.1,1.1,uT);}` },
    eclipse: { glsl: `vec3 light(vec2 p){float a=atan(p.y,p.x),r=length(p),n=noise(vec2(a*7.,uT*.3))*.6+noise(vec2(a*19.,uT*.4))*.4;float e=beat(.95,.5);vec2 b=p-vec2(-.2,.185);float d=length(b);return vec3(1.,.55,.18)*pow(n,2.)*2.2*exp(-r*2.1)*sm(.2,.42,r)*e+vec3(1.,.95,.88)*e*(.010/(d+.012)+.0018/(abs(b.x+b.y)+.005)*exp(-d*8.)+.0018/(abs(b.x-b.y)+.005)*exp(-d*8.));}` },
  };
  for (const w of Object.values(WORLDS)) { const g = w.glsl || ""; w.shader = HEAD + g + (g.includes("vec4 body(") ? "" : BODY) + (g.includes("vec3 light(") ? "" : LIGHT) + MAIN; }

  /* ── the way round ── two sheets make one turn: "front" is the card's own sway (yaw -26…26, 35 frames), "back" the long way
     behind it (30 frames, wide apart in the middle where it goes fast, close together where it meets the front) */
  const FRONT = { cols: 6, rows: 6, frames: 35, arc: 26 }, BACK = { cols: 6, rows: 5, frames: 30 };
  const backYaw = many(BACK.frames, i => { const s = (i + 1) / (BACK.frames + 1) * 2 - 1; return 180 + 154 * (.9 * (1.5 * s - .5 * s ** 3) + .1 * s); });
  const cell = (sheet, i) => [i % sheet.cols / sheet.cols, Math.floor(i / sheet.cols) / sheet.rows, 1 / sheet.cols, 1 / sheet.rows];
  /* yaw in degrees → [[sheet, frame], [sheet, frame], mix] */
  function framesAt(yaw) {
    yaw = ((yaw % 360) + 360) % 360; if (yaw >= 360 - FRONT.arc) yaw -= 360;
    if (yaw <= FRONT.arc) { const at = (yaw / FRONT.arc + 1) / 2 * (FRONT.frames - 1), i = Math.min(FRONT.frames - 2, Math.floor(at)); return [["front", i], ["front", i + 1], at - i]; }
    const path = [FRONT.arc, ...backYaw, 360 - FRONT.arc], i = Math.max(0, path.findIndex(y => y > yaw) - 1), at = j => j === 0 ? ["front", FRONT.frames - 1] : j > BACK.frames ? ["front", 0] : ["back", j - 1];
    const u = (yaw - path[i]) / (path[i + 1] - path[i]), v = Math.min(1, Math.max(0, (u - .33) / .34));   /* far apart, so they swap quickly instead of ghosting */
    return [at(i), at(i + 1), v * v * (3 - 2 * v)];
  }
  const cellOf = ([side, i]) => cell(side === "front" ? FRONT : BACK, i);
  root.CTRankWorlds = { WORLDS, TURN, LAST, framesAt, cellOf };
  if (typeof module !== "undefined" && module.exports) module.exports = root.CTRankWorlds;
})(typeof window !== "undefined" ? window : globalThis);
