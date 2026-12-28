"""Level 0: a plaster mould of the piece that fills with 500 pellets of clay, one per solve.
   python mould.py ids full empty        (about five minutes; needs out/still/clay.png for the outline: render.py still clay)
Writes three pictures into assets/ranks/: mould-banner (empty), mould-full, and mould-order, lossless: which pellet each
pixel belongs to, 1-500, as red + 256 * green. rank-cards.js uses it to show exactly the first n."""
import banners as BN; from banners import *; import cv2, os, sys
from PIL import Image
HERE=os.path.dirname(os.path.abspath(__file__)); OUT=os.path.join(HERE,'out','level0',''); ASSETS=os.path.join(HERE,'..','..','assets','ranks',''); os.makedirs(OUT,exist_ok=True)
SPAN=.72*(6.6-Z); DEEP=.40; R=.088
A=cv2.imread(os.path.join(HERE,'out','still','clay.png'),-1)[...,3]
def inside(X,Y,soft=0):
    a=cv2.GaussianBlur(A,(0,0),soft) if soft else A; s=A.shape[0]; return map_coordinates(a.astype(np.float32)/255,[np.clip((.5-Y/SPAN)*s,0,s-1),np.clip((X/SPAN+.5)*s,0,s-1)],order=1)
def pellets(n=500):
    """evenly spread inside the outline, then numbered from the bottom up"""
    r=np.random.default_rng(3); q=r.uniform(-SPAN/2,SPAN/2,(200000,2)); er=cv2.erode(A,cv2.getStructuringElement(cv2.MORPH_ELLIPSE,(int(2*R*.80/SPAN*A.shape[0])|1,)*2)); s=A.shape[0]; ok=er[np.clip(((.5-q[:,1]/SPAN)*s).astype(int),0,s-1),np.clip(((q[:,0]/SPAN+.5)*s).astype(int),0,s-1)]>128; q=q[ok]; c_=q[r.choice(len(q),n,replace=False)]
    from scipy.spatial import cKDTree
    for _ in range(60):
        i=cKDTree(c_).query(q)[1]; m=np.bincount(i,minlength=n); c_=np.stack([np.bincount(i,q[:,k],n)/np.maximum(m,1) for k in (0,1)],1)
    return c_[np.argsort(c_[:,1]+r.normal(size=n)*.10)]
def scene(full,ids=False):
    BN.stage(560,64 if not ids else 1); X,Y,r,th=field(.012); a=inside(X,Y,5); h=-DEEP*np.clip((a-.28)/.44,0,1)**.8+.018*n2(X,Y,.7,3,3)+.004*n2(X,Y,9,5,3)
    m=T('b'); col=m.mix(m.noise(1.3,6),c('#d8d2c8'),c('#efebe3')); slab(X,Y,h+.0,m.done(m.pbr(Base_Color=col,Roughness=.92,Normal=m.bump(m.math('ADD',m.noise(34,6,.7),m.vor(16).outputs['Distance']),.16,.02))) if not ids else flat((0,0,0)))
    if full:
        P=pellets(); g=np.random.default_rng(8); me=[]
        for k in range(6):
            bpy.ops.mesh.primitive_ico_sphere_add(subdivisions=4,radius=1); o=bpy.context.object; v=np.empty(len(o.data.vertices)*3); o.data.vertices.foreach_get('co',v); v=v.reshape(-1,3); f=g.normal(size=(5,3))*1.6; ph=g.uniform(0,6,5); d=1+.055*np.sin(v@f.T+ph).sum(1)/1.5; o.data.vertices.foreach_set('co',(v*d[:,None]).ravel()); o.data.polygons.foreach_set('use_smooth',[True]*len(o.data.polygons)); me.append(o.data); bpy.data.objects.remove(o)
        cl=T('clay'); inf=cl.t.nodes.new('ShaderNodeObjectInfo'); cl.done(cl.pbr(Base_Color=cl.ramp(inf.outputs['Random'],(0.,c('#a8471f')),(.5,c('#c96436')),(1.,c('#dd8351'))),Roughness=.82,Normal=cl.bump(cl.noise(3.2,6,.7),.5,.12)))
        for i,(x,y) in enumerate(P):
            o=bpy.data.objects.new('p',me[i%6] if not ids else me[i%6].copy()); o.data.materials.clear() if ids or not o.data.materials else None; o.data.materials.append(cl.m if not ids else flat((((i+1)%256)/255,((i+1)//256)/255,0))); o.location=(x,y,Z-DEEP+R*g.uniform(.95,1.15)); o.scale=(R*g.uniform(.92,1.08),)*3; o.rotation_euler=g.uniform(0,6,3); bpy.context.scene.collection.objects.link(o)
    deck('#fff8ee','#b9b2a6',.55); sun(3.1,38,138,(1,.95,.87),5)
def flat(rgb): m=T('id'); return m.done(m.new('Emission',Color=(*rgb,1),Strength=1.).outputs[0])
if __name__=='__main__':
    for job in sys.argv[1:]:
        scene(job!='empty',job=='ids'); s=bpy.context.scene
        if job=='ids': s.cycles.use_denoising=False; s.cycles.use_adaptive_sampling=False; s.cycles.pixel_filter_type='BOX'; s.cycles.filter_width=.01; s.view_settings.view_transform='Raw'; s.render.image_settings.file_format='OPEN_EXR'; s.render.image_settings.color_depth='32'; s.render.filepath=OUT+'ids.exr'; bpy.ops.render.render(write_still=True)
        else: render(OUT+job+'.png')
        print('L0',job,flush=True)
    if os.path.exists(OUT+'ids.exr'):
        q=bpy.data.images.load(OUT+'ids.exr'); q.colorspace_settings.name='Non-Color'; w,h=q.size; b=np.empty(w*h*4,np.float32); q.pixels.foreach_get(b); b=b.reshape(h,w,4)[::-1]; I=np.rint(b[...,0]*255)+256*np.rint(b[...,1]*255); np.save(OUT+'ids.npy',I.astype(np.uint16)); print('ids',len(np.unique(I)),I.max(),flush=True)
    if all(os.path.exists(OUT+f) for f in ('ids.npy','full.png','empty.png')):
        e=cv2.imread(OUT+'empty.png'); f=cv2.imread(OUT+'full.png'); I=np.load(OUT+'ids.npy'); save=lambda im,n: Image.fromarray(cv2.cvtColor(im,cv2.COLOR_BGR2RGB)).save(ASSETS+n+'.webp','WEBP',quality=86,method=5)
        k=cv2.GaussianBlur((np.isin(np.arange(e.shape[1]),[*range(1116,1136),*range(8,28)])*1.).astype(np.float32)[None],(0,0),3)[0][None,:,None]   # the noise tile meets itself here: cover the seam with its neighbour
        save((e*(1-k)+np.roll(e,-60,1)*k).round().astype(np.uint8),'mould-banner'); f[I==0]=0; save(f,'mould-full')
        Image.fromarray(np.dstack([I%256,I//256,I*0]).astype(np.uint8)).save(ASSETS+'mould-order.webp','WEBP',lossless=True,quality=100,method=6)
