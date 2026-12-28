"""The shark: jumps out of the board, goes round the piece, shows its teeth and dives. FRAMES="0,10" blender -b -P shark_move.py -- OUT shark-blue 15 PERCENT SAMPLES"""
import os
HERE_ = os.path.dirname(os.path.abspath(__file__))
for n_ in ("kit.py", "stage.py"): exec(compile(open(os.path.join(HERE_, n_)).read(), n_, "exec"))
exec(compile(part("shark.py", "P = [(2.75", "tube(P,"), "path", "exec"))
INSIDE = material("inside", tuple(v*.25 for v in COLORS[color]), rough=.5); LONG_, THICK = thickness(P)
exec(compile(part("shark.py", "def fin(", "def on("), "fins", "exec"))
HEAD = made(lambda: exec(compile(part("shark.py", "hd = Head", "R = random.Random"), "head", "exec"), globals()))
REF = basis(hd.o, hd.f); TOP, JAW = split_head(HEAD, REF, 1.0, lambda x, z: x > -.24 and z < -.285)
E0 = V(P[-1][:3]) - V(SPOT); IN_, OUT_ = V((2.72, -.25, 0)), V((-.80, -2.50, 0))
C = Path([V(SPOT)+V(p) for p in ((2.6, -2.2, -7.5), (2.66, -1.3, -3.6), (2.72, -.55, -1.2), (2.70, .05, .55))] + [V(p[:3]) for p in P[1:]] + [V(SPOT)+V(p) for p in ((E0.x+.10, E0.y-.55, 1.80), (-.86, -2.25, .95), (-.80, -2.62, -.35), (-.74, -2.85, -2.2), (-.65, -3.3, -5.5), (-.5, -4.2, -13))])
HOLD = C.near(P[-1]); GAP = (hd.o - V(P[-1][:3])).length
CAM = prepare((-2.2, -8.8, 2.7), 41, 1.9); flame = fire_light((.35, .6, 1), (-1.2, -2.6, 3.0)); DROPS = [ball(glass_m), ball(PALE), ball(glass_m)]
def pose(t):
    s = HOLD - 9.2*(1-clamp(t/1.12))**2.1 + .30*soft((t-.9)/1.0) + 10.5*clamp((t-1.84)/.94)**2.1
    live = []; n = 44; pts = []; wild = .07 + .10*(1-soft(t/1.0)) + .10*soft((t-1.8)/.3)
    for j in range(n+1):
        d = LONG_*j/n; p = C(s-LONG_+d); f = (C(s-LONG_+d+.08) - C(s-LONG_+d-.08)).normalized(); side = f.cross(V((0, 0, 1)))
        side = side.normalized() if side.length > 1e-3 else V((1, 0, 0)); p = p + side*wild*(1-j/n)**1.4*2.2*math.sin(t*10 - (1-j/n)*4.2); pts.append((*p, THICK(d)))
    q = F = None
    def body():
        nonlocal q, F
        tube(pts, INSIDE, 3, 24); q, F = scales(pts, 3, .088, 22, 1.0, -2, plates=False, patch=lambda k, a: math.sin(a) < -.22)
        def on(k): i = int(len(F)*k); return (*F[i], q[i][3])
        c, z, x, u, w = on(.66); fin(c + u*w*.96, z, u - z*.05, DORSAL, size=1.12)
        c, z, x, u, w = on(.27); fin(c + u*w*.9, z, u, DORSAL, size=.42)
        c, z, x, u, w = on(.24); fin(c - u*w*.9, z, -u, DORSAL, size=.36)
        c, z, x, u, w = on(.80); flap = .10*math.sin(t*5)
        for sd in (-1, 1): fin(c + x*sd*w*.86 - u*w*.42, z, x*sd*.86 - u*(.50+flap), PEC, size=.98, thick=.06, mid=(-.05, .35))
        c, z, x, u, w = on(.42)
        for sd in (-1, 1): fin(c + x*sd*w*.75 - u*w*.62, z, x*sd*.7 - u*.6, DORSAL, size=.40)
        c, z, x, u, w = on(0); fin(c, z, u, TAIL, size=1.0, thick=.045, mid=(-.16, .04))
    live += made(body)
    f = (C(s+.12) - C(s-.22)).normalized(); look = bump(t, 1.45, .42)
    f = (f + (hd.f - f)*look*.8).normalized(); shake = math.radians(5)*math.sin(t*17)*bump(t, 1.42, .22)
    M = basis(C(s) + f*GAP*.93, f) @ Matrix.Rotation(shake, 4, "X") @ Matrix.Rotation(math.radians(-9)*look, 4, "Y") @ REF.inverted()
    shut = math.radians(-29)*(1 - soft((t-.95)/.28)*(1-soft((t-1.72)/.12)))
    for o in TOP: o.matrix_world = M
    for o in JAW: o.matrix_world = M @ around(hd(-.15, 0, -.24), Matrix.Rotation(shut, 4, hd.l))
    live += splash(t, V(SPOT)+IN_, .14, .75, 170, DROPS, 3, 1.15) + splash(t, V(SPOT)+OUT_, 2.10, .50, 220, DROPS, 4, 1.3)
    flame.data.energy = 10 + 130*look; shoot(CAM, (-2.7, -10.6, 2.6), (-2.2, -9.7, 2.75), (.15, 0, 1.75), (-.10, 0, 1.75), t); return live
film(pose)
