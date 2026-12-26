"""Builds the magic circle effect and exports it as a glTF binary.

Usage:
    blender --background --python tools/blender/magic_circle.py -- <output.glb>
or, with the `bpy` package installed:
    python tools/blender/magic_circle.py <output.glb>

The circle lies in Blender's XZ plane, so it faces the camera (+Z) after the
Y-up conversion of the glTF exporter. The outer radius is 1 unit.
"""
import math
import random
import sys

import bpy

FPS = 30
LOOP_SECONDS = 12
FRAMES = FPS * LOOP_SECONDS


def reset_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    scene.render.fps = FPS
    scene.frame_start = 0
    scene.frame_end = FRAMES


def glow_material(name, color, strength):
    material = bpy.data.materials.new(name)
    material.use_nodes = True
    shader = material.node_tree.nodes["Principled BSDF"]
    shader.inputs["Base Color"].default_value = (0, 0, 0, 1)
    shader.inputs["Roughness"].default_value = 1.0
    shader.inputs["Emission Color"].default_value = (*color, 1)
    shader.inputs["Emission Strength"].default_value = strength
    return material


def polyline(name, strokes, thickness, material, parent, closed=False):
    """Creates one mesh out of tubes that follow the given (x, z) strokes."""
    curve = bpy.data.curves.new(name, "CURVE")
    curve.dimensions = "3D"
    curve.bevel_depth = thickness
    curve.bevel_resolution = 1
    for points in strokes:
        spline = curve.splines.new("POLY")
        spline.points.add(len(points) - 1)
        for point, (x, z) in zip(spline.points, points):
            point.co = (x, 0, z, 1)
        spline.use_cyclic_u = closed
    source = bpy.data.objects.new(name + "_curve", curve)
    bpy.context.collection.objects.link(source)
    mesh = bpy.data.meshes.new_from_object(source.evaluated_get(bpy.context.evaluated_depsgraph_get()))
    bpy.data.objects.remove(source)
    result = bpy.data.objects.new(name, mesh)
    result.data.materials.clear()
    result.data.materials.append(material)
    result.parent = parent
    bpy.context.collection.objects.link(result)
    return result


def polar(radius, angle):
    return radius * math.cos(angle), radius * math.sin(angle)


def circle(radius, segments=96):
    return [polar(radius, math.tau * i / segments) for i in range(segments)]


def polygon(radius, corners, offset=0.0):
    return [polar(radius, offset + math.tau * i / corners) for i in range(corners)]


def layer(name, turns, depth):
    """An empty that spins `turns` full turns per loop, so the loop is seamless."""
    node = bpy.data.objects.new(name, None)
    node.location.y = depth
    bpy.context.collection.objects.link(node)
    node.rotation_mode = "XYZ"
    # Quarter-turn keys keep quaternion interpolation on the right path.
    steps = max(1, abs(turns)) * 4
    for step in range(steps + 1):
        node.rotation_euler.y = math.tau * turns * step / steps
        node.keyframe_insert("rotation_euler", index=1, frame=FRAMES * step / steps)
    return node


def rune(rng, radius, angle, size):
    """A small angular glyph, written upright towards the centre."""
    grid = [(-1, -1), (0, -1), (1, -1), (-1, 0), (0, 0), (1, 0), (-1, 1), (0, 1), (1, 1)]
    points = [(-1 if rng.random() < 0.5 else 1, -1)]
    while len(points) < 5:
        candidate = rng.choice(grid)
        if candidate != points[-1]:
            points.append(candidate)
    cos, sin = math.cos(angle - math.pi / 2), math.sin(angle - math.pi / 2)
    cx, cz = polar(radius, angle)
    return [
        (cx + size * (0.6 * x * cos - z * sin), cz + size * (0.6 * x * sin + z * cos))
        for x, z in points
    ]


def build():
    rng = random.Random(7)
    amber = glow_material("amber", (1.0, 0.16, 0.01), 1.2)
    gold = glow_material("gold", (1.0, 0.34, 0.04), 2.2)

    outer = layer("outer", 1, 0.0)
    polyline("outer_rings", [circle(1.0), circle(0.8)], 0.011, gold, outer, closed=True)
    polyline("outer_hairline", [circle(0.97), circle(0.83)], 0.004, amber, outer, closed=True)
    polyline(
        "outer_runes",
        [rune(rng, 0.9, math.tau * i / 28, 0.042) for i in range(28)],
        0.006, gold, outer,
    )

    middle = layer("middle", -2, -0.05)
    polyline("middle_squares", [polygon(0.79, 4, math.pi / 4 * k) for k in range(2)], 0.009, gold, middle, closed=True)
    polyline("middle_ring", [circle(0.555)], 0.007, amber, middle, closed=True)
    polyline(
        "middle_nodes",
        [[(x + dx, z + dz) for dx, dz in circle(0.045, 16)]
         for x, z in polygon(0.68, 8, math.pi / 8)],
        0.006, amber, middle, closed=True,
    )

    inner = layer("inner", 3, -0.1)
    polyline("inner_triangles", [polygon(0.5, 3, math.pi / 2), polygon(0.5, 3, -math.pi / 2)], 0.008, gold, inner, closed=True)
    polyline("inner_ring", [circle(0.25, 64), circle(0.22, 64)], 0.006, amber, inner, closed=True)
    polyline(
        "inner_rays",
        [[polar(0.08, math.tau * i / 12), polar(0.19, math.tau * i / 12)] for i in range(12)],
        0.005, gold, inner,
    )


def export(path):
    bpy.ops.export_scene.gltf(
        filepath=path,
        export_format="GLB",
        export_animations=True,
        export_animation_mode="SCENE",
        export_force_sampling=True,
        export_frame_step=10,
        export_yup=True,
    )


if __name__ == "__main__":
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else sys.argv[1:]
    reset_scene()
    build()
    export(args[0])
