"""The Damascus board, built and rendered with Blender.

blender -b -P scene.py -- OUT_DIR WHAT [grid] [percent] [samples]
WHAT: a square type for the whole board picture (normal, safe, easy, medium, hard, surprise)
"""
import bpy, bmesh, math, sys, os, random
from mathutils import Vector
from bpy_extras.object_utils import world_to_camera_view

args = sys.argv[sys.argv.index("--") + 1:]
OUT, WHAT = args[0], args[1]
N = int(args[2]) if len(args) > 2 else 15
PERCENT = int(args[3]) if len(args) > 3 else 100
SAMPLES = int(args[4]) if len(args) > 4 else 192
OFF = (N - 15) // 2
S = 15 / N                      # every board has the same outer size
W, H = 3200, 2000
LOOK = os.environ.get("LOOK", "courtyard")
COLORS = {"red": (0.30, 0.003, 0.010), "green": (0.002, 0.15, 0.055), "yellow": (0.80, 0.47, 0.010), "blue": (0.003, 0.028, 0.27)}
ORDER = ["red", "green", "yellow", "blue"]
LEVEL = {"easy": (0.01, 0.20, 0.07), "medium": (0.62, 0.30, 0.01), "hard": (0.42, 0.012, 0.015)}

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
random.seed(7)
scene.render.resolution_x, scene.render.resolution_y = W, H     # the camera math needs the real shape of the picture


# ---------------------------------------------------------------- materials
def material(name, color, metal=0.0, rough=0.4, coat=0.0, **more):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = (*color, 1)
    b.inputs["Metallic"].default_value = metal
    b.inputs["Roughness"].default_value = rough
    b.inputs["Coat Weight"].default_value = coat
    b.inputs["Coat Roughness"].default_value = 0.08
    for k, v in more.items():
        b.inputs[k.replace("_", " ")].default_value = v
    return m


def noise_color(m, a, b, scale, stretch=(1, 1, 1), detail=8, bump=0.0, per_object=False):
    t = m.node_tree
    n, l = t.nodes, t.links
    p = n["Principled BSDF"]
    co = n.new("ShaderNodeTexCoord")
    mp = n.new("ShaderNodeMapping")
    mp.inputs["Scale"].default_value = stretch
    l.new(co.outputs["Object"], mp.inputs[0])
    tex = n.new("ShaderNodeTexNoise")
    tex.inputs["Scale"].default_value = scale
    tex.inputs["Detail"].default_value = detail
    if per_object:
        info = n.new("ShaderNodeObjectInfo")
        l.new(info.outputs["Location"], mp.inputs["Location"])
    l.new(mp.outputs[0], tex.inputs["Vector"])
    ramp = n.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.32
    ramp.color_ramp.elements[1].position = 0.7
    ramp.color_ramp.elements[0].color = (*a, 1)
    ramp.color_ramp.elements[1].color = (*b, 1)
    l.new(tex.outputs["Fac"], ramp.inputs[0])
    l.new(ramp.outputs[0], p.inputs["Base Color"])
    if bump:
        bn = n.new("ShaderNodeBump")
        bn.inputs["Strength"].default_value = bump
        bn.inputs["Distance"].default_value = 0.02
        l.new(tex.outputs["Fac"], bn.inputs["Height"])
        l.new(bn.outputs[0], p.inputs["Normal"])
    return m


WOOD = noise_color(material("wood", (0, 0, 0), rough=0.34, coat=0.5), (0.012, 0.005, 0.003), (0.062, 0.024, 0.011), 3.2, (0.35, 5, 1), bump=0.25)
TABLE = noise_color(material("table", (0, 0, 0), rough=0.42, coat=0.25), (0.010, 0.005, 0.003), (0.045, 0.019, 0.010), 1.6, (0.25, 3.2, 1), bump=0.35)
EBONY = material("ebony", (0.012, 0.008, 0.008), rough=0.25, coat=0.6)
BRASS = noise_color(material("brass", (0, 0, 0), metal=1, rough=0.24), (0.60, 0.33, 0.09), (0.92, 0.62, 0.22), 6, bump=0.05)
OLD_BRASS = noise_color(material("old brass", (0, 0, 0), metal=1, rough=0.38), (0.16, 0.08, 0.025), (0.46, 0.27, 0.09), 9, bump=0.12)
PEARL = noise_color(material("pearl", (0, 0, 0), rough=0.2, coat=0.7, Thin_Film_Thickness=420.0, Thin_Film_IOR=1.45),
                    (0.44, 0.36, 0.27), (0.80, 0.74, 0.63), 1.5, bump=0.06, per_object=True)
IVORY = material("ivory", (0.80, 0.72, 0.56), rough=0.4, coat=0.2)
BONE = noise_color(material("bone", (0, 0, 0), rough=0.35, coat=0.3), (0.46, 0.33, 0.18), (0.72, 0.58, 0.38), 7)
STONE = noise_color(material("stone", (0, 0, 0), rough=0.5), (0.07, 0.055, 0.042), (0.20, 0.165, 0.12), 1.2, bump=0.4)
DARK_STONE = noise_color(material("dark stone", (0, 0, 0), rough=0.5), (0.010, 0.010, 0.012), (0.035, 0.032, 0.032), 1.5, bump=0.4)
ENAMEL = {c: noise_color(material("enamel " + c, (0, 0, 0), rough=0.42, coat=0.22), tuple(v * (0.62 if c == "yellow" else 0.34) for v in COLORS[c]), COLORS[c], 1.1, bump=0.03) for c in ORDER}
LEVELS = {c: material("level " + c, LEVEL[c], rough=0.2, coat=1.0) for c in LEVEL}
VIOLET = material("violet", (0.13, 0.02, 0.36), rough=0.2, coat=1.0)


def glass(name, color, power):
    m = material(name, color, rough=0.15)
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Emission Color"].default_value = (*color, 1)
    b.inputs["Emission Strength"].default_value = power
    return m


# ---------------------------------------------------------------- shapes
def at(gx, gy, z=0.0):
    """From grid units (column, row) to the scene."""
    return Vector(((gx - N / 2) * S, (N / 2 - gy) * S, z))


def turned(gx, gy, turns):
    for _ in range(turns):
        gx, gy = N - gy, gx
    return gx, gy


def mesh_object(name, bm, mat, loc=(0, 0, 0)):
    me = bpy.data.meshes.new(name)
    bm.to_mesh(me)
    bm.free()
    o = bpy.data.objects.new(name, me)
    o.location = loc
    me.materials.append(mat)
    scene.collection.objects.link(o)
    return o


def slab(name, loc, sx, sy, z0, z1, mat, bevel=0.03, round_corner=0.0, segments=3):
    bm = bmesh.new()
    bmesh.ops.create_cube(bm, size=1)
    for v in bm.verts:
        v.co = Vector((v.co.x * sx, v.co.y * sy, z0 if v.co.z < 0 else z1))
    if round_corner:
        edges = [e for e in bm.edges if abs(e.verts[0].co.z - e.verts[1].co.z) > 1e-6]
        bmesh.ops.bevel(bm, geom=edges, offset=round_corner, segments=8, profile=0.5, affect="EDGES")
    if bevel:
        top = [e for e in bm.edges if all(abs(v.co.z - z1) < 1e-6 for v in e.verts)]
        bmesh.ops.bevel(bm, geom=top, offset=bevel, segments=segments, profile=0.6, affect="EDGES")
    return mesh_object(name, bm, mat, loc)


def plate(points, z0, z1, mat, bevel=0.0):
    """A flat shape with some thickness, from its outline."""
    bm = bmesh.new()
    f = bm.faces.new([bm.verts.new((p[0], p[1], z1)) for p in points])
    f.normal_update()
    if f.normal.z < 0:
        f.normal_flip()
    r = bmesh.ops.extrude_face_region(bm, geom=[f])
    for v in [g for g in r["geom"] if isinstance(g, bmesh.types.BMVert)]:
        v.co.z = z0
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    if bevel:
        top = [e for e in bm.edges if all(abs(v.co.z - z1) < 1e-6 for v in e.verts)]
        bmesh.ops.bevel(bm, geom=top, offset=bevel, segments=2, affect="EDGES")
    return mesh_object("plate", bm, mat)


def wire(points, radius, mat, z, closed=True, smooth=False):
    c = bpy.data.curves.new("wire", "CURVE")
    c.dimensions = "3D"
    c.bevel_depth = radius
    c.bevel_resolution = 2
    if smooth:
        s = c.splines.new("NURBS")
        s.order_u = 4
        s.use_endpoint_u = not closed
    else:
        s = c.splines.new("POLY")
    s.points.add(len(points) - 1)
    for i, p in enumerate(points):
        s.points[i].co = (p[0], p[1], p[2] if len(p) > 2 else z, 1)
    s.use_cyclic_u = closed
    o = bpy.data.objects.new("wire", c)
    c.materials.append(mat)
    scene.collection.objects.link(o)
    return o


def star(cx, cy, r, inner, count=8, turn=0.0):
    return [(cx + math.cos(turn + i * math.pi / count) * (r if i % 2 == 0 else inner),
             cy + math.sin(turn + i * math.pi / count) * (r if i % 2 == 0 else inner)) for i in range(count * 2)]


def circle(cx, cy, r, count=40):
    return [(cx + math.cos(i * 2 * math.pi / count) * r, cy + math.sin(i * 2 * math.pi / count) * r) for i in range(count)]


def lathe(profile, mat, loc, scale=1.0, steps=56):
    bm = bmesh.new()
    rings = []
    for r, z in profile:
        rings.append([bm.verts.new((math.cos(i * 2 * math.pi / steps) * r * scale, math.sin(i * 2 * math.pi / steps) * r * scale, z * scale)) for i in range(steps)])
    for a, b in zip(rings, rings[1:]):
        for i in range(steps):
            f = bm.faces.new((a[i], a[(i + 1) % steps], b[(i + 1) % steps], b[i]))
            f.smooth = True
    bmesh.ops.remove_doubles(bm, verts=bm.verts, dist=1e-4)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return mesh_object("lathe", bm, mat, loc)


FONT = None
def sign(text, x, y, z, size, mat, turn=0.0, depth=0.02):
    global FONT
    c = bpy.data.curves.new("sign", "FONT")
    if FONT is None:
        FONT = bpy.data.fonts.load("/System/Library/Fonts/Supplemental/Arial Black.ttf")
    c.font = FONT
    c.body = text
    c.size = size
    c.extrude = depth
    c.bevel_depth = 0.006
    c.align_x = "CENTER"
    c.align_y = "CENTER"
    o = bpy.data.objects.new("sign", c)
    o.location = (x, y, z)
    o.rotation_euler = (0, 0, turn)
    c.materials.append(mat)
    scene.collection.objects.link(o)
    return o


# ---------------------------------------------------------------- the board
TOP = 0.10          # height of the squares


def tile(row, col, mat, high=TOP):
    p = at(col + 0.5, row + 0.5)
    return slab("tile", p, S * 0.93, S * 0.93, 0, high, mat, bevel=0.035 * S)


def square(row, col, kind, owner=None):
    p = at(col + 0.5, row + 0.5)
    x, y, z = p.x, p.y, TOP
    if kind == "normal":
        tile(row, col, PEARL)
        wire(star(x, y, 0.10 * S, 0.05 * S, 4), 0.006 * S, OLD_BRASS, z)
    elif kind == "home":
        tile(row, col, ENAMEL[owner])
        plate(star(x, y, 0.20 * S, 0.09 * S, 4), z, z + 0.012, IVORY)
        frame(x, y, 0.40 * S, 0.012 * S, z)
    elif kind == "start":
        tile(row, col, ENAMEL[owner])
        frame(x, y, 0.40 * S, 0.02 * S, z)
        sign("#", x, y, z, 0.70 * S, IVORY, depth=0.03)
    elif kind == "arrow":
        tile(row, col, BONE)
        frame(x, y, 0.40 * S, 0.012 * S, z)
        a = -ORDER.index(owner) * math.pi / 2
        pts = [(-0.30, 0.09), (0.02, 0.09), (0.02, 0.25), (0.32, 0), (0.02, -0.25), (0.02, -0.09), (-0.30, -0.09)]
        plate([(x + (u * math.cos(a) - v * math.sin(a)) * S, y + (u * math.sin(a) + v * math.cos(a)) * S) for u, v in pts], z, z + 0.03, ENAMEL[owner], 0.008)
    elif kind == "safe":
        tile(row, col, EBONY)
        plate(star(x, y, 0.40 * S, 0.27 * S, 8, math.pi / 8), z, z + 0.025, SATIN, 0.01)
        plate(star(x, y, 0.22 * S, 0.09 * S, 5, math.pi / 2), z + 0.02, z + 0.05, EBONY, 0.006)
    elif kind in LEVEL:
        tile(row, col, LEVELS[kind])
        frame(x, y, 0.40 * S, 0.016 * S, z)
        sign("?", x, y + 0.09 * S, z, 0.66 * S, IVORY, depth=0.03)
        dots = {"easy": 1, "medium": 2, "hard": 3}[kind]
        for i in range(dots):
            plate(circle(x + (i - (dots - 1) / 2) * 0.16 * S, y - 0.27 * S, 0.056 * S, 16), z, z + 0.03, IVORY, 0.006)
    elif kind == "surprise":
        tile(row, col, VIOLET)
        frame(x, y, 0.40 * S, 0.016 * S, z)
        k = S
        for (cx, cy, w, h) in ((-0.125, -0.10, 0.21, 0.24), (0.125, -0.10, 0.21, 0.24), (-0.135, 0.09, 0.24, 0.10), (0.135, 0.09, 0.24, 0.10)):
            slab("gift", (x + cx * k, y + cy * k, 0), w * k, h * k, z, z + 0.04, IVORY, 0.008)
        for side in (-1, 1):
            wire([(x + side * (0.01 + 0.13 * math.sin(t * math.pi)) * k, y + (0.16 + 0.13 * math.sin(t * math.pi * 2) * 0.35 + 0.12 * math.sin(t * math.pi)) * k) for t in [i / 12 for i in range(13)]], 0.026 * k, IVORY, z + 0.03, False)


def frame(x, y, r, wide, z):
    wire([(x - r, y - r), (x + r, y - r), (x + r, y + r), (x - r, y + r)], wide, BRASS, z)


def track():
    cells = set()
    for t in range(OFF):
        last = N - 1 - t
        for i in range(t, last + 1):
            cells |= {(t, i), (last, i), (i, t), (i, last)}
    for r in range(15):
        for c in range(15):
            arm_v = c in (6, 7, 8) and not 6 <= r <= 8
            arm_h = r in (6, 7, 8) and not 6 <= c <= 8
            if (arm_v or arm_h) and not (c == 7 and 1 <= r <= 13) and not (r == 7 and 1 <= c <= 13):
                cells.add((r + OFF, c + OFF))
    return cells


def cell_turn(r, c, k):
    for _ in range(k):
        r, c = c, N - 1 - r
    return r, c


def lobed(cx, cy, r):
    """The outline of an old Damascus medallion: four round lobes with points between them."""
    pts = []
    for i in range(160):
        a = i / 160 * 2 * math.pi
        k = abs(math.cos(2 * a))
        j = abs(math.sin(2 * a))
        rr = r * (0.80 + 0.20 * k ** 0.6 + 0.10 * j ** 8)
        pts.append((cx + math.cos(a) * rr, cy + math.sin(a) * rr))
    return pts


def vine(x0, y0, angle, size, flip, z, depth=0):
    """A curling arabesque branch with leaves."""
    pts = []
    for i in range(26):
        t = i / 25
        a = angle + flip * t * t * 5.2
        step = size * (1 - t * 0.72) / 13
        if i == 0:
            x, y = x0, y0
        else:
            x, y = pts[-1][0] + math.cos(a) * step, pts[-1][1] + math.sin(a) * step
        pts.append((x, y))
        if i in (7, 12, 17, 22):
            la = a - flip * 1.0
            l = size * 0.13 * (1.15 - t * 0.5)
            q = [(x, y), (x + math.cos(la - 0.45) * l * 0.6, y + math.sin(la - 0.45) * l * 0.6), (x + math.cos(la) * l, y + math.sin(la) * l),
                 (x + math.cos(la + 0.45) * l * 0.6, y + math.sin(la + 0.45) * l * 0.6)]
            plate(q, z - 0.004, z + 0.014, BRASS)
    wire(pts, 0.017 * S, BRASS, z, False, True)
    if depth:
        vine(*pts[6], angle + flip * 0.2 - flip * 1.1, size * 0.62, -flip, z, depth - 1)


SLOTS = ((1.9, 1.9), (4.1, 1.9), (1.9, 4.1), (4.1, 4.1))


def castle(k):
    c = ORDER[k]
    gx, gy = turned(OFF + 3, OFF + 3, k)
    p = at(gx, gy)
    z = 0.16
    slab("castle", p, 5.86 * S, 5.86 * S, 0, z, ENAMEL[c], 0.05, 0.12 * S)
    for half, wide in ((2.78, 0.035), (2.62, 0.014)):
        h = half * S
        wire([(p.x - h, p.y - h), (p.x + h, p.y - h), (p.x + h, p.y + h), (p.x - h, p.y + h)], wide * S, BRASS, z)
    r = 2.42 * S
    out = lobed(p.x, p.y, r)
    wire(out, 0.035 * S, BRASS, z)
    wire([(p.x + (x - p.x) * 0.94, p.y + (y - p.y) * 0.94) for x, y in out], 0.013 * S, BRASS, z)
    # fine hatching between the frame and the medallion, like engraved metal
    for i in range(4):
        a = math.pi / 4 + i * math.pi / 2
        cx, cy = p.x + math.cos(a) * 3.62 * S, p.y + math.sin(a) * 3.62 * S
        for q in range(5):
            rr = (0.38 + q * 0.13) * S
            wire([(cx + math.cos(a + math.pi + t * 0.77) * rr, cy + math.sin(a + math.pi + t * 0.77) * rr) for t in [j / 8 - 1 for j in range(17)]], 0.010 * S, BRASS, z, False)
    for i in range(16):
        a = (i + 0.5) * math.pi / 8
        x, y = p.x + math.cos(a) * 1.0 * S, p.y + math.sin(a) * 1.0 * S
        plate(star(x, y, 0.075 * S, 0.03 * S, 4, a), z - 0.004, z + 0.012, BRASS)
    wire(circle(p.x, p.y, 0.80 * S), 0.012 * S, BRASS, z)
    # branches in the corners and round the middle
    for i in range(4):
        a = math.pi / 4 + i * math.pi / 2
        x, y = p.x + math.cos(a) * 3.10 * S, p.y + math.sin(a) * 3.10 * S
        vine(x, y, a + math.pi - 0.62, 1.15 * S, 1, z)
        vine(x, y, a + math.pi + 0.62, 1.15 * S, -1, z)
        b = i * math.pi / 2
        x, y = p.x + math.cos(b) * 0.55 * S, p.y + math.sin(b) * 0.55 * S
        vine(x, y, b - 0.12, 1.75 * S, 1, z, 1)
        vine(x, y, b + 0.12, 1.75 * S, -1, z, 1)
    plate(star(p.x, p.y, 0.50 * S, 0.34 * S, 8), z - 0.01, z + 0.03, BRASS, 0.01)
    plate(star(p.x, p.y, 0.33 * S, 0.17 * S, 8), z + 0.02, z + 0.045, PEARL)
    for sx, sy in SLOTS:
        q = at(*turned(OFF + sx, OFF + sy, k))
        plate(circle(q.x, q.y, 0.56 * S), z - 0.02, z + 0.022, BRASS, 0.012)
        plate(circle(q.x, q.y, 0.47 * S), z, z + 0.026, EBONY)
        wire(star(q.x, q.y, 0.40 * S, 0.29 * S, 8), 0.012 * S, BRASS, z + 0.028)


def center():
    m = at(N / 2, N / 2)
    slab("center", m, 2.96 * S, 2.96 * S, 0, 0.11, OLD_BRASS, 0.03)
    for k in range(4):
        a, b = at(*turned(OFF + 6.08, OFF + 6.2, k)), at(*turned(OFF + 6.08, OFF + 8.8, k))
        t = at(*turned(OFF + 7.38, OFF + 7.5, k))
        plate([(a.x, a.y), (b.x, b.y), (t.x, t.y)], 0.10, 0.15, ENAMEL[ORDER[k]], 0.012)
        wire([(a.x, a.y), (b.x, b.y), (t.x, t.y)], 0.022 * S, BRASS, 0.15)
    plate(star(m.x, m.y, 0.52 * S, 0.40 * S, 8), 0.11, 0.20, SATIN, 0.02)
    plate(star(m.x, m.y, 0.38 * S, 0.27 * S, 8, math.pi / 8), 0.19, 0.225, EBONY, 0.008)
    plate(star(m.x, m.y, 0.25 * S, 0.12 * S, 8), 0.21, 0.255, IVORY, 0.01)


def border():
    """The wooden frame with khatam inlay: small diamonds and triangles of pearl, bone and brass."""
    half = 7.5
    wide = 1.25
    slab("box", (0, 0, 0), (half + wide) * 2, (half + wide) * 2, -1.0, 0.02, WOOD, 0.08, 0.25)
    for side in range(4):
        a = side * math.pi / 2
        def put(u, v):
            return (u * math.cos(a) - v * math.sin(a), u * math.sin(a) + v * math.cos(a))
        mid = half + wide / 2
        # raised outer rim and thin rails
        for v, w, h, mat in ((half + wide - 0.10, 0.2, 0.20, WOOD), (half + 0.05, 0.10, 0.14, BRASS), (half + 0.22, 0.05, 0.055, BRASS), (half + wide - 0.26, 0.05, 0.055, BRASS)):
            L = v + w / 2
            plate([put(-L, v - w / 2), put(L, v - w / 2), put(L, v + w / 2), put(-L, v + w / 2)], 0, h, mat, 0.012)
        count = 34
        step = (half + 0.18) * 2 / count
        for i in range(count):
            u = -(half + 0.18) + (i + 0.5) * step
            hu, hv = step * 0.46, 0.27
            mat = PEARL if i % 2 == 0 else BONE
            plate([put(u - hu, mid), put(u, mid - hv), put(u + hu, mid), put(u, mid + hv)], 0.015, 0.045, mat)
            plate([put(u - hu * .42, mid), put(u, mid - hv * .42), put(u + hu * .42, mid), put(u, mid + hv * .42)], 0.04, 0.052, EBONY if i % 2 == 0 else ENAMEL["red" if i % 4 == 1 else "green"])
            for s in (-1, 1):
                e = u + step / 2
                plate([put(e - hu * .62, mid + s * hv * 1.02), put(e + hu * .62, mid + s * hv * 1.02), put(e, mid + s * hv * 0.30)], 0.015, 0.042, BRASS if i % 2 else PEARL)
        x, y = put(half + wide / 2, half + wide / 2)
        plate(star(x, y, 0.36, 0.25, 8), 0.015, 0.06, BRASS, 0.01)
        plate(star(x, y, 0.25, 0.12, 8), 0.055, 0.075, PEARL)


def board(kind):
    border()
    slab("bed", (0, 0, 0), 15.0, 15.0, -0.2, 0.035, OLD_BRASS, 0)
    fixed = {}
    for k in range(4):
        fixed[cell_turn(6, 1, k) if N == 15 else cell_turn(0, 0, k)] = ("start", ORDER[k])
        rings = OFF + 1
        for t in range(rings):
            fixed[cell_turn(OFF + 7 - (rings - 1 - t), t, k)] = ("arrow", ORDER[k])
        for h in range(1, 6):
            square(*cell_turn(OFF + 7, OFF + h, k), "home", ORDER[k])
        castle(k)
    for (r, c) in track():
        if (r, c) in fixed:
            square(r, c, *fixed[(r, c)])
        else:
            square(r, c, kind)
    center()


# ---------------------------------------------------------------- the courtyard
def recolor(m, a, b, rough=None):
    """Other colors for a material made with noise_color."""
    for n in m.node_tree.nodes:
        if n.type == "VALTORGB":
            n.color_ramp.elements[0].color = (*a, 1)
            n.color_ramp.elements[1].color = (*b, 1)
    if rough is not None:
        m.node_tree.nodes["Principled BSDF"].inputs["Roughness"].default_value = rough


def dress():
    """The materials of the other two boards."""
    if LOOK == "sunset":        # olive wood, warm limestone squares, old copper
        recolor(WOOD, (0.075, 0.030, 0.010), (0.24, 0.115, 0.042), 0.45)
        recolor(PEARL, (0.42, 0.29, 0.17), (0.74, 0.58, 0.39), 0.55)
        recolor(BONE, (0.20, 0.07, 0.03), (0.42, 0.17, 0.07))
        recolor(BRASS, (0.42, 0.13, 0.045), (0.86, 0.38, 0.15))
        recolor(OLD_BRASS, (0.10, 0.035, 0.015), (0.34, 0.13, 0.05))
    if LOOK == "coffeehouse":   # black walnut, dark green stone and silver
        recolor(WOOD, (0.006, 0.004, 0.004), (0.028, 0.014, 0.010), 0.25)
        recolor(PEARL, (0.50, 0.46, 0.38), (0.86, 0.82, 0.72), 0.16)
        recolor(BONE, (0.02, 0.09, 0.075), (0.06, 0.20, 0.16))
        recolor(BRASS, (0.45, 0.42, 0.38), (0.86, 0.80, 0.70))
        recolor(OLD_BRASS, (0.10, 0.095, 0.085), (0.30, 0.27, 0.23))


def painted_table():
    """Only catches the shadow of the board; the table itself is painted."""
    t = slab("catcher", (3, -3, 0), 44, 27, -1.8, -1.0, TABLE, 0)
    t.is_shadow_catcher = True
    t.visible_glossy = False


def other_lights():
    sun = LOOK == "sunset"
    light("AREA", (-19, 10, 11), 4200 if sun else 2300, (1, 0.46, 0.18) if sun else (1, 0.66, 0.36), 1.6, (0, 0, 0))
    light("AREA", (15, 13, 9), 900 if sun else 1500, (1, 0.34, 0.20) if sun else (1, 0.62, 0.32), 2.0, (1, 0, 0))
    light("AREA", (-3, 26, 13), 700, (1, 0.45, 0.35) if sun else (1, 0.72, 0.45), 5, (0, 2, 0))
    light("AREA", (4, -22, 10), 700 if sun else 420, (0.55, 0.50, 0.95) if sun else (0.75, 0.70, 0.60), 9, (0, 0, 0))
    w = bpy.data.worlds.new("sky")
    w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.30, 0.12, 0.09, 1) if sun else (0.10, 0.07, 0.04, 1)
    w.node_tree.nodes["Background"].inputs[1].default_value = 0.55
    scene.world = w


def light(kind, loc, power, color, size=1.0, target=None):
    d = bpy.data.lights.new("light", kind)
    d.energy = power
    d.color = color
    if kind == "AREA":
        d.size = size
    elif kind != "SUN":
        d.shadow_soft_size = size
    o = bpy.data.objects.new("light", d)
    o.location = loc
    if target is not None:
        o.rotation_euler = (Vector(target) - Vector(loc)).to_track_quat("-Z", "Y").to_euler()
    scene.collection.objects.link(o)
    return o


def lantern(x, y, z, k, power=900, colors=None):
    colors = colors or [(1, 0.10, 0.02), (1, 0.42, 0.05), (0.05, 0.22, 1), (1, 0.62, 0.18)]
    lathe([(0, 0), (1.15, 0), (1.2, 0.12), (1.0, 0.25), (0.75, 0.38), (0.95, 0.55), (1.0, 0.62), (0, 0.62)], BRASS, (x, y, z), k)
    lathe([(0, 3.3), (1.02, 3.3), (1.08, 3.42), (0.92, 3.6), (0.70, 4.05), (0.34, 4.5), (0.14, 4.75), (0.2, 4.9), (0.12, 5.05), (0.05, 5.5), (0, 5.55)], BRASS, (x, y, z), k)
    sides = 8
    for i in range(sides):
        a, b = i * 2 * math.pi / sides, (i + 1) * 2 * math.pi / sides
        def side(t, h, r=None):
            r = r or 0.86 + 0.24 * math.sin(h * math.pi)
            ax, ay, bx, by = math.cos(a) * r, math.sin(a) * r, math.cos(b) * r, math.sin(b) * r
            return (x + (ax + (bx - ax) * t) * k, y + (ay + (by - ay) * t) * k, z + (0.62 + 2.7 * h) * k)
        wire([side(0, j / 10) for j in range(11)], 0.045 * k, BRASS, 0, False)
        for row in range(5):
            h0, h1 = row / 5, (row + 1) / 5
            bm = bmesh.new()
            quad = [side(0, h0), side(1, h0), side(1, h1), side(0, h1)]
            f = bm.faces.new([bm.verts.new((Vector(q) - Vector((x, y, z))) * 0.985) for q in quad])
            mesh_object("glass", bm, GLASS[(i + row * 3) % len(GLASS)] if colors else GLASS[0], (x, y, z))
            hm = (h0 + h1) / 2
            wire([side(0.5, h0), side(1, hm), side(0.5, h1), side(0, hm)], 0.022 * k, BRASS, 0)
            wire([side(0, h1), side(1, h1)], 0.02 * k, BRASS, 0, False)
    light("POINT", (x, y, z + 2 * k), power, (1, 0.52, 0.2), 0.9 * k)


GLASS = [glass("g" + str(i), c, p) for i, (c, p) in enumerate((((1, 0.01, 0.004), 0.75), ((1, 0.17, 0.004), 1.3), ((0.004, 0.04, 1), 0.8), ((1, 0.33, 0.02), 1.9), ((0.002, 0.36, 0.06), 0.45)))]
WARM = glass("warm", (1, 0.21, 0.02), 1.0)


def arch_wall(y, z0, count, wide, high):
    """The striped wall of the courtyard with lit arches."""
    for i in range(count + 1):
        x = (i - count / 2) * wide
        for r in range(14):
            h = high * 0.62 / 14
            slab("ablaq", (x, y, 0), wide * 0.34, 1.6, z0 + r * h, z0 + (r + 1) * h - 0.04, STONE if r % 2 else DARK_STONE, 0.03)
    for i in range(count):
        x = (i + 0.5 - count / 2) * wide
        r0 = wide * 0.33
        base = z0 + high * 0.55
        for j in range(15):
            a, b = math.pi * j / 15, math.pi * (j + 1) / 15 - 0.02
            quad = [(x + math.cos(t) * r * 1.0, y, base + math.sin(t) * r * 1.25) for t, r in ((a, r0), (b, r0), (b, r0 * 1.5), (a, r0 * 1.5))]
            bm = bmesh.new()
            f = bm.faces.new([bm.verts.new(q) for q in quad])
            e = bmesh.ops.extrude_face_region(bm, geom=[f])
            for v in [g for g in e["geom"] if isinstance(g, bmesh.types.BMVert)]:
                v.co.y -= 1.0
            bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
            mesh_object("voussoir", bm, STONE if j % 2 else DARK_STONE)
        slab("lit", (x, y + 2.2, 0), wide * 0.7, 0.1, z0, z0 + high * 0.95, WARM if i % 2 == 0 else TABLE, 0)
        # lattice in front of the light
        for q in range(9):
            u = x - r0 + q * r0 / 4
            wire([(u, y + 1.6, z0), (u, y + 1.6, z0 + high)], 0.07, EBONY, 0, False)
        for q in range(12):
            wire([(x - r0, y + 1.6, z0 + q * high / 12), (x + r0, y + 1.6, z0 + q * high / 12)], 0.07, EBONY, 0, False)
    slab("top wall", (0, y + 0.6, 0), wide * (count + 1), 1.0, z0 + high * 0.92, z0 + high * 1.6, STONE, 0)


TEA = material("tea", (0.30, 0.045, 0.006), rough=0.08, coat=1.0)
TEA_GLASS = material("tea glass", (0.9, 0.85, 0.8), rough=0.03, Transmission_Weight=1.0)
LEAF = material("leaf", (0.012, 0.055, 0.014), rough=0.45, coat=0.2)
PETAL = material("petal", (0.85, 0.80, 0.68), rough=0.5, Subsurface_Weight=0.3)


def jasmine(x, y, z, k, seed):
    rnd = random.Random(seed)
    lathe([(0, 0), (0.55, 0), (0.62, 0.08), (0.42, 0.22), (0.62, 0.55), (0.86, 1.05), (0.80, 1.5), (0.46, 1.95), (0.38, 2.25), (0.56, 2.45), (0.52, 2.5), (0, 2.3)], BRASS, (x, y, z), k)
    bm_leaf, bm_petal = bmesh.new(), bmesh.new()
    for i in range(150):
        a = rnd.random() * 2 * math.pi
        h = rnd.random()
        r = (0.35 + 1.5 * math.sin(math.pi * min(1, h * 0.85 + 0.1))) * rnd.random() ** 0.4
        c = Vector((math.cos(a) * r, math.sin(a) * r, 2.5 + h * 2.1)) * k
        d = Vector((rnd.uniform(-1, 1), rnd.uniform(-1, 1), rnd.uniform(-0.2, 1))).normalized()
        s = d.cross(Vector((0.3, 0.2, 1))).normalized()
        if i % 3:
            l = 0.42 * k
            bm_leaf.faces.new([bm_leaf.verts.new(c + v) for v in (Vector(), d * l * .5 + s * l * .26, d * l, d * l * .5 - s * l * .26)])
        else:
            u = d.cross(s)
            for q in range(5):
                b = q * 2 * math.pi / 5
                e = s * math.cos(b) + u * math.sin(b)
                e2 = s * math.cos(b + .5) + u * math.sin(b + .5)
                e3 = s * math.cos(b - .5) + u * math.sin(b - .5)
                l = 0.21 * k
                bm_petal.faces.new([bm_petal.verts.new(c + v) for v in (Vector(), e3 * l * .7, e * l, e2 * l * .7)])
    mesh_object("leaves", bm_leaf, LEAF, (x, y, z))
    mesh_object("petals", bm_petal, PETAL, (x, y, z))


def courtyard():
    slab("table", (3, -3, 0), 44, 27, -1.8, -1.0, TABLE, 0.1)
    floor = -9
    slab("floor", (0, 20, 0), 120, 60, floor - 1, floor, STONE, 0)
    arch_wall(21, floor, 9, 7.6, 15)
    for i in range(9):
        x = (i + 0.5 - 4.5) * 7.6
        light("POINT", (x, 18.6, floor + 6.5), 1500 if i % 2 == 0 else 500, (1, 0.42, 0.12), 0.6)
    for x, z in ((-19, 0.6), (-7.6, -0.4), (3.8, 0.8), (15.2, -0.2), (22.8, 0.8)):
        lantern(x, 16.6, z - 4.4, 0.85, 500)
    lantern(-12.2, 6.4, -1.0, 1.0, 380)
    lantern(13.0, 5.6, -1.0, 1.1, 380)
    lantern(16.4, 2.6, -1.0, 0.74, 200)
    jasmine(17.6, 7.2, -1.0, 1.25, 3)
    jasmine(-14.4, 9.2, -1.0, 1.15, 5)
    # tea on the table, one glass for the players on the right
    for x, y in ((12.6, -1.6), (15.4, -4.6)):
        lathe([(0, 0), (1.0, 0.02), (1.25, 0.16), (1.2, 0.2), (0.4, 0.1), (0, 0.1)], BRASS, (x, y, -1.0), 1.0)
        lathe([(0, 0.12), (0.42, 0.12), (0.52, 0.5), (0.40, 0.95), (0.52, 1.5), (0.49, 1.5), (0.37, 0.95), (0.40, 0.9)], TEA_GLASS, (x, y, -1.0), 1.0)
        lathe([(0, 0.16), (0.39, 0.16), (0.48, 0.5), (0.37, 0.95), (0.46, 1.28), (0, 1.28)], TEA, (x, y, -1.0), 1.0)


def lights():
    light("AREA", (-17, 9, 12), 2300, (1, 0.60, 0.28), 2.2, (0, 0, 0))
    light("AREA", (15, 13, 9), 1300, (1, 0.50, 0.20), 2.0, (1, 0, 0))
    light("AREA", (-3, 26, 13), 420, (0.42, 0.56, 1.0), 4, (0, 2, 0))
    light("AREA", (4, -22, 8), 160, (0.40, 0.55, 1.0), 8, (0, 0, 0))
    w = bpy.data.worlds.new("night")
    w.use_nodes = True
    w.node_tree.nodes["Background"].inputs[0].default_value = (0.012, 0.022, 0.055, 1)
    w.node_tree.nodes["Background"].inputs[1].default_value = 0.6
    scene.world = w


def camera():
    d = bpy.data.cameras.new("cam")
    d.lens = 44
    d.sensor_width = 36
    o = bpy.data.objects.new("cam", d)
    tilt = math.radians(39)
    far = 33.5
    o.location = (0, -math.cos(tilt) * far, math.sin(tilt) * far)
    o.rotation_euler = (math.pi / 2 - tilt, 0, 0)
    d.shift_x = 0.135       # the board stands left of the middle, the side panel is on the right
    d.shift_y = 0.055
    d.dof.use_dof = True
    d.dof.focus_distance = far - 0.5
    d.dof.aperture_fstop = 0.8
    scene.collection.objects.link(o)
    scene.camera = o
    return o


def render(path, transparent=False, fmt="PNG"):
    r = scene.render
    r.engine = "CYCLES"
    prefs = bpy.context.preferences.addons["cycles"].preferences
    prefs.compute_device_type = "METAL"
    prefs.get_devices()
    for dev in prefs.devices:
        dev.use = dev.type == "METAL"
    scene.cycles.device = "GPU"
    scene.cycles.samples = SAMPLES
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 6
    scene.cycles.sample_clamp_indirect = 6
    r.resolution_x, r.resolution_y, r.resolution_percentage = W, H, PERCENT
    r.film_transparent = transparent
    r.image_settings.file_format = fmt
    if fmt == "PNG":
        r.image_settings.color_mode = "RGBA" if transparent else "RGB"
    scene.view_settings.view_transform = "AgX"
    scene.view_settings.look = "AgX - High Contrast"
    scene.view_settings.exposure = 0.75
    r.filepath = path
    bpy.ops.render.render(write_still=True)


def ink(path):
    """The black outlines of the board, like a drawn picture. Multiplied over the render afterwards."""
    s = scene.display.shading
    scene.render.engine = "BLENDER_WORKBENCH"
    s.light = "FLAT"
    s.color_type = "SINGLE"
    s.single_color = (1, 1, 1)
    s.show_object_outline = True
    s.object_outline_color = (0, 0, 0)
    s.show_cavity = False
    scene.display.render_aa = "16"
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.look = "None"
    scene.view_settings.exposure = 0
    scene.render.film_transparent = True
    scene.render.image_settings.color_mode = "RGBA"
    scene.camera.data.dof.use_dof = False
    scene.render.filepath = path
    bpy.ops.render.render(write_still=True)


def corners(cam):
    """Where the four corners of the squares are in the picture, from 0 to 1."""
    bpy.context.view_layer.update()
    out = []
    for gx, gy in ((0, 0), (N, 0), (N, N), (0, N)):
        v = world_to_camera_view(scene, cam, at(gx, gy, TOP))
        out += [v.x, 1 - v.y]
    return out


def pawn(color, loc, k):
    """A piece like a small minaret: dark cut glass held by engraved brass, with a pointed dome."""
    m = JEWEL[color]
    x, y, z = loc
    parts = []

    def brass(profile, steps=56, mat=None):
        parts.append(lathe(profile, mat or POLISHED, loc, k, steps))

    def cut(profile, steps):
        o = lathe(profile, m, loc, k, steps)
        for f in o.data.polygons:
            f.use_smooth = False
        parts.append(o)

    brass([(0, 0), (0.37, 0), (0.39, 0.02), (0.39, 0.07), (0.35, 0.10), (0.33, 0.115), (0.35, 0.13), (0.35, 0.17), (0.30, 0.20), (0.27, 0.215), (0.28, 0.24), (0.26, 0.28), (0, 0.28)])
    cut([(0, 0.26), (0.255, 0.27), (0.27, 0.36), (0.235, 0.50), (0.175, 0.74), (0.135, 0.98), (0.12, 1.14), (0, 1.14)], 8)
    for h, r in ((0.52, 0.232), (0.98, 0.140)):
        brass([(r - 0.02, h - 0.035), (r + 0.012, h - 0.03), (r + 0.025, h), (r + 0.012, h + 0.03), (r - 0.02, h + 0.035)])
    brass([(0, 1.12), (0.13, 1.12), (0.15, 1.15), (0.205, 1.19), (0.215, 1.21), (0.215, 1.235), (0.17, 1.25), (0.135, 1.28), (0, 1.28)])
    cut([(0, 1.26), (0.125, 1.27), (0.175, 1.35), (0.170, 1.43), (0.12, 1.54), (0.05, 1.66), (0, 1.70)], 8)
    brass([(0, 1.63), (0.062, 1.635), (0.045, 1.69), (0.022, 1.72), (0.045, 1.755), (0.042, 1.79), (0.014, 1.82), (0.008, 1.96), (0, 1.98)])
    for i in range(8):          # brass edges on the corners of the glass
        a = i * math.pi / 4
        for line in ((0.272, 0.36, 0.257, 0.27), (0.272, 0.36, 0.137, 0.98), (0.137, 0.98, 0.121, 1.14), (0.177, 1.35, 0.126, 1.27), (0.177, 1.35, 0.122, 1.54), (0.122, 1.54, 0.052, 1.66)):
            r0, h0, r1, h1 = line
            parts.append(wire([(x + math.cos(a) * r0 * k, y + math.sin(a) * r0 * k, z + h0 * k), (x + math.cos(a) * r1 * k, y + math.sin(a) * r1 * k, z + h1 * k)], 0.0085 * k, POLISHED, 0, False))
        # small points standing on the balcony, and beads round the foot
        parts.append(lathe([(0, 0), (0.020, 0.01), (0.022, 0.03), (0.010, 0.075), (0, 0.09)], POLISHED, (x + math.cos(a) * 0.195 * k, y + math.sin(a) * 0.195 * k, z + 1.23 * k), k, 10))
        b = a + math.pi / 8
        # a drop of brass on every side of the glass
        nr, nh = 0.228 * math.cos(math.pi / 8), 0.62
        q = [(-0.0, 0.10), (0.032, 0.0), (0, -0.05), (-0.032, 0.0)]
        parts.append(wire([(x + (math.cos(b) * (nr - (h * 0.25)) - math.sin(b) * u) * k, y + (math.sin(b) * (nr - (h * 0.25)) + math.cos(b) * u) * k, z + (nh + h) * k) for u, h in q], 0.007 * k, POLISHED, 0))
    for i in range(24):
        a = i * math.pi / 12
        parts.append(lathe([(0, 0), (0.016, 0.005), (0.020, 0.02), (0.012, 0.035), (0, 0.038)], POLISHED, (x + math.cos(a) * 0.372 * k, y + math.sin(a) * 0.372 * k, z + 0.062 * k), k, 8))
    return parts


POLISHED = noise_color(material("polished", (0, 0, 0), metal=1, rough=0.17), (0.72, 0.42, 0.13), (1.0, 0.74, 0.32), 9, bump=0.03)


PIPS = {1: [(0, 0)], 2: [(-1, -1), (1, 1)], 3: [(-1, -1), (0, 0), (1, 1)], 4: [(-1, -1), (1, -1), (-1, 1), (1, 1)],
        5: [(-1, -1), (1, -1), (0, 0), (-1, 1), (1, 1)], 6: [(-1, -1), (1, -1), (-1, 0), (1, 0), (-1, 1), (1, 1)]}


def die(up, loc, size, numbers=False, blank=False, faces=6):
    """A die with this number on top. The numbered one is the multiplier die: Boost has 1 to 3, UltraBoost 1 to 6."""
    from mathutils import Matrix
    root = bpy.data.objects.new("die", None)
    scene.collection.objects.link(root)
    body = slab("die", (0, 0, 0), size, size, -size / 2, size / 2, DICE_VIOLET if numbers else SATIN, 0)
    bev = body.modifiers.new("b", "BEVEL")
    bev.width, bev.segments = size * 0.10, 5
    right = 3 if up in (2, 5) else 2
    front = 4 if up in (1, 6) else 6
    if up in (3, 4):
        right, front = 2, 6
    sides = (((0, 0, 1), up), ((0, 0, -1), 7 - up), ((1, 0, 0), right), ((-1, 0, 0), 7 - right), ((0, -1, 0), front), ((0, 1, 0), 7 - front))
    parts = [body]
    for n, number in sides:
        n = Vector(n)
        u = Vector((1, 0, 0)) if abs(n.x) < 0.5 else Vector((0, 1, 0)) * n.x
        v = n.cross(u)
        m = Matrix((u, v, n)).transposed().to_4x4()
        m.translation = n * (size / 2 + 0.002)
        h = size * 0.37
        fr = wire([(-h, -h), (h, -h), (h, h), (-h, h)], size * 0.010, POLISHED if numbers else EBONY, 0)
        items = [fr]
        if numbers or blank:
            t = sign("?" if blank else str((number - 1) % faces + 1), 0, 0, 0, size * 0.62, IVORY if numbers else EBONY, depth=size * 0.012)
            items.append(t)
        else:
            for px_, py_ in PIPS[number]:
                items.append(plate(circle(px_ * size * 0.215, py_ * size * 0.215, size * 0.085, 24), 0, size * 0.014, EBONY, size * 0.006))
        for o in items:
            o.matrix_world = m @ o.matrix_world
        parts += items
    for o in parts:
        o.parent = root
    root.location = loc
    return root, parts


def sprite(name, parts, middle, box):
    """Renders only these parts, with the board still there for its light and reflections. box: size in scene units."""
    global PERCENT
    bpy.context.view_layer.update()
    kept = set(parts)
    for o in bpy.data.objects:
        if o not in kept and o.type in ("MESH", "CURVE", "FONT"):
            o.visible_camera = False
    cam = scene.camera
    cam.data.dof.use_dof = False
    c = world_to_camera_view(scene, cam, Vector(middle))
    one = world_to_camera_view(scene, cam, Vector(middle) + cam.matrix_world.to_quaternion() @ Vector((1, 0, 0))).x - c.x
    hw, hh = box * one / 2, box * one / 2 * W / H
    rr = scene.render
    rr.use_border, rr.use_crop_to_border = True, True
    rr.border_min_x, rr.border_max_x, rr.border_min_y, rr.border_max_y = c.x - hw, c.x + hw, c.y - hh, c.y + hh
    render(os.path.join(OUT, name + ".png"), True)
    hidden = [o for o in bpy.data.objects if o not in kept and not o.hide_render and o.type in ("MESH", "CURVE", "FONT")]
    for o in hidden:
        o.hide_render = True
    ink(os.path.join(OUT, name + "-ink.png"))
    for o in hidden:
        o.hide_render = False


SATIN = noise_color(material("satin brass", (0, 0, 0), metal=0.55, rough=0.42, coat=0.25), (0.52, 0.28, 0.07), (0.80, 0.50, 0.16), 5, bump=0.10)
DICE_VIOLET = material("dice violet", (0.085, 0.012, 0.27), rough=0.38, coat=0.25)
JEWEL = {}
for name_, c_ in (("red", (0.42, 0.001, 0.004)), ("green", (0.001, 0.20, 0.055)), ("yellow", (0.86, 0.36, 0.003)), ("blue", (0.002, 0.035, 0.52)), ("violet", (0.10, 0.012, 0.36))):
    JEWEL[name_] = material("jewel " + name_, c_, rough=0.10, coat=1.0, Emission_Color=(*c_, 1), Emission_Strength=0.10)


def studio():
    """Extra lights for the small things: long bright strips to mirror in the brass, and a cold rim."""
    light("AREA", (-7, -5, 9), 420, (1, 0.78, 0.50), 2.5, (0, 0, 1))
    light("AREA", (5.5, -8, 4), 150, (1, 0.70, 0.42), 1.6, (0, 0, 1))
    light("AREA", (6, 7, 6), 520, (0.35, 0.55, 1.0), 2.5, (0, 0, 1))
    light("AREA", (-6, 8, 4), 380, (1, 0.55, 0.22), 2.0, (0, 0, 1))
    light("AREA", (0, -4, 14), 260, (1, 0.86, 0.66), 1.4, (0, 0, 1))


def small_things():
    """The pieces and the dice, seen by the same camera from the middle of the board."""
    board("normal")
    courtyard()
    lights()
    studio()
    camera()
    spot = (0, 0, 0.35)
    only = sys.argv[-1] if sys.argv[-1] in ("piece", "die") else ""
    if only != "die":
        for c in ORDER:
            parts = pawn(c, spot, 1.0)
            sprite("piece-" + c, parts, (0, 0, spot[2] + 0.92), 2.5)
            for o in parts:
                bpy.data.objects.remove(o)
    if only != "piece":
        for kind in ("die", "mult", "boost"):
            for up in range(1, 4) if kind == "boost" else range(0, 7):
                root, parts = die(up or 6, (0, 0, 1.3), 1.5, kind != "die", up == 0, 3 if kind == "boost" else 6)
                root.rotation_euler = (0, 0, math.radians(-28))
                sprite("%s-%d" % (kind, up), parts, (0, 0, 1.3), 3.1)
                if up == 6:
                    for f in range(FRAMES):
                        t = f / FRAMES * 2 * math.pi
                        root.rotation_euler = (t + 0.5, t * 2 + 0.3, math.radians(-28) + t)
                        sprite("%s-roll-%02d" % (kind, f), parts, (0, 0, 1.3), 3.1)
                for o in parts + [root]:
                    bpy.data.objects.remove(o)


FRAMES = 20

if __name__ == "__main__" and WHAT == "small":
    small_things()
elif __name__ == "__main__" and LOOK != "courtyard":
    dress()
    board(WHAT)
    drawn = set(bpy.data.objects)
    painted_table()
    other_lights()
    camera()
    render(os.path.join(OUT, "%s-%d-%s.png" % (LOOK, N, WHAT)), True)
    for o in bpy.data.objects:
        if o not in drawn and o.type != "CAMERA":
            o.hide_render = True
    ink(os.path.join(OUT, "ink-%s-%d-%s.png" % (LOOK, N, WHAT)))
elif __name__ == "__main__":
    board(WHAT)
    drawn = set(bpy.data.objects)
    courtyard()
    lights()
    cam = camera()
    print("CORNERS", N, " ".join("%.6f" % v for v in corners(cam)))
    render(os.path.join(OUT, "board-%d-%s.png" % (N, WHAT)))
    for o in bpy.data.objects:
        if o not in drawn and o.type != "CAMERA":
            o.hide_render = True
    ink(os.path.join(OUT, "ink-%d-%s.png" % (N, WHAT)))
