import os; os.environ['OPENCV_IO_ENABLE_OPENEXR']='1'
import bpy,numpy as np,math
from mathutils import Matrix,Vector
# Resting pose: one outer face square to the camera, outer corner top left, foot peeking out bottom right. A Q.
LOGO=np.array([[0,0,-1],[0,1,0],[1,0,0]],float)
TILT=(0,0,0)      # yaw, pitch, roll added to it
def reset(res=420,spp=64,ortho=False):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s=bpy.context.scene; s.render.engine='CYCLES'; c=s.cycles; c.samples=spp; c.use_adaptive_sampling=True; c.adaptive_threshold=.02
    c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.max_bounces=12; c.transparent_max_bounces=40; c.transmission_bounces=10; c.glossy_bounces=5; c.diffuse_bounces=3; c.caustics_reflective=False; c.sample_clamp_indirect=6
    s.render.film_transparent=True; s.render.resolution_x=s.render.resolution_y=res; s.render.image_settings.file_format='PNG'; s.render.image_settings.color_mode='RGBA'; s.render.image_settings.color_depth='8'
    s.view_settings.view_transform='Khronos PBR Neutral'
    s.render.use_persistent_data=True
    cam=bpy.data.cameras.new('c'); o=bpy.data.objects.new('c',cam); s.collection.objects.link(o); s.camera=o; o.location=(0,0,6.6); cam.lens=50; cam.sensor_width=36
    return s
def add(v,t,name='piece',smooth=True,mat=None,parent=None):
    m=bpy.data.meshes.new(name); m.from_pydata([],[],[]) 
    m.vertices.add(len(v)); m.vertices.foreach_set('co',np.asarray(v,np.float32).ravel())
    t=np.asarray(t,np.int32); m.loops.add(t.size); m.loops.foreach_set('vertex_index',t.ravel()); m.polygons.add(len(t)); m.polygons.foreach_set('loop_start',np.arange(0,t.size,3,dtype=np.int32)); m.update(calc_edges=True); m.validate()
    m.polygons.foreach_set('use_smooth',np.full(len(t),smooth)); o=bpy.data.objects.new(name,m); bpy.context.scene.collection.objects.link(o)
    if mat:m.materials.append(mat)
    if parent:o.parent=parent
    return o
CENTER=Vector((-.41,-.41,-.41))
def rig():
    e=bpy.data.objects.new('rig',None); bpy.context.scene.collection.objects.link(e); pose(e,0,0); return e
def pose(e,yaw,pitch=0,roll=0):
    R=Matrix.Rotation(math.radians(roll),4,'Z')@Matrix.Rotation(math.radians(pitch),4,'X')@Matrix.Rotation(math.radians(yaw),4,'Y')@Matrix(LOGO.tolist()).to_4x4()
    e.matrix_world=R@Matrix.Translation(-CENTER)
def area(loc,size,power,color=(1,1,1),target=(0,0,0),sy=None,vis=True):
    l=bpy.data.lights.new('a','AREA'); l.energy=power; l.color=color; l.size=size
    if sy: l.shape='RECTANGLE'; l.size_y=sy
    o=bpy.data.objects.new('a',l); o.location=loc; o.rotation_euler=(Vector(target)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); bpy.context.scene.collection.objects.link(o); o.visible_camera=False; return o
def world(top,bot,strength=1):
    """gradient studio: reflections and refractions pick up the card's own colour"""
    w=bpy.data.worlds.new('w'); bpy.context.scene.world=w; w.use_nodes=True; n=w.node_tree.nodes; L=w.node_tree.links
    tc=n.new('ShaderNodeTexCoord'); sp=n.new('ShaderNodeSeparateXYZ'); mr=n.new('ShaderNodeMapRange'); mr.inputs[1].default_value=-1; r=n.new('ShaderNodeValToRGB'); r.color_ramp.elements[0].color=(*bot,1); r.color_ramp.elements[1].color=(*top,1)
    L.new(tc.outputs['Generated'],sp.inputs[0]); L.new(sp.outputs['Y'],mr.inputs[0]); L.new(mr.outputs[0],r.inputs[0]); L.new(r.outputs[0],n['Background'].inputs[0]); n['Background'].inputs[1].default_value=strength
    return r
def neutral(c):
    """Khronos PBR Neutral, on light that is laid over the card (premultiplied)"""
    x=c.min(2,keepdims=True); o=np.where(x<.08,x-6.25*x*x,.04); c=c-o; p=c.max(2,keepdims=True); s=.76; d=.24
    n=1-d*d/(p+d-s); k=np.where(p<s,1,n/np.maximum(p,1e-6)); g=1-1/(.15*(p-n)+1); m=c*k; return np.where(p<s,c,m*(1-g)+n*g)
def render(path,light=False):
    """light=True: things that glow through transparency. Their light must raise the alpha, or a PNG clips it to grey"""
    s=bpy.context.scene; im=s.render.image_settings
    if not light:
        im.file_format='PNG'; s.render.filepath=path; bpy.ops.render.render(write_still=True); return
    import os; os.environ['OPENCV_IO_ENABLE_OPENEXR']='1'; import cv2
    im.file_format='OPEN_EXR'; im.color_mode='RGBA'; im.color_depth='32'; e=path[:-4]+'.exr'; s.render.filepath=e; bpy.ops.render.render(write_still=True)
    q=bpy.data.images.load(e); w,h=q.size; b=np.empty(w*h*4,np.float32); q.pixels.foreach_get(b); a=b.reshape(h,w,4)[::-1][...,[2,1,0,3]]; bpy.data.images.remove(q); os.remove(e); al=np.clip(a[...,3],0,1); rgb=np.clip(neutral(np.maximum(a[...,:3],0)),0,1); rgb=np.where(rgb<=.0031308,rgb*12.92,1.055*np.maximum(rgb,1e-9)**(1/2.4)-.055)
    al=np.maximum(al,rgb.max(2)); cv2.imwrite(path,(np.dstack([rgb/np.maximum(al,1e-4)[...,None],al]).clip(0,1)*255+.5).astype(np.uint8))
LIGHT={'aurora','nebula'}

HD=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','..','assets','')   # the app's own studio lights
def hdr(name,rot=0,strength=1.,tint=(1,1,1),sat=0.,tilt=0,contrast=1.):
    """a real studio from the app's own environments, optionally tinted with the card's colour"""
    w=bpy.data.worlds.new('w'); bpy.context.scene.world=w; w.use_nodes=True; n=w.node_tree.nodes; L=w.node_tree.links
    tc=n.new('ShaderNodeTexCoord'); mp=n.new('ShaderNodeMapping'); mp.vector_type='POINT'; mp.inputs['Rotation'].default_value=(math.radians(90+tilt),0,math.radians(rot)); im=n.new('ShaderNodeTexEnvironment'); im.image=bpy.data.images.load(HD+name+'_1k.hdr'); hs=n.new('ShaderNodeHueSaturation'); hs.inputs['Saturation'].default_value=sat
    g=n.new('ShaderNodeGamma'); g.inputs[1].default_value=contrast
    mx=n.new('ShaderNodeMix'); mx.data_type='RGBA'; mx.blend_type='MULTIPLY'; mx.inputs[0].default_value=1; mx.inputs[7].default_value=(*tint,1)
    L.new(tc.outputs['Generated'],mp.inputs[0]); L.new(mp.outputs[0],im.inputs[0]); L.new(im.outputs[0],hs.inputs['Color']); L.new(hs.outputs[0],g.inputs[0]); L.new(g.outputs[0],mx.inputs[6]); L.new(mx.outputs[2],n['Background'].inputs[0]); n['Background'].inputs[1].default_value=strength
def expo(v): bpy.context.scene.view_settings.exposure=v
