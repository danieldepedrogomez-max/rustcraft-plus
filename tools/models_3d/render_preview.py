"""
Blender 5.3 headless 3-view preview renderer for Minecraft JSON 3D models.
Usage:
    blender --background --python render_preview.py -- <model.json> <output.png>
"""
from __future__ import annotations

import json
import math
import os
import sys
from pathlib import Path

import bpy
from mathutils import Euler, Matrix, Vector

argv = sys.argv
if "--" not in argv:
    raise SystemExit("Usage: blender --background --python render_preview.py -- <model.json> <output.png>")
args = argv[argv.index("--") + 1 :]
model_path = Path(args[0]).resolve()
out_path = Path(args[1]).resolve()
out_path.parent.mkdir(parents=True, exist_ok=True)

# Resolve resourcepack assets root (find .../assets/)
assets_root = None
for parent in model_path.parents:
    if parent.name == "assets":
        assets_root = parent
        break
if assets_root is None:
    raise SystemExit(f"Could not find 'assets' root above {model_path}")

with open(model_path, "r", encoding="utf-8-sig") as f:
    model = json.load(f)


def resolve_texture(tex_ref: str, textures_map: dict) -> Path:
    while tex_ref.startswith("#"):
        tex_ref = textures_map[tex_ref[1:]]
    if ":" in tex_ref:
        ns, rel = tex_ref.split(":", 1)
    else:
        ns, rel = "minecraft", tex_ref
    return assets_root / ns / "textures" / (rel + ".png")


# Clean default scene
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene

# Render engine setup (Workbench or Cycles CPU fast - Cycles with low samples gives crisp AO & studio lighting)
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = 24
scene.cycles.use_denoising = False
scene.cycles.max_bounces = 4
scene.cycles.diffuse_bounces = 2
scene.cycles.glossy_bounces = 1
scene.render.resolution_x = 520
scene.render.resolution_y = 520
scene.render.resolution_percentage = 100
scene.render.film_transparent = False
scene.render.image_settings.file_format = "PNG"

# World background (neutral dark studio charcoal so bright & dark models pop)
world = bpy.data.worlds.new("Studio")
scene.world = world
world.use_nodes = True
bg = world.node_tree.nodes.get("Background")
bg.inputs[0].default_value = (0.085, 0.092, 0.11, 1.0)
bg.inputs[1].default_value = 0.65

# Cache Blender materials per texture path
materials = {}


def get_material(tex_path: Path):
    key = str(tex_path)
    if key in materials:
        return materials[key]
    mat = bpy.data.materials.new(name=tex_path.stem)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()

    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Roughness"].default_value = 0.58
    bsdf.inputs["Specular IOR Level"].default_value = 0.35

    tex = nt.nodes.new("ShaderNodeTexImage")
    img = bpy.data.images.load(str(tex_path), check_existing=True)
    tex.image = img
    tex.interpolation = "Closest"  # Pixel-perfect like Minecraft

    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    materials[key] = mat
    return mat


def mc_to_bl(pt):
    """Map Minecraft (X east, Y up, Z south) -> Blender (X, -Z, Y) scaled to meters (/16)."""
    return Vector((pt[0] / 16.0, -pt[2] / 16.0, pt[1] / 16.0))


# Face vertex indices in local cuboid (x0,x1, y0,y1, z0,z1 in MC space)
# Ordered counter-clockwise when viewed from outside the face, matching Minecraft UV layout:
# UV (u1,v1) = top-left of face, (u2,v2) = bottom-right of face.
def build_element(idx: int, el: dict, textures_map: dict):
    fx, fy, fz = el["from"]
    tx, ty, tz = el["to"]
    # MC corners
    c = {
        (0, 0, 0): Vector((fx, fy, fz)),
        (1, 0, 0): Vector((tx, fy, fz)),
        (0, 1, 0): Vector((fx, ty, fz)),
        (1, 1, 0): Vector((tx, ty, fz)),
        (0, 0, 1): Vector((fx, fy, tz)),
        (1, 0, 1): Vector((tx, fy, tz)),
        (0, 1, 1): Vector((fx, ty, tz)),
        (1, 1, 1): Vector((tx, ty, tz)),
    }

    # Optional Minecraft element rotation
    rot_spec = el.get("rotation")
    if rot_spec:
        orig = Vector(rot_spec["origin"])
        axis = rot_spec["axis"].upper()
        angle_rad = math.radians(float(rot_spec["angle"]))
        rot_mat = Matrix.Rotation(angle_rad, 3, axis)
        for k in c:
            c[k] = orig + (rot_mat @ (c[k] - orig))

    # Convert to Blender coords
    bc = {k: mc_to_bl(v) for k, v in c.items()}

    # Face definitions: (TL, BL, BR, TR) when looking at the face from outside
    face_corners = {
        "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)),  # -Z
        "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),  # +Z
        "west":  ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)),  # -X
        "east":  ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)),  # +X
        "up":    ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),  # +Y
        "down":  ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)),  # -Y
    }

    mesh = bpy.data.meshes.new(f"el_{idx}")
    obj = bpy.data.objects.new(el.get("name", f"el_{idx}"), mesh)
    scene.collection.objects.link(obj)

    verts = []
    faces = []
    uvs = []
    mat_indices = []
    obj_mats = []

    for fname, fdata in el.get("faces", {}).items():
        if fname not in face_corners:
            continue
        tex_path = resolve_texture(fdata["texture"], textures_map)
        mat = get_material(tex_path)
        if mat not in obj_mats:
            obj_mats.append(mat)
            mesh.materials.append(mat)
        mat_idx = obj_mats.index(mat)

        corners = face_corners[fname]
        base_v = len(verts)
        for ck in corners:
            verts.append(bc[ck])
        faces.append((base_v, base_v + 1, base_v + 2, base_v + 3))
        mat_indices.append(mat_idx)

        u1, v1, u2, v2 = fdata.get("uv", [0, 0, 16, 16])
        # Convert MC UV [0..16] (v=0 top) -> Blender UV [0..1] (v=1 top)
        bu1, bu2 = u1 / 16.0, u2 / 16.0
        bv1, bv2 = 1.0 - (v1 / 16.0), 1.0 - (v2 / 16.0)
        # Corners order: TL, BL, BR, TR
        quad_uv = [(bu1, bv1), (bu1, bv2), (bu2, bv2), (bu2, bv1)]
        rot_deg = int(fdata.get("rotation", 0))
        steps = (rot_deg // 90) % 4
        if steps:
            quad_uv = quad_uv[-steps:] + quad_uv[:-steps]
        uvs.extend(quad_uv)

    mesh.from_pydata(verts, [], faces)
    uv_layer = mesh.uv_layers.new(name="UVMap")
    for loop_i, uv in enumerate(uvs):
        uv_layer.data[loop_i].uv = uv
    for poly_i, m_i in enumerate(mat_indices):
        mesh.polygons[poly_i].material_index = m_i
    mesh.update()
    return obj


objs = [build_element(i, el, model.get("textures", {})) for i, el in enumerate(model.get("elements", []))]

# Compute overall bounding box in Blender space
all_pts = [obj.matrix_world @ Vector(corner) for obj in objs for corner in obj.bound_box]
min_v = Vector((min(p.x for p in all_pts), min(p.y for p in all_pts), min(p.z for p in all_pts)))
max_v = Vector((max(p.x for p in all_pts), max(p.y for p in all_pts), max(p.z for p in all_pts)))
center = (min_v + max_v) * 0.5
extent = max((max_v - min_v).length, 0.25)

# Studio 3-point lighting
def add_light(name, loc, energy, size, color):
    ld = bpy.data.lights.new(name=name, type="AREA")
    ld.energy = energy
    ld.size = size
    ld.color = color
    lo = bpy.data.objects.new(name, ld)
    scene.collection.objects.link(lo)
    lo.location = loc
    direction = center - lo.location
    lo.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()


add_light("Key", center + Vector((extent * 1.6, -extent * 1.8, extent * 1.9)), 140 * extent * extent, extent * 1.2, (1.0, 0.97, 0.92))
add_light("Fill", center + Vector((-extent * 1.9, -extent * 1.0, extent * 0.9)), 65 * extent * extent, extent * 1.6, (0.82, 0.90, 1.0))
add_light("Rim", center + Vector((-extent * 0.4, extent * 2.0, extent * 1.4)), 95 * extent * extent, extent * 1.0, (0.95, 0.98, 1.0))

# Camera setup
cam_data = bpy.data.cameras.new("Cam")
cam_data.lens = 55.0
cam_obj = bpy.data.objects.new("Cam", cam_data)
scene.collection.objects.link(cam_obj)
scene.camera = cam_obj

# 3 angles: Front-Right 3/4, Back-Left 3/4, Side/Profile
dist = extent * 1.55
views = [
    ("front34", Vector((0.72, 0.85, 0.42)).normalized() * dist),   # Looking at MC front (-Z -> +Y in Blender) & +X
    ("side",    Vector((1.0, 0.12, 0.16)).normalized() * dist),    # Profile view showing blade/depth silhouette
    ("back34",  Vector((-0.78, -0.78, 0.45)).normalized() * dist), # Opposite 3/4 view
]

import numpy as np
import struct
import zlib

frames = []
tmp_paths = []
for vname, offset in views:
    cam_obj.location = center + offset
    direction = center - cam_obj.location
    cam_obj.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    tmp_file = out_path.parent / f"_{out_path.stem}_{vname}.png"
    scene.render.filepath = str(tmp_file)
    bpy.ops.render.render(write_still=True)
    tmp_paths.append(tmp_file)

    img = bpy.data.images.load(str(tmp_file))
    w, h = img.size
    pixels = np.array(img.pixels[:], dtype=np.float32).reshape((h, w, 4))
    pixels = np.flipud(pixels)
    frames.append(np.clip(np.round(pixels * 255.0), 0, 255).astype(np.uint8))
    bpy.data.images.remove(img)

# Stitch 3 views side-by-side with 4px dark divider
sep = np.full((frames[0].shape[0], 4, 4), (45, 50, 60, 255), dtype=np.uint8)
combined = np.concatenate([frames[0], sep, frames[1], sep, frames[2]], axis=1)

# Save stitched PNG
h, w, _ = combined.shape


def _chunk(ct, data):
    return struct.pack(">I", len(data)) + ct + data + struct.pack(">I", zlib.crc32(ct + data) & 0xFFFFFFFF)


raw = b"".join(b"\x00" + combined[y].tobytes() for y in range(h))
ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
png = b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", ihdr) + _chunk(b"IDAT", zlib.compress(raw, 9)) + _chunk(b"IEND", b"")
out_path.write_bytes(png)

for p in tmp_paths:
    if p.exists():
        p.unlink()

print(f"Rendered 3-view preview: {out_path} ({w}x{h})")
