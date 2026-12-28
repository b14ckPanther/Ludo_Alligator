import os
exec(compile(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "kit.py")).read(), "kit.py", "exec"))
Y = .75
B_ = world([(.0, Y+.25, 1.45, .10), (0, Y+.12, 1.75, .30), (0, Y, 2.15, .43), (0, Y-.12, 2.60, .37), (.02, Y-.16, 2.98, .23), (.10, Y-.08, 3.32, .175), (.07, Y-.22, 3.62, .165), (-.10, Y-.40, 3.76, .16)])
FRONT = V((0, 1, 0))
tube(B_, material("inside", tuple(v*.25 for v in COLORS[color]), rough=.5), 12, 20, up=FRONT)
scales(B_, 12, .085, 17, 1.0, -2, FRONT, plates=False)
DEEP = material("deep glass", (.62, .10, .008), rough=.10, coat=1.0, Emission_Color=(.8, .16, .01, 1), Emission_Strength=.25)
HOT = material("hot glass", (.85, .36, .03), rough=.10, coat=1.0, Emission_Color=(1, .45, .05, 1), Emission_Strength=.35)
def feather(a, b, bend, wide, mat, quill=True):
    a, b, bend = V(a), V(b), V(bend); m = (a+b)/2+bend; side = (b-a).cross(V((0, 1, .15)))
    p = [(*a, wide*.30), (*(a.lerp(m, .55)+(b-a)*.03), wide*.75), (*m.lerp(b, .35), wide), (*m.lerp(b, .8), wide*.72), (*b, .004)]
    blade([(x+SPOT.x, y+SPOT.y, z+SPOT.z, w) for x, y, z, w in p], side, mat, .0085)
    if quill: tube([(x+SPOT.x, y+SPOT.y-.03-w*.32, z+SPOT.z, .010*(1-j*.18)) for j, (x, y, z, w) in enumerate(p[:4])], POLISHED, 8, 6)
for s in (-1, 1):
    arm = [(s*.30, Y, 2.62), (s*.85, Y+.12, 3.05), (s*1.35, Y+.10, 3.55), (s*1.72, Y-.02, 4.05)]
    A = spline([(*p, 0) for p in arm], 10)
    for i in range(15):
        k = i/14; root = V(A[int(k*(len(A)-1))][:3]); ang = math.radians(-58+k*132); L = 1.05+1.05*math.sin(math.pi*(.12+.62*k))
        tip = root+V((s*math.cos(ang)*L, -.10-.25*math.sin(math.pi*k), math.sin(ang)*L)); feather(root, tip, (0, -.10, -.14*(1-k)), .135, glass_m)
    for i in range(12):
        k = i/11; root = V(A[int(k*(len(A)-1))][:3])+V((0, -.07, 0)); ang = math.radians(-52+k*122); L = .62+.42*math.sin(math.pi*(.15+.6*k))
        feather(root, root+V((s*math.cos(ang)*L, -.12, math.sin(ang)*L)), (0, -.06, -.05), .115, DEEP)
    for i in range(10):
        k = i/9; root = V(A[int(k*(len(A)-1))][:3])+V((0, -.14, 0)); ang = math.radians(-46+k*112)
        feather(root, root+V((s*math.cos(ang)*.40, -.08, math.sin(ang)*.40)), (0, -.03, 0), .085, HOT, False)
    tube(world([(*p, r) for p, r in zip([V(x)+V((0, -.16, 0)) for x in arm], (.10, .085, .065, .03))]), POLISHED, 10, 12)
for i in range(9):          # the long tail falls round the piece
    k = (i-4)/4; sg = 1 if k >= 0 else -1; e = abs(k)
    path = [(k*.12, Y+.28, 1.55, .05), (k*.75, Y+.34, 1.25+.18*e, .12), (k*1.35, Y+.0, .62+.28*e, .13), (k*1.55+sg*.10, Y-.95+.35*e, .20+.10*e, .11), (k*1.35+sg*.25*(e > 0), Y-1.55+.55*e, .16+.12*e, .015)]
    if i == 4: continue
    blade(world(path), (1, 0, .2), (glass_m, DEEP)[i % 2], .010)
    x, y, z, _ = path[-1]; p = V((x, y, z+.06))+SPOT
    for rr, m, dz in ((.17, POLISHED, 0), (.145, glass_m, .012), (.095, HOT, .024), (.05, EBONY, .036)):
        d_ = V((-.3, -1, .55)).normalized(); bpy.ops.mesh.primitive_uv_sphere_add(radius=1, location=p+d_*dz*2, segments=24, ring_count=12); o = bpy.context.object
        o.scale = (rr, rr, .03); o.rotation_euler = d_.to_track_quat("Z", "Y").to_euler(); o.data.materials.append(m); bpy.ops.object.shade_smooth()
hd = Head((-.10, Y-.40, 3.76), (-.86, -.50, -.10), .62); EYE = glass("eye", (1, .75, .25), 9)
hd.loft([(-.30, .20, .20, -.22), (-.10, .285, .31, -.26), (.12, .285, .32, -.24), (.32, .21, .22, -.18), (.46, .13, .12, -.13)], glass_m)
hd.loft([(.36, .15, .15, -.04), (.56, .115, .10, -.05), (.78, .07, .02, -.09), (.96, .02, -.13, -.19)], POLISHED, True, 12, 2.0); hd.loft([(.36, .13, -.07, -.15), (.55, .09, -.08, -.14), (.72, .03, -.11, -.14)], POLISHED, True, 12, 2.0)
for s in (-1, 1):
    hd.T([(.08, s*.245, .06, .004), (.15, s*.262, .075, .055), (.24, s*.235, .065, .055), (.33, s*.19, .04, .004)], EYE, 14, .8)
    hd.T([(-.08, s*.25, .13, .012), (.10, s*.275, .165, .030), (.28, s*.215, .13, .024), (.42, s*.13, .07, .008)])
    for y0, L, zz in ((.20, .55, .10), (.24, .50, -.05), (.20, .42, -.18)): hd.B([(-.08, s*y0, zz, .05), (-.08-L*.5, s*(y0+.14), zz+.05, .07), (-.08-L, s*(y0+.20), zz+.18, .004)], hd.u, DEEP)
for i in range(6): hd.B([(.16-.09*i, 0, .28-.015*i, .035), (-.05-.13*i, 0, .60+.05*(2.5-abs(i-2.5)), .055), (-.42-.17*i, 0, .92+.13*(2.5-i), .075), (-.62-.19*i, 0, .92+.18*(2.5-i), .004)], hd.f, (glass_m, HOT, DEEP)[i % 3])
finish((-.1, 0, 3.6), (-1.6, -10.2, 2.9), 42, 2.45)
