"""
Set Rust #2: Authentic Rust Roadsign Armor (roadsign_helmet, roadsign_chestplate, roadsign_leggings, roadsign_boots)
4 HD 3D models (64x64 dedicated texture + 28-38 elements each) matching build_armor_layers_ext.py:
- roadsign_helmet: Open-face red Rust Coffee Can Helmet (red tin crown, forehead strap, tall red jaw shield;
  eyes & back of player's head remain visible just like Rust!)
- roadsign_chestplate: Open strapped roadsign harness (white/red DANGER, green street sign, orange arrow front,
  huge red STOP on back, asymmetrical roadsign shoulder pads — no full body suit!)
- roadsign_leggings: Open Rust Roadsign Kilt (green street sign waist belt + leather straps + hanging blue/white/red hip signs)
- roadsign_boots: Compact tactical leather/steel boots with red roadsign shin plate
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def _make_roadsign_tex(seed: int) -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=seed, bg=(24, 22, 24, 255))
    white = (226, 222, 214)
    blk = (26, 26, 30)

    # (0, 0, 24, 24): Battered red Coffee Can / STOP sign metal (with 'STOP' or 'COFFEE' wear)
    c.register("red_can", 0, 0, 24, 24)
    c.paint_metal_plate(0, 0, 24, 24, base=(184, 38, 36), rust_amount=0.22, scratches=7, bevel=True, brushed_dir="h", rivets=True)
    # Subtle worn white lettering strip across top of coffee can
    for x in range(4, 20, 3):
        c.blend_px(x, 6, white, 0.72)
        c.blend_px(x + 1, 6, white, 0.65)
        c.blend_px(x, 7, white, 0.72)

    # (24, 0, 20, 24): Iconic RED STOP roadsign (for backplate & shoulder)
    c.register("stop_sign", 24, 0, 20, 24)
    c.paint_metal_plate(24, 0, 20, 24, base=(188, 34, 30), rust_amount=0.14, scratches=5, bevel=True)
    c.fill_rect(26, 2, 16, 2, white); c.fill_rect(26, 20, 16, 2, white)
    c.fill_rect(26, 2, 2, 20, white); c.fill_rect(40, 2, 2, 20, white)
    # S T O P pixel letters
    c.fill_rect(28, 9, 3, 1, white); c.set_px(28, 10, white); c.fill_rect(28, 11, 3, 1, white); c.set_px(30, 12, white); c.fill_rect(28, 13, 3, 1, white)
    c.fill_rect(32, 9, 3, 1, white); c.fill_rect(33, 9, 1, 5, white)
    c.fill_rect(36, 9, 2, 5, white); c.fill_rect(36, 10, 1, 3, (188, 34, 30))
    c.fill_rect(38, 9, 2, 5, white); c.set_px(39, 12, (188, 34, 30)); c.set_px(39, 13, (188, 34, 30))

    # (44, 0, 20, 24): White/Red 'DANGER / DO NOT ENTER' chest plate
    c.register("danger_sign", 44, 0, 20, 24)
    c.paint_metal_plate(44, 0, 20, 24, base=white, rust_amount=0.12, scratches=4, bevel=True)
    c.fill_rect(46, 3, 16, 6, (186, 34, 32))
    c.fill_rect(48, 5, 12, 2, white)
    c.fill_rect(47, 12, 14, 2, blk)
    c.fill_rect(48, 16, 12, 2, blk)
    c.fill_rect(46, 20, 16, 1, (186, 34, 32))

    # (0, 24, 22, 20): Green street sign ('MAIN BLVD')
    c.register("green_sign", 0, 24, 22, 20)
    c.paint_metal_plate(0, 24, 22, 20, base=(28, 126, 72), rust_amount=0.10, scratches=4, bevel=True)
    c.fill_rect(2, 26, 18, 1, white); c.fill_rect(2, 41, 18, 1, white)
    for y in (29, 34, 38):
        c.fill_rect(3, y, 16, 2, white)

    # (22, 24, 22, 20): Orange/Yellow arrow sign ('<-')
    c.register("arrow_sign", 22, 24, 22, 20)
    c.paint_metal_plate(22, 24, 22, 20, base=(218, 140, 34), rust_amount=0.16, scratches=4, bevel=True)
    c.bevel_rect(24, 26, 18, 16, 0.40, 0.40)
    c.fill_rect(28, 32, 12, 4, blk)
    c.fill_rect(25, 33, 4, 2, blk)
    c.fill_rect(27, 30, 3, 8, blk)

    # (44, 24, 20, 20): Blue/White PARKING sign (for kilt!)
    c.register("blue_sign", 44, 24, 20, 20)
    c.paint_metal_plate(44, 24, 20, 20, base=(44, 82, 152), rust_amount=0.12, scratches=3, bevel=True)
    c.fill_rect(47, 27, 14, 14, white)
    c.fill_rect(50, 30, 8, 8, (44, 82, 152))

    # (0, 44, 22, 20): Stitched brown leather harness straps & ropes
    c.register("leather", 0, 44, 22, 20)
    c.paint_leather_wrap(0, 44, 22, 20, base=(104, 64, 38), band_pitch=3, diagonal=False)

    # (22, 44, 20, 20): Battered bare steel backing & buckles
    c.register("steel", 22, 44, 20, 20)
    c.paint_metal_plate(22, 44, 20, 20, base=(112, 118, 126), rust_amount=0.18, scratches=5, bevel=True)

    # (42, 44, 22, 20): Dark boot rubber / inner coffee can shadow
    c.register("dark_trim", 42, 44, 22, 20)
    c.paint_metal_plate(42, 44, 22, 20, base=(36, 34, 38), rust_amount=0.06, scratches=3, bevel=True)

    return c


def build_helmet() -> None:
    """Authentic Rust Open-Face Red Coffee Can Helmet (leaves player eyes & back of head visible!)."""
    tex = _make_roadsign_tex(3510)
    tex_path = TEX_ITEM_DIR / "roadsign_helmet_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [20, 205, 0], "translation": [0, 0.2, 0], "scale": [0.85, 0.85, 0.85]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, -0.5, 0], "scale": [1.56, 1.56, 1.56]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/roadsign_helmet_3d", "particle": "rustcraft:item/roadsign_helmet_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — roadsign_helmet",
    )
    uv_rc = tex.region_uv("red_can", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_dk = tex.region_uv("dark_trim", 0.2)

    # Open-face sleek hollow shell closely hugging player head [4..12]!
    # 1. Compact red Coffee Can dome (sits snugly on top of head y=11.8..13.4, open at back!) (10 els)
    mb.box("can_top_plate",  [3.60, 11.95, 3.15], [12.40, 13.05, 10.20], uv_rc)
    mb.box("can_top_lid",    [4.20, 12.95, 3.70], [11.80, 13.50, 9.60],  uv_rc)
    mb.box("can_top_rim",    [3.45, 12.75, 3.00], [12.55, 13.20, 10.35], uv_st)
    mb.box("brow_curve_f",   [3.50, 10.45, 2.85], [12.50, 12.15, 3.75],  uv_rc)
    mb.box("brow_lip_f",     [3.40, 10.25, 2.70], [12.60, 10.60, 3.60],  uv_st)
    # Slim forehead elastic/leather headband right above eyes (y=9.75..10.35, zero z-fighting!)
    mb.box("headband_f",     [3.45, 9.75, 3.30],  [12.55, 10.35, 3.85],  uv_dk)
    mb.box("headband_l",     [3.45, 9.75, 3.85],  [3.90, 10.35, 11.95],  uv_dk)
    mb.box("headband_r",     [12.10, 9.75, 3.85], [12.55, 10.35, 11.95], uv_dk)
    mb.box("headband_b",     [3.45, 9.75, 11.95], [12.55, 10.35, 12.40], uv_dk)
    mb.box("headband_buck",  [7.25, 9.65, 12.15], [8.75, 10.45, 12.60],  uv_st)

    # 2. Slim vertical red tin side-cheeks framing wide open eye window (zero z-fighting!)
    mb.box("cheek_wall_l",   [3.20, 3.45, 3.10],  [3.88, 12.05, 5.75],   uv_rc)
    mb.box("cheek_wall_r",   [12.12, 3.45, 3.10], [12.80, 12.05, 5.75],  uv_rc)
    mb.box("cheek_rim_l",    [3.12, 6.10, 2.95],  [3.60, 10.45, 3.45],   uv_st)
    mb.box("cheek_rim_r",    [12.40, 6.10, 2.95], [12.88, 10.45, 3.45],  uv_st)
    mb.box("ear_strap_l",    [3.40, 4.65, 5.55],  [3.84, 5.45, 11.95],   uv_lt)
    mb.box("ear_strap_r",    [12.16, 4.65, 5.55], [12.60, 5.45, 11.95],  uv_lt)
    mb.box("nape_strap_b",   [3.40, 4.65, 11.95], [12.60, 5.45, 12.40],  uv_lt)
    mb.box("nape_buck_b",    [7.25, 4.55, 12.15], [8.75, 5.55, 12.60],   uv_st)

    # 3. Sleek curved RED Coffee Can jaw/mouth shield (y=3.2..6.2, hugging chin tightly!) (11 els)
    mb.box("jaw_shield_c",   [4.20, 3.30, 2.85],  [11.80, 6.20, 3.65],   uv_rc)
    mb.box("jaw_shield_l",   [3.35, 3.40, 3.00],  [4.50, 6.15, 3.85],    uv_rc)
    mb.box("jaw_shield_r",   [11.50, 3.40, 3.00], [12.65, 6.15, 3.85],   uv_rc)
    mb.box("jaw_top_lip",    [3.60, 5.98, 2.74],  [12.40, 6.32, 3.55],   uv_st)
    mb.box("jaw_rib_1",      [3.50, 4.95, 2.72],  [12.50, 5.30, 3.00],   uv_rc)
    mb.box("jaw_rib_2",      [3.55, 3.95, 2.72],  [12.45, 4.30, 3.00],   uv_rc)
    mb.box("jaw_bot_rim",    [3.90, 3.10, 2.95],  [12.10, 3.45, 3.75],   uv_st)
    for nm, rx, ry in [
        ("riv_tl", 3.55, 11.10), ("riv_tr", 12.05, 11.10),
        ("riv_bl", 3.65, 5.35),  ("riv_br", 11.95, 5.35),
    ]:
        mb.box(nm, [rx, ry, 2.72], [rx + 0.40, ry + 0.40, 3.05], uv_st)

    out_json = MODELS_DIR / "roadsign_helmet.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_chestplate() -> None:
    """Authentic Rust Open Roadsign Jacket: strapped traffic signs + shoulder pads (no full hoodie!)."""
    tex = _make_roadsign_tex(3520)
    tex_path = TEX_ITEM_DIR / "roadsign_chestplate_3d.png"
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
        textures={"0": "rustcraft:item/roadsign_chestplate_3d", "particle": "rustcraft:item/roadsign_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — roadsign_chestplate",
    )
    uv_rc = tex.region_uv("red_can", 0.2)
    uv_stop = tex.region_uv("stop_sign", 0.2)
    uv_dg = tex.region_uv("danger_sign", 0.2)
    uv_gr = tex.region_uv("green_sign", 0.2)
    uv_ar = tex.region_uv("arrow_sign", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_st = tex.region_uv("steel", 0.2)

    # 1. Open leather harness frame (no solid shirt!) (10 els)
    mb.box("strap_sh_l",     [4.45, 11.40, 5.10], [5.85, 13.30, 10.90],  uv_lt)
    mb.box("strap_sh_r",     [10.15, 11.40, 5.10],[11.55, 13.30, 10.90], uv_lt)
    mb.box("strap_f_l",      [4.55, 2.75, 5.15],  [5.75, 12.20, 5.85],   uv_lt)
    mb.box("strap_f_r",      [10.25, 2.75, 5.15], [11.45, 12.20, 5.85],  uv_lt)
    mb.box("strap_b_l",      [4.55, 2.75, 10.15], [5.75, 12.20, 10.85],  uv_lt)
    mb.box("strap_b_r",      [10.25, 2.75, 10.15],[11.45, 12.20, 10.85], uv_lt)
    mb.box("side_belt_t_l",  [3.55, 8.20, 5.20],  [4.20, 9.25, 10.80],   uv_lt)
    mb.box("side_belt_t_r",  [11.80, 8.20, 5.20], [12.45, 9.25, 10.80],  uv_lt)
    mb.box("waist_belt",     [3.65, 2.35, 5.25],  [12.35, 3.60, 10.75],  uv_lt)
    mb.box("waist_buckle",   [6.95, 2.40, 4.95],  [9.05, 3.55, 5.55],    uv_st)

    # 2. Front mismatched roadsign plates: DANGER (left), GREEN STREET (right), ORANGE ARROW (belly)! (9 els)
    mb.box("sign_danger",    [3.85, 7.45, 4.45],  [8.05, 11.75, 5.30],   {"north": uv_dg, "default": uv_st})
    mb.box("sign_green",     [7.95, 6.85, 4.55],  [12.15, 11.95, 5.35],  {"north": uv_gr, "default": uv_st})
    mb.box("sign_arrow",     [4.60, 3.70, 4.40],  [11.40, 7.25, 5.25],   {"north": uv_ar, "default": uv_st})
    mb.box("rope_tie_mid",   [7.55, 7.05, 4.25],  [8.45, 10.20, 4.65],   uv_lt)
    # Huge battered RED STOP sign on back + small red lumbar plate!
    mb.box("back_stop",      [4.10, 6.20, 10.40], [11.90, 12.15, 11.25], {"south": uv_stop, "default": uv_st})
    mb.box("back_lumbar",    [5.60, 3.75, 10.35], [10.40, 5.95, 11.10],  {"south": uv_rc, "default": uv_st})
    mb.box("back_strap_x",   [4.20, 5.55, 10.20], [11.80, 6.40, 10.85],  uv_lt)
    mb.box("front_bolt_l",   [4.20, 10.90, 4.28], [4.75, 11.45, 4.65],   uv_st)
    mb.box("front_bolt_r",   [11.25, 10.90, 4.38],[11.80, 11.45, 4.75],  uv_st)

    # 3. Open asymmetrical roadsign shoulder pauldrons ONLY (arms below stay open!) (12 els)
    # Left shoulder (-X): bent RED STOP sign pauldron
    mb.box("shldr_l_top",    [0.55, 10.60, 5.55], [4.55, 13.40, 10.45],  {"west": uv_stop, "up": uv_stop, "default": uv_st})
    mb.box("shldr_l_drop",   [0.30, 8.95, 6.05],  [1.25, 11.05, 9.95],   uv_rc)
    mb.box("shldr_l_strap",  [0.90, 9.40, 5.75],  [4.30, 10.20, 10.25],  uv_lt)
    mb.box("shldr_l_riv1",   [0.45, 12.25, 6.40], [0.90, 12.75, 6.95],   uv_st)
    mb.box("shldr_l_riv2",   [0.45, 12.25, 9.05], [0.90, 12.75, 9.60],   uv_st)
    mb.box("collar_ring_l",  [3.90, 12.35, 6.20], [5.10, 13.45, 9.80],   uv_lt)

    # Right shoulder (+X): white 'ANY TIME' pauldron + yellow diamond drop plate
    mb.box("shldr_r_top",    [11.45, 10.60, 5.55],[15.45, 13.40, 10.45], {"east": uv_dg, "up": uv_dg, "default": uv_st})
    mb.box("shldr_r_drop",   [14.75, 8.75, 6.15], [15.70, 11.15, 9.85],  uv_ar)
    mb.box("shldr_r_strap",  [11.70, 9.40, 5.75], [15.10, 10.20, 10.25], uv_lt)
    mb.box("shldr_r_riv1",   [15.10, 12.25, 6.40],[15.55, 12.75, 6.95],  uv_st)
    mb.box("shldr_r_riv2",   [15.10, 12.25, 9.05],[15.55, 12.75, 9.60],  uv_st)
    mb.box("collar_ring_r",  [10.90, 12.35, 6.20],[12.10, 13.45, 9.80],  uv_lt)

    out_json = MODELS_DIR / "roadsign_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_leggings() -> None:
    """Authentic Rust Open Roadsign Kilt: green street-sign belt + hanging hip signs (open legs!)."""
    tex = _make_roadsign_tex(3530)
    tex_path = TEX_ITEM_DIR / "roadsign_leggings_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 150, 0], "translation": [0, 1.5, 0.5], "scale": [0.46, 0.46, 0.46]},
        "thirdperson_lefthand":  {"rotation": [65, 150, 0], "translation": [0, 1.5, 0.5], "scale": [0.46, 0.46, 0.46]},
        "firstperson_righthand": {"rotation": [0, 145, 0], "translation": [0.8, 1.2, 0], "scale": [0.44, 0.44, 0.44]},
        "firstperson_lefthand":  {"rotation": [0, 145, 0], "translation": [0.8, 1.2, 0], "scale": [0.44, 0.44, 0.44]},
        "gui":                   {"rotation": [18, 200, 0], "translation": [0, -1.0, 0], "scale": [0.88, 0.88, 0.88]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 1.5, 0], "scale": [0.54, 0.54, 0.54]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, -1.0, 0], "scale": [0.90, 0.90, 0.90]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/roadsign_leggings_3d", "particle": "rustcraft:item/roadsign_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — roadsign_leggings",
    )
    uv_rc = tex.region_uv("red_can", 0.2)
    uv_dg = tex.region_uv("danger_sign", 0.2)
    uv_gr = tex.region_uv("green_sign", 0.2)
    uv_bl = tex.region_uv("blue_sign", 0.2)
    uv_ar = tex.region_uv("arrow_sign", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_st = tex.region_uv("steel", 0.2)

    # 1. Green street-sign waist band + crossed double leather kilt belt (10 els)
    mb.box("belt_green_f",   [3.65, 10.60, 5.15], [12.35, 12.60, 5.85],  {"north": uv_gr, "default": uv_st})
    mb.box("belt_green_b",   [3.65, 10.60, 10.15],[12.35, 12.60, 10.85], {"south": uv_gr, "default": uv_st})
    mb.box("belt_green_l",   [3.40, 10.60, 5.45], [4.05, 12.60, 10.55],  uv_gr)
    mb.box("belt_green_r",   [11.95, 10.60, 5.45],[12.60, 12.60, 10.55], uv_gr)
    mb.box("leather_belt_1", [3.30, 9.65, 5.00],  [12.70, 10.95, 11.00], uv_lt)
    mb.box("leather_belt_2", [3.35, 8.70, 5.10],  [12.65, 9.75, 10.90],  uv_lt, rot=([8.0, 9.2, 8.0], "z", -22.5))
    mb.box("belt_buckle_f",  [6.70, 9.55, 4.70],  [9.30, 11.05, 5.30],   uv_st)
    mb.box("belt_buckle_b",  [7.05, 9.65, 10.75], [8.95, 10.95, 11.25],  uv_st)
    mb.box("strap_loop_l",   [4.45, 9.55, 4.82],  [5.15, 12.65, 5.35],   uv_lt)
    mb.box("strap_loop_r",   [10.85, 9.55, 4.82], [11.55, 12.65, 5.35],  uv_lt)

    # 2. Hanging Rust Roadsign Kilt hip plates (open front/back legs!) (18 els)
    # Left hip (-X): Blue PARKING upper plate + White/Red ZONE lower plate, flared slightly outward!
    mb.box("hip_l_top",      [2.60, 6.45, 5.75],  [3.55, 10.30, 10.25],  {"west": uv_bl, "default": uv_st}, rot=([3.5, 10.2, 8.0], "z", -22.5))
    mb.box("hip_l_bot",      [2.65, 3.15, 6.10],  [3.50, 6.85, 9.90],    {"west": uv_dg, "default": uv_st}, rot=([3.5, 10.2, 8.0], "z", -22.5))
    mb.box("hip_l_strap_1",  [2.50, 9.65, 6.20],  [3.70, 10.45, 7.10],   uv_lt, rot=([3.5, 10.2, 8.0], "z", -22.5))
    mb.box("hip_l_strap_2",  [2.50, 9.65, 8.90],  [3.70, 10.45, 9.80],   uv_lt, rot=([3.5, 10.2, 8.0], "z", -22.5))
    mb.box("hip_l_tie",      [2.45, 6.20, 7.45],  [3.65, 7.05, 8.55],    uv_lt, rot=([3.5, 10.2, 8.0], "z", -22.5))
    mb.box("hip_l_back_fl",  [3.40, 5.55, 10.05], [6.40, 9.55, 10.85],   uv_rc)

    # Right hip (+X): White/Red upper plate + Yellow/Orange lower plate, flared outward!
    mb.box("hip_r_top",      [12.45, 6.45, 5.75], [13.40, 10.30, 10.25], {"east": uv_dg, "default": uv_st}, rot=([12.5, 10.2, 8.0], "z", 22.5))
    mb.box("hip_r_bot",      [12.50, 3.15, 6.10], [13.35, 6.85, 9.90],   {"east": uv_ar, "default": uv_st}, rot=([12.5, 10.2, 8.0], "z", 22.5))
    mb.box("hip_r_strap_1",  [12.30, 9.65, 6.20], [13.50, 10.45, 7.10],  uv_lt, rot=([12.5, 10.2, 8.0], "z", 22.5))
    mb.box("hip_r_strap_2",  [12.30, 9.65, 8.90], [13.50, 10.45, 9.80],  uv_lt, rot=([12.5, 10.2, 8.0], "z", 22.5))
    mb.box("hip_r_tie",      [12.35, 6.20, 7.45], [13.55, 7.05, 8.55],   uv_lt, rot=([12.5, 10.2, 8.0], "z", 22.5))
    mb.box("hip_r_back_fl",  [9.60, 5.55, 10.05], [12.60, 9.55, 10.85],  uv_bl)

    # Open thigh harness rings (showing empty space for legs!)
    for side, x0, x1 in [("l", 3.65, 7.40), ("r", 8.60, 12.35)]:
        mb.box(f"thigh_ring_f_{side}", [x0, 5.55, 5.65], [x1, 6.35, 6.15], uv_lt)
        mb.box(f"thigh_ring_b_{side}", [x0, 5.55, 9.85], [x1, 6.35, 10.35], uv_lt)
        mb.box(f"thigh_buck_{side}",   [(x0 + x1) * 0.5 - 0.50, 5.45, 5.45], [(x0 + x1) * 0.5 + 0.50, 6.45, 5.95], uv_st)

    out_json = MODELS_DIR / "roadsign_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_boots() -> None:
    tex = _make_roadsign_tex(3540)
    tex_path = TEX_ITEM_DIR / "roadsign_boots_3d.png"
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
        textures={"0": "rustcraft:item/roadsign_boots_3d", "particle": "rustcraft:item/roadsign_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — roadsign_boots",
    )
    uv_rc = tex.region_uv("red_can", 0.2)
    uv_ar = tex.region_uv("arrow_sign", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_dk = tex.region_uv("dark_trim", 0.2)

    for side, cx, osign in [("l", 4.75, -1), ("r", 11.25, 1)]:
        x0, x1 = cx - 2.30, cx + 2.30
        mb.box(f"sole_{side}",      [x0 - 0.20, 1.35, 3.20], [x1 + 0.20, 2.65, 11.85], uv_dk)
        mb.box(f"cleat_f_{side}",   [x0 - 0.08, 0.90, 3.50], [x1 + 0.08, 1.45, 6.20],  uv_dk)
        mb.box(f"cleat_b_{side}",   [x0 - 0.08, 0.90, 9.20], [x1 + 0.08, 1.45, 11.65], uv_dk)
        mb.box(f"foot_{side}",      [x0, 2.55, 4.10],        [x1, 5.10, 11.50],        uv_lt)
        mb.box(f"steel_toe_{side}", [x0 - 0.06, 2.60, 3.25], [x1 + 0.06, 4.90, 5.95],  uv_st)
        mb.box(f"toe_riv_l_{side}", [x0 + 0.30, 3.60, 3.10], [x0 + 0.72, 4.02, 3.40],  uv_dk)
        mb.box(f"toe_riv_r_{side}", [x1 - 0.72, 3.60, 3.10], [x1 - 0.30, 4.02, 3.40],  uv_dk)
        mb.box(f"heel_{side}",      [x0 - 0.08, 2.60, 10.30],[x1 + 0.08, 5.85, 11.75], uv_dk)
        mb.box(f"shaft_{side}",     [x0 + 0.05, 4.95, 6.45], [x1 - 0.05, 10.10, 11.40],uv_lt)
        mb.box(f"red_shin_{side}",  [x0 + 0.25, 5.35, 6.00], [x1 - 0.25, 9.15, 6.70],  uv_rc)
        mb.box(f"cuff_{side}",      [x0 - 0.14, 9.85, 6.28], [x1 + 0.14, 11.20, 11.60],uv_dk)
        mb.box(f"inner_top_{side}", [x0 + 0.50, 10.95, 7.00],[x1 - 0.50, 11.32, 10.85],uv_dk)
        mb.box(f"strap_1_{side}",   [x0 - 0.16, 7.80, 6.05], [x1 + 0.16, 8.65, 11.58], uv_lt)
        mb.box(f"strap_2_{side}",   [x0 - 0.16, 5.75, 6.05], [x1 + 0.16, 6.55, 11.58], uv_lt)
        mb.box(f"front_buck_{side}",[cx - 0.85, 7.70, 5.75], [cx + 0.85, 8.75, 6.28],  uv_st)
        ox0 = (x0 - 0.34) if osign < 0 else (x1 - 0.02)
        ox1 = (x0 + 0.02) if osign < 0 else (x1 + 0.34)
        mb.box(f"outer_sign_{side}",[ox0, 4.10, 7.10],       [ox1, 8.80, 10.50],       uv_ar)
        mb.box(f"side_buck_{side}", [ox0 - (0.10 if osign < 0 else 0), 7.70, 8.10],
                                    [ox1 + (0 if osign < 0 else 0.10), 8.75, 9.45],    uv_st)
        mb.box(f"rear_tab_{side}",  [cx - 0.55, 10.70, 11.45],[cx + 0.55, 11.95, 11.95],uv_rc)

    out_json = MODELS_DIR / "roadsign_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_all() -> None:
    build_helmet()
    build_chestplate()
    build_leggings()
    build_boots()


if __name__ == "__main__":
    build_all()
