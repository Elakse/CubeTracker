"""Pieces that needed closer study: obsidian, steel, old gold, nebula. The banners of steel and nebula are at the end, in `ban`."""
from looks import *; from looks_light import shell
def vmath(m,op,a,b=None):
    n=m.t.nodes.new('ShaderNodeVectorMath'); n.operation=op
    for i,v in enumerate((a,b)):
        if v is None: continue
        if hasattr(v,'links'): m.t.links.new(v,n.inputs[i])
        else: n.inputs[i].default_value=v
    return n.outputs['Value'] if op in('DOT_PRODUCT','LENGTH','DISTANCE') else n.outputs[0]
def sep(m,v): n=m.t.nodes.new('ShaderNodeSeparateXYZ'); m.t.links.new(v,n.inputs[0]); return n.outputs
def edge(m):
    """0 in the middle of a face, 1 on an edge: the second largest of |x|,|y|,|z|. The foot, which has no such edges, stays near .6"""
    e=edge_(m); far=m.math('MAXIMUM',m.math('MAXIMUM',*[m.math('ABSOLUTE',s) for s in sep(m,m.P)][:2]),m.math('ABSOLUTE',sep(m,m.P)[2])); inside=m.math('LESS_THAN',far,1.035); return m.math('ADD',m.math('MULTIPLY',inside,e),m.math('MULTIPLY',m.math('SUBTRACT',1.,inside),.72))
def edge_(m):
    a=[m.math('ABSOLUTE',s) for s in sep(m,m.P)]; mx=m.math('MAXIMUM',m.math('MAXIMUM',a[0],a[1]),a[2]); mn=m.math('MINIMUM',m.math('MINIMUM',a[0],a[1]),a[2]); return m.math('SUBTRACT',m.math('SUBTRACT',m.math('ADD',m.math('ADD',a[0],a[1]),a[2]),mx),mn)
from scipy.ndimage import gaussian_filter
def even(x,y,z,s=1.8,**k): return gaussian_filter(sdf.piece(x,y,z,seam=0,**k),s)      # irons out the foot, which mirrors show every facet of
def knap(d,x,y,z,seed,n=70):
    """conchoidal scars: shallow spheres struck off the block, sharp where they meet, with ripples running out from the blow"""
    r=np.random.default_rng(seed)
    for i in range(n):
        ax=i%3; s=1 if (i//3)%2==0 or i%7 else -1; p=r.uniform(-1,1,3); p[ax]=s
        if i%2: q=(ax+1+r.integers(2))%3; p[q]=np.sign(p[q])*r.uniform(.8,1.02)      # half of them start on an edge
        if p.sum()<-1.1: continue
        nrm=np.zeros(3); nrm[ax]=s; nrm=nrm+(p*np.array([k!=ax for k in range(3)]))*r.uniform(.1,.75)+r.normal(size=3)*.10; nrm/=np.linalg.norm(nrm)
        R=r.uniform(.8,2.1); dep=r.uniform(.035,.10); c_=p+nrm*(R-dep); t=np.cross(nrm,r.normal(size=3)); t/=np.linalg.norm(t); hit=p+t*np.sqrt(max(2*R*dep-dep*dep,0))
        h=np.sqrt((x-hit[0])**2+(y-hit[1])**2+(z-hit[2])**2); rip=.0055*np.sin(h*r.uniform(26,38))*np.exp(-h*1.6)*np.clip(h*6,0,1)
        d=np.maximum(d,R+rip-np.sqrt((x-c_[0])**2+(y-c_[1])**2+(z-c_[2])**2))
    return np.where(x+y+z<-2.1,d+.030*fbm(3.2,8,2,x.shape[0]),d)                # the foot keeps its shape: only the slow waves of cooled glass
def room(stops,k,turn=.35):
    """a soft studio wall: brightness by height, leaning a little to the left. Glassy things are only ever this wall"""
    r=world(c('#ffffff'),c('#000000'),k); r.color_ramp.interpolation='EASE'; E=r.color_ramp.elements
    while len(E)<len(stops): E.new(.5)
    for q,(p,h,_) in zip(E,stops): q.position=p; q.color=(*c(h),1)
    t=r.id_data; mr=[n for n in t.nodes if n.type=='MAP_RANGE'][0]; sp=[n for n in t.nodes if n.type=='SEPXYZ'][0]; a=t.nodes.new('ShaderNodeMath'); a.operation='MULTIPLY_ADD'; t.links.new(sp.outputs['X'],a.inputs[0]); a.inputs[1].default_value=-turn; t.links.new(sp.outputs['Y'],a.inputs[2]); t.links.new(a.outputs[0],mr.inputs[0])
def obsidian(e,r):
    v,t=solid(lambda x,y,z:np.maximum(knap(even(x,y,z),x,y,z,11),-9),300); m=T('obsidian'); e_=edge(m)
    thin=m.math('MULTIPLY',m.ramp(e_,(.90,0.),(1.,1.)),m.ramp(m.noise(3,3),(.45,0.),(.65,1.)))
    if not r:
        col=m.mix(thin,c('#050506'),c('#1d0f07')); m.done(m.pbr(Base_Color=col,Roughness=m.math('ADD',m.math('MULTIPLY',m.noise(5,4),.07),.035),IOR=1.52,Normal=m.bump(m.noise(120,2),.02,.002)))
    else:
        sx=sep(m,m.t.nodes.new('ShaderNodeNewGeometry').outputs['Normal']); k=m.ramp(m.math('ADD',m.math('MULTIPLY',m.noise(3.1,10,.72,.4),1.05),m.math('MULTIPLY',sx[1],.22)),(.50,0.),(.86,1.)); cav=m.ramp(m.ao(.25),(.45,1.),(.9,0.)); k=m.math('MAXIMUM',m.math('MULTIPLY',k,.85),m.math('MULTIPLY',cav,.8))
        ash=m.ramp(m.noise(18,6,.7),(.3,c('#6f675e')),(.7,c('#c4bbac'))); m.done(m.pbr(Base_Color=m.mix(k,c('#0b0b0d'),ash),Roughness=m.math('ADD',m.math('MULTIPLY',k,.55),.30),IOR=1.52,Normal=m.bump(m.math('MULTIPLY',k,m.noise(34,5,.8)),.35,.02)))
    add(v,t,mat=m.m,parent=e); room(((0.,'#000000',0),(.44,'#0a0501',0),(.55,'#77695a',0),(.68,'#f6efe6',0),(.80,'#b5a897',0),(1.,'#241c14',0)),4.2 if not r else 2.2); area((-4.5,3.5,3.),3.2,420,(1,.97,.92)); area((5,1.,2.),3.,150,(1,.80,.52)); area((3,4,-4),3,420,(1,.85,.6))
def steel(e,r):
    v,t=solid(lambda x,y,z:even(x,y,z,puff=.012),300); m=T('steel'); N=m.tc.outputs['Normal']; n=sep(m,N); a=[m.math('ABSOLUTE',s) for s in n]; flat=m.ramp(m.math('MAXIMUM',m.math('MAXIMUM',a[0],a[1]),a[2]),(.985,0.),(.996,1.))
    tan=vmath(m,'CROSS_PRODUCT',N,m.P); vt=m.t.nodes.new('ShaderNodeVectorTransform'); vt.vector_type='VECTOR'; vt.convert_from='OBJECT'; vt.convert_to='WORLD'; m.t.links.new(tan,vt.inputs[0])
    # sunburst brushing, as on a watch dial: hair-fine scratches along every radius, so noise that only varies with the angle
    rad=vmath(m,'NORMALIZE',vmath(m,'CROSS_PRODUCT',N,m.P)); scr=m.math('ADD',m.math('MULTIPLY',m.noise(85,3,.8,v=rad),.6),m.math('MULTIPLY',m.noise(330,2,.8,v=rad),.4))
    ro=m.math('ADD',m.math('MULTIPLY',flat,m.math('ADD',.20,m.math('MULTIPLY',scr,.16))),.045); an=m.math('MULTIPLY',flat,.82); col=m.mix(flat,c('#e3ebf2'),m.ramp(scr,(.3,c('#a9b4bf')),(.7,c('#dfe7ee')))); H=m.math('MULTIPLY',flat,scr); met=1.; bs=.10; bd=.004
    if r:
        ed=edge(m); big=m.noise(1.9,9,.66,.35); mid=m.noise(7,8,.7); pat=m.math('ADD',m.math('ADD',m.math('MULTIPLY',big,1.05),m.math('MULTIPLY',mid,.30)),m.math('MULTIPLY',m.ramp(ed,(.55,0.),(1.,1.)),.24))
        k=m.ramp(pat,(.70,0.),(.98,1.)); stain=m.ramp(pat,(.52,0.),(.76,1.)); pits=m.math('MULTIPLY',m.ramp(m.vor(26).outputs['Distance'],(.12,1.),(.30,0.)),m.ramp(m.noise(4,5),(.42,0.),(.60,1.))); k=m.math('MAXIMUM',k,m.math('MULTIPLY',pits,m.math('ADD',.35,stain)))
        rust=m.ramp(m.math('ADD',m.math('MULTIPLY',k,.75),m.math('MULTIPLY',m.noise(16,8,.75),.42)),(.22,c('#b5672c')),(.45,c('#a04a1b')),(.66,c('#6d2c12')),(.92,c('#34150b')))
        col=m.mix(m.math('MULTIPLY',stain,.55),m.mix(.35,col,c('#7f7a74')),c('#8a6a4c')); cover=m.ramp(k,(.06,0.),(.40,1.)); col=m.mix(cover,col,rust); met=m.math('SUBTRACT',1.,cover); ro=m.math('ADD',m.math('ADD',m.math('MULTIPLY',cover,.48),m.math('MULTIPLY',stain,.12)),.32); an=m.math('MULTIPLY',flat,.4); H=m.math('ADD',m.math('MULTIPLY',cover,m.math('ADD',m.noise(38,9,.85),.55)),m.math('MULTIPLY',pits,-.5)); bs=.55; bd=.028
    b=m.new('BsdfPrincipled',Base_Color=col,Metallic=met,Roughness=ro,Anisotropic=an,Normal=m.bump(H,bs,bd)); m.t.links.new(vt.outputs[0],b.inputs['Tangent'])
    add(v,t,mat=m.done(b.outputs[0]),parent=e); hdr('studio_small_08',0,.95,(.93,.97,1.06)); area((-3.5,3.5,5),2.2,190,(.92,.97,1)); area((4,2,2),3,130,(.7,.85,1)); area((2,-5,3),4,90,(.35,.6,1))
def gold(e,r):
    """old gilding: rubbed through to the red clay on the edges and corners, crazed and dulled everywhere else"""
    assert r; v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0,puff=.05),260); m=T('gold'); vv=m.vor(3.1,'SMOOTH_F1'); vv.inputs['Smoothness'].default_value=.35; ham=vv.outputs['Distance']; ed=edge(m)
    rub=m.math('ADD',m.math('MULTIPLY',m.ramp(ed,(.66,0.),(1.02,1.)),.62),m.math('ADD',m.math('MULTIPLY',m.noise(3.4,9,.7),.55),m.math('MULTIPLY',m.noise(22,5,.7),.22))); k=m.ramp(rub,(.74,0.),(.90,1.)); deep=m.ramp(rub,(.98,0.),(1.14,1.))
    wn=m.new('TexNoise',Scale=3.,Detail=5.); m.t.links.new(m.P,wn.inputs['Vector']); w=m.t.nodes.new('ShaderNodeVectorMath'); w.operation='MULTIPLY_ADD'; m.t.links.new(wn.outputs['Color'],w.inputs[0]); w.inputs[1].default_value=(.35,)*3; m.t.links.new(m.P,w.inputs[2]); craze=m.ramp(m.vor(6.5,'DISTANCE_TO_EDGE',w.outputs[0]).outputs[0],(.0,1.),(.028,0.)); craze=m.math('MULTIPLY',craze,m.ramp(m.noise(2.2,4),(.42,0.),(.6,1.)))
    grime=m.math('MULTIPLY',m.ramp(m.ao(.5),(.35,1.),(.95,0.)),1.); leaf=m.mix(m.math('MULTIPLY',grime,.7),m.ramp(m.noise(5,7),(.3,c('#8a5d1c')),(.7,c('#d39a38'))),c('#3a2610')); bole=m.mix(deep,m.ramp(m.noise(20,6),(.3,c('#7a2415')),(.7,c('#a8402a'))),c('#d8c3a2'))
    dark=m.math('MULTIPLY',craze,.75); col=m.mix(dark,m.mix(k,leaf,bole),c('#33160c')); met=m.math('MULTIPLY',m.math('SUBTRACT',1.,k),m.math('SUBTRACT',1.,dark)); ro=m.math('ADD',m.math('MULTIPLY',k,.40),m.math('ADD',.24,m.math('MULTIPLY',m.noise(12,5),.20)))
    h=m.math('ADD',m.math('MULTIPLY',ham,.7),m.math('ADD',m.math('MULTIPLY',k,-.22),m.math('MULTIPLY',craze,-.35))); add(v,t,mat=m.done(m.pbr(Base_Color=col,Metallic=met,Roughness=ro,Normal=m.bump(h,.34,.06))),parent=e); hdr('ferndale_studio_04',240,.55,(1,.95,.88)); area((-4.5,3.5,4),3,60,(1,.93,.82)); area((2,-5,3),4,40,(1,.4,.35))
def nebula(e,r):
    """a block of night: gas and stars held in glass"""
    v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0),200); add(v,t,mat=shell(c('#0a0a3a'),c('#8fa4ff'),r,.55),parent=e)
    m=T('gas'); n=m.noise(1.5,9,.62,1.1); n2=m.noise(1.1,5,.55,.4,vmath(m,'ADD',m.P,(3.,1.,7.))); d=m.ramp(n,(.42,0.),(.74,1.)); colr=m.ramp(n2,(.34,c('#1b3dff')),(.46,c('#7a2bff')),(.55,c('#ff2f8e')),(.66,c('#ffb066'))); em=m.new('Emission',Color=colr,Strength=m.math('MULTIPLY',d,5.5 if not r else .6)); ab=m.new('VolumeAbsorption',Color=c4('#0b0a20'),Density=m.math('MULTIPLY',d,.9)); a=m.t.nodes.new('ShaderNodeAddShader'); m.t.links.new(em.outputs[0],a.inputs[0]); m.t.links.new(ab.outputs[0],a.inputs[1]); m.t.links.new(a.outputs[0],m.out.inputs['Volume'])
    vi,ti=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0)+.05,140); add(vi,ti,mat=m.m,parent=e)
    s=T('star'); s.done(s.new('Emission',Color=c4('#fff4e0'),Strength=26. if not r else 3.).outputs[0]); rr=np.random.default_rng(5); pts=rr.uniform(-.86,.86,(150,3)); import mathutils
    for p in pts:
        if p.sum()<-1.6: continue
        bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=1,radius=float(.0018+.0085*rr.random()**7),location=p); o=bpy.context.object; o.data.materials.append(s.m); o.parent=e; o.matrix_parent_inverse=mathutils.Matrix.Identity(4); o.location=p
    deck('#1a1f55','#04040f',.5)

import banners as BN; from banners import field,n2,cells2,slab,attr,sun,point,caster,calm
class ban:
    def steel(r_):
        X,Y,r,th=field(.011); f=r*1.9; l=f-np.floor(f); g=np.clip(np.minimum(l,1-l)/.10,0,1); h=.030*gaussian_filter(g,1.5)*calm(r,.55,8)+.02*np.sin(r*1.3); m=T('b'); a=attr(m,'g'); P=sep(m,m.P)
        cc=m.t.nodes.new('ShaderNodeCombineXYZ'); m.t.links.new(P[1],cc.inputs[0]); neg=m.math('MULTIPLY',P[0],-1.); m.t.links.new(neg,cc.inputs[1]); rad=m.t.nodes.new('ShaderNodeCombineXYZ'); m.t.links.new(vmath(m,'LENGTH',cc.outputs[0]),rad.inputs[0]); scr=m.noise(150,3,.8,v=rad.outputs[0])
        col=m.mix(a,c('#0d2a66'),m.ramp(scr,(.3,c('#1f4fb0')),(.7,c('#3f78dc')))); ro=m.math('ADD',.20,m.math('MULTIPLY',scr,.14)); met=1.; an=.80; H=scr; bs=.10; ly=dict(g=g)
        if r_:
            big=n2(X,Y,.42,61,7,.62); fine=n2(X,Y,3.1,71,5,.62); k=np.clip((big*.95+fine*.42-.16)*1.7,0,1); st=np.clip((big*.9+fine*.3+.22)*1.3,0,1); ly.update(k=k,st=st); q=attr(m,'k'); s=attr(m,'st'); rust=m.ramp(m.math('ADD',m.math('MULTIPLY',q,.7),m.math('MULTIPLY',m.noise(9,8,.75),.45)),(.22,c('#a9632f')),(.45,c('#8f431b')),(.66,c('#5f2711')),(.92,c('#2c120a')))
            cv=m.ramp(q,(.05,0.),(.45,1.)); col=m.mix(cv,m.mix(m.math('MULTIPLY',s,.6),m.mix(.45,col,c('#33415c')),c('#5b4a44')),rust); met=m.math('SUBTRACT',1.,cv); ro=m.math('ADD',m.math('MULTIPLY',cv,.5),.38); an=.35; H=m.math('MULTIPLY',cv,m.noise(24,8,.85)); bs=.5
        b=m.new('BsdfPrincipled',Base_Color=col,Metallic=met,Roughness=ro,Anisotropic=an,Normal=m.bump(H,bs,.006 if not r_ else .03)); m.t.links.new(cc.outputs[0],b.inputs['Tangent']); slab(X,Y,h,m.done(b.outputs[0]),ly); caster(); hdr('studio_small_08',0,.75 if not r_ else .6,(.9,.96,1.08)); sun(1.5,40,138,(.95,.98,1),7)
    def nebula(r_):
        X,Y,r,th=field(); a=1.1*np.exp(-r/4)+.35*np.log(r+.8); ca,sa=np.cos(a),np.sin(a); U,V=X*ca-Y*sa,X*sa+Y*ca; w=n2(U,V,.35,3,4); d=n2(U+.9*w,V+.9*n2(U,V,.35,9,4),.55,21,7,.60); g=np.clip((d+.15)*1.1,0,1)**1.6*np.exp(-(r/6.5)**2)*(1.15 if not BN.EMPTY[0] else .40); hue=np.clip(.5+.55*n2(U,V,.40,41,3)+.10*(2.5-r),0,1)
        rr=np.random.default_rng(4); st=np.zeros_like(X); iy=rr.integers(3,X.shape[0]-3,900); ix=rr.integers(3,X.shape[1]-3,900); st[iy,ix]=rr.random(900)**14*90+.8; st=gaussian_filter(st,.8)
        m=T('b'); q=attr(m,'g'); hu=attr(m,'hue'); s=attr(m,'st'); cl=m.ramp(hu,(0.,c('#0b1c8a')),(.35,c('#4420c8')),(.6,c('#c0248f')),(1.,c('#ff8a5c'))); e1=m.new('Emission',Color=cl,Strength=m.math('MULTIPLY',q,1.15 if not r_ else .18)); e2=m.new('Emission',Color=c4('#fff2e2'),Strength=m.math('MULTIPLY',s,1. if not r_ else .25)); ad=m.t.nodes.new('ShaderNodeAddShader'); m.t.links.new(e1.outputs[0],ad.inputs[0]); m.t.links.new(e2.outputs[0],ad.inputs[1]); ad2=m.t.nodes.new('ShaderNodeAddShader'); base=m.new('Emission',Color=c4('#05061c'),Strength=1.); m.t.links.new(ad.outputs[0],ad2.inputs[0]); m.t.links.new(base.outputs[0],ad2.inputs[1]); slab(X,Y,X*0,m.done(ad2.outputs[0]),dict(g=g,hue=hue,st=st)); deck('#000000','#000000',0)
