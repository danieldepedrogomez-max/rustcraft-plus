"""
Model #20: hazmat_leggings — Industrial NBC Hazmat Trousers (Pantalones Hazmat)
Dedicated 64x64 pixel-art texture + ~36 3D elements matching m06_hazmat_mask.py:
- Molded black rubber utility belt with steel buckle, front clip pouches & rear sample kit
- Contoured yellow rubberized trouser legs with heat-welded vertical seams & subtle mud weathering
- Side thigh cargo pockets with black rubber storm flaps & steel fasteners
- Articulated molded black rubber kneepads with brushed steel corner rivets & wrap-around knee straps
- Sealed lower ankle gaiter cuffs ready to lock onto NBC boots
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2001, bg=(24, 24, 28, 255))

    # (0, 0, 28, 32): Industrial hazmat yellow rubberized fabric with vertical taped seam & lower grime
    c.register("suit_yellow", 0, 0, 28, 32)
    c.paint_metal_plate(0, 0, 28, 32, base=(222, 174, 34), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="v", rivets=False)
    for y in range(2, 30):
        c.blend_px(14, y, (98, 74, 20), 0.58)
        c.blend_px(15, y, (248, 214, 86), 0.30)
    for y in range(24, 32):
        for x in range(0, 28):
            c.blend_px(x, y, (68, 56, 26), (y - 23) * 0.055)

    # (28, 0, 18, 32): Darker weathered yellow cargo pocket fabric
    c.register("pocket_yellow", 28, 0, 18, 32)
    c.paint_metal_plate(28, 0, 18, 32, base=(192, 146, 26), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v", rivets=False)

    # (46, 0, 18, 32): Heavy matte black rubber belt, kneepads & straps
    c.register("rubber_black", 46, 0, 18, 32)
    c.paint_metal_plate(46, 0, 18, 32, base=(40, 44, 50), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (0, 32, 24, 32): Molded kneepad textured charcoal rubber with ridges
    c.register("kneepad", 0, 32, 24, 32)
    c.paint_metal_plate(0, 32, 24, 32, base=(48, 54, 62), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=True)
    for y in (42, 48, 54):
        c.fill_rect(3, y, 18, 2, (26, 28, 34))
        c.fill_rect(3, y + 2, 18, 1, (82, 90, 102))

    # (24, 32, 20, 32): Brushed steel buckles, fasteners & rivets
    c.register("steel", 24, 32, 20, 32)
    c.paint_metal_plate(24, 32, 20, 32, base=(128, 136, 146), rust_amount=0.0, scratches=3, bevel=True)

    # (44, 32, 20, 32): Dark slate technical pouch with yellow chemical tag
    c.register("pouch", 44, 32, 20, 32)
    c.paint_metal_plate(44, 32, 20, 32, base=(52, 58, 66), rust_amount=0.0, scratches=2, bevel=True)
    c.fill_rect(48, 44, 12, 4, (226, 178, 32))
    c.add_noise(48, 44, 12, 4, strength=7.0)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "hazmat_leggings_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 150, 0], "translation": [0, 2.0, 0.5], "scale": [0.46, 0.46, 0.46]},
        "thirdperson_lefthand":  {"rotation": [65, 150, 0], "translation": [0, 2.0, 0.5], "scale": [0.46, 0.46, 0.46]},
        "firstperson_righthand": {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.44, 0.44, 0.44]},
        "firstperson_lefthand":  {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.44, 0.44, 0.44]},
        "gui":                   {"rotation": [18, 200, 0], "translation": [0, 0.0, 0], "scale": [0.85, 0.85, 0.85]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.54, 0.54, 0.54]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0.0, 0], "scale": [0.90, 0.90, 0.90]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/hazmat_leggings_3d", "particle": "rustcraft:item/hazmat_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — hazmat_leggings",
    )

    uv_suit = tex.region_uv("suit_yellow", 0.2)
    uv_pock = tex.region_uv("pocket_yellow", 0.2)
    uv_rub = tex.region_uv("rubber_black", 0.2)
    uv_knee = tex.region_uv("kneepad", 0.2)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_pouch = tex.region_uv("pouch", 0.2)

    # ── 1. PELVIS & RUBBER UTILITY BELT WITH POUCHES (8 elements) ────────
    mb.box("pelvis_core",    [3.80, 9.70, 5.85],  [12.20, 12.60, 10.15], uv_suit)
    mb.box("waist_belt",     [3.45, 12.20, 5.50], [12.55, 14.00, 10.50], uv_rub)
    mb.box("belt_buckle",    [6.80, 12.35, 5.12], [9.20, 13.85, 5.65],   uv_steel)
    mb.box("belt_pin",       [7.70, 12.65, 4.98], [8.30, 13.55, 5.25],   uv_rub)
    mb.box("front_pouch_l",  [4.05, 11.75, 5.15], [5.85, 13.80, 5.85],   uv_pouch)
    mb.box("front_pouch_r",  [10.15, 11.75, 5.15],[11.95, 13.80, 5.85],  uv_pouch)
    mb.box("rear_kit_box",   [5.65, 11.65, 10.25],[10.35, 13.95, 11.45], uv_pouch)
    mb.box("rear_kit_clasp", [7.35, 12.40, 11.35],[8.65, 13.25, 11.65],  uv_steel)

    # ── 2. LEFT & RIGHT TROUSER LEGS + SEALS (10 elements) ───────────────
    # Left leg (-X: 3.70..7.55), Right leg (+X: 8.45..12.30)
    for side, x0, x1 in [("l", 3.70, 7.55), ("r", 8.45, 12.30)]:
        mb.box(f"leg_upper_{side}",  [x0, 5.80, 5.95], [x1, 10.20, 10.05], uv_suit)
        mb.box(f"leg_lower_{side}",  [x0 + 0.15, 1.85, 6.10], [x1 - 0.15, 6.10, 9.90], uv_suit)
        # Upper thigh black harness strap
        mb.box(f"thigh_strap_{side}",[x0 - 0.18, 8.70, 5.78], [x1 + 0.18, 9.60, 10.22], uv_rub)
        # Knee strap wrapping around back
        mb.box(f"knee_strap_{side}", [x0 - 0.15, 5.55, 5.85], [x1 + 0.15, 6.55, 10.15], uv_rub)
        # Sealed ankle cuff ring
        mb.box(f"ankle_cuff_{side}", [x0 + 0.05, 1.55, 5.95], [x1 - 0.05, 2.35, 10.05], uv_rub)

    # ── 3. ARTICULATED KNEEPADS & RIVETS (10 elements) ───────────────────
    for side, x0, x1 in [("l", 4.05, 7.20), ("r", 8.80, 11.95)]:
        mb.box(f"kneepad_{side}",     [x0, 4.75, 5.25], [x1, 7.40, 6.10], uv_knee)
        mb.box(f"kneepad_cap_{side}", [x0 + 0.45, 5.35, 5.02], [x1 - 0.45, 6.80, 5.45], uv_rub)
        mb.box(f"k_riv_t_{side}",     [x0 + 0.25, 6.85, 5.10], [x0 + 0.75, 7.25, 5.35], uv_steel)
        mb.box(f"k_riv_b_{side}",     [x1 - 0.75, 4.90, 5.10], [x1 - 0.25, 5.30, 5.35], uv_steel)
        mb.box(f"thigh_buckle_{side}",[(x0 + x1) * 0.5 - 0.45, 8.65, 5.58], [(x0 + x1) * 0.5 + 0.45, 9.65, 5.95], uv_steel)

    # ── 4. OUTER THIGH CARGO POCKETS & FLAPS (8 elements) ────────────────
    # Left outer pocket (-X)
    mb.box("cargo_l_body",   [3.05, 6.80, 6.60],  [3.80, 9.50, 9.40],   uv_pock)
    mb.box("cargo_l_flap",   [2.92, 8.80, 6.50],  [3.82, 9.65, 9.50],   uv_rub)
    mb.box("cargo_l_snap",   [2.78, 8.95, 7.65],  [3.05, 9.45, 8.35],   uv_steel)
    mb.box("seam_l",         [3.52, 2.30, 7.72],  [3.78, 12.15, 8.28],  uv_rub)

    # Right outer pocket (+X)
    mb.box("cargo_r_body",   [12.20, 6.80, 6.60], [12.95, 9.50, 9.40],  uv_pock)
    mb.box("cargo_r_flap",   [12.18, 8.80, 6.50], [13.08, 9.65, 9.50],  uv_rub)
    mb.box("cargo_r_snap",   [12.95, 8.95, 7.65], [13.22, 9.45, 8.35],  uv_steel)
    mb.box("seam_r",         [12.22, 2.30, 7.72], [12.48, 12.15, 8.28], uv_rub)

    out_json = MODELS_DIR / "hazmat_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
