"""The hit of a capture, seen from close to the board: blender -b -P smash.py -- OUT WHAT 15 PERCENT SAMPLES
WHAT: back (the empty board), hit-COLOR (the piece that strikes), whole-COLOR, or break-COLOR (the pictures of a piece that breaks)."""
import os
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
source = open(os.path.join(HERE, "scene.py")).read().split('if __name__ == "__main__" and WHAT')[0]
exec(compile(source, "scene.py", "exec"))
from mathutils import Matrix, Euler       # noqa: E402

W, H = 1920, 620
scene.render.resolution_x, scene.render.resolution_y = W, H
SPOT = Vector((0.9, -4.55, TOP))
SIZE = 1.12
BREAK = 14


def close_camera():
    d = bpy.data.cameras.new("close")
    d.lens, d.sensor_width = 35, 36
    o = bpy.data.objects.new("close", d)
    o.location = SPOT + Vector((-0.9, -8.2, 2.7))
    look = SPOT + Vector((-0.75, 0, 1.05)) - o.location
    o.rotation_euler = look.to_track_quat("-Z", "Y").to_euler()
    d.dof.use_dof = True
    d.dof.focus_distance = look.length
    d.dof.aperture_fstop = 0.35
    scene.collection.objects.link(o)
    scene.camera = o


def close_lights():
    """Dark, with a warm lantern on the left and a cold edge of light from behind."""
    for o in list(bpy.data.objects):
        if o.type == "LIGHT":
            o.data.energy *= 0.10
    x, y, z = SPOT
    light("AREA", (x - 4.5, y - 3.5, 3.6), 85, (1, 0.62, 0.30), 0.9, SPOT)
    light("AREA", (x + 4.5, y + 1.0, 3.0), 70, (1, 0.52, 0.20), 0.8, SPOT)
    light("AREA", (x + 1, y + 5, 4), 130, (0.38, 0.56, 1.0), 1.6, SPOT)


def only(parts):
    kept = set(parts)
    for o in bpy.data.objects:
        if o.type in ("MESH", "CURVE", "FONT") and o not in kept:
            o.visible_camera = False
    scene.camera.data.dof.use_dof = False


def cells(parts, seeds):
    """Cuts the glass into pieces: every place goes to the nearest seed. The brass stays whole and flies on its own."""
    out = []
    for o in parts:
        glass = o.type == "MESH" and o.data.materials and o.data.materials[0].name.startswith("jewel")
        if not glass:
            out.append(o)
            continue
        for i, s in enumerate(seeds):
            bm = bmesh.new()
            bm.from_mesh(o.data)
            bm.transform(o.matrix_world)
            for j, q in enumerate(seeds):
                if i == j or not bm.verts:
                    continue
                cut = bmesh.ops.bisect_plane(bm, geom=bm.verts[:] + bm.edges[:] + bm.faces[:], dist=1e-5, plane_co=(s + q) / 2,
                                             plane_no=q - s, clear_outer=True)
                edges = [e for e in cut["geom_cut"] if isinstance(e, bmesh.types.BMEdge)]
                if edges:
                    bmesh.ops.edgeloop_fill(bm, edges=edges)
            if len(bm.faces) > 3:
                bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
                shard = mesh_object("shard", bm, o.data.materials[0])
                for f in shard.data.polygons:
                    f.use_smooth = False
                out.append(shard)
            else:
                bm.free()
        bpy.data.objects.remove(o)
    return out


def middle(o):
    bpy.context.view_layer.update()
    c = [o.matrix_world @ Vector(v) for v in o.bound_box]
    return sum(c, Vector()) / 8


name, _, color = WHAT.partition("-")
random.seed(7)
board("normal")
courtyard()
lights()
close_lights()
close_camera()
if name == "back":
    render(os.path.join(OUT, "back.png"))
else:
    parts = pawn(color, SPOT if name != "hit" else SPOT + Vector((-1.15, -0.25, 0.35)), SIZE)
    bpy.context.view_layer.update()
    if name == "hit":           # it comes down leaning, foot first
        foot = SPOT + Vector((-1.15, -0.25, 0.35))
        turn = Matrix.Translation(foot) @ Euler((0.10, math.radians(-34), 0)).to_matrix().to_4x4() @ Matrix.Translation(-foot)
        for o in parts:
            o.matrix_world = turn @ o.matrix_world
        only(parts)
        render(os.path.join(OUT, WHAT + ".png"), True)
    elif name == "whole":
        only(parts)
        render(os.path.join(OUT, WHAT + ".png"), True)
    else:
        r = random.Random(5)
        seeds = [SPOT + Vector((r.uniform(-0.2, 0.2), r.uniform(-0.2, 0.2), h)) for h in [0.30 + 0.062 * i for i in range(30)]]
        parts = cells(parts, seeds)
        bpy.context.view_layer.update()

        first = {o: o.matrix_world.copy() for o in parts}
        centers = {o: middle(o) for o in parts}
        only(parts)
        frames = [int(sys.argv[-1])] if sys.argv[-1].isdigit() and len(args) > 5 else range(BREAK)
        for f in frames:
            seconds = 0.02 + 0.62 * (f / (BREAK - 1)) ** 1.25
            rr = random.Random(23)
            hit = SPOT + Vector((-0.35, -0.1, 0.55 * SIZE))
            for o in parts:
                c = centers[o]
                speed = (c - hit).normalized() * rr.uniform(1.4, 3.8) + Vector((rr.uniform(0.6, 3.0), rr.uniform(-1.8, 0.6), rr.uniform(0.6, 3.0)))
                spin = Vector((rr.uniform(-1, 1), rr.uniform(-1, 1), rr.uniform(-1, 1))) * 9
                t = (1 - math.exp(-1.7 * seconds)) / 1.7
                p = c + speed * t + Vector((0, 0, -4.2)) * seconds ** 2
                p.z = max(p.z, TOP + 0.06)
                o.matrix_world = Matrix.Translation(p) @ Euler(spin * t).to_matrix().to_4x4() @ Matrix.Translation(-c) @ first[o]
            render(os.path.join(OUT, "%s-%02d.png" % (WHAT, f)), True)
