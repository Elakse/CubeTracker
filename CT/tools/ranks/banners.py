"""The banner behind each piece: a slab of the piece's own world. Its pattern spreads out from behind the piece,
and the piece (invisible to this camera) throws its real shadow or light on it."""
from looks import *
import looks_light as looks2, cv2, time
from scipy.ndimage import map_coordinates, gaussian_filter
EMPTY=[0]                       # 1: the banner alone, without what the piece does to it (its shadow, its light)
ASPECT=3.5; TALL=1.25           # banner width / card height; piece frame height / card height
Z=-1.55                         # how far behind the piece the slab lies
X0,X1,Y0,Y1=-14.2,3.6,-2.6,3.0
def stage(res,spp):
    s=reset(res,spp); s.render.film_transparent=False; s.render.resolution_y=res; s.render.resolution_x=int(res*ASPECT); c=s.camera.data
    c.sensor_fit='VERTICAL'; c.sensor_height=36/TALL; c.shift_x=-(ASPECT/2-.60); c.shift_y=.02; s.render.image_settings.color_mode='RGB'; return s
def field(step=.013):
    x=np.arange(X0,X1,step,dtype=np.float32); y=np.arange(Y0,Y1,step,dtype=np.float32); X,Y=np.meshgrid(x,y); return X,Y,np.hypot(X,Y),np.arctan2(Y,X)
def n2(X,Y,f,seed,o=4,gain=.5):
    """smooth 2D noise, -1..1"""
    s=0;a=1.;t=0
    for i in range(o):
        g=np.random.default_rng(seed+i*17).uniform(-1,1,(256,256)).astype(np.float32); s=s+a*map_coordinates(g,[(Y*f*2**i+91.3)%255,(X*f*2**i+37.7)%255],order=3,mode='grid-wrap'); t+=a; a*=gain
    return s/t*1.6
def cells2(U,V,seed,jit=.9,wrap=None):
    """2D voronoi on any coordinates: nearest id, distance to the border, offset to the seed"""
    iu,iv=np.floor(U).astype(int),np.floor(V).astype(int); f1=np.full(U.shape,9.,np.float32); f2=f1.copy(); ID=np.zeros(U.shape,int); du=f1.copy(); dv=f1.copy()
    def h(a,b,k): 
        if wrap: b=b%wrap
        q=np.sin(a*127.1+b*311.7+k*74.7+seed)*43758.5453; return q-np.floor(q)
    for i in (-1,0,1):
        for j in (-1,0,1):
            a,b=iu+i,iv+j; pu=a+.5+(h(a,b,1)-.5)*jit; pv=b+.5+(h(a,b,2)-.5)*jit; d=(U-pu)**2+(V-pv)**2; lt=d<f1
            f2=np.where(lt,f1,np.minimum(f2,d)); f1=np.where(lt,d,f1); du=np.where(lt,U-pu,du); dv=np.where(lt,V-pv,dv); ID=np.where(lt,(a*7919+(b%wrap if wrap else b)*104729)%99991,ID)
    r=np.sin(ID*12.9898+seed)*43758.5453; r=r-np.floor(r); q=np.sin(ID*78.233+seed)*12578.1459; q=q-np.floor(q)
    return (np.sqrt(f2)-np.sqrt(f1))*.5,du,dv,r.astype(np.float32),q.astype(np.float32)
def slab(X,Y,h,mat,layers=None):
    H,W=X.shape; v=np.stack([X,Y,Z+h],-1).reshape(-1,3); i=(np.arange(H-1)[:,None]*W+np.arange(W-1)[None]).ravel(); q=np.stack([i,i+1,i+W+1,i+W],1).astype(np.int32)
    m=bpy.data.meshes.new('slab'); m.vertices.add(len(v)); m.vertices.foreach_set('co',v.astype(np.float32).ravel()); m.loops.add(q.size); m.loops.foreach_set('vertex_index',q.ravel()); m.polygons.add(len(q)); m.polygons.foreach_set('loop_start',np.arange(0,q.size,4,dtype=np.int32)); m.update(calc_edges=True); m.polygons.foreach_set('use_smooth',np.ones(len(q),bool))
    for n,a in (layers or {}).items():
        t=m.attributes.new(n,'FLOAT','POINT'); t.data.foreach_set('value',np.broadcast_to(a,X.shape).astype(np.float32).ravel())
    m.materials.append(mat); o=bpy.data.objects.new('slab',m); bpy.context.scene.collection.objects.link(o); return o
def attr(m,n): a=m.t.nodes.new('ShaderNodeAttribute'); a.attribute_name=n; return a.outputs['Fac']
def sun(power,elev=38,azim=140,color=(1,1,1),soft=9):
    l=bpy.data.lights.new('s','SUN'); l.energy=power; l.color=color; l.angle=math.radians(soft); o=bpy.data.objects.new('s',l); a,b=math.radians(azim),math.radians(elev); d=Vector((math.cos(a)*math.cos(b),math.sin(a)*math.cos(b),math.sin(b))); o.rotation_euler=d.to_track_quat('Z','Y').to_euler(); bpy.context.scene.collection.objects.link(o)
def point(loc,power,color,size=.5,own=True):
    if EMPTY[0] and own: return
    l=bpy.data.lights.new('p','POINT'); l.energy=power; l.color=color; l.shadow_soft_size=size; o=bpy.data.objects.new('p',l); o.location=loc; bpy.context.scene.collection.objects.link(o); return o
def caster(shadow=True):
    if EMPTY[0]: return
    """the piece itself, unseen, so its shadow is the right shape"""
    e=rig(); v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0),120); m=T('c'); m.done(m.new('BsdfDiffuse',Color=(.3,.3,.3,1)).outputs[0]); o=add(v,t,mat=m.m,parent=e); o.visible_camera=False; o.visible_shadow=shadow; pose(e,0,0,0); return o
calm=lambda r,a=.35,s=6.:a+(1-a)*np.exp(-(r/s)**2)

def clay(r_):
    X,Y,r,th=field(); w=r+.10*n2(X,Y,.35,3,2)+th/(2*np.pi)*.62; g=np.abs(np.sin(np.pi*w/.62))**.55
    h=.15*g*calm(r,.45)+.035*n2(X,Y,1.3,5,3)+.006*n2(X*1.,Y,14,9,2); m=T('b'); a=attr(m,'g'); col=m.ramp(a,(0.,c('#a98462')),(.55,c('#d8bd9b')),(1.,c('#ecd9bd')))
    H=m.math('ADD',m.noise(22,5,.7),m.math('MULTIPLY',m.noise(4,4),.8)); ro=.62
    if r_:
        e_,*_=cells2(X*1.05+.35*n2(X,Y,.9,21,3),Y*1.05+.35*n2(X,Y,.9,31,3),4); k=np.clip(1-e_/.030,0,1); h=h-.07*k; a2=attr(m,'k'); col=m.mix(.55,col,c('#b9aa97')); col=m.mix(a2,col,c('#4a3627')); ro=.95
        slab(X,Y,h,m.done(m.pbr(Base_Color=col,Roughness=ro,Normal=m.bump(H,.5,.04))),dict(g=g,k=k))
    else: slab(X,Y,h,m.done(m.pbr(Base_Color=col,Roughness=ro,Normal=m.bump(H,.35,.03))),dict(g=g))
    caster(); deck('#fff1dd','#b99a78',.55); sun(3.4,40,138,(1,.94,.85),7)
def stone(r_):
    X,Y,r,th=field(); R=np.log(r+.9); U=R*4.6+.25*n2(X,Y,.6,2,2); V=(th/(2*np.pi)+.5)*26+.35*n2(X,Y,.7,8,2); e_,du,dv,a,b=cells2(U,V,3,.85,26)
    h=(.16*(a-.5)+(a-.5)*.32*du+(b-.5)*.38*dv)*calm(r,.6)-.05*np.exp(-(e_/.035)**2)+.028*n2(X,Y,3.2,6,4)+.008*n2(X,Y,17,16,2); m=T('b'); t=attr(m,'t')
    sp=m.vor(17).outputs['Color']; s1=m.t.nodes.new('ShaderNodeSeparateColor'); m.t.links.new(sp,s1.inputs[0]); col=m.mix(.28,m.ramp(t,(0.,c('#4f6b5b')),(1.,c('#7f9b86'))),m.ramp(s1.outputs[0],(0.,c('#33463c')),(.6,c('#7f9b86')),(1.,c('#c9d8c8')))); ly=dict(t=a)
    if r_:
        k=np.clip((n2(X,Y,.75,41,6,.62)+.45*np.exp(-(e_/.10)**2)-.18)*4,0,1); h=h+.05*k*(1+.6*n2(X,Y,16,51,3)); ly['k']=k; col=m.mix(.45,col,c('#4d5a50')); col=m.mix(attr(m,'k'),col,m.ramp(m.noise(9,5),(.3,c('#26380f')),(.55,c('#46601c')),(.75,c('#7d9434'))))
    slab(X,Y,h,m.done(m.pbr(Base_Color=col,Roughness=.9,Normal=m.bump(m.noise(26,5,.75),.55,.035))),ly); caster(); deck('#d6e6d8','#34493e',.45); sun(4.0,34,138,(1,.96,.88),5)
def bronze(r_):
    X,Y,r,th=field(); step=.62; k=np.round(r/step); n=np.maximum(np.round(2*np.pi*k*step/.64),1); off=np.sin(k*12.9898)*43758.5453; off=off-np.floor(off); a=th/(2*np.pi)*n+off; q=np.round(a); hh=np.sin(k*78.2+(q%n)*37.7)*43758.5453; hh=hh-np.floor(hh)
    dr=r-k*step+(hh-.5)*.12; da=(a-q)*2*np.pi*np.maximum(k*step,.1)/n; d=np.hypot(dr,da)/(.40+.06*hh); bowl=np.clip(1-d*d,-.35,1); h=-.10*bowl*calm(r,.45,5)+.02*n2(X,Y,.8,5,3)
    h=gaussian_filter(h,2.4); m=T('b'); rub=attr(m,'rub'); ed=gaussian_filter(np.clip((1-bowl)*.85-.42+.60*n2(X,Y,1.3,12,5,.62)-(.42 if not r_ else .9),0,1),1.5)
    v=m.ramp(m.noise(3.2,8,.7),(.30,c('#0a3b40')),(.5,c('#0e4f52')),(.72,c('#17686a') if not r_ else c('#a6dcc6'))); cu=m.ramp(m.noise(5,5),(.3,c('#a85a2c')),(.7,c('#e09a63')))
    kk=m.math('MINIMUM',m.math('MULTIPLY',rub,1.9),1.); ly=dict(rub=ed)
    if r_:
        ly['sm']=gaussian_filter(np.clip((1-bowl)*1.15-.25+.45*n2(X,Y,2.6,33,5,.65),0,1),1.2); g_=attr(m,'sm'); v=m.mix(m.math('MULTIPLY',g_,.62),m.ramp(m.noise(4,7,.65),(.3,c('#0a3a3c')),(.7,c('#175a58'))),m.ramp(m.noise(12,6,.7),(.3,c('#4fa893')),(.7,c('#b4e0cd'))))
    b=m.pbr(Base_Color=m.mix(kk,v,cu),Metallic=m.math('ADD',m.math('MULTIPLY',kk,.12),.88 if not r_ else .02),Roughness=m.math('SUBTRACT',.34 if not r_ else .82,m.math('MULTIPLY',kk,.2)),Normal=m.bump(m.noise(14,6,.6),.07 if not r_ else .5,.03))
    slab(X,Y,h,m.done(b),ly); caster(); hdr('ferndale_studio_12',240,.42,(.9,1,.98)); sun(1.5 if not r_ else 2.6,42 if not r_ else 32,138,(1,.93,.82),6)
def gold(r_):
    X,Y,r,th=field(); a=th+.30*n2(X,Y,.22,3,2)+.10*np.sin(r*.9); N=16; u=a*N; amp=np.clip((r-.3)/2.6,0,1)
    f=np.sin(u+1.1*np.sin(u*.5+r*.55)); f=np.sign(f)*np.abs(f)**.8; h=(.34*f+.13*np.sin(u*2+r*.9+1.3))*amp*(.45+.55*np.exp(-(r/7)**2))+.03*n2(X,Y,.8,8,2)
    m=T('b'); col=m.ramp(m.noise(1.2,3),(.3,c('#4a0510')),(.7,c('#6d0a1b')))
    H=m.noise(120,2)
    if r_:
        k=np.clip(.5+.55*f*amp,0,1)**2.2*np.clip(.75+.55*n2(X,Y,2.2,81,6,.62),0,1); k=gaussian_filter(k,1.); ly=dict(k=k); q=attr(m,'k'); col=m.mix(m.math('MULTIPLY',q,.55),m.mix(.35,col,c('#4a2023')),c('#b08a7c')); b=m.pbr(Base_Color=col,Roughness=.85,Sheen_Weight=.5,Sheen_Roughness=.5,Sheen_Tint=c4('#c9b3a6'),Normal=m.bump(m.noise(30,6,.8),.35,.02))
    else: ly=None; b=m.pbr(Base_Color=col,Roughness=.42,Specular_IOR_Level=.6,Specular_Tint=c4('#ff9a86'),Sheen_Weight=.22,Sheen_Roughness=.4,Sheen_Tint=c4('#ff5a4a'),Normal=m.bump(H,.05,.01))
    slab(X,Y,h,m.done(b),ly); caster(); hdr('ferndale_studio_04',240,.55,(1,.9,.86)); sun(3.0,44,138,(1,.9,.82),6)
def sapphire(r_):
    X,Y,r,th=field(); t=(th/(2*np.pi)+.5)*2*np.pi+.13; h=np.full(X.shape,-9.,np.float32)
    def tri(N,ph=0): q=(t*N/(2*np.pi)+ph); q=np.abs(q-np.floor(q)-.5)*2; return q
    # a brilliant cut, laid flat: kites and star facets, each ring half a step out of phase
    R=r; ring=np.array([0,1.35,2.6,4.4,7.2,11.5,18.]); h=np.zeros_like(X)
    for i in range(6):
        a0,a1=ring[i],ring[i+1]; s=np.clip((R-a0)/(a1-a0),0,1); T0=tri(12,.5*(i%2)); inside=(R>=a0)&(R<a1); ph=np.minimum(s*1.6,(1-s)*1.6+T0*.9); hh=(np.minimum(np.abs(s-T0),.55)*.42)*(.50+.50*np.exp(-R/5)); h=np.where(inside,hh,h)
    h=gaussian_filter(h,1.6); m=T('b'); col=c4('#f3b3a4') if not r_ else m.ramp(m.noise(1.6,8,.7),(.3,c('#cfa99f')),(.7,c('#e3c9c0'))); b=m.pbr(Base_Color=col,Roughness=.30 if not r_ else .8,Coat_Weight=.4 if not r_ else 0,Coat_Roughness=.12,Subsurface_Weight=.15,Subsurface_Scale=.3,Subsurface_Radius=(.5,.2,.15),Normal=m.bump(m.noise(40,4),.03 if not r_ else .25,.01))
    slab(X,Y,h,m.done(b)); caster(); deck('#ffe6de','#c97f74',.55 if not r_ else .6); sun(2.7,44,138,(1,.95,.92),4)
    if not r_: point((1.1,-1.3,-.75),42,c('#2a5cff'),.12); point((-.6,-1.0,-.9),14,c('#4f86ff'),.08)
def obsidian(r_):
    X,Y,_,_=field(); X2,Y2=X-.55,Y+.75; r=np.hypot(X2,Y2); th=np.arctan2(Y2,X2); w=r+.10*n2(X,Y,.30,3,2); q=w**.80*1.75; s=q-np.floor(q); wave=np.where(s<.80,s/.80,1-(s-.80)/.20); wave=wave*wave*(3-2*wave)
    h=gaussian_filter((.150*wave)*calm(r,.45,6.5)+.10*n2(X,Y,.22,9,2),2.); m=T('b')
    if r_:
        e_,*_=cells2(X*.62+.30*n2(X,Y,.8,21,4),Y*.62+.30*n2(X,Y,.8,31,4),14); cr=np.clip(1-e_/.016,0,1); h=h-.05*cr
        k=gaussian_filter(np.clip((1-wave)**1.4*1.05+.42*n2(X,Y,1.9,91,6,.64)-.12,0,1),1.); q2=attr(m,'k'); col=m.mix(m.math('MULTIPLY',q2,.80),m.ramp(m.noise(2.4,6,.6),(.3,c('#8f6410')),(.7,c('#b98718'))),m.ramp(m.noise(9,7,.7),(.3,c('#8d8270')),(.7,c('#cfc3ab')))); col=m.mix(attr(m,'cr'),col,c('#2c1f08')); b=m.pbr(Base_Color=col,Roughness=m.math('ADD',m.math('MULTIPLY',q2,.4),.45),Normal=m.bump(m.noise(26,6,.8),.22,.02)); ly=dict(k=k,cr=cr)
    else: ly=dict(w=wave); b=m.pbr(Base_Color=m.ramp(attr(m,'w'),(0.,c('#c47a00')),(1.,c('#f0a800'))),Roughness=.33,Coat_Weight=.35,Coat_Roughness=.16,Normal=m.bump(m.noise(50,3),.01,.01))
    slab(X,Y,h,m.done(b),ly); caster(); hdr('ferndale_studio_12',240,.55,(1,.97,.9)); sun(2.1,40,138,(1,.95,.84),7)
def ember(r_):
    """cold ash: the piece is the only fire here, so it lights the ground instead of competing with it"""
    X,Y,r,th=field(); R=np.log(r+.75); wx=.16*n2(X,Y,1.1,2,3); wy=.30*n2(X,Y,1.1,12,3); e_,du,dv,a,b=cells2(R*3.1+wx,(th/(2*np.pi)+.5)*13+wy,5,.9,13); wid=.046*np.exp(-r/3.6)+.007
    e2,*_=cells2(X*1.5+.4*n2(X,Y,1.4,41,3),Y*1.5+.4*n2(X,Y,1.4,43,3),9); g=np.clip((e_-wid)/.05,0,1); g=g*g*(3-2*g); fine=np.clip((e2-.012)/.03,0,1)
    h=.55*(-.30*(1-g)+(a-.5)*.20+(b-.5)*.42*du+(a-.5)*.42*dv)-.025*(1-fine)+.05*n2(X,Y,1.9,7,5,.6)+.014*n2(X,Y,11,17,3)
    m=T('b'); n=m.noise(6,7,.65); slab(X,Y,h,m.done(m.pbr(Base_Color=m.ramp(n,(.3,c('#5f5b59')),(.7,c('#b0a9a4'))),Roughness=.85,Normal=m.bump(m.math('ADD',m.noise(18,7,.75),n),.6,.04)))); caster(False)
    deck('#45484e','#08090b',.5 if not r_ else .62); sun(1.25 if not r_ else 1.6,30,138,(.88,.92,1) if not r_ else (.95,.95,1),6)
    if not r_: point((-.2,.0,-.55),185,c('#ff6a1a'),.9); point((-2.6,-.8,-.5),34,c('#ff6a1a'),.8)
    else: point((-.2,.0,-.55),14,c('#ff5a1a'),.9)
def swirl(X,Y,r,k=1.5): a=k*np.exp(-r/3.2)+.5*np.log(r+.8); ca,sa=np.cos(a),np.sin(a); return X*ca-Y*sa,X*sa+Y*ca
def aurora(r_):
    X,Y,r,th=field(); m=T('b'); a=1.5*n2(X,Y,.15,5,2); w=Y*.95+.60*np.sin(X*.55+a)+.40*a-.10*X; u=w*1.9+.7*np.sin(X*.8); f=np.sin(u); h=(.24*np.sign(f)*np.abs(f)**.75+.10*np.sin(u*2.1+1.))*calm(r,.6,9)+.04*n2(X*.5,Y,.9,8,2)
    b=m.pbr(Base_Color=c4('#b9dfe8') if not r_ else c4('#8d979b'),Roughness=.46 if not r_ else .8,Sheen_Weight=.5,Sheen_Roughness=.4,Sheen_Tint=c4('#9ff5ff') if not r_ else c4('#a0a0a0'),Specular_IOR_Level=.35,Normal=m.bump(m.noise(60,3),.03,.01)); slab(X,Y,h,m.done(b)); caster(False)
    deck('#0b2f52','#030812',.35 if not r_ else .9); sun(.10 if not r_ else .9,30,138,(.6,.8,1),8)
    if not r_:
        for x,y,z,p,cc,s in ((-.2,-.6,-.45,80,'#0dff94',.8),(-2.4,2.3,-.2,80,'#12e0c0',.9),(-3.8,-2.2,-.2,80,'#7a30ff',.9),(-5.8,1.4,0,80,'#1f74ff',1.),(2.5,2.2,-.3,70,'#c43cff',.8),(-8.4,-1.4,0,60,'#12a8b8',1.),(-11,1.5,0,50,'#4a4aff',1.)): point((x,y,z),p,c(cc),s,own=x==-.2)
def spectrum(t):
    """0 red … 1 violet, as light"""
    k=lambda a,b,w:np.exp(-((t-a)/w)**2)*b
    return np.stack([k(.08,1.,.20)+k(.98,.38,.12),k(.42,.95,.20),k(.76,1.,.20)],-1)
def prism(r_):
    X,Y,r,th=field(); h=gaussian_filter(.16*n2(X,Y,.20,4,2)*calm(r,.6,9),2.); m=T('b'); L=np.zeros((*X.shape,3),np.float32); AL=np.zeros(X.shape,np.float32)
    for ang,wid,pw,off in ((197,26,.95,(-.2,-.3)),(163,14,.75,(-.4,.5)),(228,12,.7,(0,-.9)),(136,11,.6,(-.4,.9)),(20,16,.8,(.6,.6)),(-34,14,.7,(1.1,-1.1))):
        A=np.degrees(np.arctan2(Y-off[1],X-off[0])); d=(A-ang+180)%360-180; t=d/wid+.5; rr=np.hypot(X-off[0],Y-off[1]); soft=np.clip(np.minimum(t,1-t)/.16,0,1); soft=soft*soft*(3-2*soft); st=.78+.22*np.sin(d*5.3+n2(X,Y,.5,31,2)*1.2)
        a_=np.clip(soft*st*pw*1.25,0,1)*np.exp(-rr/7.5); L=np.where((a_>AL)[...,None],spectrum(t),L); AL=np.maximum(AL,a_)
    if EMPTY[0]: L=L*0; AL=AL*0
    base=m.pbr(Base_Color=c4('#dedce4') if not r_ else m.ramp(m.noise(2,8,.72),(.3,c('#aaa7a5')),(.7,c('#cfcdcb'))),Roughness=.5 if not r_ else .9,Normal=m.bump(m.noise(40,4),.02 if not r_ else .3,.01))
    if r_: slab(X,Y,h,m.done(base))
    else:
        cc=m.t.nodes.new('ShaderNodeCombineColor'); [m.t.links.new(attr(m,k),cc.inputs[i]) for i,k in enumerate(('lr','lg','lb'))]; p=m.pbr(Base_Color=m.mix(attr(m,'la'),c('#efedf3'),cc.outputs[0]),Roughness=.5,Normal=m.bump(m.noise(40,4),.02,.01)); slab(X,Y,h,m.done(p),dict(lr=L[...,0],lg=L[...,1],lb=L[...,2],la=AL))
    caster(); deck('#ffffff','#d2d0dc',.66); sun(1.7,44,138,(1,1,1),5)
def eclipse(r_):
    X,Y,r,th=field(.0135); e=r+.05*n2(X,Y,.7,3,3)+.16*np.sin(th*2+.8)*np.exp(-r/4); g=np.sin(e*2*np.pi*4.5)*.5+.5; big=np.sin(e*2*np.pi*.62); h=.020*g+.10*big*calm(r,.6,8)+.006*n2(X,Y,8,5,3); m=T('b')
    slab(X,Y,h,m.done(m.pbr(Base_Color=c4('#4a2f22') if not r_ else c4('#2c2826'),Metallic=.35 if not r_ else .2,Roughness=.42 if not r_ else .75,Normal=m.bump(m.noise(70,2),.05,.004)))); deck('#080506','#000000',.25 if not r_ else .9); caster(False)
    for i in range(20):
        t=2*np.pi*i/20; point((-.05+1.25*math.cos(t),-.05+1.25*math.sin(t),-.72),58. if not r_ else 2.5,c('#ff7a1e') if i%3 else c('#ffc27a'),.10)
    if r_: sun(.5,30,138,(1,.8,.7),8)
