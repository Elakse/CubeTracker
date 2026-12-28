import cv2,numpy as np
from scipy.ndimage import distance_transform_edt as edt
def load(p): return cv2.imread(p,-1).astype(np.float32)/255
def save(p,rgb,a):   # premultiplied in, straight out
    a=np.clip(a,0,1); o=np.where(a[...,None]>1e-4,rgb/np.maximum(a,1e-4)[...,None],0); cv2.imwrite(p,(np.dstack([np.clip(o,0,1),a])*255+.5).astype(np.uint8))
def bloom(p,layers,thr=.55):
    im=load(p); a=im[...,3]; pm=im[...,:3]*a[...,None]; s=im.shape[0]/480; hot=pm*np.clip((pm.max(2)-thr)/(1-thr),0,1)[...,None]
    g=np.zeros_like(pm)
    for sig,k,tint in layers: g+=cv2.GaussianBlur(hot,(0,0),sig*s)*k*np.array(tint[::-1],np.float32)
    g=1-np.exp(-g); out=pm+g*(1-pm*.6); save(p,out,1-(1-a)*(1-g.max(2)))
def vnoise(t,seed,per):
    r=np.random.default_rng(seed).uniform(0,1,per); i=np.floor(t).astype(int); f=t-i; f=f*f*(3-2*f); return r[i%per]*(1-f)+r[(i+1)%per]*f
def corona(p,phase=0.,rusty=0):
    im=load(p); a=im[...,3]; pm=im[...,:3]*a[...,None]; H=im.shape[0]; s=H/480; d=edt(a<.5)/s; yy,xx=np.mgrid[0:H,0:H]; cy,cx=(yy*(a>.5)).sum()/(a>.5).sum(),(xx*(a>.5)).sum()/(a>.5).sum()
    d=cv2.GaussianBlur(d.astype(np.float32),(0,0),1.2*s); th=(np.arctan2(yy-cy,xx-cx)/(2*np.pi)+.5)
    sw=th+.0011*d+phase*.01
    n=.5*vnoise(sw*26,1,26)+.3*vnoise(sw*61+phase,2,61)+.2*vnoise(sw*170-phase*2,3,170); fine=.5*vnoise(sw*420,4,420)+.5*vnoise(sw*230+phase,5,230)
    out=(1-a)
    if not rusty:
        L=17+62*n**2.1; I=1.25*np.exp(-d/2.2)+.95*np.exp(-d/L)*(.55+.75*fine)+.34*np.exp(-d/52)
        edge=np.clip(1-d/60,0,1)
        c0,c1,c2,c3=[np.array(q,np.float32) for q in ([1,.97,.86],[1,.70,.24],[.95,.26,.07],[.42,.06,.30])]
        u=np.clip(I,0,1)[...,None]; col=np.where(u>.75,c1+(c0-c1)*((u-.75)/.25),np.where(u>.32,c2+(c1-c2)*((u-.32)/.43),c3+(c2-c3)*(u/.32)))
        i=np.argmin(np.where(a>.5,xx*-.55+yy*.9,1e9)); by,bx=np.unravel_index(i,a.shape); q=np.hypot(yy-by,xx-bx)/s; ang=np.arctan2(yy-by,xx-bx)
        bead=np.exp(-(q/5.5)**2)+.55*np.exp(-q/13)+.35*np.exp(-q/40)*(np.abs(np.cos(ang*2))**60)*out
    else:
        L=4+16*n**2; I=.42*np.exp(-d/2.)+.42*np.exp(-d/L)*(.4+.8*fine)*(.3+.7*vnoise(sw*7,8,7)); col=np.zeros((*a.shape,3),np.float32)+np.array([.86,.26,.07],np.float32); bead=0*a
    I=I*np.clip(np.minimum(np.minimum(xx,H-1-xx),np.minimum(yy,H-1-yy))/(.13*H),0,1)**1.5   # never reaches the edge of the picture
    glow=(np.clip(I,0,1)*out)[...,None]*col[...,:]; g=glow[...,::-1]; gb=np.clip(bead,0,1)[...,None]*np.array([.90,.97,1.],np.float32)
    rgb=pm+g; rgb=rgb+gb*(1-np.clip(rgb,0,1)); al=1-(1-a)*(1-np.clip(I,0,1)*out)*(1-np.clip(bead,0,1)); save(p,np.minimum(rgb,al[...,None]),al)
def post(name,rusty,path,phase=0.):
    if name=='ember': bloom(path,[(2.5,.9,(1,.55,.2)),(9,1.1,(1,.36,.08)),(26,1.2,(1,.22,.05))] if not rusty else [(6,.5,(1,.3,.1))],.5)
    if name=='nebula' and not rusty: bloom(path,[(2,.8,(1,.9,1)),(9,.8,(.8,.4,1)),(26,.8,(.4,.3,1))],.6)
    if name=='aurora': bloom(path,[(5,.5,(.6,1,.9)),(20,.8,(.2,1,.7))] if not rusty else [],.5)
    if name=='eclipse': corona(path,phase,rusty)
