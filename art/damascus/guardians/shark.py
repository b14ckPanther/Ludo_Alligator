import os
exec(compile(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "kit.py")).read(), "kit.py", "exec"))
P = [(2.75, .30, 1.55, .055), (2.25, .42, 1.50, .10), (1.75, .68, 1.50, .19)]
for i in range(9):
    k = i/8; a = math.radians(52 + 150*k); r = 1.38
    P.append((math.cos(a)*r, math.sin(a)*r, 1.52 + .42*k, .27 + .23*math.sin(math.pi*min(.5, .08 + k*.62))))
FW = V((.36, -.92, -.12)).normalized(); E_ = V(P[-1][:3]) + V((.06, -.42, .0)); P.append((*E_, .47)); P.append((*(E_ + FW*.30), .44))
P = world([(x - .42*min(1, i/5), y - .10*min(1, i/5), z + .08, w_) for i, (x, y, z, w_) in enumerate(P)]); E_ += V((-.42, -.10, .08))
tube(P, material("inside", tuple(v*.25 for v in COLORS[color]), rough=.5), 16, 24)
q, F = scales(P, 16, .088, 22, 1.0, -2, plates=False, patch=lambda k, a: math.sin(a) < -.22)
def fin(base, fwd, up, outline, mat=None, thick=.05, rim=.013, ribs=3, size=1.0, mid=(-.04, .22)):
    base, fwd, up = V(base), V(fwd).normalized(), V(up).normalized(); up = (up - fwd*up.dot(fwd)).normalized(); n = fwd.cross(up)
    pts = [base + (fwd*f + up*h)*size for f, h in spline([(*p, 0) for p in outline], 5) and [(x[0], x[1]) for x in spline([(*p, 0) for p in outline], 5)]]
    bm = bmesh.new(); c = base + (fwd*mid[0] + up*mid[1])*size; vs = [bm.verts.new(p) for p in pts]; a, b = bm.verts.new(c + n*thick), bm.verts.new(c - n*thick)
    for i in range(len(vs)): j = (i+1) % len(vs); bm.faces.new((vs[i], vs[j], a)); bm.faces.new((vs[j], vs[i], b))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces); mesh_object("fin", bm, mat or glass_m); wire([tuple(p) for p in pts], rim, POLISHED, 0)
DORSAL = [(.46, -.10), (.27, .26), (.02, .60), (-.24, .84), (-.36, .86), (-.30, .58), (-.27, .30), (-.36, .08), (-.44, -.10)]
PEC = [(.28, -.08), (.16, .42), (-.08, .90), (-.40, 1.32), (-.50, 1.34), (-.42, .95), (-.28, .52), (-.26, .20), (-.32, -.08)]
TAIL = [(.16, .05), (-.16, .46), (-.52, .98), (-.84, 1.28), (-.94, 1.28), (-.76, .82), (-.54, .34), (-.46, .04), (-.52, -.26), (-.66, -.66), (-.62, -.80), (-.36, -.54), (-.08, -.24), (.16, -.05)]
def on(k): i = int(len(F)*k); return (*F[i], q[i][3])
c, t, s, u, w = on(.66); fin(c + u*w*.96, t, u*1.0 - t*.05, DORSAL, size=1.12)
c, t, s, u, w = on(.27); fin(c + u*w*.9, t, u, DORSAL, size=.42)
c, t, s, u, w = on(.24); fin(c - u*w*.9, t, -u, DORSAL, size=.36)
c, t, s, u, w = on(.80)
for sd in (-1, 1): fin(c + s*sd*w*.86 - u*w*.42, t, s*sd*.86 - u*.50, PEC, size=.98, thick=.06, mid=(-.05, .35))
c, t, s, u, w = on(.42)
for sd in (-1, 1): fin(c + s*sd*w*.75 - u*w*.62, t, s*sd*.7 - u*.6, DORSAL, size=.40)
c, t, s, u, w = on(.0); fin(c, t, u, TAIL, size=1.0, thick=.045, mid=(-.16, .04))
hd = Head(E_ + FW*.28, FW, 1.0); GUM = material("gum", (.26, .012, .018), rough=.25, coat=.8)
# ---- the head: a blunt nose over a wide open mouth
UP = [(-.16, .455, .465, -.20), (.10, .45, .455, -.13), (.36, .405, .41, -.06), (.60, .325, .335, .0), (.82, .225, .25, .035), (.98, .125, .175, .055), (1.06, .04, .125, .08)]
hd.loft(UP, glass_m, seg=16, power=2.1)
LOW = [(-.22, .43, -.10, -.47), (.0, .385, -.36, -.56), (.20, .33, -.49, -.65), (.38, .25, -.585, -.70), (.52, .15, -.64, -.715), (.58, .05, -.665, -.705)]
hd.loft(LOW, PALE, seg=16, power=2.1)
hd.T([(-.20, 0, -.27, .27), (.05, 0, -.28, .25), (.22, 0, -.24, .16), (.42, 0, -.10, .08)], MOUTH, 16)
hd.T([(-.05, 0, -.40, .16), (.15, 0, -.46, .15), (.34, 0, -.54, .09), (.44, 0, -.58, .02)], GUM, 14, .4)
def jaw(st, x, col):
    for a, b in zip(st, st[1:]):
        if a[0] <= x <= b[0]: k = (x-a[0])/(b[0]-a[0]); return a[1]+(b[1]-a[1])*k, a[col]+(b[col]-a[col])*k
def tooth(x, y, z, L, up_, lean, w):
    o_ = hd(x, y, z); ax = (hd.u*up_ + hd.f*lean).normalized(); sd = V((hd.l*y + hd.f*.25)).normalized().cross(ax).normalized(); nn = sd.cross(ax); bm = bmesh.new()
    base = [bm.verts.new(o_ + sd*w - ax*.03), bm.verts.new(o_ + nn*w*.45 - ax*.03), bm.verts.new(o_ - sd*w - ax*.03), bm.verts.new(o_ - nn*w*.45 - ax*.03)]; tip = bm.verts.new(o_ + ax*L)
    for j in range(4): bm.faces.new((base[j], base[(j+1) % 4], tip))
    bm.faces.new(base); bmesh.ops.recalc_face_normals(bm, faces=bm.faces); mesh_object("tooth", bm, IVORY)
UX, LX = [.16, .27, .38, .48, .57, .655, .73, .79], [.02, .11, .20, .285, .36, .425, .48]
for s in (-1, 1):
    for row in (0, 1):
        for i, x in enumerate(UX):
            w_, z_ = jaw(UP, x, 3); tooth(x - .05*row, s*(w_*.87 - .055*row), z_ + .015, (.13 + .05*math.sin(math.pi*i/7))*(1 - .3*row), -1, -.18, .052)
        for i, x in enumerate(LX):
            w_, z_ = jaw(LOW, x, 2); tooth(x - .05*row, s*(w_*.84 - .055*row), z_ - .01, (.12 + .045*math.sin(math.pi*i/6))*(1 - .3*row), 1, -.10, .046)
    hd.T([(x, s*jaw(UP, x, 3)[0]*.90, jaw(UP, x, 3)[1] + .012, .026) for x in (-.10, .1, .3, .5, .7, .85)] + [(.93, s*.06, .06, .024), (.945, 0, .065, .024)], GUM)
    hd.T([(x, s*jaw(UP, x, 3)[0]*1.0, jaw(UP, x, 3)[1] + .055, .014) for x in (-.10, .1, .3, .5, .7, .9)] + [(1.02, s*.05, .10, .012), (1.04, 0, .10, .012)])
    hd.T([(x, s*jaw(LOW, x, 2)[0]*.90, jaw(LOW, x, 2)[1] - .012, .024) for x in (-.14, .0, .15, .3, .45)] + [(.545, s*.06, -.655, .022), (.555, 0, -.66, .022)], GUM)
    hd.T([(x, s*jaw(LOW, x, 2)[0]*1.0, jaw(LOW, x, 2)[1] - .05, .013) for x in (-.14, .0, .15, .3, .45)] + [(.575, s*.05, -.69, .012), (.585, 0, -.69, .012)])
    hd.T([(-.13, s*.455, -.14, .018), (-.19, s*.47, -.24, .020), (-.15, s*.43, -.33, .016)])
    # a small cold eye under a hard brow
    hd.T([(.455, s*.355, .165, .045), (.462, s*.385, .168, .062), (.468, s*.402, .170, .030)], EBONY, 18, n=3)
    hd.T([(.478, s*.408, .185, .003), (.486, s*.418, .188, .013), (.494, s*.412, .190, .003)], glass("glint", (1, .75, .45), 6), 10, n=3)
    for e_ in range(18):
        a0, a1 = e_*math.pi/9, (e_+1)*math.pi/9; hd.T([(.462+.066*math.cos(z), s*(.385-.028*math.cos(z)-.02*math.sin(z)), .168+.066*math.sin(z), .009) for z in (a0, a1)], n=1, seg=8)
    hd.T([(.30, s*.425, .235, .008), (.44, s*.415, .238, .034), (.56, s*.365, .185, .030), (.72, s*.275, .115, .008)])
    hd.T([(.86, s*.165, .135, .004), (.885, s*.168, .125, .018), (.91, s*.150, .115, .004)], EBONY)
    for g_ in range(5):          # gills
        x = -.27 - .105*g_; R_ = .487 + .004*g_; hd.T([(x + .05*math.sin(v*1.4), s*R_*math.cos(v), R_*math.sin(v) - .01, .004 + .017*math.cos((v+.05)*1.9)) for v in (-.60, -.35, -.05, .25, .52)])
hd.T([(-.10, 0, .468, .010), (.2, 0, .445, .013), (.5, 0, .375, .013), (.8, 0, .262, .012), (1.0, 0, .165, .006)])
R = random.Random(3)
for i in range(50):
    a = R.uniform(0, 6.28); r = R.uniform(.7, 1.9); z = R.uniform(.04, 1.0)**1.6*1.5; bpy.ops.mesh.primitive_uv_sphere_add(radius=R.uniform(.012, .045), location=SPOT+V((math.cos(a)*r, math.sin(a)*r, z)), segments=16, ring_count=10)
    bpy.context.object.data.materials.append(glass_m if i % 3 else PALE); bpy.ops.object.shade_smooth()
finish((-1.05, -.9, 1.98), (-2.2, -8.8, 2.7), 44, 1.7)
