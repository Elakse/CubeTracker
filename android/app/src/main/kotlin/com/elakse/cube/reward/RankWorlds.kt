package com.elakse.cube.reward

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.random.Random

/**
 * What each rank adds when its card opens: the piece turns once into place and its material shows itself for a moment.
 * Bronze arrives hot and cools, a light runs over the obsidian, embers rise. The same as `CT/assets/reward-ranks.js`.
 * Everything here is over by [com.elakse.cube.core.Unlocking.LAST].
 */
internal class RankWorld(
    /** `float3 body(float3 c, float2 q)`: the piece's own colour, as it should look now; q is the place in its picture, 0 to 1. */
    body: String? = null,
    /** `float3 light(float2 p)`: light added over the card. */
    light: String? = null,
    /** How it lands: from how many piece sizes above, and how much it squashes. Null just turns in. */
    val drop: Drop? = null,
    val sparks: Sparks? = null,
) {
    val piece = body?.let { Shaders.PIECE + it + Shaders.PIECE_MAIN }
    val glow = light?.let { Shaders.GLOW + it + Shaders.GLOW_MAIN }

    class Drop(val high: Float, private val soft: Float) {
        /** Down is positive, in piece sizes. */
        fun fall(t: Float) = (t / LAND).coerceIn(0f, 1f).let { -(1 - it * it) * high } + wobble(t) * .3f
        fun wobble(t: Float): Float { val s = t - LAND; return if (s > 0) exp(-s * 7) * cos(s * 20) * soft else 0f }
        fun near(t: Float) = (t / LAND).coerceIn(0f, 1f).let { it * it }
    }

    companion object {
        /** When a piece that falls touches the ground. */
        const val LAND = .42f

        private fun chips(cold: Color, hot: Color) = Sparks(cold, hot, solid = true) { r ->
            List(22) { i -> val d = if (i % 2 == 0) -1f else 1f; Spark(d * r.of(.05f, .28f), .27f, d * r.of(20f, 150f), -r.of(20f, 130f), LAND + r.of(0f, .05f), r.of(.35f, .75f), r.of(.8f, 2.4f), drag = 1f, pull = 620f) }
        }
        private const val GLINT = "float s=(q.x+q.y*%s)-mix(%s,%s,sm(%s,%s,uT));"
        private fun glint(lean: String, from: String, to: String, start: String, end: String) = GLINT.format(lean, from, to, start, end)

        private val ALL = mapOf(
            "clay" to RankWorld(drop = Drop(.5f, .16f), sparks = chips(Color(.55f, .30f, .18f), Color(.80f, .50f, .32f))),
            "stone" to RankWorld(drop = Drop(.6f, .02f), sparks = chips(Color(.36f, .42f, .38f), Color(.70f, .76f, .70f))),
            "bronze" to RankWorld(
                "float3 body(float3 c,float2 q){float h=clamp(1.02-uT*0.72+0.20*(fbm(q*5.0)-0.5),0.0,1.0);return mix(c,heat(0.30+0.50*h)*(0.55+0.7*c),sm(0.08,0.65,h));}",
                "float3 light(float2 p){return float3(1.0,0.36,0.08)*exp(-uT*1.7)*around(p)*0.55;}",
            ),
            "steel" to RankWorld(
                "float3 body(float3 c,float2 q){${glint("0.5", "-0.3", "1.8", "0.75", "1.7")}return c+float3(0.9,0.95,1.0)*exp(-s*s*90.0)*0.55;}",
                sparks = Sparks(Color(.4f, .6f, 1f), Color.White, stretch = .022f) { r -> List(46) { Spark(r.of(-.22f, .16f), r.of(-.24f, .2f), r.of(-260f, 120f), -r.of(20f, 260f), r.of(.05f, .8f), r.of(.25f, .6f), r.of(.6f, 1.2f), drag = .5f, pull = 620f) } },
            ),
            "gold" to RankWorld(
                "float3 body(float3 c,float2 q){${glint("0.6", "-0.4", "1.9", "0.7", "1.75")}return c+float3(1.0,0.82,0.45)*exp(-s*s*50.0)*0.6;}",
                sparks = Sparks(Color(.8f, .42f, .06f), Color(1f, .88f, .55f)) { r -> List(40) { Spark(r.of(-.9f, .45f), r.of(-.6f, .3f), r.of(-12f, 12f), r.of(6f, 34f), r.of(.1f, 1.1f), r.of(.7f, 1.3f), r.of(.7f, 1.9f), sway = 9f, rate = r.of(1.5f, 3f)) } },
            ),
            "ember" to RankWorld(
                "float3 body(float3 c,float2 q){float hot=sm(0.10,0.42,c.r-c.b*1.15);float g=sm(0.0,0.9,uT)+0.55*beat(0.95,0.35);return c*mix(1.0,g,hot);}",
                "float3 light(float2 p){return float3(1.0,0.30,0.05)*around(p)*beat(0.95,0.4)*0.6*sm(0.9,1.05,uT);}",
                sparks = Sparks(Color(.9f, .14f, .01f), Color(1f, .72f, .28f), stretch = .012f) { r -> List(70) { Spark(r.of(-.32f, .3f), r.of(-.05f, .32f), r.of(-16f, 12f), -r.of(24f, 120f), r.of(.35f, 1.3f), r.of(.5f, .8f), r.of(.6f, 1.6f), drag = .2f, sway = r.of(3f, 10f), rate = r.of(1f, 2.6f)) } },
            ),
            "obsidian" to RankWorld("float3 body(float3 c,float2 q){float s=(q.x*0.8+q.y*0.6)-mix(-0.45,1.9,sm(0.45,1.7,uT));return c*(1.0+3.2*exp(-s*s*34.0));}"),
            "sapphire" to RankWorld(light = """float net(float2 p,float t){float2 i=p;float c=1.0;for(int n=0;n<4;n++){float u=t*(1.0-3.5/float(n+1));i=p+float2(cos(u-i.x)+sin(u+i.y),sin(u-i.y)+cos(u+i.x));c+=1.0/length(float2(p.x/(sin(i.x+u)/0.005),p.y/(cos(i.y+u)/0.005)));}c=1.17-pow(c/4.0,1.4);return pow(abs(c),8.0);}
float3 light(float2 p){float r=length(p);float f=uT*1.9;return float3(0.35,0.45,1.0)*min(net(p*6.5-250.0,uT*1.5+4.0),1.4)*exp(-r*1.5)*(1.0-sm(f-0.7,f,r))*(1.0-sm(1.1,2.1,uT))*0.7;}"""),
            "prism" to RankWorld(
                "float3 body(float3 c,float2 q){return c+0.35*beat(0.95,0.3);}",
                "float3 light(float2 p){float2 d=p-float2(-0.2,0.0);float a=atan(d.y,-d.x);float r=length(d);float t=0.5+(a-mix(0.9,0.0,sm(0.5,1.6,uT)))/0.55;float on=sm(0.0,0.12,t)*(1.0-sm(0.88,1.0,t))*step(d.x,0.0);return max(rainbow(clamp(t,0.0,1.0))-0.55,float3(0))*on*sm(0.05,0.4,r)*exp(-r*0.45)*sm(0.35,0.7,uT)*(1.0-sm(1.35,2.1,uT))*0.75;}",
            ),
            "aurora" to RankWorld(light = "float3 light(float2 p){float x=p.x*1.3+uT*0.25;float w=fbm(float2(x,2.0));float u=0.35+0.5*(w-0.5)-p.y;float ray=0.35+0.65*noise(float2(x*13.0+w*9.0,uT));float a=sm(-0.03,0.06,u)*exp(-max(u,0.0)*2.1)*ray*sm(0.0,0.5,uT)*(1.0-sm(1.0,2.1,uT))*sm(-3.2,-1.4,p.x+uT*1.2);return mix(float3(0.08,1.0,0.56),float3(0.35,0.25,1.0),sm(0.05,0.9,u))*a*0.55;}"),
            "nebula" to RankWorld(
                "float3 body(float3 c,float2 q){return c*(1.0+0.55*beat(0.95,0.4));}",
                "float3 light(float2 p){float r=length(p);float a=atan(p.y,p.x)+1.4*exp(-r*0.6)+uT*0.25;float2 z=float2(cos(a),sin(a))*r;float g=fbm(z*2.1+3.0);float f=sm(0.42,0.85,g)*exp(-r*0.85)*sm(0.1,0.4,r);float2 s=floor(p*uPiece.z/uUnit/2.0);float st=step(0.9985,hash(s))*(0.5+0.5*sin(uT*9.0+hash(s+3.0)*40.0));return (mix(float3(0.55,0.12,0.75),float3(1.0,0.42,0.35),g)*f*0.9+float3(1.0,0.95,0.9)*st*exp(-r*0.5))*sm(0.1,0.7,uT)*(1.0-sm(1.1,2.1,uT));}",
            ),
            "eclipse" to RankWorld(light = "float3 light(float2 p){float a=atan(p.y,p.x);float r=length(p);float n=noise(float2(a*7.0,uT*0.3))*0.6+noise(float2(a*19.0,uT*0.4))*0.4;float e=beat(0.95,0.5);float2 b=p-float2(-0.2,0.185);float d=length(b);return float3(1.0,0.55,0.18)*pow(n,2.0)*2.2*exp(-r*2.1)*sm(0.2,0.42,r)*e+float3(1.0,0.95,0.88)*e*(0.010/(d+0.012)+0.0018/(abs(b.x+b.y)+0.005)*exp(-d*8.0)+0.0018/(abs(b.x-b.y)+0.005)*exp(-d*8.0));}"),
        )
        private val PLAIN = RankWorld()
        fun of(name: String) = ALL[name] ?: PLAIN
    }
}
internal fun Random.of(from: Float, to: Float) = from + nextFloat() * (to - from)
internal const val TAU = 2 * PI.toFloat()
