"""The clock of The Hunt: brass, colored glass and the star of the board. The game draws the hands, because they turn.

blender -b -P clock.py -- OUT normal 15 PERCENT SAMPLES
"""
import os
HERE = os.path.dirname(os.path.abspath(__file__))
exec(compile(open(HERE + "/scene.py").read().split('if __name__ == "__main__" and WHAT')[0], "scene.py", "exec"))
W, H = 1000, 1000
brass = material("clock brass", (0.83, 0.55, 0.20), metal=1, rough=0.24, coat=0.3)
dark = material("clock dark", (0.045, 0.022, 0.012), rough=0.35, coat=0.6)
gold = material("clock gold", (1.0, 0.72, 0.28), metal=1, rough=0.16)
def ring(r0, r1, z0, z1, mat, a0=0, a1=2 * math.pi, n=96):
    pts = [(r1 * math.cos(a0 + (a1 - a0) * i / n), r1 * math.sin(a0 + (a1 - a0) * i / n)) for i in range(n + 1)] + [(r0 * math.cos(a1 - (a1 - a0) * i / n), r0 * math.sin(a1 - (a1 - a0) * i / n)) for i in range(n + 1)]
    bm = bmesh.new(); low = [bm.verts.new((x, y, z0)) for x, y in pts]; top = [bm.verts.new((x, y, z1)) for x, y in pts]
    k = len(pts)
    for i in range(k):
        j = (i + 1) % k; bm.faces.new((low[i], low[j], top[j], top[i]))
    m = 2 * n + 2
    for i in range(n):
        bm.faces.new((top[i], top[i + 1], top[m - 2 - i], top[m - 1 - i]))
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    return mesh_object("ring", bm, mat)
def poly(points, z0, z1, mat):
    return plate(points, z0, z1, mat, 0.03)
ring(0.02, 4.3, -0.2, 0.0, dark)
bpy.ops.mesh.primitive_torus_add(major_radius=4.35, minor_radius=0.30, major_segments=128, minor_segments=24); bpy.context.object.data.materials.append(brass)
bpy.ops.mesh.primitive_torus_add(major_radius=3.0, minor_radius=0.09, major_segments=128, minor_segments=16, location=(0, 0, 0.05)); bpy.context.object.data.materials.append(gold)
colors = [(0.55, 0.004, 0.006), (0.002, 0.22, 0.05), (0.90, 0.36, 0.004), (0.003, 0.05, 0.62)]
for i in range(12):
    a = 2 * math.pi * i / 12
    ring(3.18, 3.98, 0.0, 0.10, glass("pane%d" % i, colors[i % 4], 0.35), a + 0.045, a + 2 * math.pi / 12 - 0.045, 10)
    ring(3.05, 4.1, 0.0, 0.17, gold, a - 0.022, a + 0.022, 2)
def star8(r, inner, turn=0):
    return [((r if i % 2 == 0 else inner) * math.cos(turn + math.pi * i / 8), (r if i % 2 == 0 else inner) * math.sin(turn + math.pi * i / 8)) for i in range(16)]
poly(star8(2.7, 1.75), 0.0, 0.05, brass); poly(star8(2.55, 1.62), 0.05, 0.08, dark); poly(star8(1.25, 0.72, math.pi / 8), 0.08, 0.13, brass)
bpy.ops.mesh.primitive_uv_sphere_add(radius=0.28, location=(0, 0, 0.38), segments=32, ring_count=16); bpy.context.object.data.materials.append(brass); bpy.ops.object.shade_smooth()
for k in range(3):      # the crown on top
    bpy.ops.mesh.primitive_uv_sphere_add(radius=0.34 - 0.07 * k, location=(0, 4.75 + 0.42 * k, 0), segments=24, ring_count=12); bpy.context.object.data.materials.append(gold); bpy.ops.object.shade_smooth()
light("AREA", (-6, 7, 9), 900, (1, 0.72, 0.42), 4, (0, 0, 0)); light("AREA", (7, -5, 8), 420, (0.45, 0.6, 1), 5, (0, 0, 0)); light("AREA", (0, 10, 3), 300, (1, 0.8, 0.5), 3, (0, 0, 0))
w = bpy.data.worlds.new("w"); w.use_nodes = True; w.node_tree.nodes["Background"].inputs[0].default_value = (0.10, 0.07, 0.05, 1); scene.world = w
d = bpy.data.cameras.new("c"); d.lens = 60; o = bpy.data.objects.new("c", d); o.location = (0, -4.2, 19.5); o.rotation_euler = (Vector((0, 0.35, 0)) - o.location).to_track_quat("-Z", "Y").to_euler(); scene.collection.objects.link(o); scene.camera = o
render(os.path.join(OUT, "clock.png"), True)
