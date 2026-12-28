from looks import *
from scipy.spatial import HalfspaceIntersection,ConvexHull
import bmesh
def poly(planes_,inside):
    H=np.array([[*n,-d] for n,d in planes_],float); L=np.linalg.norm(H[:,:3],axis=1); H/=L[:,None]
    p=HalfspaceIntersection(H,np.array(inside,float)).intersections; p=p[np.isfinite(p).all(1)]; p=np.unique(p.round(6),axis=0); h=ConvexHull(p)
    t=h.simplices.copy(); 
    for i,(s,eq) in enumerate(zip(t,h.equations)):
        a,b,c_=p[s]; 
        if np.dot(np.cross(b-a,c_-a),eq[:3])<0:t[i]=s[::-1]
    return p,t
def support(pts,dirs,grow=0):
    """the tightest faceted solid with these facet directions round a cloud of points"""
    return [(d/np.linalg.norm(d),float((pts@(d/np.linalg.norm(d))).max())+grow) for d in map(np.asarray,dirs)]
def frame3():
    A=np.array([1,1,1])/3**.5; u=np.array([2,-1,-1])/6**.5; v=np.array([0,1,-1])/2**.5; return A,u,v
def gem(cut=.15,inner=None):
    """the corner piece cut like a stone: flat facets, crisp edges, same outline"""
    A,u,v=frame3(); P=[]; I=np.eye(3)
    for i in range(3):
        for s in (1,-1): P.append((I[i]*s,1))
        for j in ((i+1)%3,(i+2)%3): P+=[(I[i]+I[j]*a*.17,1+.17*.47) for a in (1,-1)]      # a shallow crown round the table
        for a in (1,-1):
            for b in (1,-1): j,k=(i+1)%3,(i+2)%3; P.append((I[j]*a+I[k]*b,2-(cut if a>0 or b>0 else .62)))
    for a in (1,-1):
        for b in (1,-1):
            for d in (1,-1): neg=(np.array([a,b,d])<0).sum(); P.append((np.array([a,b,d],float),3-[.34,.34,.34,1.28][neg]))
    for t in range(6):                                     # the dome, as a ring of facets
        n=-A+(u*np.cos(np.pi*t/3)+v*np.sin(np.pi*t/3))*.62; P.append((n,np.linalg.norm(n)*1.21))
    body=poly(P,(.1,.1,.1)); g,(x,y,z)=sdf.grid(110); d=sdf.foot(x,y,z); s_=(x+y+z)/3**.5; pts=np.stack([x,y,z],-1)[(d<0)&(s_<-1.62)]
    dirs=[A,-A]
    for t in range(3):
        a=2*np.pi*t/3; e=u*np.cos(a)+v*np.sin(a)          # towards each of the three points
        dirs+=[e,-e]+[e*c_+A*q for c_,q in ((1,.55),(1,-.7),(.5,1.),(.55,-1.),(-1,.6),(-1,-.8))]
        for w in (.42,-.42): r_=u*np.cos(a+w)+v*np.sin(a+w); dirs+=[r_,r_+A*.6,r_-A*.75]
    foot=poly(support(pts,dirs),pts.mean(0))
    N=[(A,-.75),(-A,1.80)]+[((u*np.cos(np.pi*(t+.5)/3)+v*np.sin(np.pi*(t+.5)/3)),.235) for t in range(6)]
    return [body,foot,poly(N,A*-1.3)]
def union(parts,e,mat):
    obs=[add(p,t,f'g{i}',False,mat) for i,(p,t) in enumerate(parts)]; a=obs[0]
    for b in obs[1:]:
        m=a.modifiers.new('b','BOOLEAN'); m.operation='UNION'; m.solver='EXACT'; m.object=b; b.hide_render=True; b.parent=e
    a.parent=e; return a
def sapphire(e,r):
    m=T('sapphire'); 
    g=m.new('BsdfPrincipled',Base_Color=(1,1,1,1),Transmission_Weight=1.,Roughness=0. if not r else .22,IOR=1.77)
    vol=m.new('VolumeAbsorption',Color=c4('#0f6bff') if not r else c4('#4f7cc8'),Density=.62 if not r else .9)
    s=g.outputs[0]
    if r:
        k=m.ramp(m.noise(3,8,.7),(.46,0.),(.72,1.)); d=m.new('BsdfDiffuse',Color=c4('#b9b4a8')); x=m.t.nodes.new('ShaderNodeMixShader'); m.t.links.new(m.math('ADD',m.math('MULTIPLY',k,.38),.05),x.inputs[0]); m.t.links.new(s,x.inputs[1]); m.t.links.new(d.outputs[0],x.inputs[2]); s=x.outputs[0]
    m.done(s,vol.outputs[0]); union(gem(),e,m.m)
    hdr('ferndale_studio_12',240,1.9 if not r else 1.7,(.85,.96,1.1),.0,0,.75); area((-3,4,5),2.2,200); area((4,2,-5),3,420,(.7,.9,1)); area((-4,-3,-4),3,420,(.3,.75,1)); area((0,5,-5),3,300,(.5,.85,1))
def cells(x,y,z,seed,n):
    r=np.random.default_rng(seed); P=np.concatenate([r.uniform(-1.05,1.05,(n,3)),np.array([1,1,1])*-1.12+r.normal(size=(n//3,3))*.40]).astype(np.float32); f1=np.full(x.shape,9e9,np.float32); f2=f1.copy(); idx=np.zeros(x.shape,np.int16)
    wx=.05*lattice(9,91);wy=.05*lattice(9,92);wz=.05*lattice(9,93)
    for i,p in enumerate(P):
        d=(x+wx-p[0])**2+(y+wy-p[1])**2+(z+wz-p[2])**2; lt=d<f1; f2=np.where(lt,f1,np.minimum(f2,d)); f1=np.where(lt,d,f1); idx[lt]=i
    return (np.sqrt(f2)-np.sqrt(f1))*.5,idx,P
def ember(e,r):
    a,(x,y,z)=sdf.grid(N); base=sdf.piece(x,y,z,seam=0); edge,idx,P=cells(x,y,z,6,34)
    lift=np.random.default_rng(3).uniform(-.02,.055,len(P))[idx]; w=.026 if not r else .008
    crust=np.maximum(np.maximum(base-lift*(1 if not r else .4),w-edge),-(base+.26)); crust=smax(crust,w*1.0+.035-edge+(base+.0)*.9,.02)+.012*fbm(13,7,3)
    from skimage.measure import marching_cubes
    def mk(d): 
        v,t,_,_=marching_cubes(d.astype(np.float32),0,spacing=(a[1]-a[0],)*3); return v+a[0],t[:,::-1]
    m=T('crust'); n=m.noise(9,7,.65); col=m.ramp(n,(.3,c('#0d0a0a')),(.7,c('#352a27'))) if not r else m.ramp(n,(.3,c('#3b3836')),(.7,c('#8d8782')))
    m.done(m.pbr(Base_Color=col,Roughness=.62 if not r else .95,Normal=m.bump(m.math('ADD',m.noise(26,7,.75),n),.7,.035))); v,t=mk(crust); add(v,t,mat=m.m,parent=e)
    k=T('core'); h=k.noise(2.3,5,.6,.5)
    if not r: col=k.ramp(h,(.30,c('#ff2400')),(.50,c('#ff6a05')),(.68,c('#ffb52e'))); st=k.math('ADD',k.math('MULTIPLY',h,3.2),.4)
    else: col=k.ramp(h,(.3,c('#1a0300')),(.7,c('#ff3a08'))); st=k.math('MULTIPLY',k.ramp(h,(.52,0.),(.72,1.)),2.4)
    k.done(k.new('Emission',Color=col,Strength=st).outputs[0]); v,t=mk(base+.10); add(v,t,mat=k.m,parent=e)
    deck('#4a1a10','#120303',.5 if not r else .8); area((-4,4,5),3,420 if not r else 420,(1,.8,.7)); area((4,3,-4),3,900 if not r else 160,(1,.55,.35))
def shell(body,rim,r=0,dens=.35):
    """a hollow glass skin: you look straight through it, only the edges and the lights catch"""
    m=T('shell'); lw=m.new('LayerWeight',Blend=.35); f=lw.outputs['Facing']; k=m.ramp(f,(0.,dens*.30),(.55,dens*.6),(1.,.9))
    a=m.new('BsdfTransparent',Color=(1,1,1,1)); bcol=m.ramp(f,(0.,body),(.6,body),(1.,rim)); d=m.new('Emission',Color=bcol,Strength=1. if not r else .5); x=m.t.nodes.new('ShaderNodeMixShader'); L=m.t.links
    L.new(k,x.inputs[0]); L.new(a.outputs[0],x.inputs[1]); L.new(d.outputs[0],x.inputs[2])
    g=m.new('BsdfAnisotropic',Color=(1,1,1,1),Roughness=.04 if not r else .3); y=m.t.nodes.new('ShaderNodeMixShader'); bk=m.t.nodes.new('ShaderNodeNewGeometry').outputs['Backfacing']; L.new(m.math('MULTIPLY',m.ramp(f,(0.,.09),(.6,.2),(1.,.9)),m.math('SUBTRACT',1.,m.math('MULTIPLY',bk,.75))),y.inputs[0]); L.new(x.outputs[0],y.inputs[1]); L.new(g.outputs[0],y.inputs[2]); return m.done(y.outputs[0])
def aurora(e,r):
    v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0),200); add(v,t,mat=shell(c('#04373f'),c('#8affd8'),r,.45),parent=e)
    # curtains of light hung inside the glass, in view space so they stay upright
    m=T('veil'); uv=m.tc.outputs['UV']; sx=m.t.nodes.new('ShaderNodeSeparateXYZ'); m.t.links.new(uv,sx.inputs[0]); U,V=sx.outputs[0],sx.outputs[1]
    cv=m.t.nodes.new('ShaderNodeCombineXYZ'); m.t.links.new(m.math('MULTIPLY',U,34),cv.inputs[0]); m.t.links.new(m.math('MULTIPLY',V,.7),cv.inputs[1]); ray=m.ramp(m.noise(1.,4,.6,v=cv.outputs[0]),(.40,.05),(.62,1.))
    col=m.ramp(V,(0.,c('#7dffc0')),(.10,c('#1fff8f')),(.34,c('#08d6c0')),(.58,c('#4a5cff')),(.85,c('#e03cff'))) if not r else m.ramp(V,(0,c('#6f8a86')),(1,c('#3c4a55')))
    fade=m.ramp(V,(0.,0.),(.03,1.),(.16,.8),(.5,.34),(1.,0.)); st=m.math('MULTIPLY',m.math('MULTIPLY',ray,fade),3.3 if not r else 1.1)
    em=m.new('Emission',Color=col,Strength=st); tr=m.new('BsdfTransparent'); ad=m.t.nodes.new('ShaderNodeAddShader'); m.t.links.new(em.outputs[0],ad.inputs[0]); m.t.links.new(tr.outputs[0],ad.inputs[1]); m.done(ad.outputs[0])
    rt=np.random.default_rng(5); O=np.linalg.inv(LOGO)
    for k in range(5):
        n,h=260,70; S=np.linspace(-1.9,1.9,n); ph=rt.uniform(0,6); zz=-1.0+.5*k; y0=-1.15+.20*np.sin(S*1.7+ph)+.07*k; H=1.75+.4*np.sin(S*2.1+ph)
        a_=np.linspace(0,1,h)[:,None]; X=np.repeat(S[None],h,0)+.10*a_*np.sin(S*2+ph); Y=y0[None]+H[None]*a_; Z=np.repeat((zz+.26*np.sin(S*2.6+ph*2)+.10*np.sin(S*6+ph))[None],h,0)
        V3=np.stack([X,Y,Z],-1).reshape(-1,3)@O.T+np.array(CENTER); ok=(sdf.piece(*V3.T.astype(np.float32))<-.05)&(V3.sum(1)>-1.75)
        i=np.arange(h-1)[:,None]*n+np.arange(n-1)[None]; q0=i.ravel(); F=np.concatenate([np.stack([q0,q0+1,q0+n+1],1),np.stack([q0,q0+n+1,q0+n],1)]); F=F[ok[F].all(1)]
        o=add(V3,F,f'veil{k}',True,m.m,e); uvl=o.data.uv_layers.new(name='u'); li=np.zeros(len(o.data.loops),np.int32); o.data.loops.foreach_get('vertex_index',li); q=np.stack([(li%n)/n+k*.37,(li//n)/(h-1)],1).astype(np.float32); uvl.data.foreach_set('uv',q.ravel())
    deck('#0fb5a0','#04121c',.6 if not r else .35); area((-3.5,4,4),1.4,240 if not r else 160,(.8,1,.95)); area((-1.5,1.2,7),1.5,16 if not r else 30,(.8,1,.95),sy=4); area((5,0,-1),1.2,300 if not r else 80,(.3,1,.8),sy=6); area((-5,-2,-2),1.5,300 if not r else 40,(.7,.3,1),sy=5)
def prism(e,r):
    m=T('prism')
    if not r:
        cur=None
        for col,ior in (((1,0,0,1),1.46),((1,.62,0,1),1.55),((0,1,.12,1),1.64),((0,.35,1,1),1.74),((.45,0,1,1),1.85)):
            col=tuple(x*y for x,y in zip(col,(1/2.45,1/1.97,1/2.12,1))); g=m.new('BsdfGlass',Color=(*col[:3],1),Roughness=0.,IOR=ior).outputs[0]
            if cur is None: cur=g
            else: a=m.t.nodes.new('ShaderNodeAddShader'); m.t.links.new(cur,a.inputs[0]); m.t.links.new(g,a.inputs[1]); cur=a.outputs[0]
        m.done(cur)
    else: 
        k=m.ramp(m.noise(2.6,8,.7),(.35,.15),(.7,.55)); m.done(m.pbr(Base_Color=c4('#d8d6d4'),Transmission_Weight=.85,Roughness=k,IOR=1.5))
    union(gem(.17),e,m.m); hdr('studio_small_08',0,1.7,(1,1,1),0,0,.75)
    if not r: area((-4,4,5),1.2,500); area((4,3,-5),1.4,900); area((-3,-4,-5),1.2,700); area((5,-3,2),.8,300,sy=5)
def eclipse(e,r):
    v,t=solid(lambda x,y,z:sdf.piece(x,y,z,seam=0),200); m=T('void')
    lw=m.new('LayerWeight',Blend=.12); f=lw.outputs['Facing']; k=m.ramp(f,(.80,0.),(.97,1.)) if not r else m.ramp(f,(.72,0.),(1.,1.))
    col=m.ramp(f,(.8,c('#ff7a18')),(1.,c('#fff1cf'))) if not r else c4('#a8320c')
    m.done(m.new('Emission',Color=col,Strength=m.math('MULTIPLY',k,2.2 if not r else .55)).outputs[0]); add(v,t,mat=m.m,parent=e); deck('#000000','#000000',0)
