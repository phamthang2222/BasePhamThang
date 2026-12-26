"""Exports every .blend file in this folder to app/src/main/assets/models as a .glb of the same name.

Usage, with Blender 5.3 or newer:
    blender --background --python tools/blender/export.py
or, with the `bpy` package installed:
    python tools/blender/export.py

What the app expects of a file:
- Shapes face Blender's front view (-Y) and fit in a radius of 1 unit around the origin.
- The app draws light on black, so a material shows its emission only.
- Animations loop over the frame range of the scene.
- A file holds one shape for each gesture, which the app finds by the start of the object names:
  "one_finger", "two_fingers", "open_palm" and "fist". They all sit around the origin, so hide the
  others while you work on one. In stars.blend, "two_fingers_star" and "two_fingers_moon" move apart.
- A shape that the app bends lies stretched out along Z. Its bones have no parent and
  are named after it, such as "fist_dragon_bone_00" at the tail.
"""
from pathlib import Path

import bpy

SOURCES = Path(__file__).resolve().parent
MODELS = SOURCES.parents[1] / "app/src/main/assets/models"


def export(source):
    bpy.ops.wm.open_mainfile(filepath=str(source))
    bpy.ops.export_scene.gltf(
        filepath=str(MODELS / f"{source.stem}.glb"),
        export_format="GLB",
        export_animations=True,
        export_animation_mode="SCENE",
        export_force_sampling=True,
        export_frame_step=10,
        # The app bends the dragons itself, so their bones need no keys.
        export_optimize_animation_keep_anim_armature=False,
        export_yup=True,
        # The app lights nothing, so these would only make the files bigger.
        export_texcoords=False,
    )


if __name__ == "__main__":
    for file in sorted(SOURCES.glob("*.blend")):
        export(file)
