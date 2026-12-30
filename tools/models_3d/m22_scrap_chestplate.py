"""
Model #22: scrap_chestplate — Welded Heavy Scrap Chestplate (Pechera de Chatarra)
Dedicated 64x64 pixel-art texture + ~46 3D elements matching m07_scrap_helmet.py:
- Hammered dark scrap steel cuirass with stitched brown leather collar & shoulder straps
- Heavy layered breastplate with gunmetal frame, welded oxidized scrap patch, weathered hazard caution bar & bright steel center rib
- Overlapping segmented abdominal plates + stitched leather waist belt with brass buckle
- Asymmetric heavy bolted shoulder pauldrons (hazard + rust + rivets) & forearm bracers
- Rear welded twin armor plates with bolted bright-steel dorsal cross-brace & brass bolts
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2201, bg=(24, 24, 28, 255))

    # (0, 0, 26, 28): Dark hammered scrap steel base armor
    c.register("steel", 0, 0, 26, 28)
    c.paint_metal_plate(0, 0, 26, 28, base=(78, 84, 92), rust_amount=0.22, scratches=8, bevel=True, brushed_dir="h", rivets=True)

    # (26, 0, 20, 28): Heavy oxidized orange-brown welded scrap plates with weld bead
    c.register("rust_plate", 26, 0, 20, 28)
    c.paint_metal_plate(26, 0, 20, 28, base=(126, 80, 56), rust_amount=0.56, scratches=6, bevel=True, brushed_dir="v", rivets=True)
    for y in range(2, 26):
        c.set_px(35, y, (46, 36, 32))
        c.set_px(36, y, (180, 146, 108) if y % 2 == 0 else (112, 82, 58))

    # (46, 0, 18, 28): Dark gunmetal iron frame & trim
    c.register("gunmetal", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(52, 56, 64), rust_amount=0.14, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (0, 28, 24, 16): Weathered yellow/black hazard caution plate
    c.register("hazard", 0, 28, 24, 16)
    c.paint_hazard(0, 28, 24, 16, stripe_w=3)
    c.add_noise(0, 28, 24, 16, strength=12.0)

    # (24, 28, 22, 16): Worn stitched brown leather straps & collar
    c.register("leather", 24, 28, 22, 16)
    c.paint_leather_wrap(24, 28, 22, 16, base=(96, 56, 34), band_pitch=4, diagonal=False)

    # (46, 28, 18, 16): Brass/copper rivets, bolts & buckles
    c.register("brass", 46, 28, 18, 16)
    c.paint_metal_plate(46, 28, 18, 16, base=(184, 138, 60), rust_amount=0.08, scratches=3, bevel=True)

    # (0, 44, 32, 20): Bright honed steel cross-braces & center reinforcement rib
    c.register("bright_steel", 0, 44, 32, 20)
    c.paint_metal_plate(0, 44, 32, 20, base=(142, 150, 162), rust_amount=0.06, scratches=5, bevel=True)

    # (32, 44, 32, 20): Dark padded under-gambeson / inner lining
    c.register("inner_dark", 32, 44, 32, 20)
    c.paint_leather_wrap(32, 44, 32, 20, base=(58, 40, 28), band_pitch=3, diagonal=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "scrap_chestplate_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 150, 0], "translation": [0, 2.2, 0.5], "scale": [0.46, 0.46, 0.46]},
        "thirdperson_lefthand":  {"rotation": [65, 150, 0], "translation": [0, 2.2, 0.5], "scale": [0.46, 0.46, 0.46]},
        "firstperson_righthand": {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.44, 0.44, 0.44]},
        "firstperson_lefthand":  {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.44, 0.44, 0.44]},
        "gui":                   {"rotation": [18, 200, 0], "translation": [0, 0.0, 0], "scale": [0.82, 0.82, 0.82]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.2, 0], "scale": [0.52, 0.52, 0.52]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0.2, 0], "scale": [0.88, 0.88, 0.88]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/scrap_chestplate_3d", "particle": "rustcraft:item/scrap_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — scrap_chestplate",
    )

    uv_steel = tex.region_uv("steel", 0.2)
    uv_rust = tex.region_uv("rust_plate", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_haz = tex.uv(0.2, 30.0, 23.6, 6.0)
    uv_leath = tex.region_uv("leather", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_bright = tex.region_uv("bright_steel", 0.2)
    uv_inner = tex.region_uv("inner_dark", 0.2)

    # ── 1. CORE CUIRASS, COLLAR & LEATHER WAIST BELT (9 elements) ────────
    mb.box("torso_core",     [3.90, 2.20, 5.70],  [12.10, 12.90, 10.30], uv_steel)
    mb.box("leather_collar", [5.15, 12.65, 5.85], [10.85, 14.05, 10.15], uv_leath)
    mb.box("gorget_front",   [5.40, 11.75, 5.10], [10.60, 12.95, 5.95],  uv_gun)
    # Shoulder leather harness straps & brass buckles
    mb.box("sh_strap_l",     [4.65, 11.00, 5.10], [5.95, 13.30, 10.90],  uv_leath)
    mb.box("sh_strap_r",     [10.05, 11.00, 5.10],[11.35, 13.30, 10.90], uv_leath)
    mb.box("sh_buckle_l",    [4.55, 11.20, 4.92], [6.05, 12.25, 5.45],   uv_brass)
    mb.box("sh_buckle_r",    [9.95, 11.20, 4.92], [11.45, 12.25, 5.45],  uv_brass)
    # Heavy stitched leather belt & brass center buckle
    mb.box("waist_belt",     [3.65, 1.75, 5.35],  [12.35, 3.30, 10.65],  uv_leath)
    mb.box("waist_buckle",   [6.80, 1.85, 4.98],  [9.20, 3.20, 5.55],    uv_brass)

    # ── 2. HEAVY WELDED BREASTPLATE & ABDOMINAL PLATES (12 elements) ─────
    mb.box("chest_frame",    [4.15, 6.25, 4.95],  [11.85, 11.45, 5.85],  uv_gun)
    mb.box("chest_rust_l",   [4.50, 6.60, 4.60],  [8.15, 11.10, 5.15],   uv_rust)
    mb.box("chest_rust_r",   [8.05, 6.60, 4.65],  [11.50, 11.10, 5.15],  uv_steel)
    # Weathered hazard caution strip on upper-left pectoral (echoing helmet!)
    mb.box("chest_hazard",   [4.55, 9.65, 4.42],  [8.85, 10.85, 4.78],   uv_haz)
    # Center bright honed steel reinforcement rib
    mb.box("chest_rib",      [7.10, 7.35, 4.35],  [8.90, 9.75, 4.85],    uv_bright)
    # 4 prominent 3D brass rivets on breastplate corners
    for nm, rx, ry in [
        ("c_riv_tl", 4.55, 10.45), ("c_riv_tr", 10.90, 10.45),
        ("c_riv_bl", 4.55, 6.80),  ("c_riv_br", 10.90, 6.80),
    ]:
        mb.box(nm, [rx, ry, 4.35], [rx + 0.52, ry + 0.52, 4.72], uv_brass)
    # Layered abdominal belly plates + side iron clasp bands
    mb.box("belly_plate_1",  [4.35, 4.65, 4.90],  [11.65, 6.35, 5.75],   uv_steel)
    mb.box("belly_plate_2",  [4.65, 3.25, 5.05],  [11.35, 4.80, 5.80],   uv_rust)
    mb.box("side_clasp_l",   [3.50, 5.30, 6.10],  [4.05, 6.50, 9.90],    uv_gun)
    mb.box("side_clasp_r",   [11.95, 5.30, 6.10], [12.50, 6.50, 9.90],   uv_gun)

    # ── 3. ASYMMETRIC PAULDRONS & FOREARM BRACERS (16 elements) ──────────
    # Left arm (-X): heavy rusted pauldron with hazard strip & brass bolts
    orig_l = [3.40, 11.40, 8.00]
    mb.box("pauldron_l_top", [0.65, 10.00, 5.50], [4.35, 13.45, 10.50],  uv_rust)
    mb.box("pauldron_l_rim", [0.45, 9.55, 5.35],  [4.15, 10.30, 10.65],  uv_gun)
    mb.box("pauldron_l_haz", [0.48, 10.45, 6.10], [0.85, 11.75, 9.90],   uv_haz)
    mb.box("pauldron_l_b1",  [0.40, 12.35, 6.35], [0.85, 12.90, 6.90],   uv_brass)
    mb.box("pauldron_l_b2",  [0.40, 12.35, 9.10], [0.85, 12.90, 9.65],   uv_brass)
    mb.box("sleeve_l",       [1.15, 5.85, 6.35],  [3.75, 10.20, 9.65],   uv_inner, rot=(orig_l, "z", -22.5))
    mb.box("bracer_l",       [0.85, 3.60, 6.05],  [4.00, 6.75, 9.95],    uv_steel, rot=(orig_l, "z", -22.5))
    mb.box("bracer_l_rim",   [0.75, 3.35, 5.95],  [4.10, 4.10, 10.05],   uv_bright,rot=(orig_l, "z", -22.5))

    # Right arm (+X): multi-plate steel pauldron with bright edge & bolted bracer
    orig_r = [12.60, 11.40, 8.00]
    mb.box("pauldron_r_top", [11.65, 10.00, 5.50],[15.35, 13.45, 10.50], uv_steel)
    mb.box("pauldron_r_pat", [14.90, 10.50, 6.00],[15.55, 13.00, 10.00], uv_rust)
    mb.box("pauldron_r_rim", [11.85, 9.55, 5.35], [15.55, 10.30, 10.65], uv_gun)
    mb.box("pauldron_r_b1",  [15.35, 12.25, 6.45],[15.75, 12.80, 7.00],  uv_brass)
    mb.box("pauldron_r_b2",  [15.35, 12.25, 9.00],[15.75, 12.80, 9.55],  uv_brass)
    mb.box("sleeve_r",       [12.25, 5.85, 6.35], [14.85, 10.20, 9.65],  uv_inner, rot=(orig_r, "z", 22.5))
    mb.box("bracer_r",       [12.00, 3.60, 6.05], [15.15, 6.75, 9.95],   uv_steel, rot=(orig_r, "z", 22.5))
    mb.box("bracer_r_rim",   [11.90, 3.35, 5.95], [15.25, 4.10, 10.05],  uv_bright,rot=(orig_r, "z", 22.5))

    # ── 4. REAR WELDED PLATES & BRIGHT STEEL DORSAL CROSS-BRACE (9 elements)
    mb.box("back_plate_l",   [4.35, 4.40, 10.15], [7.95, 12.00, 11.00],  uv_rust)
    mb.box("back_plate_r",   [8.05, 4.40, 10.15], [11.65, 12.00, 11.00], uv_gun)
    mb.box("back_spine_weld",[7.65, 4.30, 10.55], [8.35, 12.10, 11.18],  uv_steel)
    mb.box("back_cross_bar", [4.25, 8.70, 10.80], [11.75, 10.30, 11.45], uv_bright)
    for i, bx in enumerate([4.85, 7.72, 10.60]):
        mb.box(f"back_bolt_{i}", [bx, 9.20, 11.28], [bx + 0.56, 9.78, 11.65], uv_brass)
    mb.box("back_belt_buck", [6.85, 1.85, 10.45], [9.15, 3.20, 10.95],   uv_brass)
    mb.box("back_low_patch", [5.20, 3.35, 10.15], [10.80, 4.75, 10.85],  uv_steel)

    out_json = MODELS_DIR / "scrap_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
