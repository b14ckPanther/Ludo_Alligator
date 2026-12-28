import os
exec(compile(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "kit.py")).read(), "kit.py", "exec"))
Y = .95; CREAM = material("cream glass", (.72, .56, .33), rough=.12, coat=1.0); AMBER = material("amber glass", (.50, .13, .003), rough=.10, coat=1.0, Emission_Color=(.7, .18, .005, 1), Emission_Strength=.08); FRONT = V((0, 1, 0))
def G(p, seg=8, n=2, r=.011, mat=None, up=V((0, 0, 1)), flat=1.0): return gem(world(p), seg, n, r, mat or AMBER, up, flat)
GLOW = material("gold glass", (.66, .27, .004), rough=.10, coat=1.0)
# it sits behind the piece: chest, back, legs
G([(.10, Y+.55, .18, .30), (.10, Y+.52, .60, .56), (.06, Y+.32, 1.10, .53), (0, Y+.10, 1.60, .44), (-.02, Y-.02, 2.02, .34), (-.05, Y-.10, 2.40, .26)], 9, 2, up=FRONT)
for s in (-1, 1):
    G([(s*.44+.06, Y+.50, .95, .16), (s*.58+.06, Y+.28, .62, .36), (s*.62+.06, Y-.05, .30, .26), (s*.60+.05, Y-.40, .13, .13), (s*.58+.04, Y-.68, .09, .10), (s*.58+.04, Y-.80, .07, .03)], 7, 2)
    G([(s*.27, Y-.02, 1.70, .20), (s*.345, Y-.16, 1.25, .175), (s*.36, Y-.22, .75, .115), (s*.36, Y-.24, .32, .095), (s*.36, Y-.27, .14, .115)], 7, 2, up=FRONT)
    G([(s*.36, Y-.20, .12, .11), (s*.36, Y-.42, .10, .12), (s*.36, Y-.56, .07, .05)], 7, 2, mat=EBONY)
for r_ in range(6):
    for j in range(5-(r_ % 2)):
        x = (j-(4-(r_ % 2))/2)*.115*(1.25-r_*.05); z = 2.32-r_*.155; blade(world([(x*.8, Y-.32-.02*r_, z+.05, .05), (x, Y-.43+.012*r_-abs(x)*-.25, z-.12, .075), (x*1.05, Y-.42+.03*r_-abs(x)*-.35, z-.34, .004)]), (1, 0, 0), CREAM, .007)
for i in range(9):          # nine tails
    k = (i-4)/4; a = math.radians(90-k*78); L = 3.55-.45*abs(k); d_ = V((math.cos(a), 0, math.sin(a))); side = V((d_.z, 0, -d_.x)); w = side*(.30 if k > 0 else -.30 if k < 0 else 0); o = V((.10, Y+1.0+.05*(i % 2), .55))
    pts = [(o, .07), (o+d_*L*.26-w*.6, .20), (o+d_*L*.56-w*.6, .36), (o+d_*L*.79+w*.2, .30), (o+d_*L+w*1.7, .006)]
    blade(world([(*p, r) for p, r in pts]), side, (GLOW, AMBER)[i % 2], .014)
    q_ = [(p+V((0, -.075-r*.30, 0)), r) for p, r in pts]; blade(world([(*q_[2][0].lerp(q_[3][0], .35), .11), (*q_[3][0], .16), (*q_[4][0], .005)]), side, CREAM, .009)
    tube(world([(*p, .012) for p, r in q_[:3]]), POLISHED, 8, 6)
hd = Head((-.10, Y-.18, 2.72), (-.60, -.79, -.12), 1.36); EYE = glass("eye", (1, .55, .10), 9)
hd.loft([(-.34, .20, .20, -.18), (-.16, .37, .33, -.24), (.06, .40, .33, -.25), (.24, .29, .23, -.21), (.40, .165, .10, -.18), (.62, .115, .035, -.165), (.80, .075, -.01, -.14), (.86, .035, -.03, -.10)], AMBER, seg=10, power=2.2, wired=.009)
hd.loft([(.05, .24, -.21, -.30), (.35, .125, -.165, -.235), (.62, .075, -.155, -.20), (.76, .03, -.14, -.17)], CREAM, seg=8, power=2.0, wired=.007)
hd.T([(.82, 0, -.0, .03), (.875, 0, -.025, .048), (.90, 0, -.05, .02)], EBONY, 12)
for s in (-1, 1):
    hd.T([(.16, s*.300, .055, .004), (.23, s*.285, .075, .045), (.31, s*.235, .055, .042), (.40, s*.165, .015, .004)], EYE, 12, .62)
    hd.T([(.08, s*.33, .13, .008), (.20, s*.295, .135, .022), (.33, s*.215, .10, .022), (.45, s*.13, .04, .008)], EBONY)
    ear = [(-.16, s*.10, .29), (.06, s*.17, .30), (-.02, s*.375, .20), (-.20, s*.33, .22)]; tip = hd(-.12, s*.36, .95)
    for grow, m, sh in ((1, AMBER, 0), (.62, EBONY, .035)):
        bm = bmesh.new(); mid = sum((V(x) for x in ear), V())/4; b_ = [bm.verts.new(hd(*(mid+(V(x)-mid)*grow))+hd.f*sh*1.6) for x in ear]; t_ = bm.verts.new(hd(*mid).lerp(tip, .55+.45*grow)+hd.f*sh*.8)
        for j in range(4): bm.faces.new((b_[j], b_[(j+1) % 4], t_))
        bm.faces.new(b_); bmesh.ops.recalc_face_normals(bm, faces=bm.faces); o = mesh_object("ear", bm, m)
        if grow == 1: edges(o, .012)
    for z0, L, up_ in ((.05, .42, .02), (-.08, .50, -.12), (-.18, .44, -.26)): hd.B([(.04, s*.36, z0, .05), (-.12, s*(.40+L*.35), z0+up_*.4, .085), (-.26, s*(.40+L*.75), z0+up_, .004)], hd.u, CREAM, .008)
    for z_ in (0, .03): hd.T([(.72, s*.08, -.07-z_, .006), (.70, s*.30, -.05-z_*3, .005), (.62, s*.50, -.10-z_*5, .001)], n=6, seg=6)
hd.B([(.30, 0, .19, .02), (.12, 0, .345, .05), (-.10, 0, .37, .004)], hd.l, glass("mark", (1, .16, .02), 3), .007)
finish((-.25, 0, 2.85), (-1.9, -9.4, 2.5), 47, 2.05, .75)
