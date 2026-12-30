"""
Model #9: landmine_3d — Industrial Pressure Landmine (Mina Terrestre)
Dedicated 64x64 pixel-art texture + ~30 3D elements (upgraded from 1 flat box!):
- True octagonal chamfered military-olive & rusted steel mine casing resting at Y=0
- 4 diagonal ground-anchor claws (+45/-45 deg) with bolts
- Raised octagonal pressure plate with non-slip tread, brass center fuse plug & 4 trigger prongs
- 8 perimeter locking bolts around upper rim + folded side carrying handle
- Armed glowing red indicator LED inside steel guard cage
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=909, bg=(24, 24, 28, 255))

    # (0, 0, 28, 28): Military olive-drab weathered steel casing with scuffs & rust
    c.register("olive_metal", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(74, 86, 62), rust_amount=0.22, scratches=7, bevel=True, brushed_dir="h", rivets=True)

    # (28, 0, 20, 28): Dark ribbed pressure plate top (non-slip radial/cross tread)
    c.register("plate_tread", 28, 0, 20, 28)
    c.paint_metal_plate(28, 0, 20, 28, base=(58, 66, 54), rust_amount=0.14, scratches=4, bevel=True)
    for ty in range(3, 25, 3):
        for tx in range(30, 46, 3):
            c.fill_rect(tx, ty, 2, 1, (96, 106, 90))
            c.fill_rect(tx, ty + 1, 2, 1, (26, 30, 26))

    # (48, 0, 16, 28): Dark cast iron (claws, handle, collar)
    c.register("cast_iron", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(48, 52, 58), rust_amount=0.16, scratches=4, bevel=True)

    # (0, 28, 28, 18): Warning yellow/black hazard rim band
    c.register("hazard", 0, 28, 28, 18)
    c.paint_hazard(0, 28, 28, 18, stripe_w=3)
    c.add_noise(0, 28, 28, 18, strength=10.0)

    # (28, 28, 18, 18): Brass fuse plug & bolts
    c.register("brass", 28, 28, 18, 18)
    c.paint_metal_plate(28, 28, 18, 18, base=(186, 142, 62), rust_amount=0.06, scratches=2, bevel=True)

    # (46, 28, 18, 18): Brushed steel prongs & perimeter screws
    c.register("steel", 46, 28, 18, 18)
    c.paint_metal_plate(46, 28, 18, 18, base=(138, 146, 156), rust_amount=0.08, scratches=3, bevel=True)

    # (0, 46, 20, 18): Glowing armed red LED beacon
    c.register("led_red", 0, 46, 20, 18)
    c.fill_rect(0, 46, 20, 18, (235, 34, 28))
    c.fill_rect(4, 50, 12, 10, (255, 118, 92))
    c.bevel_rect(0, 46, 20, 18, 0.72, 0.72)

    # (20, 46, 44, 18): Heavy rusted steel skirt / underside rim
    c.register("rust_rim", 20, 46, 44, 18)
    c.paint_metal_plate(20, 46, 44, 18, base=(112, 72, 52), rust_amount=0.52, scratches=6, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "landmine_3d_hd.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [60, 45, 0], "translation": [0, 3.0, 1.5], "scale": [0.52, 0.52, 0.52]},
        "thirdperson_lefthand":  {"rotation": [60, 45, 0], "translation": [0, 3.0, 1.5], "scale": [0.52, 0.52, 0.52]},
        "firstperson_righthand": {"rotation": [18, 45, 0], "translation": [0.5, 4.0, 0.5], "scale": [0.56, 0.56, 0.56]},
        "firstperson_lefthand":  {"rotation": [18, 45, 0], "translation": [0.5, 4.0, 0.5], "scale": [0.56, 0.56, 0.56]},
        "gui":                   {"rotation": [45, 225, 0], "translation": [0, 2.8, 0], "scale": [0.84, 0.84, 0.84]},
        "ground":                {"rotation": [0, 0, 0], "translation": [0, 2.5, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/landmine_3d_hd", "particle": "rustcraft:block/landmine_3d_hd"},
        display=display,
        credit="RustCraft+ HD 3D Model — landmine_3d",
    )

    uv_olive = tex.region_uv("olive_metal", 0.2)
    uv_tread = tex.region_uv("plate_tread", 0.2)
    uv_iron = tex.region_uv("cast_iron", 0.2)
    uv_haz = tex.uv(0.2, 30.0, 27.6, 5.0)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_led = tex.region_uv("led_red", 0.2)
    uv_rust = tex.region_uv("rust_rim", 0.2)

    # Helper: true convex octagon cylinder built from 4 thin intersecting slabs (0, 90, 45, -45 deg)
    def add_octagon(prefix: str, cx: float, cz: float, r: float, y0: float, y1: float, uv_spec):
        # Side of regular octagon of inradius r is s = 2 * r * tan(22.5 deg) ≈ 0.8284 * r
        half_s = r * 0.4142
        eps = 0.006  # Prevent z-fighting on coplanar top/bottom faces
        mb.box(f"{prefix}_0",  [cx - r, y0, cz - half_s], [cx + r, y1, cz + half_s], uv_spec)
        mb.box(f"{prefix}_90", [cx - half_s, y0 + eps, cz - r], [cx + half_s, y1 - eps, cz + r], uv_spec)
        mb.box(f"{prefix}_45", [cx - r, y0 + 2*eps, cz - half_s], [cx + r, y1 - 2*eps, cz + half_s], uv_spec,
               rot=([cx, (y0 + y1) * 0.5, cz], "y", 45.0))
        mb.box(f"{prefix}_m45",[cx - r, y0 + 3*eps, cz - half_s], [cx + r, y1 - 3*eps, cz + half_s], uv_spec,
               rot=([cx, (y0 + y1) * 0.5, cz], "y", -45.0))

    # ── 1. TRUE CONVEX OCTAGONAL MINE BODY (resting at Y=0) ──────────────
    add_octagon("skirt", 8.0, 8.0, 6.20, 0.00, 0.85, uv_rust)
    add_octagon("body",  8.0, 8.0, 5.75, 0.85, 2.35, uv_olive)
    add_octagon("waist", 8.0, 8.0, 5.86, 1.15, 1.85, uv_haz)

    # ── 2. 4 DIAGONAL GROUND-ANCHOR CLAWS & CARRY HANDLE (4 elements) ────
    mb.box("claw_bar_1",     [1.10, 0.00, 7.20],  [14.90, 0.60, 8.80], uv_iron,
           rot=([8.0, 0.30, 8.0], "y", 45.0))
    mb.box("claw_bar_2",     [1.10, 0.00, 7.20],  [14.90, 0.60, 8.80], uv_iron,
           rot=([8.0, 0.30, 8.0], "y", -45.0))
    # Side folded steel carry handle loop on +Z
    mb.box("handle_lugs",    [6.10, 0.85, 13.45], [9.90, 1.55, 14.35], uv_iron)
    mb.box("handle_bar",     [5.90, 0.90, 14.25], [10.10, 1.45, 14.85], uv_steel)

    # ── 3. RAISED OCTAGONAL PRESSURE PLATE & FUSE CAP ────────────────────
    mb.box("plate_collar",   [5.10, 2.35, 5.10],  [10.90, 2.75, 10.90], uv_iron)
    add_octagon("plate", 8.0, 8.0, 4.05, 2.70, 3.45, uv_tread)
    # Central brass fuse plug & cap
    mb.box("fuse_ring",      [6.85, 3.45, 6.85],  [9.15, 3.85, 9.15], uv_brass)
    mb.box("fuse_pin",       [7.40, 3.85, 7.40],  [8.60, 4.18, 8.60], uv_steel)

    # ── 4. 4 TRIGGER PRONGS + 8 PERIMETER BOLTS + ARMED LED ──────────────
    for nm, px, pz in [
        ("prong_n", 7.65, 4.75), ("prong_s", 7.65, 10.55),
        ("prong_w", 4.75, 7.65), ("prong_e", 10.55, 7.65),
    ]:
        mb.box(nm, [px, 3.45, pz], [px + 0.70, 4.05, pz + 0.70], uv_steel)

    # 8 perimeter casing bolts
    for nm, bx, bz in [
        ("bolt_n", 7.72, 2.65), ("bolt_s", 7.72, 12.80),
        ("bolt_w", 2.65, 7.72), ("bolt_e", 12.80, 7.72),
        ("bolt_nw", 4.10, 4.10), ("bolt_ne", 11.35, 4.10),
        ("bolt_sw", 4.10, 11.35), ("bolt_se", 11.35, 11.35),
    ]:
        mb.box(nm, [bx, 2.35, bz], [bx + 0.56, 2.70, bz + 0.56], uv_brass)

    # Armed glowing red LED + protective housing on -Z front rim
    mb.box("led_cage",       [7.15, 2.35, 2.45],  [8.85, 3.05, 3.85], uv_iron)
    mb.box("led_bulb",       [7.45, 2.65, 2.65],  [8.55, 3.28, 3.55], uv_led, shade=False)

    out_json = MODELS_DIR / "landmine_3d.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
