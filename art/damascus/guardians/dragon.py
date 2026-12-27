"""A guardian of cut glass and gold round a piece. blender -b -P dragon.py -- OUT dragon-green 15 PERCENT SAMPLES"""
import os
exec(compile(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "kit.py")).read(), "kit.py", "exec"))
# ---- the body winds round the piece and the neck comes over it
P = []
for i in range(17):
    k = i / 16; a = math.radians(-55 - 560*k); r = 1.55 - .55*k**.7
    P.append((math.cos(a)*r, math.sin(a)*r, .20 + 1.75*k**1.25, .035 + .235*min(1, k*1.55)**.75))
P += [(-.55, .95, 2.45, .275), (.05, .72, 2.95, .27), (.42, .15, 3.30, .25), (0.20, -.26, 3.42, .235)]
P = [(x + SPOT.x, y + SPOT.y, z + SPOT.z - .02, w) for x, y, z, w in P]
Q = spline(P, 20)
tube(P, material("inside", tuple(v*.25 for v in COLORS[color]), rough=.5), 20, 20)
ROW = .072; q = even(Q, ROW); F = frames(q); N_ = 15
gold, gems = bmesh.new(), bmesh.new()
for i, (c, t, s, u) in enumerate(F):
    w = q[i][3]
    for k in range(N_):
        a = (k + .5*(i % 2)) * 2*math.pi / N_
        out = s*math.cos(a) + u*math.sin(a); round_ = -s*math.sin(a) + u*math.cos(a)
        belly = out.dot(u) < -.62
        if belly: continue
        half = math.pi*w/N_*1.12; length = max(ROW*1.75, half*1.5)
        root = c + out*w*.995
        def at_(l, h, up): return root - t*l*length + round_*h*half + out*(up*w*.16 + l*.030*min(1, w*5) )
        for bm, inset, lift in ((gold, 1.0, 0.0), (gems, .80, .10)):
            mid = .45
            o_ = [(-.05, -.8), (.45, -1), (.80, -.62), (1.0, 0), (.80, .62), (.45, 1), (-.05, .8)]
            rim_ = [bm.verts.new(at_(mid + (l-mid)*inset, h*inset, .10 + lift)) for l, h in o_]
            top = bm.verts.new(at_(mid, 0, .24 + lift*1.6))
            low = [bm.verts.new(at_(mid + (l-mid)*inset, h*inset, -.05)) for l, h in o_]
            for j in range(7):
                bm.faces.new((rim_[j], rim_[(j+1) % 7], top)); bm.faces.new((low[j], low[(j+1) % 7], rim_[(j+1) % 7], rim_[j]))
    if i % 2 == 0:            # gold plates below
        arc = [bm_ for bm_ in range(9)]
        rows = []
        for l, up in ((0, 1.0), (.5, 1.07), (1.0, 1.02)):
            rows.append([gold.verts.new(c - t*l*ROW*2.1 + (s*math.cos(math.radians(218 + 104*z/8)) + u*math.sin(math.radians(218 + 104*z/8)))*w*up) for z in arc])
        for A, B in zip(rows, rows[1:]):
            for z in range(8): gold.faces.new((A[z], A[z+1], B[z+1], B[z]))
    if i % 3 == 0 and w > .06 and i < len(F) - 5:
        b = c + u*w*1.02; h = .10 + w*.75
        blade([(*(b + t*.05), .055), (*(b + u*h*.55 - t*.05), .045), (*(b + u*h - t*.20), .004)], t, rim=.007)
for bm in (gold, gems): bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
mesh_object("gold scales", gold, POLISHED); mesh_object("glass scales", gems, glass_m)
# ---- the head: x forward, y to its left, z up
Hd = V((SPOT.x + .06, SPOT.y - .34, SPOT.z + 3.42)); fw = V((-.93, -.50, -.14)).normalized(); lf = V((0, 0, 1)).cross(fw).normalized(); hu = fw.cross(lf); K = .92
def h_(x, y, z): return Hd + (fw*x + lf*y + hu*z)*K
def loft(st, mat, smooth=False, seg=14, power=2.6):
    bm = bmesh.new(); rs = []
    for x, w, top, bot in st:
        m, hh = (top+bot)/2, (top-bot)/2; r_ = []
        for j in range(seg):
            a = 2*math.pi*(j+.5)/seg; ca, sa = math.cos(a), math.sin(a)
            r_.append(bm.verts.new(h_(x, math.copysign(abs(ca)**(2/power), ca)*w*(1 - .22*max(0, sa)), m + math.copysign(abs(sa)**(2/power), sa)*hh)))
        rs.append(r_)
    for a, b in zip(rs, rs[1:]):
        for j in range(seg): bm.faces.new((a[j], a[(j+1) % seg], b[(j+1) % seg], b[j]))
    bm.faces.new(rs[0]); bm.faces.new(rs[-1]); bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    o = mesh_object("head", bm, mat)
    for f in o.data.polygons: f.use_smooth = smooth
    return o
up_ = [(-.35, .26, .24, -.20), (-.10, .36, .36, -.20), (.18, .37, .40, -.14), (.42, .29, .29, -.10), (.68, .215, .20, -.075), (.95, .20, .175, -.07), (1.16, .215, .20, -.07), (1.30, .17, .15, -.055), (1.37, .09, .07, -.03)]
loft(up_, glass_m)
def low_(x): return -.17 - .34*max(0, x+.05)**.95
loft([(-.12, .27, -.10, -.34)] + [(x, w, low_(x)+.045, low_(x)-d) for x, w, d in ((.15, .26, .14), (.45, .20, .10), (.75, .165, .085), (1.0, .155, .08), (1.14, .12, .06), (1.20, .06, .03))], glass_m)
def T(p, mat=POLISHED, seg=10, flat=1.0, n=8): return tube([(*h_(x, y, z), r*K) for x, y, z, r in p], mat, n, seg, True, flat)
MOUTH = material("mouth", (.10, .004, .004), rough=.35); EYE = glass("eye", (1, .62, .16), 9)
T([(.0, 0, -.19, .17), (.4, 0, -.24, .13), (.8, 0, -.30, .10), (1.08, 0, -.31, .05)], MOUTH, 12, .30)
T([(.2, 0, -.18, .10), (.55, 0, -.22, .085), (.9, 0, -.23, .06), (1.2, 0, -.30, .035), (1.38, 0, -.22, .008)], material("tongue", (.45, .02, .02), rough=.25, coat=.8), 12, .35)
for s in (-1, 1):
    T([(-.05, s*.29, -.13, .020), (.2, s*.36, -.12, .024), (.45, s*.285, -.085, .024), (.7, s*.215, -.065, .022), (.95, s*.20, -.06, .022), (1.18, s*.21, -.062, .022), (1.33, s*.11, -.035, .018), (1.38, 0, -.01, .014)])
    T([(-.05, s*.27, -.17, .018), (.2, s*.255, low_(.2)+.05, .020), (.6, s*.185, low_(.6)+.05, .020), (1.0, s*.155, low_(1.0)+.05, .018), (1.2, s*.05, low_(1.2)+.03, .014)])
    T([(-.12, s*.30, .20, .02), (.10, s*.355, .31, .055), (.33, s*.305, .30, .062), (.52, s*.215, .215, .035), (.72, s*.12, .195, .012)], n=8)                 # brow
    T([(.60, s*.10, .20, .010), (.85, s*.105, .19, .022), (1.05, s*.12, .205, .040), (1.20, s*.135, .20, .050), (1.30, s*.10, .15, .02)])                        # nose
    T([(1.235, s*.150, .165, .001), (1.245, s*.158, .160, .030), (1.25, s*.165, .155, .022)], MOUTH)
    T([(.0, s*.36, .02, .012), (.18, s*.385, .06, .028), (.38, s*.31, .055, .022), (.52, s*.25, .09, .008)])                                                     # below the eye
    e = T([(.12, s*.325, .165, .004), (.20, s*.335, .165, .055), (.31, s*.305, .155, .058), (.42, s*.265, .145, .004)], EYE, 14, .72)
    T([(.268, s*.352, .205, .004), (.274, s*.366, .160, .015), (.280, s*.345, .105, .004)], EBONY, 8)
    for x, L in ((.42, .10), (.56, .07), (.70, .07), (.84, .08), (.98, .09), (1.10, .13), (1.22, .20)):
        y = s*(.265 if x < .5 else .20 if x < 1.15 else .165)
        T([(x, y, -.055, .032), (x-.01, y*1.03, -.055-L*.55, .023), (x-.045, y*1.0, -.055-L*1.15, .003)], IVORY, 8)
    for x, L in ((.50, .08), (.66, .08), (.80, .09), (.94, .11), (1.08, .17)):
        T([(x, s*(.175 if x < .9 else .135), low_(x)+.03, .026), (x+.01, s*.17, low_(x)+.03+L*.6, .018), (x-.02, s*.165, low_(x)+.03+L*1.15, .003)], IVORY, 8)
    T([(-.05, s*.17, .33, .075), (-.25, s*.26, .55, .066), (-.55, s*.36, .75, .052), (-.88, s*.36, .84, .036), (-1.12, s*.27, 1.02, .018), (-1.2, s*.22, 1.16, .003)], seg=12)   # horn
    T([(-.50, s*.35, .72, .040), (-.58, s*.47, .90, .028), (-.72, s*.52, 1.08, .003)])
    for r_ in range(5): T([(-.13-.07*r_, s*(.185+.03*r_), .41+.075*r_, .080-.004*r_), (-.15-.07*r_, s*(.195+.03*r_), .43+.075*r_, .080-.004*r_)], OLD_BRASS, 14, n=2)
    T([(1.18, s*.20, .02, .022), (1.35, s*.42, .12, .018), (1.30, s*.72, .02, .015), (1.10, s*.95, -.22, .012), (1.20, s*1.15, -.40, .009), (1.38, s*1.22, -.34, .002)])
    for y0, z0, y1, z1, L, wd in ((.24, .26, .50, .55, .85, .075), (.31, .12, .66, .30, .95, .085), (.33, -.04, .72, .02, .90, .085), (.29, -.18, .62, -.28, .80, .075), (.22, -.28, .44, -.52, .65, .06)):
        blade([(*h_(-.05, s*y0, z0), wd*.55*K), (*h_(-.05-L*.4, s*(y0+(y1-y0)*.7), z0+(z1-z0)*.4), wd*K), (*h_(-.05-L*.75, s*y1, z1), wd*.75*K), (*h_(-.05-L*1.1, s*(y1+.10), z1+.16), .004)], hu)
    blade([(*h_(-.02, s*.30, .20), .05*K), (*h_(-.20, s*.52, .30), .085*K), (*h_(-.42, s*.74, .36), .003)], hu)                                                    # ear
    for y_, L in ((.05, .34), (.12, .26)): blade([(*h_(1.02-y_, s*y_, low_(1)-.05), .035*K), (*h_(.92, s*y_, low_(1)-.05-L*.6), .04*K), (*h_(1.02, s*y_, low_(1)-.05-L), .003)], fw, rim=.007)
for i in range(5): blade([(*h_(-.05-.12*i, 0, .33-.02*i), .06*K), (*h_(-.25-.12*i, 0, .55-.03*i), .055*K), (*h_(-.50-.13*i, 0, .66-.05*i), .003)], fw, rim=.009)
# ---- light and camera
light("AREA", (SPOT.x - 3.2, SPOT.y - 4.2, 5.2), 240, (1, .72, .42), 1.2, SPOT + V((0, 0, 2)))
light("AREA", (SPOT.x + 3.6, SPOT.y + 2.5, 5.0), 300, (.42, .62, 1.0), 1.5, SPOT + V((0, 0, 2)))
light("AREA", (SPOT.x + 3.5, SPOT.y - 3.5, 3.0), 60, (1, .55, .22), 1.0, SPOT + V((0, 0, 1.5)))
d = bpy.data.cameras.new("c"); d.lens, d.sensor_width = 42, 36
o = bpy.data.objects.new("c", d); o.location = SPOT + V((-2.6, -8.6, 2.9)); look = SPOT + V((.05, 0, 2.2)) - o.location
o.rotation_euler = look.to_track_quat("-Z", "Y").to_euler(); d.dof.use_dof = True; d.dof.focus_distance = look.length - .5; d.dof.aperture_fstop = .7
scene.collection.objects.link(o); scene.camera = o
if os.environ.get("NEAR"):
    o.location = SPOT + V((-2.3, -5.2, 3.5)); look = SPOT + V((-.45, -.4, 3.25)) - o.location; d.lens = 62
    o.rotation_euler = look.to_track_quat("-Z", "Y").to_euler(); d.dof.focus_distance = look.length - .15
render(os.path.join(OUT, WHAT + os.environ.get("NEAR", "") + ".png"))
