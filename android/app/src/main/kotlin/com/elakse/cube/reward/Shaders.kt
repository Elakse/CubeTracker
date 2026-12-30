package com.elakse.cube.reward

/**
 * The small programs the effects are painted with, brought over from the web app (`CT/assets/reward-fx.js` and
 * `reward-ranks.js`) and written in Android's own shading language. Lengths are in dp and `uUnit` is the pixels in one, so an
 * effect is the same size on any phone. `content` is whatever the layer they are applied to has drawn. Colours leave them
 * premultiplied, never brighter than their alpha.
 */
internal object Shaders {
    const val NOISE = """
float hash(float2 p){p=fract(p*float2(123.34,456.21));p+=dot(p,p+45.32);return fract(p.x*p.y);}
float noise(float2 p){float2 i=floor(p);float2 f=fract(p);f=f*f*f*(f*(f*6.0-15.0)+10.0);return mix(mix(hash(i),hash(i+float2(1,0)),f.x),mix(hash(i+float2(0,1)),hash(i+float2(1,1)),f.x),f.y);}
float fbm(float2 p){float s=0.0;float a=0.5;for(int i=0;i<5;i++){s+=a*noise(p);p=float2(0.8*p.x-0.6*p.y,0.6*p.x+0.8*p.y)*2.03;a*=0.5;}return s;}
float sm(float a,float b,float x){float t=clamp((x-a)/(b-a),0.0,1.0);return t*t*(3.0-2.0*t);}
float3 heat(float h){return clamp(float3(1.75*h,1.45*h*h-0.12,1.35*h*h*h-0.32),0.0,1.6);}
float most(float3 c){return max(c.r,max(c.g,c.b));}
float bell(float x,float at,float wide){float d=(x-at)/wide;return exp(-d*d);}
float3 rainbow(float t){float3 c=float3(bell(t,0.10,0.25)+0.42*bell(t,1.0,0.13),0.95*bell(t,0.44,0.22),1.1*bell(t,0.80,0.23));return c/most(c);}
half4 lit(float3 c,float a){float k=clamp(max(a,most(c)),0.0,1.0);return half4(half3(clamp(c,0.0,1.0)),half(k));}
"""

    /** Rings on still water lit from the top left: the shock of anything that lands or breaks. uW: six rings { radius, strength, wavelength, width }. */
    const val RINGS = NOISE + """
uniform float4 uW[6];uniform float3 uTone;uniform float2 uAt;uniform float uUnit;uniform float uDark;
half4 main(float2 at){float2 d=(at-uAt)/uUnit;float r=max(length(d),0.001);float2 n=d/r;float slope=0.0;
for(int i=0;i<6;i++){float4 w=uW[i];if(w.y>0.0){float x=(r-w.x)/w.w;slope+=cos((r-w.x)/w.z*6.2832)*exp(-x*x)*w.y;}}
float side=dot(n,float2(-0.55,-0.84));float up=max(slope*(0.45+0.75*side),0.0);float down=max(-slope*(0.45+0.75*side),0.0);float crest=pow(max(slope,0.0),3.0);
float a=up*0.34+crest*0.30;float shade=down*0.22;
if(uDark>0.5){return lit(uTone*a+float3(crest*0.12),shade*0.8);}
float k=clamp(a*0.75+shade*0.55,0.0,1.0);return half4(half3(uTone*k*0.9),half(k));}
"""

    /** A time taken apart into its colours, sideways: uSpread is how far, in dp, uDrop how much it hangs. */
    const val SPECTRUM = NOISE + """
uniform shader content;uniform float3 uTone;uniform float2 uAt;uniform float2 uHalf;uniform float uUnit;uniform float uSpread;uniform float uDrop;uniform float uFade;uniform float uDark;uniform float uT;
half4 main(float2 at){float2 v=(at-uAt)/uUnit;if(abs(v.y)>uHalf.y+30.0||abs(v.x)>uHalf.x+uSpread+4.0){return half4(0);}
float3 c=float3(0);float3 n=float3(0);float j=hash(at+uT)-0.5;
for(int i=0;i<36;i++){float t=(float(i)+0.5+j)/36.0;float3 k=rainbow(t);float u=t*2.0-1.0;float a=float(content.eval(at-float2(u*uSpread,uDrop*(1.0-0.35*u*u))*uUnit).a);c+=k*a;n+=k;}
c/=n;c=pow(c,float3(0.72));float w=min(c.r,min(c.g,c.b));float a=most(c);float3 rgb=(c-w)*mix(0.82,1.0,uDark)+w*uTone;return lit(rgb,mix(a,a*0.75,uDark))*half(uFade);}
"""

    /** The time and the water it falls into, or that lifts it. uLine is the height of the surface and uDy how far the time is from its place, in dp from uAt. */
    const val WATER = NOISE + """
uniform shader content;uniform float3 uTone;uniform float2 uAt;uniform float2 uRes;uniform float uUnit;uniform float uLine;uniform float uSplash;uniform float uAge;uniform float uIn;uniform float uDark;uniform float uDy;uniform float uFall;uniform float uT;
float top(float x){float d=sqrt(x*x+4900.0)-70.0;float r=uAge*560.0;float front=1.0-sm(r-60.0,r+40.0,d);
return uLine+uSplash*(1.0-exp(-uAge*22.0))*exp(-uAge*2.3)*cos(d*0.030-uAge*13.0)*exp(-d/(170.0+r*0.6))*front+1.3*(sin(x*0.011+uT*1.7)+0.5*sin(x*0.023-uT*2.3));}
half4 main(float2 at){float2 v=(at-uAt)/uUnit;float y=top(v.x);float slope=top(v.x+1.0)-y;float deep=v.y-y;float under=sm(-0.7,0.7,deep);
float2 p=v-float2(0,uDy);p.x+=under*(sin(v.y*0.060+uT*4.5)*2.2+slope*9.0)*(uFall+0.10);float4 t=float4(content.eval(p*uUnit+uAt));
float across=at.x/uRes.x;float side=sm(0.0,0.20,across)*(1.0-sm(0.80,1.0,across));float d=max(deep,0.0);
float shaft=pow(noise(float2((v.x+d*0.38)*0.0105,uT*0.32)),2.0)*1.5+0.5*pow(noise(float2((v.x+d*0.2)*0.03,uT*0.5+4.0)),3.0);
float body=under*exp(-d/150.0)*(0.13+0.24*shaft)*side;float line=((1.0-sm(0.5,1.8,abs(deep)))+0.30*exp(-abs(deep)/7.0))*side;float hot=sm(0.10,0.5,abs(slope))*line;
float3 light=mix(uTone,float3(1),0.35*hot*uDark);float a=clamp(body+line*0.85,0.0,1.0)*uIn;
float3 ink=t.rgb*mix(1.0,0.80,under*uFall)+uTone*t.a*0.20*under*uFall;float3 c=light*a*(1.0-t.a)+min(ink,float3(t.a));return half4(half3(c),half(a*(1.0-t.a)+t.a));}
"""

    /** The state a title is leaving, eaten away by rust or swept off: uK goes from 0 to 1. uPiece: middle and size of the piece. */
    const val WEAR = NOISE + """
uniform shader content;uniform float2 uRes;uniform float3 uPiece;uniform float uK;uniform float uClean;uniform float uT;
half4 main(float2 at){float2 p=at/uRes;float2 z=float2(p.x*uRes.x/uRes.y,p.y);float n=fbm(z*5.0)*0.62+fbm(z*19.0+7.0)*0.38;float4 c=float4(content.eval(at));
if(uClean>0.5){float x=p.x+(p.y-0.5)*0.10+(n-0.5)*0.09-mix(-0.12,1.16,uK);float a=sm(-0.004,0.004,x);float hot=(exp(-abs(x)*90.0)+0.35*exp(-abs(x)*16.0))*(0.75+0.5*noise(z*60.0+uT*9.0))*step(0.001,uK)*step(uK,0.999);
return lit(c.rgb*a+float3(1.0,0.93,0.80)*hot,a*c.a);}
float r=length((at-uPiece.xy)/uPiece.z);float near=1.0-sm(0.16,0.46,r);n+=0.16*near-0.10*near*(1.0-near)*4.0*0.5;
float t=mix(0.12,0.98,uK);float a=sm(t-0.012,t+0.02,n);float rim=(1.0-sm(t,t+0.13,n))*a;return half4(c*a)*half4(half3(half(1.0-0.62*rim)),1);}
"""

    /** What each rank adds while its piece turns into place. In both, p is measured in pieces from its middle. See [RankWorlds]. */
    const val PIECE = NOISE + """
uniform shader content;uniform float3 uPiece;uniform float uT;
float beat(float at,float fall){return uT<at?0.0:exp(-(uT-at)/fall);}
"""
    const val PIECE_MAIN = """
half4 main(float2 at){float4 c=float4(content.eval(at));if(c.a<=0.0){return half4(0);}float2 q=(at-uPiece.xy)/uPiece.z+0.5;float3 b=body(c.rgb/c.a,q)*c.a;return half4(half3(clamp(b,float3(0),float3(c.a))),half(c.a));}
"""
    const val GLOW = NOISE + """
uniform shader uShape;uniform float2 uShapeSize;uniform float3 uPiece;uniform float uUnit;uniform float uT;
float beat(float at,float fall){return uT<at?0.0:exp(-(uT-at)/fall);}
float around(float2 p){float2 q=p+0.5;if(q.x<0.0||q.y<0.0||q.x>1.0||q.y>1.0){return 0.0;}return float(uShape.eval(q*uShapeSize).a);}
"""
    const val GLOW_MAIN = """
half4 main(float2 at){float2 p=(at-uPiece.xy)/uPiece.z;return half4(half3(clamp(light(p),float3(0),float3(1))),1);}
"""
}
