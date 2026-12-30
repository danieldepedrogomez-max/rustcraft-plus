"""
Model #23: scrap_leggings — Welded Heavy Scrap Greaves (Grebas de Chatarra)
Dedicated 64x64 pixel-art texture + ~38 3D elements matching m07_scrap_helmet.py:
- Stitched brown leather belt with oversized brass buckle & riveted hanging iron/rust tassets
- Hammered dark steel armored legs with welded oxidized outer thigh plates & leather wrap straps
- Heavy bolted gunmetal kneepads with bright honed steel ridge bars & 4 brass corner bolts each
- Riveted lower shin armor plates & rear leather flex-straps with brass clasps
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2301, bg=(24, 24, 28, 255))

    # (0, 0, 26, 32): Dark hammered scrap steel greaves
    c.register("steel", 0, 0, 26, 32)
    c.paint_metal_plate(0, 0, 26, 32, base=(78, 84, 92), rust_amount=0.22, scratches=8, bevel=True, brushed_dir="v", rivets=True)

    # (26, 0, 20, 32): Heavy oxidized welded rust patches with horizontal weld seam
    c.register("rust_plate", 26, 0, 20, 32)
    c.paint_metal_plate(26, 0, 20, 32, base=(126, 80, 56), rust_amount=0.56, scratches=5, bevel=True, brushed_dir="h", rivets=True)
    for x in range(28, 44):
        c.set_px(x, 15, (46, 36, 32))
        c.set_px(x, 16, (180, 146, 108) if x % 2 == 0 else (112, 82, 58))

    # (46, 0, 18, 32): Dark gunmetal kneepads & tasset trim
    c.register("gunmetal", 46, 0, 18, 32)
    c.paint_metal_plate(46, 0, 18, 32, base=(52, 56, 64), rust_amount=0.14, scratches=4, bevel=True, brushed_dir="h", rivets=True)

    # (0, 32, 24, 32): Worn stitched brown leather belt & leg straps
    c.register("leather", 0, 32, 24, 32)
    c.paint_leather_wrap(0, 32, 24, 32, base=(96, 56, 34), band_pitch=4, diagonal=False)

    # (24, 32, 20, 32): Brass rivets, bolts & belt buckle
    c.register("brass", 24, 32, 20, 32)
    c.paint_metal_plate(24, 32, 20, 32, base=(184, 138, 60), rust_amount=0.08, scratches=3, bevel=True)

    # (44, 32, 20, 32): Bright honed steel knee ridge & trim
    c.register("bright_steel", 44, 32, 20, 32)
    c.paint_metal_plate(44, 32, 20, 32, base=(142, 150, 162), rust_amount=0.06, scratches=4, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "scrap_leggings_3d.png"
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
        textures={"0": "rustcraft:item/scrap_leggings_3d", "particle": "rustcraft:item/scrap_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — scrap_leggings",
    )

    uv_steel = tex.region_uv("steel", 0.2)
    uv_rust = tex.region_uv("rust_plate", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_leath = tex.region_uv("leather", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_bright = tex.region_uv("bright_steel", 0.2)

    # ── 1. LEATHER WAIST BELT, BRASS BUCKLE & IRON TASSETS (10 elements) ─
    mb.box("pelvis_core",    [3.85, 9.75, 5.85],  [12.15, 12.55, 10.15], uv_gun)
    mb.box("leather_belt",   [3.40, 12.15, 5.45], [12.60, 14.05, 10.55], uv_leath)
    mb.box("belt_buckle",    [6.65, 12.25, 5.02], [9.35, 13.95, 5.60],   uv_brass)
    mb.box("belt_prong",     [7.68, 12.60, 4.88], [8.32, 13.60, 5.18],   uv_gun)
    # Hanging riveted armor tassets (front left rust, front right steel, rear steel, side hips)
    mb.box("tasset_fl",      [3.95, 9.55, 5.20],  [7.35, 12.15, 5.95],   uv_rust)
    mb.box("tasset_fr",      [8.65, 9.55, 5.20],  [12.05, 12.15, 5.95],  uv_steel)
    mb.box("tasset_back",    [4.40, 9.75, 10.05], [11.60, 12.20, 10.80], uv_steel)
    mb.box("tasset_hip_l",   [3.15, 9.80, 6.20],  [3.95, 12.25, 9.80],   uv_rust)
    mb.box("tasset_hip_r",   [12.05, 9.80, 6.20], [12.85, 12.25, 9.80],  uv_gun)
    mb.box("groin_guard",    [7.15, 9.35, 5.15],  [8.85, 12.05, 5.85],   uv_gun)

    # ── 2. ARMORED LEGS, LEATHER STRAPS & OUTER RUST PLATES (14 elements) ─
    for side, x0, x1, outer_sign in [("l", 3.70, 7.55, -1), ("r", 8.45, 12.30, 1)]:
        mb.box(f"thigh_{side}",       [x0, 5.80, 5.95], [x1, 10.10, 10.05], uv_steel)
        mb.box(f"shin_{side}",        [x0 + 0.12, 1.80, 6.10], [x1 - 0.12, 6.00, 9.90], uv_steel)
        mb.box(f"shin_plate_{side}",  [x0 + 0.35, 2.25, 5.55], [x1 - 0.35, 4.95, 6.20], uv_rust)
        mb.box(f"thigh_strap_{side}", [x0 - 0.18, 8.30, 5.78], [x1 + 0.18, 9.25, 10.22], uv_leath)
        mb.box(f"rear_strap_{side}",  [x0 - 0.14, 5.55, 9.75], [x1 + 0.14, 6.65, 10.35], uv_leath)
        mb.box(f"rear_buck_{side}",   [(x0 + x1) * 0.5 - 0.55, 5.65, 10.18], [(x0 + x1) * 0.5 + 0.55, 6.55, 10.55], uv_brass)
        # Welded outer oxidized thigh plate
        ox0 = (x0 - 0.45) if outer_sign < 0 else (x1 - 0.05)
        ox1 = (x0 + 0.05) if outer_sign < 0 else (x1 + 0.45)
        mb.box(f"outer_plate_{side}", [ox0, 6.05, 6.40], [ox1, 9.35, 9.60], uv_rust)

    # ── 3. HEAVY BOLTED GUNMETAL KNEEPADS WITH BRIGHT RIDGE (14 elements) ─
    for side, x0, x1 in [("l", 3.95, 7.30), ("r", 8.70, 12.05)]:
        mb.box(f"knee_base_{side}",  [x0, 4.85, 5.20], [x1, 7.55, 6.15], uv_gun)
        mb.box(f"knee_ridge_{side}", [x0 + 0.35, 5.75, 4.88], [x1 - 0.35, 6.65, 5.40], uv_bright)
        # 4 brass corner bolts per kneepad
        for bnm, bx, by in [
            ("tl", x0 + 0.18, 6.95), ("tr", x1 - 0.62, 6.95),
            ("bl", x0 + 0.18, 5.02), ("br", x1 - 0.62, 5.02),
        ]:
            mb.box(f"k_bolt_{side}_{bnm}", [bx, by, 4.98], [bx + 0.44, by + 0.44, 5.32], uv_brass)
        # Lower ankle iron rim
        mb.box(f"ankle_rim_{side}",  [x0 + 0.05, 1.55, 5.95], [x1 - 0.05, 2.25, 10.05], uv_gun)

    out_json = MODELS_DIR / "scrap_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
