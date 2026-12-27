"""The dragon: winds up out of the board round the piece, roars and flies away. FRAMES="0,10" blender -b -P dragon_move.py -- OUT dragon-green 15 PERCENT SAMPLES"""
import os
HERE_ = os.path.dirname(os.path.abspath(__file__))
for n_ in ("kit.py", "stage.py"): exec(compile(open(os.path.join(HERE_, n_)).read(), n_, "exec"))
exec(compile(part("dragon.py", "P = []\n", "Q = spline"), "path", "exec"))
INSIDE = material("inside", tuple(v*.25 for v in COLORS[color]), rough=.5); LONG_, THICK = thickness(P)
HEAD = made(lambda: exec(compile(part("dragon.py", "Hd = V(", "# ---- light and camera"), "head", "exec"), globals()))
REF = basis(Hd, fw); TOP, JAW = split_head(HEAD, REF, K, lambda x, z: x > .1 and z < -.10 - .22*x)
a0 = math.radians(-55); st = V((math.cos(a0)*1.55, math.sin(a0)*1.55, 0)); tg = V((math.sin(a0), -math.cos(a0), 0))
before = [V(SPOT) + st - tg*d + V((0, 0, z)) for d, z in ((5.0, -14.0), (3.2, -7.5), (1.8, -3.2), (.75, -.95))]
E0 = V(P[-1][:3]) - V(SPOT); after = [V(SPOT)+V(p) for p in ((E0.x-.55, E0.y-.42, 3.52), (-1.25, -.85, 3.95), (-1.75, -.55, 4.9), (-1.75, .1, 6.2), (-1.5, .6, 8.5), (-1.2, .9, 14), (-1, 1, 24))]
C = Path(before + [V(p[:3]) for p in P] + after); HOLD = C.near(P[-1]); GAP = Hd - V(P[-1][:3])
CAM = prepare((-2.6, -8.6, 2.9), 38, 2.2); flame = fire_light((.45, 1, .45), (-1.6, -2.2, 3.9)); MOTE = ball(glass("spark", (.08, .8, .06), 1.8)); DROPS = [ball(glass_m), ball(POLISHED)]
def pose(t):
    s = HOLD - (LONG_+2.6)*(1-clamp(t/1.22))**2.0 + .16*soft((t-1.05)/.8) + 21*clamp((t-1.80)/.98)**2.2
    live = []; n = 84; pts = []; breathe = 1 + .02*math.sin(t*6)
    for j in range(n+1):
        d = LONG_*j/n; p = C(s-LONG_+d); f = (C(s-LONG_+d+.08) - C(s-LONG_+d-.08)).normalized(); side = f.cross(V((0, 0, 1))); side = side.normalized() if side.length > 1e-3 else V((1, 0, 0))
        pts.append((*(p + side*.05*(1-j/n)*math.sin(t*9 - (1-j/n)*9)), THICK(d)*breathe))
    def body():
        tube(pts, INSIDE, 2, 20); q, F = scales(pts, 3)
        for i in range(0, len(F)-5, 3):
            c, z, x, u = F[i]; w = q[i][3]
            if w > .06: b = c + u*w*1.02; h = .10 + w*.75; blade([(*(b + z*.05), .055), (*(b + u*h*.55 - z*.05), .045), (*(b + u*h - z*.20), .004)], z, rim=.007)
    live += made(body)
    look = bump(t, 1.45, .45); f = (C(s+.45) - C(s-.05)).normalized(); f = (f + (fw - f)*min(1, look*1.15)).normalized()
    if (V((f.x, f.y, 0))).length < .25: f = (f + V((-.3, -.1, 0))).normalized()
    f = (f + V((.16, -.42, .04))*bump(t, 1.52, .30)).normalized()
    M = basis(C(s) + GAP*look + f*.10*(1-look), f) @ Matrix.Rotation(math.radians(5)*math.sin(t*19)*bump(t, 1.48, .2), 4, "X") @ REF.inverted()
    shut = math.radians(-15) + math.radians(24)*soft((t-1.12)/.22)*(1-soft((t-1.80)/.16))
    for o in TOP: o.matrix_world = M
    for o in JAW: o.matrix_world = M @ around(h_(0, 0, -.2), Matrix.Rotation(shut, 4, lf))
    live += motes(t, MOTE, bump(t, 1.5, .3)) + splash(t, V(SPOT)+st, .10, .55, 70, DROPS, 6, .8)
    flame.data.energy = 10 + 120*look; shoot(CAM, (-2.9, -10.2, 2.7), (-2.6, -9.3, 2.95), (.05, 0, 2.2), (.05, 0, 2.45), t); return live
film(pose)
