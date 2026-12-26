"""The slow moment before the first capture: the camera swings round both pieces and stops where smash.py begins.
blender -b -P bullet.py -- OUT WHAT 15 PERCENT SAMPLES [FROM TO]
WHAT: back, hit-COLOR (the piece that strikes) or whole-COLOR (the one that gets cracks)."""
import os
import sys
HERE = os.path.dirname(os.path.abspath(__file__))
source = open(os.path.join(HERE, "smash.py")).read().split("name, _, color = WHAT.partition")[0]
exec(compile(source, "smash.py", "exec"))
from bpy_extras.object_utils import world_to_camera_view   # noqa: E402

FRAMES = 48
TURN = math.radians(64)
CRACKS = 32                 # the first picture with cracks
numbers = [int(a) for a in sys.argv[sys.argv.index("--") + 6:]]
first, last = numbers if numbers else (0, FRAMES - 1)


def smooth(k):
    return k * k * (3 - 2 * k)


def swing(f):
    """The camera of smash.py, turned round the pieces, lower and nearer at the start."""
    k = 1 - smooth(f / (FRAMES - 1))
    middle_of = SPOT + Vector((-0.75 + 0.25 * k, 0, 1.05 + 0.15 * k))
    away = SPOT + Vector((-0.9, -8.2, 2.7)) - (SPOT + Vector((-0.75, 0, 1.05)))
    away = Matrix.Rotation(-TURN * k, 3, "Z") @ away
    away.z -= 1.55 * k
    away *= 1 - 0.20 * k
    o = scene.camera
    o.location = middle_of + away
    o.rotation_euler = (-away).to_track_quat("-Z", "Y").to_euler()
    o.data.dof.focus_distance = away.length


name, _, color = WHAT.partition("-")
random.seed(7)
board("normal")
courtyard()
lights()
close_lights()
close_camera()
parts, start, centers, glow = [], {}, {}, None
end = SPOT + Vector((-1.15, -0.25, 0.35))
if name != "back":
    parts = pawn(color, end if name == "hit" else SPOT, SIZE)
    bpy.context.view_layer.update()
    if name == "hit":
        lean = Matrix.Translation(end) @ Euler((0.10, math.radians(-34), 0)).to_matrix().to_4x4() @ Matrix.Translation(-end)
        for o in parts:
            o.matrix_world = lean @ o.matrix_world
    elif last >= CRACKS:
        r = random.Random(5)
        seeds = [SPOT + Vector((r.uniform(-0.2, 0.2), r.uniform(-0.2, 0.2), 0.30 + 0.062 * i)) for i in range(30)]
        if first >= CRACKS:
            parts = cells(parts, seeds)
            heat = bpy.data.materials.new("heat")
            heat.use_nodes = True
            nodes = heat.node_tree.nodes
            nodes.clear()
            glow = nodes.new("ShaderNodeEmission")
            glow.inputs["Color"].default_value = (1, 0.26, 0.03, 1)
            heat.node_tree.links.new(glow.outputs[0], nodes.new("ShaderNodeOutputMaterial").inputs[0])
            bpy.ops.mesh.primitive_cone_add(vertices=24, radius1=0.17 * SIZE, radius2=0.05 * SIZE, depth=1.25 * SIZE,
                                            location=SPOT + Vector((0, 0, 0.98 * SIZE)))
            core = bpy.context.object
            core.data.materials.append(heat)
    bpy.context.view_layer.update()
    start = {o: o.matrix_world.copy() for o in parts}
    centers = {o: middle(o) for o in parts}
    only(parts + ([core] if glow else []))



def around(objects):
    """Only the part of the picture with the piece is rendered; the rest is empty anyway."""
    bpy.context.view_layer.update()
    seen = [world_to_camera_view(scene, scene.camera, o.matrix_world @ Vector(v)) for o in objects for v in o.bound_box]
    r = scene.render
    r.use_border, r.use_crop_to_border = True, False
    r.border_min_x, r.border_max_x = max(0, min(p.x for p in seen) - 0.01), min(1, max(p.x for p in seen) + 0.01)
    r.border_min_y, r.border_max_y = max(0, min(p.y for p in seen) - 0.03), min(1, max(p.y for p in seen) + 0.03)


for f in range(first, last + 1):
    swing(f)
    k = f / (FRAMES - 1)
    if name == "hit":       # it hangs in the air and sinks towards the other one
        left = (1 - k) ** 1.5
        move = Matrix.Translation(Vector((-0.75, -0.15, 0.95)) * left)
        for o in parts:
            o.matrix_world = move @ start[o]
    elif name == "whole" and f >= CRACKS:
        open_by = 0.20 * ((f - CRACKS + 1) / (FRAMES - CRACKS)) ** 1.3
        glow.inputs["Strength"].default_value = 1 + 22 * open_by
        heart = SPOT + Vector((-0.1, 0, 0.55 * SIZE))
        for o in parts:
            o.matrix_world = Matrix.Translation((centers[o] - heart) * open_by) @ start[o]
    if name != "back":
        around(parts)
    render(os.path.join(OUT, "%s-%02d.png" % (WHAT, f)), name != "back")
