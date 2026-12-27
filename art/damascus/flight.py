"""The opening flight: one move of the camera through the room, over the board, up to where the game is seen from.
LOOK=courtyard|sunset|coffeehouse blender -b -P flight.py -- OUT normal 15|17|19 PERCENT SAMPLES ROOMS_DIR [FROM TO [STEP]]
ROOMS_DIR: sunset.png and coffeehouse.png. pack_movie.py makes a film of the pictures."""
import os
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
source = open(os.path.join(HERE, "scene.py")).read().split('if __name__ == "__main__" and WHAT')[0]
exec(compile(source, "scene.py", "exec"))
import numpy as np   # noqa: E402

W, H = 1280, 800
scene.render.resolution_x, scene.render.resolution_y = W, H
FPS, FRAMES = 24, 108
ROOMS = args[5]
numbers = [int(a) for a in args[6:]]
first, last = numbers[:2] if numbers else (0, FRAMES - 1)
step = numbers[2] if len(numbers) > 2 else 1
SUN = LOOK == "sunset"


# ---------------------------------------------------------------- the courtyard, seen from below
def tall_wall():
    """Over the arches the wall goes on: stripes, a band of brass and a row of small towers, with stars above."""
    y, z0, wide, high = 21, -9, 7.6, 15
    for o in [o for o in bpy.data.objects if o.name.startswith("top wall")]:
        bpy.data.objects.remove(o)
    slab("behind", (0, y + 3.0, 0), wide * 18, 0.4, z0, z0 + high * 1.5, DARK_STONE, 0)
    slab("spandrel", (0, y + 0.9, 0), wide * 18, 0.5, z0 + high * 0.99, z0 + high * 1.32, STONE, 0)
    for r in range(5):
        slab("course", (0, y + 0.5, 0), wide * 18, 1.1, z0 + high * (0.99 + 0.066 * r), z0 + high * (0.99 + 0.066 * (r + 1)) - 0.05,
             DARK_STONE if r % 2 else STONE, 0.03)
    top = z0 + high * 1.32
    slab("band", (0, y + 0.3, 0), wide * 18, 1.5, top, top + 0.22, OLD_BRASS, 0.05)
    for i in range(int(wide * 18 / 1.9)):
        slab("tower", (-wide * 9 + 1.9 * i, y + 0.5, 0), 1.15, 0.9, top + 0.22, top + 1.5, STONE if i % 2 else DARK_STONE, 0.06)
    r = random.Random(3)
    bm = bmesh.new()
    for _ in range(420):
        a = r.uniform(-1.25, 1.25)
        c = Vector((math.sin(a) * 95, math.cos(a) * 95, r.uniform(8, 75)))
        k = r.uniform(0.05, 0.17)
        bm.faces.new([bm.verts.new(c + Vector(v) * k) for v in ((-1, 0, 0), (0, 0, -1), (1, 0, 0), (0, 0, 1))])
    mesh_object("stars", bm, glass("starlight", (0.75, 0.85, 1), 3.0))


# ---------------------------------------------------------------- the painted rooms
def pixels(path):
    """The picture as numbers; the first row is the lowest."""
    i = bpy.data.images.load(path)
    return np.array(i.pixels[:], dtype=np.float32).reshape(i.size[1], i.size[0], 4)


def painted(name, a, glow, rough):
    i = bpy.data.images.new(name, a.shape[1], a.shape[0])
    i.pixels = a.astype(np.float32).ravel()
    i.pack()
    m = material(name, (0, 0, 0), rough=rough)
    t = m.node_tree
    n = t.nodes.new("ShaderNodeTexImage")
    n.image, n.extension = i, "EXTEND"
    p = t.nodes["Principled BSDF"]
    t.links.new(n.outputs[0], p.inputs["Emission Color"])
    p.inputs["Emission Strength"].default_value = glow
    if rough < 0.9:
        t.links.new(n.outputs[0], p.inputs["Base Color"])
    return m


def quad(points, mat):
    me = bpy.data.meshes.new("quad")
    me.from_pydata(points, [], [(0, 1, 2, 3)])
    for l, c in zip(me.uv_layers.new().data, ((0, 0), (1, 0), (1, 1), (0, 1))):
        l.uv = c
    me.materials.append(mat)
    o = bpy.data.objects.new("quad", me)
    scene.collection.objects.link(o)


def painted_room(game):
    """The painted table lies flat under the board, as the game camera sees it. The room stands behind it."""
    p = pixels(os.path.join(HERE, "../../src/main/resources/damascus/room-%s.jpg" % LOOK))
    ph, pw = p.shape[:2]
    x, y = np.meshgrid(np.linspace(-30, 30, 1800), np.linspace(-16, 17, 1000))
    # what stands on the table at the right is left out: the free part is mirrored
    u = np.mod(x + 8.6, 35.2)
    x, y = np.where(u > 17.6, 35.2 - u, u) - 8.6, np.minimum(y, (16.6 if SUN else 20.4) - y)
    c = np.stack([x, y, np.full_like(x, -1.0), np.ones_like(x)], -1) @ np.array(game.matrix_world.inverted()).T
    sx = 0.5 + 44 / 36 * c[..., 0] / -c[..., 2] - 0.135
    sy = 0.5 + (44 / 36 * c[..., 1] / -c[..., 2] - 0.055) * W / H
    table = p[np.clip(sy * ph, 0, int(ph * 0.68)).astype(int), np.clip(sx * pw, 2, pw - 3).astype(int)]
    quad([(-30, -16, -1), (30, -16, -1), (30, 17, -1), (-30, 17, -1)], painted("painted table", table, 0.35, 0.38))

    r = pixels(os.path.join(ROOMS, LOOK + ".png"))
    r = r[int(r.shape[0] * (1 - (0.405 if SUN else 0.359))) + 4:]
    if SUN:     # without the lantern on the right
        r = r[:, :int(r.shape[1] * 0.89)]
    high, wide = r.shape[:2]
    up = int(high * 0.9)
    lid = r[::-1][:up] * np.linspace(0.8 if SUN else 0.55, 0, up)[:, None, None]    # above the painting it gets dark
    full = np.concatenate([r, lid])
    full[..., 3] = 1
    broad, back = 60.0 if SUN else 46.0, 17.0
    tall = broad * full.shape[0] / wide - 1.4
    quad([(-broad / 2, back, -1.4), (broad / 2, back, -1.4), (broad / 2, back, tall), (-broad / 2, back, tall)], painted("room", full, 1.0 if SUN else 1.15, 1))
    side = full[:, ::-1] * np.array([0.55, 0.55, 0.55, 1])
    for s in (-1, 1):
        quad([(s * broad / 2, back, -1.4), (s * (broad / 2 + 30), back - 30, -1.4), (s * (broad / 2 + 30), back - 30, tall), (s * broad / 2, back, tall)],
             painted("side", side, 1, 1))


# ---------------------------------------------------------------- the way of the camera
# when (0 to 1), where it is, what it looks at, the lens, what is sharp, how open it is
WAY = [(0.00, (-15.9, -0.6, 1.3), (-11.2, 8.4, 2.3), 30, (-12.2, 6.4, 1.5), 0.5),
       (0.20, (-10.4, -1.9, 2.3), (-2.4, 8.0, 0.9), 27, (-4.6, 4.6, 1.0), 0.6),
       (0.33, (-6.6, -8.3, 1.9), (-1.0, 6.0, 0.7), 24, (-3.4, -3.4, 1.0), 0.6),
       (0.46, (-0.2, -8.9, 0.95), (0.3, 4.0, 0.75), 22, (-1.5, -3.2, 0.8), 0.6),
       (0.60, (7.6, -9.0, 1.9), (0.8, 4.0, 0.6), 25, (4.3, -3.4, 0.9), 0.7),
       (0.77, (5.4, -16.0, 8.4), (0.8, 0.6, 0.2), 32, (0, 0, 0.2), 0.8)]
if LOOK != "courtyard":     # there is no lantern to start from
    WAY[0] = (0.00, (-13.4, 1.6, 3.4), (-3.0, 9.0, 1.2), 28, (-4.6, 4.6, 1.0), 0.6)


def way(game):
    forward = game.matrix_world.to_quaternion() @ Vector((0, 0, -1))
    where = game.matrix_world.translation
    end = (1.0, tuple(where), tuple(where + forward * 33.0), 44, tuple(where + forward * 33.0), 0.8)
    keys = [[k[0], *k[1], *k[2], k[3], *k[4], k[5], 0.0, 0.0] for k in WAY + [end]]
    keys[-1][-2:] = [0.135, 0.055]
    return np.array(keys)


def on(keys, t):
    """A smooth line through all places. It leaves softly and comes to rest at the end."""
    times, v = keys[:, 0], keys[:, 1:]
    slope = np.zeros_like(v)
    for i in range(1, len(v) - 1):
        a, b = times[i] - times[i - 1], times[i + 1] - times[i]
        slope[i] = ((v[i] - v[i - 1]) / a * b + (v[i + 1] - v[i]) / b * a) / (a + b)
    slope[0] = (v[1] - v[0]) / (times[1] - times[0]) * 0.8
    i = min(len(v) - 2, max(0, int(np.searchsorted(times, t, "right")) - 1))
    d = times[i + 1] - times[i]
    k = (t - times[i]) / d
    return ((2 * k ** 3 - 3 * k ** 2 + 1) * v[i] + (k ** 3 - 2 * k ** 2 + k) * d * slope[i]
            + (3 * k ** 2 - 2 * k ** 3) * v[i + 1] + (k ** 3 - k ** 2) * d * slope[i + 1])


def fly(game):
    keys = way(game)
    d = bpy.data.cameras.new("fly")
    d.sensor_width, d.dof.use_dof = 36, True
    o = bpy.data.objects.new("fly", d)
    o.rotation_mode = "QUATERNION"
    scene.collection.objects.link(o)
    before = None
    for f in range(-1, FRAMES + 1):
        v = on(keys, min(1, max(0, f / (FRAMES - 1))))
        place, look, sharp = Vector(v[0:3]), Vector(v[3:6]), Vector(v[7:10])
        o.location = place
        q = (look - place).to_track_quat("-Z", "Y")
        if before is not None:
            q.make_compatible(before)
        before = o.rotation_quaternion = q
        d.lens, d.dof.focus_distance, d.dof.aperture_fstop, d.shift_x, d.shift_y = v[6], (sharp - place).length, max(0.3, v[10]), v[11], v[12]
        o.keyframe_insert("location", frame=f)
        o.keyframe_insert("rotation_quaternion", frame=f)
        for what in ("lens", "shift_x", "shift_y", "dof.focus_distance", "dof.aperture_fstop"):
            d.keyframe_insert(what, frame=f)
    scene.camera = o


if LOOK != "courtyard":
    dress()
else:
    plain_wall = arch_wall

    def arch_wall(y, z0, count, wide, high):    # noqa: F811
        plain_wall(y, z0, 17, wide, high)
board("normal")
if LOOK == "courtyard":
    courtyard()
    tall_wall()
    lights()
else:
    other_lights()
game_camera = camera()
bpy.context.view_layer.update()
if LOOK != "courtyard":
    painted_room(game_camera)
for turn in range(4):
    for sx_, sy_ in SLOTS:
        q_ = at(*turned(OFF + sx_, OFF + sy_, turn))
        pawn(ORDER[turn], (q_.x, q_.y, 0.186), S)
fly(game_camera)
r_ = scene.render
r_.fps, r_.use_motion_blur, r_.motion_blur_shutter, r_.use_persistent_data = FPS, True, 0.3, True
scene.cycles.adaptive_threshold = 0.03
for frame_ in range(first, last + 1, step):
    path_ = os.path.join(OUT, "%04d.png" % frame_)
    if not os.path.exists(path_):
        scene.frame_set(frame_)
        render(path_)
