import bpy
class T:
    """terse shader-node builder"""
    def __init__(s,name='m'):
        s.m=bpy.data.materials.new(name); s.m.use_nodes=True; s.t=s.m.node_tree; s.t.nodes.clear(); s.out=s.t.nodes.new('ShaderNodeOutputMaterial'); s.tc=s.t.nodes.new('ShaderNodeTexCoord'); s.P=s.tc.outputs['Object']
    def set(s,n,**k):
        for a,v in k.items():
            a=a.replace('_',' '); i=n.inputs[a]
            if hasattr(v,'links') : s.t.links.new(v,i)
            else: i.default_value=v
        return n
    def new(s,ty,**k): return s.set(s.t.nodes.new('ShaderNode'+ty),**k)
    def noise(s,scale,detail=4,rough=.55,dist=0,v=None):
        n=s.new('TexNoise',Scale=scale,Detail=detail,Roughness=rough,Distortion=dist); s.t.links.new(v or s.P,n.inputs['Vector']); return n.outputs[0]
    def vor(s,scale,feat='F1',v=None,rnd=1.):
        n=s.t.nodes.new('ShaderNodeTexVoronoi'); n.feature=feat; n.inputs['Scale'].default_value=scale; n.inputs['Randomness'].default_value=rnd; s.t.links.new(v or s.P,n.inputs['Vector']); return n
    def ramp(s,f,*st,interp='LINEAR'):
        n=s.t.nodes.new('ShaderNodeValToRGB'); s.t.links.new(f,n.inputs[0]); r=n.color_ramp; r.interpolation=interp
        while len(r.elements)<len(st): r.elements.new(.5)
        for e,(p,c) in zip(r.elements,st): e.position=p; e.color=(*c,1) if hasattr(c,'__len__') else (c,c,c,1)
        return n.outputs[0]
    def math(s,op,a,b=0.,c=None):
        n=s.t.nodes.new('ShaderNodeMath'); n.operation=op
        for i,v in enumerate([a,b]+([c] if c is not None else [])):
            if hasattr(v,'links'): s.t.links.new(v,n.inputs[i])
            else: n.inputs[i].default_value=v
        return n.outputs[0]
    def mix(s,f,a,b,mode='MIX'):
        n=s.t.nodes.new('ShaderNodeMix'); n.data_type='RGBA'; n.blend_type=mode
        for i,v in ((0,f),(6,a),(7,b)):
            if hasattr(v,'links'): s.t.links.new(v,n.inputs[i])
            else: n.inputs[i].default_value=(v if i==0 else (*v,1))
        return n.outputs[2]
    def bump(s,h,strength=.3,dist=.05,normal=None):
        n=s.new('Bump',Height=h,Strength=strength,Distance=dist)
        if normal: s.t.links.new(normal,n.inputs['Normal'])
        return n.outputs[0]
    def ao(s,dist=.3,inside=False):
        n=s.new('AmbientOcclusion',Distance=dist); n.inside=inside; n.samples=4; return n.outputs['AO']
    def point(s):
        return s.t.nodes.new('ShaderNodeNewGeometry').outputs['Pointiness']
    def pbr(s,**k): return s.new('BsdfPrincipled',**k).outputs[0]
    def done(s,surf,vol=None):
        s.t.links.new(surf,s.out.inputs['Surface'])
        if vol: s.t.links.new(vol,s.out.inputs['Volume'])
        return s.m
def c(h):
    h=h.lstrip('#'); f=lambda v:v/12.92 if v<=.04045 else ((v+.055)/1.055)**2.4
    return tuple(f(int(h[i:i+2],16)/255) for i in (0,2,4))
def c4(h): return (*c(h),1)
