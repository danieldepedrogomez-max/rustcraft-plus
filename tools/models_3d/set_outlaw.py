"""
Set Fallout #3: Atuendo de Forastero / El Necrófago (outlaw_hat, outlaw_chestplate, outlaw_leggings, outlaw_boots)
4 HD 3D models (64x64 dedicated texture + 32-44 elements each) matching build_armor_layers_ext.py.
- outlaw_hat: Wide-brimmed weathered wasteland cowboy hat perched ON TOP OF the player's head (y=11.4..15.8),
  so the player's face stays 100% visible beneath the curled brim!
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def _make_outlaw_tex(seed: int) -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=seed, bg=(24, 18, 14, 255))

    # (0, 0, 28, 30): Weathered brown wasteland duster coat / cowboy hat leather
    c.register("coat_brown", 0, 0, 28, 30)
    c.paint_metal_plate(0, 0, 28, 30, base=(94, 64, 44), rust_amount=0.0, scratches=5, bevel=True, brushed_dir="v")
    for y in range(22, 30):
        for x in range(0, 28):
            c.blend_px(x, y, (42, 26, 16), (y - 21) * 0.06)

    # (28, 0, 18, 30): Darker aged leather (hatband, vest, boots, belts, cuffs)
    c.register("dark_leather", 28, 0, 18, 30)
    c.paint_leather_wrap(28, 0, 18, 30, base=(62, 40, 26), band_pitch=3, diagonal=False)

    # (46, 0, 18, 30): Reddish-brown stitched bandolier & holster leather
    c.register("bandolier", 46, 0, 18, 30)
    c.paint_leather_wrap(46, 0, 18, 30, base=(118, 58, 34), band_pitch=3, diagonal=True)

    # (0, 30, 22, 18): Gleaming brass buttons, oval cowboy buckle, spurs & cartridges
    c.register("brass", 0, 30, 22, 18)
    c.paint_metal_plate(0, 30, 22, 18, base=(208, 166, 64), rust_amount=0.04, scratches=3, bevel=True)

    # (22, 30, 20, 18): Navy collared shirt fabric
    c.register("navy_shirt", 22, 30, 20, 18)
    c.paint_metal_plate(22, 30, 20, 18, base=(34, 48, 78), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v")

    # (42, 30, 22, 18): Charcoal pinstriped outlaw trousers
    c.register("pinstripe", 42, 30, 22, 18)
    c.paint_metal_plate(42, 30, 22, 18, base=(46, 48, 54), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v")
    for px in range(44, 63, 3):
        for py in range(31, 47):
            c.blend_px(px, py, (104, 110, 120), 0.58)

    # (0, 48, 22, 16): Copper-tipped cartridge bullet tips
    c.register("copper", 0, 48, 22, 16)
    c.paint_metal_plate(0, 48, 22, 16, base=(176, 98, 54), rust_amount=0.04, scratches=2, bevel=True)

    # (22, 48, 22, 16): Dark boot sole & pistol grip
    c.register("sole_dark", 22, 48, 22, 16)
    c.paint_metal_plate(22, 48, 22, 16, base=(36, 26, 20), rust_amount=0.0, scratches=2, bevel=True)

    # (44, 48, 20, 16): Worn gunmetal revolver barrel / spur steel
    c.register("gunmetal", 44, 48, 20, 16)
    c.paint_metal_plate(44, 48, 20, 16, base=(78, 84, 92), rust_amount=0.08, scratches=3, bevel=True)

    return c


def build_hat() -> None:
    """Wasteland Outlaw Cowboy Hat perched ON TOP OF the player's head (y=11.3..15.9)."""
    tex = _make_outlaw_tex(3310)
    tex_path = TEX_ITEM_DIR / "outlaw_hat_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 135, 0], "translation": [0, 1.0, 0.5], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [65, 135, 0], "translation": [0, 1.0, 0.5], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 0.5, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 0.5, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [24, 210, 0], "translation": [0, -4.2, 0], "scale": [0.76, 0.76, 0.76]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, -2.0, 0], "scale": [1.62, 1.62, 1.62]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 0.2, 0], "scale": [0.52, 0.52, 0.52]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, -4.0, 0], "scale": [0.80, 0.80, 0.80]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/outlaw_hat_3d", "particle": "rustcraft:item/outlaw_hat_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — outlaw_hat",
    )
    uv_ct = tex.region_uv("coat_brown", 0.2)
    uv_dk = tex.region_uv("dark_leather", 0.2)
    uv_bd = tex.region_uv("bandolier", 0.2)
    uv_br = tex.region_uv("brass", 0.2)
    uv_cp = tex.region_uv("copper", 0.2)

    # 1. Wide sculpted cowboy brim sitting RIGHT ON TOP OF player's head (y=11.35..12.15) (11 els)
    mb.box("brim_core",      [1.80, 11.45, 1.60], [14.20, 12.15, 14.40], uv_ct)
    # Front dipped brim peak & rear brim flare
    mb.box("brim_front",     [3.20, 11.35, 0.15], [12.80, 12.00, 1.95],  uv_ct, rot=([8.0, 11.80, 1.85], "x", 22.5))
    mb.box("brim_back",      [3.00, 11.45, 14.05],[13.00, 12.10, 15.85], uv_ct, rot=([8.0, 11.85, 14.15], "x", -22.5))
    # Signature curled-up side cowboy brim wings (±22.5 deg around Z)
    mb.box("brim_wing_l",    [-0.10, 11.55, 2.20],[2.10, 12.22, 13.80],  uv_ct, rot=([2.0, 11.85, 8.0], "z", -22.5))
    mb.box("brim_wing_r",    [13.90, 11.55, 2.20],[16.10, 12.22, 13.80], uv_ct, rot=([14.0, 11.85, 8.0], "z", 22.5))
    # Corner brim transitions + dark weathered underside sweatband rim
    mb.box("brim_fl",        [1.10, 11.48, 0.95], [3.35, 12.08, 2.65],   uv_ct)
    mb.box("brim_fr",        [12.65, 11.48, 0.95],[14.90, 12.08, 2.65],  uv_ct)
    mb.box("brim_bl",        [1.10, 11.50, 13.35],[3.35, 12.10, 15.05],  uv_ct)
    mb.box("brim_br",        [12.65, 11.50, 13.35],[14.90, 12.10, 15.05],uv_ct)
    mb.box("brim_under_rim", [3.30, 11.15, 3.30], [12.70, 11.55, 12.70], uv_dk)
    mb.box("brim_trim_f",    [4.40, 11.20, 0.50], [11.60, 11.65, 1.30],  uv_dk, rot=([8.0, 11.80, 1.85], "x", 22.5))

    # 2. Sculpted cattleman-crease cowboy crown (y=12.10..15.95) (9 els)
    mb.box("crown_base",     [3.55, 12.05, 3.35], [12.45, 14.30, 12.65], uv_ct)
    mb.box("crown_front_pin",[4.45, 13.70, 3.55], [11.55, 15.35, 5.20],  uv_ct)
    # Left & right raised crown ridges with authentic central dent/crease!
    mb.box("crown_ridge_l",  [3.90, 14.15, 4.10], [6.65, 15.95, 12.15],  uv_ct)
    mb.box("crown_ridge_r",  [9.35, 14.15, 4.10], [12.10, 15.95, 12.15], uv_ct)
    mb.box("crown_crease",   [6.45, 14.10, 4.30], [9.55, 15.10, 11.95],  uv_dk)
    mb.box("crown_back_top", [4.30, 14.00, 11.55],[11.70, 15.65, 12.50], uv_ct)
    mb.box("crown_pinch_l",  [3.35, 12.60, 3.90], [4.15, 14.80, 6.20],   uv_dk)
    mb.box("crown_pinch_r",  [11.85, 12.60, 3.90],[12.65, 14.80, 6.20],  uv_dk)
    mb.box("crown_seam_top", [7.65, 14.95, 4.55], [8.35, 15.25, 11.70],  uv_ct)

    # 3. Leather hatband, brass buckle & 3 tucked wasteland rifle cartridges (zero z-fighting!)
    mb.box("hatband_f",      [3.12, 12.12, 3.12], [12.88, 13.15, 3.65],  uv_bd)
    mb.box("hatband_b",      [3.12, 12.12, 12.35],[12.88, 13.15, 12.88], uv_bd)
    mb.box("hatband_l",      [3.12, 12.12, 3.65], [3.65, 13.15, 12.35],  uv_bd)
    mb.box("hatband_r",      [12.35, 12.12, 3.65],[12.88, 13.15, 12.35], uv_bd)
    mb.box("band_buckle",    [2.90, 12.02, 5.20], [3.40, 13.25, 6.65],   uv_br)
    mb.box("band_concho_f",  [7.20, 12.15, 2.95], [8.80, 13.12, 3.32],   uv_br)
    # 3 brass/copper rifle shells tucked vertically on right side of hatband (+X)
    for i, cz in enumerate([5.20, 6.75, 8.30]):
        mb.box(f"shell_case_{i}", [12.62, 12.20, cz], [13.20, 13.65, cz + 0.65], uv_br)
        mb.box(f"shell_tip_{i}",  [12.70, 13.60, cz + 0.08], [13.12, 14.35, cz + 0.57], uv_cp)

    out_json = MODELS_DIR / "outlaw_hat.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_chestplate() -> None:
    tex = _make_outlaw_tex(3320)
    tex_path = TEX_ITEM_DIR / "outlaw_chestplate_3d.png"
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
        textures={"0": "rustcraft:item/outlaw_chestplate_3d", "particle": "rustcraft:item/outlaw_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — outlaw_chestplate",
    )
    uv_ct = tex.region_uv("coat_brown", 0.2)
    uv_dk = tex.region_uv("dark_leather", 0.2)
    uv_bd = tex.region_uv("bandolier", 0.2)
    uv_br = tex.region_uv("brass", 0.2)
    uv_nv = tex.region_uv("navy_shirt", 0.2)
    uv_cp = tex.region_uv("copper", 0.2)

    # 1. Open wasteland duster coat, navy shirt, leather vest & collars (12 els)
    mb.box("vest_core",      [4.20, 2.30, 5.85],  [11.80, 12.70, 10.15], uv_dk)
    mb.box("navy_shirt",     [6.20, 8.80, 5.55],  [9.80, 13.60, 9.60],   uv_nv)
    mb.box("coat_flap_l",    [3.75, 1.85, 5.10],  [6.50, 12.85, 10.45],  uv_ct)
    mb.box("coat_flap_r",    [9.50, 1.85, 5.10],  [12.25, 12.85, 10.45], uv_ct)
    mb.box("coat_back",      [3.85, 1.85, 9.75],  [12.15, 12.90, 10.65], uv_ct)
    mb.box("lapel_l",        [4.10, 11.40, 4.80], [6.65, 13.45, 6.20],   uv_ct)
    mb.box("lapel_r",        [9.35, 11.40, 4.80], [11.90, 13.45, 6.20],  uv_ct)
    mb.box("coat_collar_b",  [5.00, 12.60, 9.70], [11.00, 14.20, 10.75], uv_ct)
    mb.box("double_belt",    [4.00, 2.15, 5.15],  [12.00, 3.65, 6.10],   uv_dk)
    mb.box("oval_buckle",    [6.90, 2.25, 4.82],  [9.10, 3.55, 5.38],    uv_br)
    mb.box("back_cinch",     [5.40, 3.80, 10.45], [10.60, 4.95, 10.95],  uv_dk)
    mb.box("back_band_str",  [5.20, 4.20, 10.50], [10.80, 12.60, 11.00], uv_bd, rot=([8.0, 8.4, 10.75], "z", -45.0))

    # 2. Double-breasted brass buttons & diagonal cartridge bandolier (14 els)
    for i, by in enumerate([4.80, 7.20, 9.60]):
        mb.box(f"btn_l_{i}", [4.55, by, 4.85], [5.15, by + 0.55, 5.20], uv_br)
        mb.box(f"btn_r_{i}", [10.85, by, 4.85],[11.45, by + 0.55, 5.20],uv_br)
    # Diagonal bandolier strap across chest (-45 deg around Z) + 5 gleaming 3D brass cartridges!
    mb.box("bandolier_str",  [3.60, 7.45, 4.55],  [12.40, 9.35, 5.25],   uv_bd, rot=([8.0, 8.40, 4.90], "z", -45.0))
    for i, cx in enumerate([4.60, 6.15, 7.70, 9.25, 10.80]):
        mb.box(f"cart_b_{i}", [cx, 7.75, 4.30], [cx + 0.72, 9.05, 4.85], uv_br, rot=([8.0, 8.40, 4.90], "z", -45.0))
    mb.box("band_shldr_top", [4.15, 12.65, 5.05], [5.90, 13.35, 10.95],  uv_bd)
    mb.box("vest_btn_1",     [7.72, 10.20, 5.38], [8.28, 10.72, 5.75],   uv_br)

    # 3. Duster sleeves, upturned cuffs & leather gunfighter gloves (12 els)
    orig_l = [3.40, 11.40, 8.00]
    mb.box("shldr_l",        [1.15, 10.10, 6.00], [4.10, 13.00, 10.00],  uv_ct)
    mb.box("epaulette_l",    [1.30, 12.80, 7.25], [4.25, 13.28, 8.75],   uv_dk)
    mb.box("sleeve_l",       [1.00, 5.15, 6.20],  [3.80, 10.60, 9.80],   uv_ct, rot=(orig_l, "z", -22.5))
    mb.box("cuff_fold_l",    [0.85, 4.55, 6.05],  [3.95, 5.55, 9.95],    uv_dk, rot=(orig_l, "z", -22.5))
    mb.box("cuff_btn_l",     [0.72, 4.85, 7.70],  [1.05, 5.30, 8.30],    uv_br, rot=(orig_l, "z", -22.5))
    mb.box("glove_l",        [0.98, 2.95, 6.18],  [3.82, 4.70, 9.82],    uv_bd, rot=(orig_l, "z", -22.5))

    orig_r = [12.60, 11.40, 8.00]
    mb.box("shldr_r",        [11.90, 10.10, 6.00],[14.85, 13.00, 10.00], uv_ct)
    mb.box("epaulette_r",    [11.75, 12.80, 7.25],[14.70, 13.28, 8.75],  uv_dk)
    mb.box("sleeve_r",       [12.20, 5.15, 6.20], [15.00, 10.60, 9.80],  uv_ct, rot=(orig_r, "z", 22.5))
    mb.box("cuff_fold_r",    [12.05, 4.55, 6.05], [15.15, 5.55, 9.95],   uv_dk, rot=(orig_r, "z", 22.5))
    mb.box("cuff_btn_r",     [14.95, 4.85, 7.70], [15.28, 5.30, 8.30],   uv_br, rot=(orig_r, "z", 22.5))
    mb.box("glove_r",        [12.18, 2.95, 6.18], [15.02, 4.70, 9.82],   uv_bd, rot=(orig_r, "z", 22.5))

    out_json = MODELS_DIR / "outlaw_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_leggings() -> None:
    tex = _make_outlaw_tex(3330)
    tex_path = TEX_ITEM_DIR / "outlaw_leggings_3d.png"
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
        textures={"0": "rustcraft:item/outlaw_leggings_3d", "particle": "rustcraft:item/outlaw_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — outlaw_leggings",
    )
    uv_ct = tex.region_uv("coat_brown", 0.2)
    uv_dk = tex.region_uv("dark_leather", 0.2)
    uv_bd = tex.region_uv("bandolier", 0.2)
    uv_br = tex.region_uv("brass", 0.2)
    uv_ps = tex.region_uv("pinstripe", 0.2)
    uv_gm = tex.region_uv("gunmetal", 0.2)

    # Belt, gunbelt & tattered duster coat tails framing pinstriped trousers (34 els)
    mb.box("pelvis",         [3.85, 9.75, 5.90],  [12.15, 12.60, 10.10], uv_ps)
    mb.box("waist_belt",     [3.45, 12.25, 5.50], [12.55, 14.00, 10.50], uv_dk)
    mb.box("belt_buckle",    [6.70, 12.35, 5.10], [9.30, 13.90, 5.65],   uv_br)
    mb.box("gunbelt_drop",   [3.35, 10.55, 5.45], [12.65, 11.75, 10.55], uv_bd, rot=([8.0, 11.15, 8.0], "z", -22.5))
    # Rear & side tattered duster tails hanging over trousers
    mb.box("coat_tail_back", [3.65, 3.80, 10.05], [12.35, 12.35, 10.75], uv_ct)
    mb.box("tail_jag_1",     [3.70, 2.15, 10.15], [6.10, 4.10, 10.70],   uv_dk)
    mb.box("tail_jag_2",     [6.85, 2.65, 10.15], [9.25, 4.10, 10.70],   uv_dk)
    mb.box("tail_jag_3",     [9.95, 1.95, 10.15], [12.30, 4.10, 10.70],  uv_dk)
    mb.box("coat_side_l",    [3.15, 3.40, 6.20],  [3.90, 12.30, 10.50],  uv_ct)
    mb.box("coat_side_r",    [12.10, 3.40, 6.20], [12.85, 12.30, 10.50], uv_ct)
    mb.box("tail_side_l",    [3.20, 2.10, 7.60],  [3.85, 3.60, 10.20],   uv_dk)
    mb.box("tail_side_r",    [12.15, 2.30, 7.20], [12.80, 3.60, 9.80],   uv_dk)

    # Pinstriped legs + thigh holster with revolver grip on right thigh!
    for side, x0, x1 in [("l", 3.80, 7.50), ("r", 8.50, 12.20)]:
        mb.box(f"leg_up_{side}",   [x0, 5.80, 6.00], [x1, 10.10, 10.00], uv_ps)
        mb.box(f"leg_lo_{side}",   [x0 + 0.10, 1.75, 6.10], [x1 - 0.10, 6.05, 9.90], uv_ps)
        mb.box(f"knee_fold_{side}",[x0 - 0.05, 5.65, 5.88], [x1 + 0.05, 6.35, 10.12], uv_dk)
        mb.box(f"hem_{side}",      [x0 + 0.04, 1.55, 6.00], [x1 - 0.04, 2.25, 10.00], uv_dk)
        mb.box(f"coat_trim_{side}",[x0 - 0.10 if side == "l" else x1 - 0.55, 3.80, 5.65],
                                   [x0 + 0.55 if side == "l" else x1 + 0.10, 12.20, 6.30], uv_ct)

    # Holster & tucked revolver butt on right leg (+X) + pouch on left leg (-X)
    mb.box("holster_strap",  [8.30, 8.05, 5.75],  [12.50, 8.95, 10.25],  uv_dk)
    mb.box("holster_buck",   [9.85, 8.00, 5.50],  [10.85, 9.00, 5.95],   uv_br)
    mb.box("holster_body",   [12.55, 5.95, 6.55], [13.75, 10.45, 9.35],  uv_bd)
    mb.box("holster_riv",    [13.55, 9.55, 7.60], [13.95, 10.10, 8.20],  uv_br)
    mb.box("revolver_grip",  [12.70, 10.35, 7.20],[13.60, 12.10, 9.10],  uv_dk, rot=([13.15, 10.40, 7.80], "x", 22.5))
    mb.box("revolver_cyl",   [12.68, 9.85, 6.80], [13.62, 10.75, 7.95],  uv_gm)
    mb.box("side_pouch_l",   [2.35, 8.05, 6.85],  [3.35, 10.65, 9.35],   uv_bd)
    mb.box("pouch_flap_l",   [2.20, 9.90, 6.75],  [3.40, 10.80, 9.45],   uv_dk)
    mb.box("pouch_clasp_l",  [2.05, 9.95, 7.75],  [2.38, 10.50, 8.45],   uv_br)
    mb.box("belt_ammo_1",    [4.40, 12.35, 5.20], [5.00, 13.70, 5.65],   uv_br)
    mb.box("belt_ammo_2",    [5.30, 12.35, 5.20], [5.90, 13.70, 5.65],   uv_br)
    mb.box("belt_ammo_3",    [10.10, 12.35, 5.20],[10.70, 13.70, 5.65],  uv_br)

    out_json = MODELS_DIR / "outlaw_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_boots() -> None:
    tex = _make_outlaw_tex(3340)
    tex_path = TEX_ITEM_DIR / "outlaw_boots_3d.png"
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
        textures={"0": "rustcraft:item/outlaw_boots_3d", "particle": "rustcraft:item/outlaw_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — outlaw_boots",
    )
    uv_ct = tex.region_uv("coat_brown", 0.2)
    uv_dk = tex.region_uv("dark_leather", 0.2)
    uv_bd = tex.region_uv("bandolier", 0.2)
    uv_br = tex.region_uv("brass", 0.2)
    uv_sl = tex.region_uv("sole_dark", 0.2)
    uv_gm = tex.region_uv("gunmetal", 0.2)

    # Pair of outlaw cowboy boots with stacked heels & gleaming brass spurs (18 els each = 36 total)
    for side, cx, osign in [("l", 4.75, -1), ("r", 11.25, 1)]:
        x0, x1 = cx - 2.20, cx + 2.20
        mb.box(f"sole_{side}",      [x0 - 0.12, 1.45, 3.15], [x1 + 0.12, 2.35, 11.75], uv_sl)
        mb.box(f"cowboy_heel_{side}",[x0 - 0.08, 0.85, 9.25],[x1 + 0.08, 2.20, 11.65], uv_sl)
        mb.box(f"foot_{side}",      [x0, 2.30, 4.10],        [x1, 4.90, 11.45],        uv_ct)
        mb.box(f"pointed_toe_{side}",[x0 + 0.25, 2.35, 3.15],[x1 - 0.25, 4.45, 5.45],  uv_ct)
        mb.box(f"toe_cap_{side}",   [x0 + 0.45, 2.40, 2.90], [x1 - 0.45, 3.70, 4.20],  uv_br)
        mb.box(f"shaft_{side}",     [x0 + 0.05, 4.70, 6.55], [x1 - 0.05, 11.30, 11.35],uv_ct)
        mb.box(f"scallop_f_{side}", [cx - 1.35, 10.60, 6.45],[cx + 1.35, 11.75, 7.05], uv_bd)
        mb.box(f"scallop_b_{side}", [cx - 1.35, 10.60, 10.85],[cx + 1.35, 11.75, 11.45],uv_bd)
        mb.box(f"pull_l_{side}",    [x0 - 0.12, 10.75, 8.40],[x0 + 0.35, 12.15, 9.50], uv_dk)
        mb.box(f"pull_r_{side}",    [x1 - 0.35, 10.75, 8.40],[x1 + 0.12, 12.15, 9.50], uv_dk)
        mb.box(f"inner_top_{side}", [x0 + 0.45, 11.05, 7.05],[x1 - 0.45, 11.45, 10.85],uv_sl)
        # Spur harness strap, side buckle & iconic brass cowboy spur with rowel wheel!
        mb.box(f"spur_strap_{side}",[x0 - 0.15, 3.60, 6.30], [x1 + 0.15, 4.55, 11.62], uv_dk)
        mb.box(f"spur_band_{side}", [x0 - 0.18, 3.25, 8.20], [x1 + 0.18, 4.05, 11.75], uv_gm)
        mb.box(f"spur_shank_{side}",[cx - 0.38, 3.30, 11.65],[cx + 0.38, 4.00, 12.85], uv_gm)
        mb.box(f"spur_rowel_{side}",[cx - 0.22, 2.85, 12.55],[cx + 0.22, 4.45, 13.55], uv_br)
        mb.box(f"spur_pin_{side}",  [cx - 0.45, 3.45, 12.85],[cx + 0.45, 3.85, 13.25], uv_br)
        bx0 = (x0 - 0.32) if osign < 0 else (x1 - 0.02)
        bx1 = (x0 + 0.02) if osign < 0 else (x1 + 0.32)
        mb.box(f"side_buck_{side}", [bx0, 3.55, 7.40], [bx1, 4.60, 8.85], uv_br)
        mb.box(f"stitch_emb_{side}",[bx0, 6.80, 7.80], [bx1, 9.60, 10.00], uv_bd)

    out_json = MODELS_DIR / "outlaw_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_all() -> None:
    build_hat()
    build_chestplate()
    build_leggings()
    build_boots()


if __name__ == "__main__":
    build_all()
