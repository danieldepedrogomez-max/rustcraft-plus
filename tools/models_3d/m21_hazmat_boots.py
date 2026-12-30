"""
Model #21: hazmat_boots — Industrial NBC Hazmat Chemical Boots (Botas Hazmat)
Dedicated 64x64 pixel-art texture + ~36 3D elements matching m06_hazmat_mask.py:
- Pair of heavy molded black chemical rubber boots with sealed yellow gaiter collars
- Brushed steel ankle clamping buckles & front shin seal straps
- Molded reinforced toe caps with lighter charcoal bumper & heel counters
- Thick vulcanized lugged treads underneath with sculpted traction cleats
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2101, bg=(24, 24, 28, 255))

    # (0, 0, 28, 32): Heavy matte black chemical rubber shaft
    c.register("rubber_black", 0, 0, 28, 32)
    c.paint_metal_plate(0, 0, 28, 32, base=(40, 44, 50), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="v", rivets=False)

    # (28, 0, 20, 32): Industrial hazmat yellow sealed upper gaiter collar
    c.register("collar_yellow", 28, 0, 20, 32)
    c.paint_metal_plate(28, 0, 20, 32, base=(222, 174, 34), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="h", rivets=False)
    for x in range(29, 47):
        c.blend_px(x, 16, (92, 70, 18), 0.55)

    # (48, 0, 16, 32): Lighter charcoal reinforced rubber toe cap & heel guard
    c.register("toe_rubber", 48, 0, 16, 32)
    c.paint_metal_plate(48, 0, 16, 32, base=(68, 74, 84), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (0, 32, 24, 32): Deep charcoal lugged sole tread rubber
    c.register("sole", 0, 32, 24, 32)
    c.paint_metal_plate(0, 32, 24, 32, base=(26, 28, 34), rust_amount=0.0, scratches=2, bevel=True)
    for y in range(36, 62, 4):
        c.fill_rect(2, y, 20, 2, (14, 16, 20))

    # (24, 32, 20, 32): Brushed steel buckles & shin clamps
    c.register("steel", 24, 32, 20, 32)
    c.paint_metal_plate(24, 32, 20, 32, base=(128, 136, 146), rust_amount=0.0, scratches=3, bevel=True)

    # (44, 32, 20, 32): Ribbed rubber flex gusset
    c.register("rib_rubber", 44, 32, 20, 32)
    c.paint_leather_wrap(44, 32, 20, 32, base=(46, 50, 58), band_pitch=3, diagonal=False)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "hazmat_boots_3d.png"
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
        textures={"0": "rustcraft:item/hazmat_boots_3d", "particle": "rustcraft:item/hazmat_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — hazmat_boots",
    )

    uv_rub = tex.region_uv("rubber_black", 0.2)
    uv_yel = tex.region_uv("collar_yellow", 0.2)
    uv_toe = tex.region_uv("toe_rubber", 0.2)
    uv_sole = tex.region_uv("sole", 0.2)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_rib = tex.region_uv("rib_rubber", 0.2)

    # Build Left boot (-X) & Right boot (+X), 18 elements each = 36 total
    for side, cx, outer_sign in [("l", 4.75, -1), ("r", 11.25, 1)]:
        x0, x1 = cx - 2.35, cx + 2.35
        # 1. Lugged sole + front & rear traction cleats
        mb.box(f"sole_base_{side}",   [x0 - 0.20, 1.40, 3.25], [x1 + 0.20, 2.70, 11.85], uv_sole)
        mb.box(f"lug_front_{side}",   [x0 - 0.10, 0.95, 3.55], [x1 + 0.10, 1.50, 6.25],  uv_sole)
        mb.box(f"lug_mid_{side}",     [x0 - 0.10, 0.95, 6.95], [x1 + 0.10, 1.50, 8.65],  uv_sole)
        mb.box(f"lug_heel_{side}",    [x0 - 0.10, 0.95, 9.35], [x1 + 0.10, 1.50, 11.65], uv_sole)

        # 2. Boot foot body & reinforced molded toe cap
        mb.box(f"foot_body_{side}",   [x0, 2.60, 4.10],        [x1, 5.15, 11.55],        uv_rub)
        mb.box(f"toe_cap_{side}",     [x0 + 0.10, 2.65, 3.35], [x1 - 0.10, 4.85, 5.85],  uv_toe)
        mb.box(f"toe_ridge_{side}",   [x0 + 0.45, 4.55, 4.20], [x1 - 0.45, 5.25, 6.40],  uv_toe)
        mb.box(f"heel_guard_{side}",  [x0 - 0.08, 2.65, 10.35],[x1 + 0.08, 5.65, 11.75], uv_toe)

        # 3. Boot shaft & ribbed ankle flex panel
        mb.box(f"shaft_{side}",       [x0 + 0.05, 4.95, 6.50], [x1 - 0.05, 9.65, 11.45], uv_rub)
        mb.box(f"ankle_rib_{side}",   [x0 + 0.35, 5.10, 6.20], [x1 - 0.35, 7.65, 6.75],  uv_rib)

        # 4. Sealed yellow upper NBC gaiter collar + inner opening rim
        mb.box(f"collar_yel_{side}",  [x0 - 0.12, 9.55, 6.32], [x1 + 0.12, 11.55, 11.62], uv_yel)
        mb.box(f"collar_trim_{side}", [x0 - 0.18, 9.25, 6.25], [x1 + 0.18, 9.75, 11.68],  uv_rub)
        mb.box(f"inner_top_{side}",   [x0 + 0.55, 11.35, 7.05],[x1 - 0.55, 11.72, 10.90], uv_sole)

        # 5. Ankle tightening strap, front steel clasp & outer side buckle + yellow chemical tag
        mb.box(f"ankle_strap_{side}", [x0 - 0.16, 7.55, 6.25], [x1 + 0.16, 8.60, 11.62],  uv_rub)
        mb.box(f"front_clasp_{side}", [cx - 0.95, 7.45, 5.95], [cx + 0.95, 8.70, 6.50],   uv_steel)
        bx0 = (x0 - 0.36) if outer_sign < 0 else (x1 - 0.04)
        bx1 = (x0 + 0.04) if outer_sign < 0 else (x1 + 0.36)
        mb.box(f"side_buckle_{side}", [bx0, 7.45, 8.15],       [bx1, 8.70, 9.75],         uv_steel)
        mb.box(f"side_tag_{side}",    [bx0, 4.10, 7.20],       [bx1, 4.95, 9.10],         uv_yel)
        mb.box(f"rear_pull_{side}",   [cx - 0.60, 10.90, 11.50],[cx + 0.60, 12.25, 12.05], uv_rub)

    out_json = MODELS_DIR / "hazmat_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
