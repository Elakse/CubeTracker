"""Alejo's Corner.stl, simplified. The foot and stalk come straight from the model; the body is rebuilt without its magnet
holes, clearance scoops and steps. Run once: it writes foot.npz, which sdf.py reads."""
import sys, numpy as np, trimesh
from scipy.ndimage import distance_transform_edt as edt, gaussian_filter
m=trimesh.load(sys.argv[1]); m.merge_vertices(); v=m.vertices*[-1,-1,1]                     # outer corner to +++
v=(v-18.6667)/9.3333                                                                         # the cube becomes -1..1, the puzzle's core sits at -2
m=trimesh.Trimesh(v,m.faces,process=False); h=.0125; vox=m.voxelized(h).fill(); occ=vox.matrix; o=vox.transform[:3,3]
pad=24; occ=np.pad(occ,pad); o=o-pad*h; d=(edt(~occ)-edt(occ)).astype(np.float32)*h; d=gaussian_filter(d,1.6)
i=np.indices(d.shape,dtype=np.float32)*h; s=(i[0]+o[0]+i[1]+o[1]+i[2]+o[2])/np.sqrt(3)
k=int((.1-o[0])/h); d=d[:k,:k,:k]; s=s[:k,:k,:k]
# only the foot and its stalk; average the three-fold symmetry so it is exactly regular
d=(d+d.transpose(1,2,0)+d.transpose(2,0,1))/3
inside=d<0; q=[(round(a,2),int((inside&(np.abs(s-a)<h/2)).sum())) for a in np.arange(-3.3,-.6,.12)]; print(q)
np.savez_compressed('foot.npz',d=np.clip(np.round(d/.002)*.002,-.3,.3).astype(np.float16),o=o,h=h); print(d.shape,o)
