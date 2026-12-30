"""
Blender 5.3 headless full-set 4/4 Minecraft armor mannequin preview renderer.
Mounts:
- Neutral charcoal mannequin body (head, torso, arms, legs)
- Layer 2 (humanoid_leggings/*.png) inflated +0.5 MC px (pelvis + legs)
- Layer 1 (humanoid/*.png) inflated +1.0 MC px (chestplate + sleeves + boots)
- Actual 3D helmet model JSON (hazmat_mask.json / scrap_helmet.json) mounted on head!

Usage:
    blender --background --python render_armor_preview.py -- <set_name> <helmet_model.json> <output.png>
"""
from __future__ import annotations

import json
import math
import struct
import sys
import zlib
from pathlib import Path

import bpy
import numpy as np
from mathutils import Matrix, Vector

argv = sys.argv
if "--" not in argv:
    raise SystemExit("Usage: blender --background --python render_armor_preview.py -- <set_name> <helmet_model.json> <output.png>")
args = argv[argv.index("--") + 1 :]
set_name = args[0]
helmet_model_path = Path(args[1]).resolve()
out_path = Path(args[2]).resolve()
out_path.parent.mkdir(parents=True, exist_ok=True)

assets_root = None
for parent in helmet_model_path.parents:
    if parent.name == "assets":
        assets_root = parent
        break
if assets_root is None:
    raise SystemExit(f"Could not find 'assets' root above {helmet_model_path}")

tex_l1 = assets_root / "rustcraft" / "textures" / "entity" / "equipment" / "humanoid" / f"{set_name}.png"
tex_l2 = assets_root / "rustcraft" / "textures" / "entity" / "equipment" / "humanoid_leggings" / f"{set_name}.png"

# Clean scene & Cycles setup
bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene
scene.render.engine = "CYCLES"
scene.cycles.device = "CPU"
scene.cycles.samples = 28
scene.cycles.use_denoising = False
scene.cycles.max_bounces = 6
scene.cycles.transparent_max_bounces = 8
scene.cycles.diffuse_bounces = 2
scene.cycles.glossy_bounces = 1
scene.render.resolution_x = 460
scene.render.resolution_y = 640
scene.render.resolution_percentage = 100
scene.render.film_transparent = False
scene.render.image_settings.file_format = "PNG"

world = bpy.data.worlds.new("Studio")
scene.world = world
world.use_nodes = True
bg = world.node_tree.nodes.get("Background")
bg.inputs[0].default_value = (0.085, 0.092, 0.11, 1.0)
bg.inputs[1].default_value = 0.70

materials = {}


def get_tex_material(tex_path: Path, use_alpha: bool = True):
    key = (str(tex_path), use_alpha)
    if key in materials:
        return materials[key]
    mat = bpy.data.materials.new(name=tex_path.stem)
    mat.use_nodes = True
    nt = mat.node_tree
    nt.nodes.clear()
    out = nt.nodes.new("ShaderNodeOutputMaterial")
    bsdf = nt.nodes.new("ShaderNodeBsdfPrincipled")
    bsdf.inputs["Roughness"].default_value = 0.56
    bsdf.inputs["Specular IOR Level"].default_value = 0.35

    tex = nt.nodes.new("ShaderNodeTexImage")
    img = bpy.data.images.load(str(tex_path), check_existing=True)
    tex.image = img
    tex.interpolation = "Closest"

    nt.links.new(tex.outputs["Color"], bsdf.inputs["Base Color"])
    if use_alpha:
        nt.links.new(tex.outputs["Alpha"], bsdf.inputs["Alpha"])
    nt.links.new(bsdf.outputs["BSDF"], out.inputs["Surface"])
    materials[key] = mat
    return mat


def get_solid_material(name: str, color):
    if name in materials:
        return materials[name]
    mat = bpy.data.materials.new(name=name)
    mat.use_nodes = True
    bsdf = mat.node_tree.nodes.get("Principled BSDF")
    bsdf.inputs["Base Color"].default_value = (*color, 1.0)
    bsdf.inputs["Roughness"].default_value = 0.78
    materials[name] = mat
    return mat


def mc_to_bl(pt):
    return Vector((pt[0] / 16.0, -pt[2] / 16.0, pt[1] / 16.0))


FACE_CORNERS = {
    "north": ((1, 1, 0), (1, 0, 0), (0, 0, 0), (0, 1, 0)),  # -Z (Front of player!)
    "south": ((0, 1, 1), (0, 0, 1), (1, 0, 1), (1, 1, 1)),  # +Z (Back)
    "west":  ((0, 1, 0), (0, 0, 0), (0, 0, 1), (0, 1, 1)),  # -X (Player's Right)
    "east":  ((1, 1, 1), (1, 0, 1), (1, 0, 0), (1, 1, 0)),  # +X (Player's Left)
    "up":    ((0, 1, 0), (0, 1, 1), (1, 1, 1), (1, 1, 0)),  # +Y
    "down":  ((0, 0, 1), (0, 0, 0), (1, 0, 0), (1, 0, 1)),  # -Y
}


def add_mc_box(name: str, frm, to, mat, uv_faces=None, rot_x_deg: float = 0.0, rot_pivot=None):
    fx, fy, fz = frm
    tx, ty, tz = to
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
    if rot_x_deg != 0.0 and rot_pivot is not None:
        orig = Vector(rot_pivot)
        rm = Matrix.Rotation(math.radians(rot_x_deg), 3, "X")
        for k in c:
            c[k] = orig + (rm @ (c[k] - orig))
    bc = {k: mc_to_bl(v) for k, v in c.items()}

    mesh = bpy.data.meshes.new(name)
    obj = bpy.data.objects.new(name, mesh)
    scene.collection.objects.link(obj)
    mesh.materials.append(mat)

    verts, faces, uvs = [], [], []
    for fname, corners in FACE_CORNERS.items():
        base_v = len(verts)
        for ck in corners:
            verts.append(bc[ck])
        faces.append((base_v, base_v + 1, base_v + 2, base_v + 3))
        if uv_faces and fname in uv_faces:
            u1, v1, u2, v2 = uv_faces[fname]
        else:
            u1, v1, u2, v2 = (0.0, 0.0, 1.0, 1.0)
        bu1, bu2 = u1, u2
        bv1, bv2 = 1.0 - v1, 1.0 - v2
        uvs.extend([(bu1, bv1), (bu1, bv2), (bu2, bv2), (bu2, bv1)])

    mesh.from_pydata(verts, [], faces)
    uv_layer = mesh.uv_layers.new(name="UVMap")
    for li, uv in enumerate(uvs):
        uv_layer.data[li].uv = uv
    mesh.update()
    return obj


def box_uv_64x32(u0: float, v0: float, w: float, h: float, d: float, mirror: bool = False):
    """Standard Minecraft 64x32 entity box UV mapping normalized to [0,1]."""
    W, H = 64.0, 32.0

    def rect(x, y, rw, rh, flip_x=False):
        u1, u2 = x / W, (x + rw) / W
        v1, v2 = y / H, (y + rh) / H
        return (u2, v1, u1, v2) if flip_x else (u1, v1, u2, v2)

    # Note: Looking at north (-Z) from outside, TL is (+X, +Y) which is viewer's LEFT.
    # So standard front texture left->right maps cleanly onto north with flip_x=False.
    if not mirror:
        return {
            "up":    rect(u0 + d, v0, w, d),
            "down":  rect(u0 + d + w, v0, w, d),
            "west":  rect(u0, v0 + d, d, h),                # -X (Right side of player)
            "north": rect(u0 + d, v0 + d, w, h),            # -Z (Front)
            "east":  rect(u0 + d + w, v0 + d, d, h),        # +X (Left side of player)
            "south": rect(u0 + d + w + d, v0 + d, w, h),    # +Z (Back)
        }
    else:
        return {
            "up":    rect(u0 + d, v0, w, d, flip_x=True),
            "down":  rect(u0 + d + w, v0, w, d, flip_x=True),
            "east":  rect(u0, v0 + d, d, h, flip_x=True),               # Outer face mirrored onto +X
            "north": rect(u0 + d, v0 + d, w, h, flip_x=True),
            "west":  rect(u0 + d + w, v0 + d, d, h, flip_x=True),       # Inner face
            "south": rect(u0 + d + w + d, v0 + d, w, h, flip_x=True),
        }


def inflate(frm, to, amt):
    return (
        [frm[0] - amt, frm[1] - amt, frm[2] - amt],
        [to[0] + amt, to[1] + amt, to[2] + amt],
    )


# ── 1. NEUTRAL MANNEQUIN BASE BODY (MC pixel units: feet at Y=0, head top at Y=32) ──
skin_body = get_solid_material("MannequinBody", (0.14, 0.15, 0.17))
skin_head = get_solid_material("MannequinSkin", (0.38, 0.30, 0.25))

parts = {
    "head":      ([-4, 24, -4],   [4, 32, 4]),
    "body":      ([-4, 12, -2],   [4, 24, 2]),
    "right_arm": ([-9.6, 12, -2], [-5.6, 24, 2]),
    "left_arm":  ([5.6, 12, -2],  [9.6, 24, 2]),
    "right_leg": ([-4.8, 0, -2],  [-0.8, 12, 2]),
    "left_leg":  ([0.8, 0, -2],   [4.8, 12, 2]),
}

for pname, (f, t) in parts.items():
    mat = skin_head if pname in ("head", "right_arm", "left_arm") else skin_body
    add_mc_box(f"base_{pname}", f, t, mat)

# ── 2. LAYER 2: LEGGINGS (inflated +0.35 px, clean no-overlap gap) ───────
mat_l2 = get_tex_material(tex_l2, use_alpha=True)
f, t = inflate(*parts["body"], 0.35)
add_mc_box("l2_body", f, t, mat_l2, box_uv_64x32(16, 16, 8, 12, 4, mirror=False))
f, t = inflate(*parts["right_leg"], 0.35)
add_mc_box("l2_rleg", f, t, mat_l2, box_uv_64x32(0, 16, 4, 12, 4, mirror=False))
f, t = inflate(*parts["left_leg"], 0.35)
add_mc_box("l2_lleg", f, t, mat_l2, box_uv_64x32(0, 16, 4, 12, 4, mirror=True))

# ── 3. LAYER 1: CHESTPLATE + SLEEVES + BOOTS (inflated +0.72 px) ─────────
mat_l1 = get_tex_material(tex_l1, use_alpha=True)
f, t = inflate(*parts["body"], 0.72)
add_mc_box("l1_body", f, t, mat_l1, box_uv_64x32(16, 16, 8, 12, 4, mirror=False))
f, t = inflate(*parts["right_arm"], 0.72)
add_mc_box("l1_rarm", f, t, mat_l1, box_uv_64x32(40, 16, 4, 12, 4, mirror=False))
f, t = inflate(*parts["left_arm"], 0.72)
add_mc_box("l1_larm", f, t, mat_l1, box_uv_64x32(40, 16, 4, 12, 4, mirror=True))
f, t = inflate(*parts["right_leg"], 0.72)
add_mc_box("l1_rboot", f, t, mat_l1, box_uv_64x32(0, 16, 4, 12, 4, mirror=False))
f, t = inflate(*parts["left_leg"], 0.72)
add_mc_box("l1_lboot", f, t, mat_l1, box_uv_64x32(0, 16, 4, 12, 4, mirror=True))

# ── 4. ACTUAL 3D HELMET MODEL MOUNTED ON HEAD (CustomHeadLayer transform) ─
with open(helmet_model_path, "r", encoding="utf-8-sig") as fp:
    hmodel = json.load(fp)


def resolve_tex(tex_ref: str, tmap: dict) -> Path:
    while tex_ref.startswith("#"):
        tex_ref = tmap[tex_ref[1:]]
    ns, rel = tex_ref.split(":", 1) if ":" in tex_ref else ("minecraft", tex_ref)
    return assets_root / ns / "textures" / (rel + ".png")


head_disp = hmodel.get("display", {}).get("head", {})
h_scale = head_disp.get("scale", [1.0, 1.0, 1.0])
h_trans = head_disp.get("translation", [0.0, 0.0, 0.0])
# Vanilla CustomHeadLayer scales item space (0..16, center 8,8,8) by 0.625 * head_display.scale and mounts at head center (0, 28, 0)
eff_scale = [0.625 * s for s in h_scale]
head_center = Vector((0.0 + h_trans[0] * 0.625, 28.0 + h_trans[1] * 0.625, 0.0 + h_trans[2] * 0.625))

tmap = hmodel.get("textures", {})
for idx, el in enumerate(hmodel.get("elements", [])):
    fx, fy, fz = el["from"]
    tx, ty, tz = el["to"]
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
    rot_spec = el.get("rotation")
    if rot_spec:
        orig = Vector(rot_spec["origin"])
        rm = Matrix.Rotation(math.radians(float(rot_spec["angle"])), 3, rot_spec["axis"].upper())
        for k in c:
            c[k] = orig + (rm @ (c[k] - orig))
    # Map item space (center 8,8,8) onto player head center (0, 28, 0)
    bc = {}
    for k, v in c.items():
        centered = Vector(((v.x - 8.0) * eff_scale[0], (v.y - 8.0) * eff_scale[1], (v.z - 8.0) * eff_scale[2]))
        bc[k] = mc_to_bl(head_center + centered)

    mesh = bpy.data.meshes.new(f"helm_{idx}")
    obj = bpy.data.objects.new(f"helm_{el.get('name', idx)}", mesh)
    scene.collection.objects.link(obj)
    verts, faces, uvs, mat_indices, obj_mats = [], [], [], [], []
    for fname, fdata in el.get("faces", {}).items():
        if fname not in FACE_CORNERS:
            continue
        mat = get_tex_material(resolve_tex(fdata["texture"], tmap), use_alpha=False)
        if mat not in obj_mats:
            obj_mats.append(mat)
            mesh.materials.append(mat)
        mi = obj_mats.index(mat)
        base_v = len(verts)
        for ck in FACE_CORNERS[fname]:
            verts.append(bc[ck])
        faces.append((base_v, base_v + 1, base_v + 2, base_v + 3))
        mat_indices.append(mi)
        u1, v1, u2, v2 = fdata.get("uv", [0, 0, 16, 16])
        bu1, bu2 = u1 / 16.0, u2 / 16.0
        bv1, bv2 = 1.0 - (v1 / 16.0), 1.0 - (v2 / 16.0)
        quv = [(bu1, bv1), (bu1, bv2), (bu2, bv2), (bu2, bv1)]
        steps = (int(fdata.get("rotation", 0)) // 90) % 4
        if steps:
            quv = quv[-steps:] + quv[:-steps]
        uvs.extend(quv)
    mesh.from_pydata(verts, [], faces)
    uv_layer = mesh.uv_layers.new(name="UVMap")
    for li, uv in enumerate(uvs):
        uv_layer.data[li].uv = uv
    for pi, mi in enumerate(mat_indices):
        mesh.polygons[pi].material_index = mi
    mesh.update()

# ── 5. STUDIO LIGHTING & 3-VIEW CAMERA (Front 3/4, Front, Back 3/4) ──────
center = Vector((0.0, 0.0, 1.05))
extent = 2.35


def add_light(name, loc, energy, size, color):
    ld = bpy.data.lights.new(name=name, type="AREA")
    ld.energy = energy
    ld.size = size
    ld.color = color
    lo = bpy.data.objects.new(name, ld)
    scene.collection.objects.link(lo)
    lo.location = loc
    lo.rotation_euler = (center - lo.location).to_track_quat("-Z", "Y").to_euler()


add_light("Key",  center + Vector((2.8,  3.2, 2.6)), 380, 2.2, (1.0, 0.97, 0.93))
add_light("Fill", center + Vector((-3.0, 2.2, 1.2)), 180, 2.6, (0.84, 0.91, 1.0))
add_light("Rim",  center + Vector((-1.4, -3.5, 2.2)), 260, 2.0, (0.96, 0.98, 1.0))
add_light("BackKey", center + Vector((2.2, -3.2, 1.8)), 160, 2.2, (1.0, 0.98, 0.94))

cam_data = bpy.data.cameras.new("Cam")
cam_data.lens = 58.0
cam_obj = bpy.data.objects.new("Cam", cam_data)
scene.collection.objects.link(cam_obj)
scene.camera = cam_obj

dist = 4.65
views = [
    ("front34", Vector((0.55, 0.92, 0.16)).normalized() * dist),   # Front-Left 3/4
    ("front",   Vector((0.02, 1.00, 0.08)).normalized() * dist),   # Straight Front
    ("back34",  Vector((-0.58, -0.88, 0.18)).normalized() * dist), # Back 3/4
]

frames, tmp_paths = [], []
for vname, offset in views:
    cam_obj.location = center + offset
    cam_obj.rotation_euler = (center - cam_obj.location).to_track_quat("-Z", "Y").to_euler()
    tmp_file = out_path.parent / f"_{out_path.stem}_{vname}.png"
    scene.render.filepath = str(tmp_file)
    bpy.ops.render.render(write_still=True)
    tmp_paths.append(tmp_file)

    img = bpy.data.images.load(str(tmp_file))
    w, h = img.size
    pixels = np.flipud(np.array(img.pixels[:], dtype=np.float32).reshape((h, w, 4)))
    frames.append(np.clip(np.round(pixels * 255.0), 0, 255).astype(np.uint8))
    bpy.data.images.remove(img)

sep = np.full((frames[0].shape[0], 4, 4), (45, 50, 60, 255), dtype=np.uint8)
combined = np.concatenate([frames[0], sep, frames[1], sep, frames[2]], axis=1)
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

print(f"Rendered full armor set preview: {out_path} ({w}x{h})")
