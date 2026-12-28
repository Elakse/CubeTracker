import bpy,numpy as np,math,sys
from scipy.ndimage import zoom
from scene import *; import sdf
from sdf import smin,smax,sst
from nodes import T,c,c4
N=240
def lattice(freq,seed,n=N):
    """smooth 3D noise in -1..1 on the meshing grid, `freq` cells across"""
    r=np.random.default_rng(seed); k=max(4,int(freq)+3); a=r.uniform(-1,1,(k,)*3).astype(np.float32)
    z=zoom(a,(n+20)/k,order=3)[:n,:n,:n]; return z
def fbm(freq,seed,o=3,n=N):
    s=0;a=1
    for i in range(o): s=s+a*lattice(freq*2**i,seed+i,n); a*=.5
    return s
def planes(d,x,y,z,count,depth,seed,k=.02,lo=1.35,hi=1.62):
    """knock chips off: random planes that shave corners and edges of the cube"""
    r=np.random.default_rng(seed)
    for i in range(count):
        n=r.normal(size=3); 
        if i%3: n[r.integers(3)]*=.12
        n/=np.linalg.norm(n)
        h=np.abs(n).sum()*r.uniform(1-depth,1-depth*.25)
        on=x*n[0]+y*n[1]+z*n[2]-h
        if n.sum()<-.75: continue
        d=smax(d,on,k)
    return d
MESH={}
def solid(f,n=N,**k):
    import inspect; key=(sys._getframe(1).f_code.co_name,n,sys._getframe(1).f_locals.get('r'))
    if key not in MESH: MESH[key]=sdf.mesh(f,n,**k)
    return MESH[key]
def deck(top,bot,s=1.): return world(c(top),c(bot),s)
def std(key=700,fill=120,rim=350,kc=(1,1,1),fc=(1,1,1),rc=(1,1,1)):
    area((-4.5,4.5,5),3.2,key,kc); area((5,-2,4),5,fill,fc); area((3.5,4,-4),3,rim,rc)

def clay(e,r):
    def f(x,y,z):
        d=sdf.piece(x,y,z,seam=0)+.028*fbm(5,3,2)
        for p,rad,dep in (((1.03,.38,.40),.46,.085),((1.03,-.42,-.12),.42,.075),((1.03,.30,-.52),.34,.05),((1.03,-.5,.55),.34,.045),((.25,1.0,-.1),.4,.06),((.2,-1.02,.3),.4,.06),((.55,.1,-1.02),.42,.07),((-.1,-.45,-1.03),.36,.05)):
            q=np.sqrt((x-p[0])**2+(y-p[1])**2+(z-p[2])**2); d=d+dep*np.exp(-(q/rad*1.5)**2)
        return d
    v,t=solid(f); m=T('clay')
    cr=m.vor(2.6,'DISTANCE_TO_EDGE',v=None).outputs[0]
    n1=m.noise(3,5); fine=m.noise(38,3,.7)
    col=m.ramp(n1,(.3,c('#b4532f')),(.7,c('#d67a4c')))
    h=m.math('ADD',m.math('MULTIPLY',fine,.35),m.noise(9,4))
    if r:
        wn=m.new('TexNoise',Scale=2.6,Detail=5.,Roughness=.6); m.t.links.new(m.P,wn.inputs['Vector']); w=m.t.nodes.new('ShaderNodeVectorMath'); w.operation='MULTIPLY_ADD'; m.t.links.new(wn.outputs['Color'],w.inputs[0]); w.inputs[1].default_value=(.85,)*3; m.t.links.new(m.P,w.inputs[2])
        a1=m.ramp(m.vor(1.15,'DISTANCE_TO_EDGE',w.outputs[0]).outputs[0],(.0,0.),(.030,1.)); a2=m.ramp(m.vor(3.4,'DISTANCE_TO_EDGE',w.outputs[0]).outputs[0],(.0,.55),(.022,1.)); k=m.math('MULTIPLY',a1,a2)
        col=m.mix(m.noise(2.4,6),c('#8b6a55'),c('#c2a58c')); col=m.mix(k,c('#2a1a12'),col); h=m.math('ADD',m.math('MULTIPLY',k,2.2),h)
    b=m.pbr(Base_Color=col,Roughness=.82 if not r else .95,Subsurface_Weight=.12 if not r else 0,Subsurface_Radius=(.3,.12,.06),Subsurface_Scale=.2,Normal=m.bump(h,.55 if not r else .8,.05))
    add(v,t,mat=m.done(b),parent=e); deck('#f2b48e','#7d3018',.42); std(1000,30,420,(1,.92,.82),(1,.7,.55),(1,.85,.7))

def stone(e,r):
    def f(x,y,z):
        d=sdf.piece(x,y,z,seam=0)+.03*fbm(3.2,8,1); d=planes(d,x,y,z,90,.17,12,.008); return d+.010*fbm(12,8,3)
    v,t=solid(f); m=T('stone')
    sp=m.vor(26).outputs['Color']; s1=m.t.nodes.new('ShaderNodeSeparateColor'); m.t.links.new(sp,s1.inputs[0])
    col=m.ramp(s1.outputs[0],(0,c('#4c5254')),(.16,c('#8f9694')),(.55,c('#b9bdb6')),(.86,c('#dcdcd2')),(1,c('#f2efe4')),interp='LINEAR')
    col=m.mix(.45,col,m.ramp(m.noise(2.2,6),(.3,c('#8b918e')),(.7,c('#cfcfc4'))))
    h=m.math('ADD',m.noise(30,5,.7),m.noise(8,5)); nb=m.bump(h,.75,.045); rough=.88
    if r:
        g=m.t.nodes.new('ShaderNodeNewGeometry'); sx=m.t.nodes.new('ShaderNodeSeparateXYZ'); m.t.links.new(g.outputs['Normal'],sx.inputs[0])
        mo=m.math('ADD',m.math('MULTIPLY',sx.outputs['Y'],.55),m.math('MULTIPLY',m.noise(4.2,8,.65),1.25)); mk=m.ramp(mo,(.72,0.),(.84,1.))
        mc=m.ramp(m.noise(20,5),(.3,c('#2c3d14')),(.55,c('#5d7a22')),(.75,c('#9bb43e'))); col=m.mix(.5,col,c('#5b5f58'),'MULTIPLY'); col=m.mix(mk,col,mc)
        h=m.math('ADD',h,m.math('MULTIPLY',mk,m.math('ADD',m.noise(46,4,.8),1.1))); nb=m.bump(h,.95,.07)
    b=m.pbr(Base_Color=col,Roughness=rough,Normal=nb)
    add(v,t,mat=m.done(b),parent=e); deck('#cfe0cf','#2c4238',.42); std(1100,30,420,(1,.95,.86),(.7,.9,.8))

def metal(e,r,base,rough,h=None,deckc=('#ffffff','#101010',1),lights=None,extra=None,coat=0):
    v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0)); m=T('metal'); return v,t,m

def studio(top,bot,s,key=(1,1,1),strip=(1,1,1),k=1.):
    """softboxes that the metals mirror: one large key, a tall strip and a low kicker"""
    deck(top,bot,s); area((-3.2,3.6,5.2),2.4,420*k,key,sy=3.4); area((5.2,1.2,2.2),.7,260*k,strip,sy=6); area((-5,-2.5,1.5),1.2,140*k,strip,sy=5); area((1,-5,2.5),3,90*k,key); area((2,5,-3),3,260*k,strip)

def bronze(e,r):
    v,t=solid(lambda x,y,z:sdf.piece(x,y,z,puff=.10)+.012*fbm(4,2,2)); m=T('bronze')
    cav=m.ramp(m.ao(.42),(.35,0.),(.95,1.)); n1=m.noise(3.4,7,.62)
    col=m.mix(cav,c('#3a1a0a'),m.ramp(n1,(.32,c('#7d3f1b')),(.52,c('#b96c35')),(.72,c('#e3a064'))))
    ro=m.math('ADD',m.math('MULTIPLY',m.noise(9,6,.7),.28),.16); h=m.math('ADD',m.noise(60,3),m.math('MULTIPLY',m.noise(7,3),1.6)); met=1.
    if r:
        dr=m.t.nodes.new('ShaderNodeMapping'); m.t.links.new(m.P,dr.inputs[0]); 
        pat=m.math('ADD',m.math('MULTIPLY',m.noise(2.6,9,.68,.6),1.15),m.math('MULTIPLY',m.math('SUBTRACT',1.,cav),.42)); k=m.ramp(pat,(.60,0.),(.70,1.))
        vc=m.ramp(m.noise(11,7,.7),(.28,c('#0f4a46')),(.5,c('#2f9a86')),(.72,c('#9adcc4')))
        col=m.mix(k,m.mix(.6,col,c('#4a2c18'),'MULTIPLY'),vc); met=m.math('SUBTRACT',1.,k); ro=m.math('ADD',m.math('MULTIPLY',k,.55),.32); h=m.math('ADD',h,m.math('MULTIPLY',k,m.math('ADD',m.noise(26,6,.8),1.3)))
    b=m.pbr(Base_Color=col,Metallic=met,Roughness=ro,Normal=m.bump(h,.14 if not r else .7,.02 if not r else .04))
    add(v,t,mat=m.done(b),parent=e); hdr('ferndale_studio_04',240,.95,(1,.95,.88)); area((-4,3,5),4,50,(.75,1,.95)); area((2,-5,3),4,60,(.5,1,.95))


def gold(e):
    v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0,puff=.05)); m=T('gold')
    vv=m.vor(3.1,'SMOOTH_F1'); vv.inputs['Smoothness'].default_value=.35; h=vv.outputs['Distance']; col=c4('#ffc04d'); ro=.13; met=1.
    b=m.pbr(Base_Color=col,Metallic=met,Roughness=ro,Normal=m.bump(h,.16,.07))
    add(v,t,mat=m.done(b),parent=e); hdr('ferndale_studio_04',240,1.05,(1,.97,.92)); area((-4,2.5,5),4,120,(1,.95,.85)); area((2,-5,3),4,70,(1,.35,.3))
