"""What all the guardians are made of: the glass and gold of the pieces, scales, feathers, gems and heads."""
import os, sys
HERE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
source = open(os.path.join(HERE, "smash.py")).read().split("name, _, color = WHAT.partition")[0]
MINE, __file__ = __file__, os.path.join(HERE, "smash.py")      # smash.py looks for scene.py next to itself
exec(compile(source, "smash.py", "exec"))
__file__ = MINE
W, H = 1600, 1200
V = Vector
color = WHAT.split("-")[1]
random.seed(7); board("normal"); courtyard(); lights(); close_lights()
glass_m = JEWEL[color]
def spline(p, n):
    o = []
    for i in range(len(p) - 1):
        a, b, c, d = p[max(0, i-1)], p[i], p[i+1], p[min(len(p)-1, i+2)]
        for k in range(n):
            t = k / n
            o.append(tuple(.5*(2*b[m]+(c[m]-a[m])*t+(2*a[m]-5*b[m]+4*c[m]-d[m])*t*t+(3*b[m]-a[m]-3*c[m]+d[m])*t**3) for m in range(len(b))))
    return o + [tuple(p[-1])]
def even(q, step):
    o = [q[0]]; left = step
    for a, b in zip(q, q[1:]):
        L = (V(b[:3]) - V(a[:3])).length; at_ = left
        while at_ <= L:
            o.append(tuple(a[m] + (b[m]-a[m])*at_/L for m in range(len(a)))); at_ += step
        left = at_ - L
    return o
def frames(q, up=V((0, 0, 1))):
    o = []
    for i in range(len(q)):
        t = (V(q[min(i+1, len(q)-1)][:3]) - V(q[max(i-1, 0)][:3])).normalized()
        s = t.cross(up)
        s = s.normalized() if s.length > 1e-3 else V((1, 0, 0))
        o.append((V(q[i][:3]), t, s, s.cross(t).normalized()))
    return o
def tube(p, mat, n=10, seg=12, smooth=True, flat=1.0, up=V((0, 0, 1))):
    q = spline(p, n); f = frames(q, up); bm = bmesh.new(); rings = []
    for (c, t, s, u), pt in zip(f, q):
        rings.append([bm.verts.new(c + (s*math.cos(a*2*math.pi/seg) + u*math.sin(a*2*math.pi/seg)*flat)*pt[3]) for a in range(seg)])
    for a, b in zip(rings, rings[1:]):
        for i in range(seg): bm.faces.new((a[i], a[(i+1) % seg], b[(i+1) % seg], b[i]))
    for e in (rings[0], rings[-1]): bm.faces.new(e)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    o = mesh_object("tube", bm, mat)
    for x in o.data.polygons: x.use_smooth = smooth
    return o
def blade(p, side, mat=None, rim=0.012):
    """A flame of glass with a gold edge. p: x, y, z, half width"""
    q = spline(p, 9); bm = bmesh.new(); L, M, R, B = [], [], [], []; side = V(side).normalized()
    for i, x in enumerate(q):
        c = V(x[:3]); t = (V(q[min(i+1, len(q)-1)][:3]) - V(q[max(0, i-1)][:3])).normalized(); w = (side - t*side.dot(t)).normalized(); n = t.cross(w)
        L.append(c - w*x[3]); R.append(c + w*x[3]); M.append(c + n*(x[3]*.35 + .004)); B.append(c - n*(x[3]*.35 + .004))
    vs = [[bm.verts.new(v) for v in row] for row in (L, M, R, B)]
    for a in range(4):
        for i in range(len(q)-1): bm.faces.new((vs[a][i], vs[(a+1) % 4][i], vs[(a+1) % 4][i+1], vs[a][i+1]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces); mesh_object("blade", bm, mat or glass_m)
    pts = [tuple(v) for v in L] + [tuple(v) for v in reversed(R)]
    wire(pts, rim, POLISHED, 0)


def world(p): return [(x[0]+SPOT.x, x[1]+SPOT.y, x[2]+SPOT.z, *x[3:]) for x in p]
def scales(p, n, step=.072, count=15, tall=1.0, belly=-.62, up=V((0, 0, 1)), first=0.0, last=1.0, plates=True, glass_=None, patch=None):
    """Glass scales with gold edges along a body. p: x, y, z, radius"""
    q = even(spline(p, n), step); F = frames(q, up); gold, gems, pale = bmesh.new(), bmesh.new(), bmesh.new()
    for i, (c, t, s, u) in enumerate(F):
        if not first <= i/len(F) <= last: continue
        w = q[i][3]
        for k in range(count):
            a = (k + .5*(i % 2))*2*math.pi/count; ca, sa = math.cos(a), math.sin(a)
            spot_ = c + s*ca*w + u*sa*w*tall; out = (s*ca*tall + u*sa).normalized(); round_ = (-s*sa + u*ca*tall).normalized()
            if sa < belly: continue
            half = math.pi*w*(1+tall)/2/count*1.12; length = max(step*1.75, half*1.5)
            def at_(l, h, up_): return spot_ - t*l*length + round_*h*half + out*(up_*w*.16 + l*.030*min(1, w*5))
            for bm, inset, lift in ((gold, 1.0, 0.0), (pale if patch and patch(i/len(F), a) else gems, .80, .10)):
                mid = .45; o_ = [(-.05, -.8), (.45, -1), (.80, -.62), (1.0, 0), (.80, .62), (.45, 1), (-.05, .8)]
                rim_ = [bm.verts.new(at_(mid+(l-mid)*inset, h*inset, .10+lift)) for l, h in o_]; top = bm.verts.new(at_(mid, 0, .24+lift*1.6))
                low = [bm.verts.new(at_(mid+(l-mid)*inset, h*inset, -.05)) for l, h in o_]
                for j in range(7): bm.faces.new((rim_[j], rim_[(j+1) % 7], top)); bm.faces.new((low[j], low[(j+1) % 7], rim_[(j+1) % 7], rim_[j]))
        if plates and i % 2 == 0:
            rows = [[gold.verts.new(c - t*l*step*2.1 + (s*math.cos(math.radians(218+104*z/8)) + u*tall*math.sin(math.radians(218+104*z/8)))*w*g_) for z in range(9)] for l, g_ in ((0, 1.0), (.5, 1.07), (1.0, 1.02))]
            for A, B in zip(rows, rows[1:]):
                for z in range(8): gold.faces.new((A[z], A[z+1], B[z+1], B[z]))
    for bm in (gold, gems, pale): bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    mesh_object("pale", pale, PALE); mesh_object("gold", gold, POLISHED); mesh_object("gems", gems, glass_ or glass_m); return q, F
class Head:
    def __init__(self, at, fw, k): self.o = V(at)+SPOT; self.f = V(fw).normalized(); self.l = V((0, 0, 1)).cross(self.f).normalized(); self.u = self.f.cross(self.l); self.k = k
    def __call__(self, x, y, z): return self.o + (self.f*x + self.l*y + self.u*z)*self.k
    def T(self, p, mat=None, seg=10, flat=1.0, n=8): return tube([(*self(x, y, z), r*self.k) for x, y, z, r in p], mat or POLISHED, n, seg, True, flat)
    def B(self, p, side, mat=None, rim=.010): return blade([(*self(x, y, z), r*self.k) for x, y, z, r in p], side, mat, rim)
    def loft(self, st, mat=None, smooth=False, seg=14, power=2.6, wired=0):
        bm = bmesh.new(); rs = []
        for x, w, top, bot in st:
            m, hh = (top+bot)/2, (top-bot)/2; r_ = []
            for j in range(seg):
                a = 2*math.pi*(j+.5)/seg; ca, sa = math.cos(a), math.sin(a)
                r_.append(bm.verts.new(self(x, math.copysign(abs(ca)**(2/power), ca)*w*(1-.22*max(0, sa)), m+math.copysign(abs(sa)**(2/power), sa)*hh)))
            rs.append(r_)
        for a, b in zip(rs, rs[1:]):
            for j in range(seg): bm.faces.new((a[j], a[(j+1) % seg], b[(j+1) % seg], b[j]))
        bm.faces.new(rs[0]); bm.faces.new(rs[-1]); bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
        o = mesh_object("loft", bm, mat or glass_m)
        for f in o.data.polygons: f.use_smooth = smooth
        if wired: edges(o, wired)
        return o
def edges(o, r=.012):
    """Gold along every edge of a cut stone"""
    e = o.copy(); e.data = o.data.copy(); scene.collection.objects.link(e); e.data.materials.clear(); e.data.materials.append(POLISHED)
    m = e.modifiers.new("w", "WIREFRAME"); m.thickness = r*2; m.offset = 0; m.use_replace = True; m.use_even_offset = False
def gem(p, seg=7, n=1, r=.012, mat=None, up=V((0, 0, 1)), flat=1.0):
    o = tube(p, mat or glass_m, n, seg, False, flat, up); edges(o, r); return o
def finish(eye_at, back, lens=42, up=2.2, power=1.0):
    light("AREA", (SPOT.x-3.2, SPOT.y-4.2, 5.2), 240*power, (1, .72, .42), 1.2, SPOT+V((0, 0, 2)))
    light("AREA", (SPOT.x+3.6, SPOT.y+2.5, 5.0), 300*power, (.42, .62, 1.0), 1.5, SPOT+V((0, 0, 2)))
    light("AREA", (SPOT.x+3.5, SPOT.y-3.5, 3.0), 60*power, (1, .55, .22), 1.0, SPOT+V((0, 0, 1.5)))
    d = bpy.data.cameras.new("c"); d.lens, d.sensor_width = lens, 36; o = bpy.data.objects.new("c", d); o.location = SPOT+V(back); look = SPOT+V((.05, 0, up))-o.location
    if os.environ.get("NEAR"): d.lens = 66; look = SPOT+V(eye_at)-o.location
    o.rotation_euler = look.to_track_quat("-Z", "Y").to_euler(); d.dof.use_dof = True; d.dof.focus_distance = look.length-.4; d.dof.aperture_fstop = .8
    scene.collection.objects.link(o); scene.camera = o; render(os.path.join(OUT, WHAT+os.environ.get("NEAR", "")+".png"))
PALE = material("pale glass", (.66, .72, .80), rough=.12, coat=1.0)
MOUTH = material("mouth", (.10, .004, .004), rough=.35)
pawn(color, SPOT, SIZE)
