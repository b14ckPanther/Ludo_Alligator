"""The fox: rises behind the piece, opens its nine tails and lets them go like leaves. FRAMES="0,10" blender -b -P fox_move.py -- OUT fox-yellow 15 PERCENT SAMPLES"""
import os
HERE_ = os.path.dirname(os.path.abspath(__file__))
for n_ in ("kit.py", "stage.py"): exec(compile(open(os.path.join(HERE_, n_)).read(), n_, "exec"))
BODY = made(lambda: exec(compile(part("fox.py", "Y = .95", "for i in range(9):          # nine tails"), "body", "exec"), globals()))
HEAD = made(lambda: exec(compile(part("fox.py", "hd = Head", "finish("), "head", "exec"), globals()))
CAM = prepare((-1.9, -9.4, 2.5), 41, 2.05, .75); flame = fire_light((1, .55, .15), (-.6, -2.0, 2.6)); MOTE = ball(glass("spark", (1, .20, .006), 1.8)); DROPS = [ball(AMBER), ball(CREAM), ball(POLISHED)]
eye_ = [m for m in bpy.data.materials if m.name.startswith(("eye", "mark"))]; EYES = [(m, m.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value) for m in eye_]
def pose(t):
    live = []; R = random.Random(12); rise = 4.6*(1-back((t-.08)/.52, .9)); leave = soft((t-2.10)/.42)
    whole = Matrix.Translation(V((0, 0, -rise))); breathe = 1 + .012*math.sin(t*5)
    middle = V(SPOT)+V((0, Y, 1.2)); body = whole @ around(middle, Matrix.Rotation(-leave*2.4, 4, "Z") @ Matrix.Scale(max(.001, (1-leave)*breathe), 4))
    turn = math.radians(-26 + 34*soft((t-1.12)/.34)); nod = math.radians(30*(1-soft((t-.72)/.40)) - 5*bump(t, 1.5, .3)); neck = V(SPOT)+V((-.05, Y-.08, 2.42))
    for o in BODY: o.matrix_world = body
    for o in HEAD: o.matrix_world = body @ around(neck, Matrix.Rotation(turn, 4, "Z") @ Matrix.Rotation(nod, 4, hd.l))
    for i in range(9):
        k = (i-4)/4; o = back((t-.42-.075*(4-abs(i-4)) if False else t-.40-.09*abs(i-4))/.55, 1.6); wave = math.radians(3.5)*math.sin(t*5.2 - abs(k)*2 + i*.4)*soft((t-.8)/.4)
        a = math.radians(90 - k*78*o - (1-o)*k*8) + wave; L = (3.55 - .45*abs(k))*(.72 + .28*o); d_ = V((math.cos(a), 0, math.sin(a))); side = V((d_.z, 0, -d_.x)); w = side*(.30 if k > 0 else -.30 if k < 0 else 0)*(1 + 1.2*(1-o)) + side*2.2*wave
        base = V((.10, Y+1.0+.05*(i % 2)+.02*i, .55)); pts = [(base, .07), (base+d_*L*.26-w*.6, .20), (base+d_*L*.56-w*.6, .36), (base+d_*L*.79+w*.2, .30), (base+d_*L+w*1.7, .006)]
        def tail():
            blade(world([(*p, r) for p, r in pts]), side, (GLOW, AMBER)[i % 2], .014); q_ = [(p+V((0, -.075-r*.30, 0)), r) for p, r in pts]
            blade(world([(*q_[2][0].lerp(q_[3][0], .35), .11), (*q_[3][0], .16), (*q_[4][0], .005)]), side, CREAM, .009); tube(world([(*p, .012) for p, r in q_[:3]]), POLISHED, 8, 6)
        new = made(tail); e = clamp((t-2.02-.035*abs(i-4))/.55); c = V(SPOT) + base.lerp(pts[-1][0], .5); ax = V((R.uniform(-.4, .4), R.uniform(-1, 1), R.uniform(-.4, .4))).normalized(); away = V((k*1.5+R.uniform(-.3, .3), R.uniform(-1.2, .2), R.uniform(.5, 1.4)))*e**1.2
        for x in new: x.matrix_world = Matrix.Translation(away) @ whole @ around(c, Matrix.Rotation(e*R.uniform(1.5, 3.2), 4, ax) @ Matrix.Scale(max(.001, 1-e**1.4), 4))
        live += new
    glow = bump(t, .30, .16)*.5 + bump(t, 1.42, .22)*.6 + bump(t, 2.30, .2); live += motes(t, MOTE, glow) + splash(t, V(SPOT)+V((0, Y+.4, 0)), .08, .30, 70, DROPS, 8, .85)
    for m, e in EYES: m.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"].default_value = e*(1 + 2.2*bump(t, 1.45, .28))
    flame.data.energy = 8 + 130*glow; shoot(CAM, (-2.4, -11.0, 2.4), (-1.9, -10.1, 2.6), (-.05, 0, 2.15), (-.05, 0, 2.25), t); return live
film(pose)
