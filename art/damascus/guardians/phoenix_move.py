"""The phoenix comes out of a piece, opens its wings and breaks into sparks.
FRAMES="0,10,20" blender -b -P phoenix_move.py -- OUT phoenix-red 15 PERCENT SAMPLES"""
import os
HERE_ = os.path.dirname(os.path.abspath(__file__))
exec(compile(open(os.path.join(HERE_, "kit.py")).read(), "kit.py", "exec"))
from mathutils import Matrix
W, H = 1280, 800
FPS, LONG = 30, 84
src = open(os.path.join(HERE_, "phoenix.py")).read()
def made(what):
    old = set(bpy.data.objects); what(); return [o for o in bpy.data.objects if o not in old]
BODY = made(lambda: exec(compile(src[src.index("Y = .75"):src.index("def feather")], "body", "exec"), globals()))
HEAD = made(lambda: exec(compile(src[src.index("hd = Head"):src.index("finish(")], "head", "exec"), globals()))
real, render = render, lambda *a: None
finish((0, 0, 3), (-1.6, -10.2, 2.9), 35, 2.35)
render = real; CAM = scene.camera
flame = bpy.data.objects.new("flame", bpy.data.lights.new("flame", "POINT")); flame.data.color = (1, .36, .08); flame.data.shadow_soft_size = .5; scene.collection.objects.link(flame)
SPARK = glass("spark", (1, .13, .008), 5)
def clamp(x): return max(0., min(1., x))
def soft(x): x = clamp(x); return x*x*(3 - 2*x)
def back(x, s=1.5): x = clamp(x) - 1; return 1 + (s+1)*x**3 + s*x**2
def bump(t, m, w): return math.exp(-((t-m)/w)**2)
R = random.Random(5)
EMBERS = [(R.uniform(0, 6.28), R.uniform(.25, 1.9), R.uniform(-.2, 2.5), R.uniform(.8, 1.9), R.uniform(.010, .030), R.uniform(-1.6, 1.6)) for _ in range(150)]
bpy.ops.mesh.primitive_uv_sphere_add(radius=1, segments=10, ring_count=6); EM = bpy.context.object.data; EM.use_fake_user = True; EM.materials.append(SPARK); bpy.data.objects.remove(bpy.context.object)
def lerp(a, b, k): return V(a).lerp(V(b), k)
def around(p, m): return Matrix.Translation(p) @ m @ Matrix.Translation(-V(p))
def feather(a, b, bend, wide, mat, quill=True):
    a, b, bend = V(a), V(b), V(bend); m = (a+b)/2+bend; side = (b-a).cross(V((0, 1, .15)))
    p = [(*a, wide*.30), (*(a.lerp(m, .55)+(b-a)*.03), wide*.75), (*m.lerp(b, .35), wide), (*m.lerp(b, .8), wide*.72), (*b, .004)]
    blade([(x+SPOT.x, y+SPOT.y, z+SPOT.z, w) for x, y, z, w in p], side, mat, .0085)
    if quill: tube([(x+SPOT.x, y+SPOT.y-.03-w*.32, z+SPOT.z, .010*(1-j*.18)) for j, (x, y, z, w) in enumerate(p[:4])], POLISHED, 8, 6)
def frame_(f):
    t = f/FPS; live = []; R = random.Random(9)
    grow = .02 + .98*back((t-.10)/.55, 1.1); spin = math.radians(-200)*(1-soft((t-.05)/.75)); gone = clamp((t-2.02)/.62)
    beat = .05*math.sin((t-1.1)*6.5)*soft((t-1.05)/.3); rise = .07*math.sin((t-.9)*4)*soft((t-.9)/.4)
    base = V(SPOT) + V((0, .25, .55)); leave = soft((t-2.05)/.42)
    whole = Matrix.Translation(V((0, 0, rise))) @ around(base, Matrix.Rotation(spin, 4, "Z") @ Matrix.Scale(max(.001, grow), 4))
    body = whole @ around(V(SPOT)+V((0, .1, 1.5)), Matrix.Rotation(leave*2.6, 4, "Z") @ Matrix.Scale(max(.001, 1-leave), 4))
    turn = math.radians(-34 + 50*soft((t-1.05)/.38) - 10*soft((t-1.75)/.25)); nod = math.radians(34*(1-soft((t-.55)/.45)))
    neck = V(SPOT)+V((.03, Y-.30, 3.55))
    for o in BODY: o.matrix_world = body
    for o in HEAD: o.matrix_world = body @ around(neck, Matrix.Rotation(turn, 4, "Z") @ Matrix.Rotation(nod, 4, hd.l))
    def loose(n):          # one feather with its gold edge: joins the bird, later flies away and burns out
        d = R.random(); e = clamp((gone*1.45 - d*.45)); away = V((R.uniform(-.5, .5), R.uniform(-.5, .1), R.uniform(.5, 1.5)))*e**1.3
        ax = V((R.uniform(-1, 1), R.uniform(-1, 1), R.uniform(-1, 1))).normalized(); a = R.uniform(1.5, 4)*e
        new = made(n); m = next(o for o in new if o.type == "MESH"); c = sum((v.co for v in m.data.vertices), V())/len(m.data.vertices)
        for o in new: o.matrix_world = Matrix.Translation(away) @ whole @ around(c, Matrix.Rotation(a, 4, ax) @ Matrix.Scale(max(.001, 1-e**1.5), 4))
        live.extend(new)
    for s in (-1, 1):
        def arm(o): return [lerp(a, b, o) for a, b in zip([(s*.28, Y, 2.62), (s*.52, Y-.02, 2.70), (s*.60, Y-.16, 2.28), (s*.50, Y-.32, 1.75)], [(s*.30, Y, 2.62), (s*.85, Y+.12, 3.05), (s*1.35, Y+.10, 3.55+beat*2), (s*1.72, Y-.02, 4.05+beat*4)])]
        def open_(k): return back((t-.50-.16*k)/.50, 1.35)
        def layer(n, dy, a0, a1, L, wide, mat, quill=True, bend=0):
            for i in range(n):
                k = i/(n-1); o = open_(k); A = spline([(*p, 0) for p in arm(o)], 10); root = V(A[int(k*(len(A)-1))][:3]) + V((0, dy, 0))
                ang = math.radians((-99 + 16*k)*(1-o) + (a0 + a1*k)*o) + beat*(1+k)*1.6; l = L(k)*(.62 + .38*o)
                tip = root + V((s*math.cos(ang)*l, -.10 - .25*math.sin(math.pi*k), math.sin(ang)*l)); loose(lambda: feather(root, tip, (0, -.08, -bend*(1-k)), wide, mat, quill))
        layer(15, 0, -58, 132, lambda k: 1.05+1.05*math.sin(math.pi*(.12+.62*k)), .135, glass_m, True, .14)
        layer(12, -.07, -52, 122, lambda k: .62+.42*math.sin(math.pi*(.15+.6*k)), .115, DEEP, True, .05)
        layer(10, -.14, -46, 112, lambda k: .40, .085, HOT, False)
        new = made(lambda: tube(world([(*(p+V((0, -.16, 0))), r) for p, r in zip(arm(open_(.4)), (.10, .085, .065, .03))]), POLISHED, 10, 12))
        for o in new: o.matrix_world = body
        live.extend(new)
    for i in range(9):
        if i == 4: continue
        k = (i-4)/4; sg = 1 if k >= 0 else -1; e = abs(k); o = back((t-.42-.10*e)/.55, 1.2); wave = .07*math.sin(t*5 + i)
        full = [(k*.12, Y+.28, 1.55), (k*.75, Y+.34, 1.25+.18*e), (k*1.35, Y, .62+.28*e), (k*1.55+sg*.10+wave, Y-.95+.35*e, .20+.10*e), (k*1.35+sg*.25+wave*1.5, Y-1.55+.55*e, .16+.12*e)]
        shut = [(k*.12, Y+.28, 1.55), (k*.25, Y+.32, 1.25), (k*.30, Y+.30, .95), (k*.32, Y+.22, .66), (k*.34, Y+.10, .42)]
        pts = [lerp(a, b, o) for a, b in zip(shut, full)]
        def one():
            blade(world([(*p, r) for p, r in zip(pts, (.05, .12, .13, .11, .015))]), (1, 0, .2), (glass_m, DEEP)[i % 2], .010)
            p = pts[-1] + V((0, 0, .06)) + SPOT; d_ = V((-.3, -1, .55)).normalized()
            for rr, m, dz in ((.17, POLISHED, 0), (.145, glass_m, .012), (.095, HOT, .024), (.05, EBONY, .036)):
                bm = bmesh.new(); bmesh.ops.create_uvsphere(bm, u_segments=20, v_segments=10, radius=1)
                bmesh.ops.transform(bm, verts=bm.verts, matrix=Matrix.Translation(p+d_*dz*2) @ d_.to_track_quat("Z", "Y").to_matrix().to_4x4() @ Matrix.Diagonal((rr, rr, .03, 1)))
                x_ = mesh_object("eye", bm, m)
                for z in x_.data.polygons: z.use_smooth = True
        loose(one)
    for a, r, t0, v, size, w in EMBERS:
        for start in (t0,):
            x = t - start
            if 0 < x < 1.1:
                o = bpy.data.objects.new("e", EM); k = size*math.sin(math.pi*x/1.1)*(1 + .8*gone); aa = a + w*x; rr = r*(.35 + .65*soft(x/.6))
                o.location = V(SPOT) + V((math.cos(aa)*rr, .3 + math.sin(aa)*rr*.7, .1 + v*x*1.5 + r*.3)); o.scale = (k, k, k*1.5); scene.collection.objects.link(o); live.append(o)
    glow = bump(t, .22, .16)*1.0 + bump(t, .78, .16)*.55 + bump(t, 2.30, .22)*.8
    flame.location = V(SPOT) + V((-.1, -.9, 1.5)); flame.data.energy = 8 + 200*glow
    for m, e in ((HOT, .35), (DEEP, .25)): m.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = e*(1 + 3*glow)
    p = soft(t/2.2); CAM.location = V(SPOT) + V((-2.3 + .8*p, -11.3 + .6*p, 2.6 + .35*p)); look = V(SPOT) + V((.05, 0, 2.62)) - CAM.location
    CAM.rotation_euler = look.to_track_quat("-Z", "Y").to_euler(); CAM.data.dof.focus_distance = look.length - .4
    return live
scene.render.use_persistent_data = True
for f in [int(x) for x in os.environ["FRAMES"].split(",")]:
    live = frame_(f); render(os.path.join(OUT, "%03d.png" % f))
    for o in live:
        d = o.data; bpy.data.objects.remove(o)
        if d.users == 0: (bpy.data.meshes if isinstance(d, bpy.types.Mesh) else bpy.data.curves).remove(d)
