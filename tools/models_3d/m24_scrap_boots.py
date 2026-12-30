"""
Model #24: scrap_boots — Welded Heavy Scrap Armored Boots (Botas de Chatarra)
Dedicated 64x64 pixel-art texture + ~38 3D elements matching m07_scrap_helmet.py:
- Pair of heavy welded scrap steel boots with gunmetal armored lugged soles
- Honed bright steel armored toe caps with bolted brass studs
- Welded oxidized rust outer ankle plates & stitched brown leather upper cuffs
- Instep leather cinch straps with brass buckles & reinforced heel spurs
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2401, bg=(24, 24, 28, 255))

    # (0, 0, 26, 32): Dark hammered scrap steel boot body
    c.register("steel", 0, 0, 26, 32)
    c.paint_metal_plate(0, 0, 26, 32, base=(78, 84, 92), rust_amount=0.22, scratches=6, bevel=True, brushed_dir="v", rivets=True)

    # (26, 0, 20, 32): Heavy oxidized welded rust outer plates
    c.register("rust_plate", 26, 0, 20, 32)
    c.paint_metal_plate(26, 0, 20, 32, base=(126, 80, 56), rust_amount=0.55, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (46, 0, 18, 32): Heavy gunmetal armored sole & heel
    c.register("gunmetal", 46, 0, 18, 32)
    c.paint_metal_plate(46, 0, 18, 32, base=(44, 48, 54), rust_amount=0.14, scratches=4, bevel=True)

    # (0, 32, 24, 32): Worn stitched brown leather upper collar & instep straps
    c.register("leather", 0, 32, 24, 32)
    c.paint_leather_wrap(0, 32, 24, 32, base=(96, 56, 34), band_pitch=4, diagonal=False)

    # (24, 32, 20, 32): Bright honed steel armored toe cap
    c.register("bright_steel", 24, 32, 20, 32)
    c.paint_metal_plate(24, 32, 20, 32, base=(142, 150, 162), rust_amount=0.08, scratches=4, bevel=True)

    # (44, 32, 20, 32): Brass buckles & rivets
    c.register("brass", 44, 32, 20, 32)
    c.paint_metal_plate(44, 32, 20, 32, base=(184, 138, 60), rust_amount=0.08, scratches=3, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "scrap_boots_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 145, 0], "translation": [0, 2.2, 0.5], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [65, 145, 0], "translation": [0, 2.2, 0.5], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 140, 0], "translation": [0.8, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 140, 0], "translation": [0.8, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [22, 208, 0], "translation": [0, 1.2, 0], "scale": [0.92, 0.92, 0.92]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.56, 0.56, 0.56]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 1.0, 0], "scale": [0.94, 0.94, 0.94]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/scrap_boots_3d", "particle": "rustcraft:item/scrap_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — scrap_boots",
    )

    uv_steel = tex.region_uv("steel", 0.2)
    uv_rust = tex.region_uv("rust_plate", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_leath = tex.region_uv("leather", 0.2)
    uv_bright = tex.region_uv("bright_steel", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)

    # Left & right armored scrap boots (19 elements each = 38 total)
    for side, cx, outer_sign in [("l", 4.75, -1), ("r", 11.25, 1)]:
        x0, x1 = cx - 2.35, cx + 2.35
        # 1. Heavy gunmetal armored sole & steel cleats
        mb.box(f"sole_base_{side}",   [x0 - 0.22, 1.40, 3.15], [x1 + 0.22, 2.75, 11.95], uv_gun)
        mb.box(f"cleat_front_{side}", [x0 - 0.10, 0.95, 3.45], [x1 + 0.10, 1.50, 6.20],  uv_gun)
        mb.box(f"cleat_heel_{side}",  [x0 - 0.10, 0.95, 9.15], [x1 + 0.10, 1.50, 11.75], uv_gun)

        # 2. Steel foot chassis + bright honed steel armored toe cap with brass studs
        mb.box(f"foot_body_{side}",   [x0, 2.65, 4.10],        [x1, 5.20, 11.55],        uv_steel)
        mb.box(f"toe_armor_{side}",   [x0 - 0.08, 2.70, 3.25], [x1 + 0.08, 4.95, 6.05],  uv_bright)
        mb.box(f"toe_crest_{side}",   [x0 + 0.55, 4.75, 4.00], [x1 - 0.55, 5.45, 6.55],  uv_bright)
        mb.box(f"toe_stud_l_{side}",  [x0 + 0.25, 3.70, 3.08], [x0 + 0.72, 4.18, 3.40],  uv_brass)
        mb.box(f"toe_stud_r_{side}",  [x1 - 0.72, 3.70, 3.08], [x1 - 0.25, 4.18, 3.40],  uv_brass)
        mb.box(f"heel_guard_{side}",  [x0 - 0.12, 2.65, 10.25],[x1 + 0.12, 6.10, 11.88], uv_gun)

        # 3. Armored steel shaft & welded front shin plate
        mb.box(f"shaft_{side}",       [x0 + 0.05, 5.00, 6.45], [x1 - 0.05, 9.55, 11.45], uv_steel)
        mb.box(f"shin_guard_{side}",  [x0 + 0.25, 5.20, 6.05], [x1 - 0.25, 9.35, 6.75],  uv_rust)

        # 4. Stitched brown leather upper cuff lining & inner opening
        mb.box(f"cuff_leath_{side}",  [x0 - 0.15, 9.40, 6.25], [x1 + 0.15, 11.45, 11.65], uv_leath)
        mb.box(f"inner_top_{side}",   [x0 + 0.55, 11.25, 7.00],[x1 - 0.55, 11.62, 10.90], uv_gun)

        # 5. Instep leather strap, brass buckle, welded outer rust plate & brass rivets
        mb.box(f"ankle_strap_{side}", [x0 - 0.18, 7.15, 6.10], [x1 + 0.18, 8.25, 11.68], uv_leath)
        mb.box(f"front_buck_{side}",  [cx - 0.90, 7.05, 5.75], [cx + 0.90, 8.35, 6.32],  uv_brass)

        ox0 = (x0 - 0.38) if outer_sign < 0 else (x1 - 0.04)
        ox1 = (x0 + 0.04) if outer_sign < 0 else (x1 + 0.38)
        mb.box(f"outer_rust_{side}",  [ox0, 3.65, 6.70],       [ox1, 9.05, 10.85],       uv_rust)
        rx0 = (x0 - 0.52) if outer_sign < 0 else (x1 + 0.10)
        rx1 = (x0 - 0.10) if outer_sign < 0 else (x1 + 0.52)
        mb.box(f"outer_riv1_{side}",  [rx0, 7.90, 7.45],       [rx1, 8.42, 7.98],        uv_brass)
        mb.box(f"outer_riv2_{side}",  [rx0, 4.35, 9.45],       [rx1, 4.88, 9.98],        uv_brass)
        mb.box(f"heel_spur_{side}",   [cx - 0.75, 2.85, 11.75],[cx + 0.75, 4.10, 12.25], uv_bright)

    out_json = MODELS_DIR / "scrap_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
