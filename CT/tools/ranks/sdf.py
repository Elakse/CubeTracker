"""The QBo corner piece as a signed distance field: Alejo's Corner.stl, simplified.
Cube body is [-1,1]^3 with the outer corner at +++; the foot and its stalk (foot.npz, made by corner.py) hang off the opposite one."""
import os, numpy as np
from scipy.ndimage import map_coordinates
from skimage.measure import marching_cubes
_F=np.load(os.path.join(os.path.dirname(os.path.abspath(__file__)),'foot.npz')); _D=_F['d'].astype(np.float32); _O=_F['o']; _H=float(_F['h'])
def smin(a,b,k):
    h=np.clip(.5+.5*(b-a)/k,0,1); return b*(1-h)+a*h-k*h*(1-h)
def smax(a,b,k): return -smin(-a,-b,k)
def sst(a,b,t):
    t=np.clip((t-a)/(b-a),0,1); return t*t*(3-2*t)
def body(x,y,z,r=.085):
    q=[np.abs(t)-1+r for t in (x,y,z)]; m=[np.maximum(t,0) for t in q]
    box=np.sqrt(m[0]**2+m[1]**2+m[2]**2)+np.minimum(np.maximum(np.maximum(q[0],q[1]),q[2]),0)-r
    return smax(box,-(x+y+z)/np.sqrt(3)-.98,.34)          # the inner corner is one soft dome
def foot(x,y,z,fat=.035):
    """slightly fuller than the real one, so it still reads at card size"""
    p=[(np.asarray(t,np.float32)-o)/_H for t,o in zip((x,y,z),_O)]; far=np.maximum(np.maximum(x,y),z)-(_O[0]+_H*(_D.shape[0]-1)); n=_D.shape[0]-1.001
    d=map_coordinates(_D,[np.clip(t,0,n) for t in p],order=1)+np.maximum(far,0)-fat
    return np.maximum(d,(x+y+z)/np.sqrt(3)+.88)            # the model's own body starts here; ours takes over
def pillow(x,y,z,a):
    b=lambda p,q:np.clip(1-p*p,0,1)*np.clip(1-q*q,0,1)
    return a*(b(y,z)*(np.abs(x)>np.maximum(np.abs(y),np.abs(z)))+b(z,x)*(np.abs(y)>np.maximum(np.abs(z),np.abs(x)))+b(x,y)*(np.abs(z)>np.maximum(np.abs(x),np.abs(y))))
def piece(x,y,z,seam=0,puff=0,**k):
    B=body(x,y,z)
    if puff: B=B-pillow(x,y,z,puff)
    return smin(B,foot(x,y,z),.10)
def grid(n=220,lo=-2.0,hi=1.12):
    a=np.linspace(lo,hi,n,dtype=np.float32); return a,np.meshgrid(a,a,a,indexing='ij')
def mesh(f,n=220,lo=-2.0,hi=1.12):
    a,(x,y,z)=grid(n,lo,hi); d=f(x,y,z).astype(np.float32)
    v,t,_,_=marching_cubes(d,0,spacing=(a[1]-a[0],)*3); return v+lo,t[:,::-1]
