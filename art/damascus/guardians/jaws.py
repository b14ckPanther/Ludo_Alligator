import os, sys
exec(compile(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "kit.py")).read().replace("pawn(color, SPOT, SIZE)\n", ""), "kit.py", "exec"))
W, H = 1360, 850
WHAT = sys.argv[-1]
Z = SPOT.z
who = ["red", "green", "blue", "yellow"]
if WHAT in who:
    who.remove(WHAT); who.insert(0, WHAT)
    for c, x, y in zip(who + who[:1], (-1.05, 1.75, -3.2, 3.6, .4), (-4.1, -3.0, -1.6, -.6, .8)): pawn(c, V((x, y, Z)), SIZE)
before = set(bpy.data.objects)
eye = V((.1, -9.6, Z+1.75)); target = V((-.15, -3.2, Z+1.0)); f = (target-eye).normalized(); r = f.cross(V((0, 0, 1))).normalized(); u = r.cross(f)
def C(a, up, R): return eye + f*(R*math.cos(a)) + r*(R*1.05*math.sin(a)) + u*up
GUM = material("gum", (.16, .010, .014), rough=.22, coat=1.0); DARK = noise_color(material("skin", (0, 0, 0), rough=.6), (.02, .026, .010), (.09, .095, .036), 5, bump=.6); TOOTH = noise_color(material("tooth", (0, 0, 0), rough=.5, coat=.15), (.20, .13, .06), (.62, .52, .34), 7, (1, 1, .25), bump=.18)
R = 1.55; rnd = random.Random(8)
for sg, base in ((1, .74), (-1, -.72)):
    if WHAT != ("top" if sg > 0 else "bottom"): continue
    arc = [math.radians(d) for d in range(-75, 76, 6)]
    tube([(*C(a, base*1.02+sg*.05, R), .13 + .035*math.sin(a*23)) for a in arc], GUM, 5, 18); tube([(*C(a, base*1.02+sg*.20, R*1.03), .20) for a in arc], DARK, 4, 16)
    for i, d in enumerate(range(-63, 64, 9)):
        a = math.radians(d + (4.5 if sg < 0 else 0)); L = (.30 + .20*abs(math.sin(i*1.7)) + rnd.uniform(-.03, .05)); p = C(a, base*.98, R*.985); inn = (eye-p); inn = (inn - u*inn.dot(u)).normalized()
        tube([(*(p + u*sg*.05), .085), (*(p - u*sg*L*.35 - inn*.02), .070), (*(p - u*sg*L*.75), .042), (*(p - u*sg*L + inn*.05), .004)], TOOTH, 6, 14)
light("AREA", eye + u*1.2 - f*.6, 15, (1, .30, .15), .8, C(0, 0, R)); light("AREA", V((-1, -5.5, Z+5)), 260, (1, .72, .42), 1.2, V((0, -3, Z)))
if WHAT in ("top", "bottom"):
    for q in before:
        if q.type != "LIGHT": q.hide_render = True
d = bpy.data.cameras.new("c"); d.lens, d.sensor_width = 24, 36; o = bpy.data.objects.new("c", d); o.location = eye; o.rotation_euler = f.to_track_quat("-Z", "Y").to_euler(); d.dof.use_dof = True; d.dof.focus_distance = 5.6; d.dof.aperture_fstop = 2.4; d.clip_start = .05
scene.collection.objects.link(o); scene.camera = o; render(os.path.join(OUT, "jaw_" + WHAT + ".png"), transparent=WHAT in ("top", "bottom"))
