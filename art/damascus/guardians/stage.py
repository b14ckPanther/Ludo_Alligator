"""What the moving guardians share: timing, a body that follows a path, a head with a jaw, sparks, water and the loop over the pictures."""
from mathutils import Matrix
from bisect import bisect_left
W, H = 1280, 800
FPS = 30
def made(what):
    old = set(bpy.data.objects); what(); return [o for o in bpy.data.objects if o not in old]
def part(name, a, b=None):
    s = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), name)).read(); return s[s.index(a):s.index(b) if b else None]
def clamp(x): return max(0., min(1., x))
def soft(x): x = clamp(x); return x*x*(3 - 2*x)
def back(x, s=1.5): x = clamp(x) - 1; return 1 + (s+1)*x**3 + s*x**2
def bump(t, m, w): return math.exp(-((t-m)/w)**2)
def around(p, m): return Matrix.Translation(p) @ m @ Matrix.Translation(-V(p))
def basis(o, f):
    f = V(f).normalized(); l = V((0, 0, 1)).cross(f).normalized(); u = f.cross(l); return Matrix.Translation(o) @ Matrix((f, l, u)).transposed().to_4x4()
class Path:
    def __init__(self, pts):
        self.p = [V(x[:3]) for x in spline([(*p[:3], 0) for p in pts], 24)]; self.s = [0.]
        for a, b in zip(self.p, self.p[1:]): self.s.append(self.s[-1] + (b-a).length)
    def __call__(self, s):
        s = max(1e-4, min(self.s[-1]-1e-4, s)); i = bisect_left(self.s, s); a, b = self.s[i-1], self.s[i]; return self.p[i-1].lerp(self.p[i], (s-a)/max(1e-9, b-a))
    def near(self, p): return min(zip(self.p, self.s), key=lambda x: (x[0]-V(p[:3])).length)[1]
def thickness(pts):
    q = spline(pts, 24); s = [0.]
    for a, b in zip(q, q[1:]): s.append(s[-1] + (V(b[:3])-V(a[:3])).length)
    def w(d): i = max(1, min(len(s)-1, bisect_left(s, d))); k = clamp((d-s[i-1])/max(1e-9, s[i]-s[i-1])); return q[i-1][3] + (q[i][3]-q[i-1][3])*k
    return s[-1], w
def split_head(objs, ref, k, low):
    """The lower jaw apart from the rest of the head"""
    inv = ref.inverted(); up_, down = [], []
    for o in objs:
        c = inv @ (sum((V(x) for x in o.bound_box), V())/8); (down if low(c.x/k, c.z/k) else up_).append(o)
    return up_, down
def ball(mat):
    bm = bmesh.new(); bmesh.ops.create_uvsphere(bm, u_segments=12, v_segments=8, radius=1); m = bpy.data.meshes.new("ball"); bm.to_mesh(m); bm.free(); m.materials.append(mat); m.use_fake_user = True
    for f in m.polygons: f.use_smooth = True
    return m
def put(mesh, at, size, tall=1.0):
    o = bpy.data.objects.new("e", mesh); o.location = at; o.scale = (size, size, size*tall); scene.collection.objects.link(o); return o
_r = random.Random(5)
MOTES = [(_r.uniform(0, 6.28), _r.uniform(.3, 1.9), _r.uniform(-.2, 2.5), _r.uniform(.8, 1.9), _r.uniform(.010, .028), _r.uniform(-1.6, 1.6)) for _ in range(130)]
def motes(t, mesh, extra=0.):
    o = []
    for a, r, t0, v, size, w in MOTES:
        x = t - t0
        if 0 < x < 1.1: aa = a + w*x; rr = r*(.35 + .65*soft(x/.6)); k = size*math.sin(math.pi*x/1.1)*(1+extra); o.append(put(mesh, V(SPOT) + V((math.cos(aa)*rr, .2 + math.sin(aa)*rr*.7, .1 + v*x*1.5 + r*.3)), k, 1.5))
    return o
def splash(t, at, start, long, n, meshes, seed, power=1.0):
    """Drops thrown up where something breaks through the board, and rings running outwards"""
    r = random.Random(seed); o = []; at = V(at)
    for i in range(n):
        t0 = start + r.random()**1.5*long; a = r.uniform(0, 6.28); v = r.uniform(.4, 1.7)*power; up_ = r.uniform(1.8, 5.2)*power; size = r.uniform(.015, .06); x = t - t0
        z = up_*x - 5.2*x*x
        if x > 0 and z > -.05: o.append(put(meshes[i % len(meshes)], at + V((math.cos(a)*(.25+v*x), math.sin(a)*(.25+v*x), z)), size, 1 + .25*abs(up_-10.4*x)/3))
    for i in range(3):
        x = (t - start - i*.13)/.75
        if 0 < x < 1:
            rr = .2 + 1.5*x**.7; o += made(lambda: wire([(at.x+math.cos(b*math.pi/24)*rr, at.y+math.sin(b*math.pi/24)*rr, at.z+.03) for b in range(48)], .030*(1-x)**1.2+.001, POLISHED if i % 2 else glass_m, 0))
    return o
def prepare(back_, lens, up, power=1.0):
    global render
    real = render; render = lambda *a: None; finish((0, 0, 3), back_, lens, up, power); render = real; scene.render.use_persistent_data = True; return scene.camera
def shoot(cam, a, b, look_a, look_b, t, whole=2.2):
    p = soft(t/whole); cam.location = V(SPOT) + V(a).lerp(V(b), p); look = V(SPOT) + V(look_a).lerp(V(look_b), p) - cam.location
    cam.rotation_euler = look.to_track_quat("-Z", "Y").to_euler(); cam.data.dof.focus_distance = look.length - .4
def fire_light(color, at):
    o = bpy.data.objects.new("flame", bpy.data.lights.new("flame", "POINT")); o.data.color = color; o.data.shadow_soft_size = .5; o.location = V(SPOT) + V(at); scene.collection.objects.link(o); return o
def film(pose):
    for f in [int(x) for x in os.environ["FRAMES"].split(",")]:
        live = pose(f/FPS); render(os.path.join(OUT, "%03d.png" % f))
        for o in live:
            d = o.data; bpy.data.objects.remove(o)
            if d and d.users == 0: (bpy.data.meshes if isinstance(d, bpy.types.Mesh) else bpy.data.curves).remove(d)
