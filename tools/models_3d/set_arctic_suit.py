"""
Set Rust #1: Traje Ártico (arctic_hood, arctic_chestplate, arctic_leggings, arctic_boots)
4 HD 3D models (64x64 dedicated texture + 34-44 elements each) matching build_armor_layers_ext.py.
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def _make_arctic_tex(seed: int) -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=seed, bg=(20, 24, 34, 255))

    # (0, 0, 28, 30): Cobalt blue quilted arctic parka fabric with horizontal baffle seams
    c.register("parka_blue", 0, 0, 28, 30)
    c.paint_metal_plate(0, 0, 28, 30, base=(36, 76, 152), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v")
    for y in (7, 15, 23):
        for x in range(1, 27):
            c.blend_px(x, y, (16, 32, 68), 0.65)
            c.blend_px(x, y + 1, (82, 126, 212), 0.35)

    # (28, 0, 18, 30): Fluffy frosted grey-white wolf fur hood trim!
    c.register("fur_trim", 28, 0, 18, 30)
    c.paint_metal_plate(28, 0, 18, 30, base=(198, 202, 208), rust_amount=0.0, scratches=5, bevel=False, brushed_dir="v")
    c.add_noise(28, 0, 18, 30, strength=18.0)
    for y in range(1, 29, 2):
        for x in range(29, 45, 3):
            c.blend_px(x, y, (118, 124, 134), 0.55)

    # (46, 0, 18, 30): Thermal charcoal-black mask, harness, gloves & snow pants
    c.register("thermal_black", 46, 0, 18, 30)
    c.paint_metal_plate(46, 0, 18, 30, base=(34, 38, 44), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h")

    # (0, 30, 22, 18): Dark reflective blizzard ski goggles glass
    c.register("goggles", 0, 30, 22, 18)
    c.paint_glass(0, 30, 22, 18, base=(44, 72, 102), frame=True)

    # (22, 30, 22, 18): Braided yellow climbing rope
    c.register("rope_yellow", 22, 30, 22, 18)
    c.paint_leather_wrap(22, 30, 22, 18, base=(218, 178, 44), band_pitch=3, diagonal=True)

    # (44, 30, 20, 18): Reflective silver-white expedition stripes & buckles
    c.register("reflective", 44, 30, 20, 18)
    c.paint_metal_plate(44, 30, 20, 18, base=(198, 208, 222), rust_amount=0.0, scratches=2, bevel=True)

    # (0, 48, 20, 16): Medium slate insulated knee/gaiter panels & snow boots
    c.register("slate_grey", 0, 48, 20, 16)
    c.paint_metal_plate(0, 48, 20, 16, base=(76, 82, 92), rust_amount=0.0, scratches=3, bevel=True)

    # (20, 48, 16, 16): Orange-brown radio housing / red hose accent
    c.register("radio_brown", 20, 48, 16, 16)
    c.paint_metal_plate(20, 48, 16, 16, base=(148, 86, 46), rust_amount=0.0, scratches=2, bevel=True)

    # (36, 48, 14, 16): Glowing radio green screen
    c.register("radio_led", 36, 48, 14, 16)
    c.fill_rect(36, 48, 14, 16, (62, 236, 124))
    c.fill_rect(39, 51, 8, 10, (176, 255, 198))

    # (50, 48, 14, 16): Red thermal tube / patch accent
    c.register("red_accent", 50, 48, 14, 16)
    c.paint_metal_plate(50, 48, 14, 16, base=(184, 46, 42), rust_amount=0.0, scratches=1, bevel=True)

    return c


def build_hood() -> None:
    """Fur-lined Arctic Parka Hood with ski goggles & thermal respirator mask."""
    tex = _make_arctic_tex(3410)
    tex_path = TEX_ITEM_DIR / "arctic_hood_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [20, 205, 0], "translation": [0, 0.2, 0], "scale": [0.85, 0.85, 0.85]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, 0.5, 0], "scale": [1.62, 1.62, 1.62]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/arctic_hood_3d", "particle": "rustcraft:item/arctic_hood_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — arctic_hood",
    )
    uv_bl = tex.region_uv("parka_blue", 0.2)
    uv_fr = tex.region_uv("fur_trim", 0.2)
    uv_bk = tex.region_uv("thermal_black", 0.2)
    uv_gg = tex.region_uv("goggles", 0.2)
    uv_rf = tex.region_uv("reflective", 0.2)
    uv_sl = tex.region_uv("slate_grey", 0.2)
    uv_rd = tex.region_uv("red_accent", 0.2)

    # 1. Quilted cobalt blue parka hood & rear cinch toggle (8 els)
    mb.box("hood_core",      [3.15, 3.30, 3.60],  [12.85, 12.60, 12.90], uv_bl)
    mb.box("hood_crown",     [3.80, 12.55, 4.10], [12.20, 13.65, 12.40], uv_bl)
    mb.box("hood_back",      [3.65, 3.80, 12.65], [12.35, 12.20, 13.55], uv_bl)
    mb.box("hood_seam_top",  [7.40, 13.20, 3.90], [8.60, 13.80, 12.70],  uv_bk)
    mb.box("rear_refl",      [5.20, 7.60, 13.35], [10.80, 8.70, 13.75],  uv_rf)
    mb.box("rear_cinch",     [7.25, 6.20, 13.40], [8.75, 7.40, 13.95],   uv_bk)
    mb.box("neck_gaiter",    [3.65, 2.00, 4.00],  [12.35, 3.45, 12.20],  uv_bk)
    mb.box("hood_rim_inner", [3.60, 3.40, 3.00],  [12.40, 12.40, 4.00],  uv_bk)

    # 2. Thick 3D sculpted fluffy fur ruff framing the entire face (zero coplanar z-fighting!)
    mb.box("fur_top",        [2.75, 11.45, 1.90], [13.25, 13.40, 4.30],  uv_fr)
    mb.box("fur_top_tuft_l", [3.40, 12.90, 1.75], [6.80, 13.95, 3.75],   uv_fr)
    mb.box("fur_top_tuft_r", [9.20, 12.90, 1.75], [12.60, 13.95, 3.75],  uv_fr)
    mb.box("fur_left",       [2.45, 4.10, 1.96],  [4.35, 11.45, 4.24],   uv_fr)
    mb.box("fur_left_tuft",  [2.15, 6.20, 1.75],  [3.60, 10.60, 3.75],   uv_fr)
    mb.box("fur_right",      [11.65, 4.10, 1.96], [13.55, 11.45, 4.24],  uv_fr)
    mb.box("fur_right_tuft", [12.40, 6.20, 1.75], [13.85, 10.60, 3.75],  uv_fr)
    mb.box("fur_chin_l",     [2.85, 2.75, 2.18],  [6.10, 4.45, 4.32],    uv_fr)
    mb.box("fur_chin_r",     [9.90, 2.75, 2.18],  [13.15, 4.45, 4.32],   uv_fr)
    mb.box("fur_ear_l",      [2.50, 4.40, 3.68],  [3.40, 11.40, 5.10],   uv_fr)
    mb.box("fur_ear_r",      [12.60, 4.40, 3.68], [13.50, 11.40, 5.10],  uv_fr)
    mb.box("fur_crown_mid",  [6.50, 13.10, 1.85], [9.50, 14.05, 3.85],   uv_fr)

    # 3. Blizzard ski goggles recessed inside the fur ruff (zero z-fighting!)
    mb.box("goggle_glass",   [4.45, 7.65, 2.35],  [11.55, 10.75, 3.20],  uv_gg)
    mb.box("goggle_top",     [4.05, 10.55, 2.04], [11.95, 11.35, 3.40],  uv_sl)
    mb.box("goggle_bot",     [4.20, 7.15, 2.04],  [11.80, 7.80, 3.40],   uv_sl)
    mb.box("goggle_l",       [3.95, 7.60, 2.08],  [4.65, 10.80, 3.36],   uv_sl)
    mb.box("goggle_r",       [11.35, 7.60, 2.08], [12.05, 10.80, 3.36],  uv_sl)
    mb.box("goggle_bridge",  [7.45, 7.10, 1.85],  [8.55, 8.20, 2.65],    uv_bk)
    mb.box("goggle_vent",    [5.20, 11.10, 1.85], [10.80, 11.50, 2.40],  uv_rf)

    # 4. Black thermal respirator snout, frost filter & red breather hose (zero z-fighting!)
    mb.box("mask_snout",     [5.60, 3.30, 1.80],  [10.40, 7.20, 3.60],   uv_bk)
    mb.box("mask_nose",      [6.65, 6.40, 1.65],  [9.35, 7.65, 2.85],    uv_bk)
    mb.box("mask_vent_ring", [6.60, 4.10, 1.40],  [9.40, 6.10, 2.05],    uv_sl)
    mb.box("mask_vent_core", [7.15, 4.55, 1.25],  [8.85, 5.65, 1.65],    uv_bk)
    mb.box("cheek_valve_l",  [4.55, 4.00, 2.05],  [5.85, 5.65, 3.50],    uv_sl)
    mb.box("cheek_valve_r",  [10.15, 4.00, 2.05], [11.45, 5.65, 3.50],   uv_sl)
    mb.box("red_hose_front", [10.50, 2.40, 2.35], [11.25, 4.50, 3.10],   uv_rd)
    mb.box("red_hose_side",  [11.00, 2.20, 2.45], [12.90, 2.95, 5.20],   uv_rd)
    mb.box("side_patch_r",   [12.75, 7.60, 6.80], [13.15, 9.80, 9.40],   uv_rf)

    out_json = MODELS_DIR / "arctic_hood.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_chestplate() -> None:
    tex = _make_arctic_tex(3420)
    tex_path = TEX_ITEM_DIR / "arctic_chestplate_3d.png"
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
        textures={"0": "rustcraft:item/arctic_chestplate_3d", "particle": "rustcraft:item/arctic_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — arctic_chestplate",
    )
    uv_bl = tex.region_uv("parka_blue", 0.2)
    uv_fr = tex.region_uv("fur_trim", 0.2)
    uv_bk = tex.region_uv("thermal_black", 0.2)
    uv_rp = tex.region_uv("rope_yellow", 0.2)
    uv_rf = tex.region_uv("reflective", 0.2)
    uv_sl = tex.region_uv("slate_grey", 0.2)
    uv_rb = tex.region_uv("radio_brown", 0.2)
    uv_rl = tex.region_uv("radio_led", 0.2)
    uv_rd = tex.region_uv("red_accent", 0.2)

    # 1. Quilted parka torso, fluffy fur collar, harness straps, coiled yellow rope & waist radio! (16 els)
    mb.box("torso_core",     [3.70, 2.00, 5.55],  [12.30, 12.90, 10.45], uv_bl)
    mb.box("parka_baffle_t", [3.95, 8.60, 5.10],  [12.05, 12.20, 5.85],  uv_bl)
    mb.box("parka_baffle_m", [3.95, 4.90, 5.10],  [12.05, 8.35, 5.85],   uv_bl)
    mb.box("fur_collar",     [4.95, 12.50, 5.45], [11.05, 14.25, 10.55], uv_fr)
    mb.box("neck_inner",     [5.65, 13.60, 6.15], [10.35, 14.40, 9.85],  uv_bk)
    mb.box("harness_l",      [4.55, 3.30, 4.85],  [5.80, 13.10, 5.45],   uv_bk)
    mb.box("harness_r",      [10.20, 3.30, 4.85], [11.45, 13.10, 5.45],  uv_bk)
    # Coiled yellow climbing rope slung diagonally across chest!
    mb.box("rope_coil_1",    [4.20, 7.60, 4.30],  [11.80, 9.35, 5.15],   uv_rp, rot=([8.0, 8.5, 4.75], "z", -45.0))
    mb.box("rope_coil_2",    [4.60, 6.75, 4.20],  [11.60, 7.75, 5.05],   uv_rp, rot=([8.0, 7.9, 4.65], "z", -45.0))
    mb.box("waist_belt",     [3.50, 3.00, 5.00],  [12.50, 4.35, 10.70],  uv_bk)
    mb.box("belt_buckle",    [9.40, 3.10, 4.75],  [10.90, 4.25, 5.25],   uv_rf)
    # Handheld walkie-talkie clipped to front waist with glowing green screen!
    mb.box("radio_body",     [6.65, 2.25, 4.10],  [9.35, 5.55, 5.25],    uv_rb)
    mb.box("radio_frame",    [6.95, 3.30, 3.92],  [9.05, 5.10, 4.30],    uv_bk)
    mb.box("radio_screen",   [7.25, 3.60, 3.80],  [8.75, 4.80, 4.05],    uv_rl, shade=False)
    mb.box("radio_ant",      [8.60, 5.45, 4.35],  [9.10, 7.55, 4.85],    uv_bk)
    mb.box("zipper_flap",    [7.55, 5.55, 4.95],  [8.45, 12.60, 5.30],   uv_bk)

    # 2. Quilted sleeves, expedition patches, reflective bands & thermal gloves (14 els)
    orig_l = [3.40, 11.40, 8.00]
    mb.box("shldr_l",        [1.00, 10.00, 5.85], [4.10, 13.05, 10.15],  uv_bl)
    mb.box("sleeve_l",       [0.90, 5.25, 6.10],  [3.85, 10.60, 9.90],   uv_bl, rot=(orig_l, "z", -22.5))
    mb.box("patch_l",        [0.68, 8.20, 6.80],  [1.08, 10.10, 9.20],   uv_rf, rot=(orig_l, "z", -22.5))
    mb.box("patch_red_l",    [0.64, 7.60, 7.00],  [1.04, 8.20, 9.00],    uv_rd, rot=(orig_l, "z", -22.5))
    mb.box("refl_band_l",    [0.78, 5.65, 6.00],  [3.98, 6.50, 10.00],   uv_rf, rot=(orig_l, "z", -22.5))
    mb.box("glove_l",        [0.85, 2.90, 6.10],  [3.90, 5.35, 9.90],    uv_bk, rot=(orig_l, "z", -22.5))
    mb.box("glove_pad_l",    [0.72, 3.60, 5.95],  [4.02, 4.45, 6.45],    uv_sl, rot=(orig_l, "z", -22.5))

    orig_r = [12.60, 11.40, 8.00]
    mb.box("shldr_r",        [11.90, 10.00, 5.85],[15.00, 13.05, 10.15], uv_bl)
    mb.box("sleeve_r",       [12.15, 5.25, 6.10], [15.10, 10.60, 9.90],  uv_bl, rot=(orig_r, "z", 22.5))
    mb.box("patch_r",        [14.92, 8.20, 6.80], [15.32, 10.10, 9.20],  uv_rf, rot=(orig_r, "z", 22.5))
    mb.box("patch_red_r",    [14.96, 7.60, 7.00], [15.36, 8.20, 9.00],   uv_rd, rot=(orig_r, "z", 22.5))
    mb.box("refl_band_r",    [12.02, 5.65, 6.00], [15.22, 6.50, 10.00],  uv_rf, rot=(orig_r, "z", 22.5))
    mb.box("glove_r",        [12.10, 2.90, 6.10], [15.15, 5.35, 9.90],   uv_bk, rot=(orig_r, "z", 22.5))
    mb.box("glove_pad_r",    [11.98, 3.60, 5.95], [15.28, 4.45, 6.45],   uv_sl, rot=(orig_r, "z", 22.5))

    # 3. Polar expedition backpack with reflective strip & yellow bedroll/rope (8 els)
    mb.box("pack_main",      [4.75, 4.55, 10.30], [11.25, 12.10, 13.35], uv_bk)
    mb.box("pack_flap",      [4.60, 9.80, 10.50], [11.40, 12.40, 13.55], uv_bl)
    mb.box("pack_refl",      [5.10, 8.40, 13.15], [10.90, 9.45, 13.65],  uv_rf)
    mb.box("pack_pocket",    [5.35, 5.20, 12.95], [10.65, 8.10, 13.95],  uv_sl)
    mb.box("pack_rope_roll", [4.95, 3.30, 10.80], [11.05, 4.95, 12.85],  uv_rp)
    mb.box("pack_strap_l",   [5.40, 3.15, 10.40], [6.20, 12.55, 13.65],  uv_bk)
    mb.box("pack_strap_r",   [9.80, 3.15, 10.40], [10.60, 12.55, 13.65], uv_bk)
    mb.box("pack_hook",      [7.45, 10.20, 13.45],[8.55, 11.40, 13.85],  uv_rd)

    out_json = MODELS_DIR / "arctic_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_leggings() -> None:
    tex = _make_arctic_tex(3430)
    tex_path = TEX_ITEM_DIR / "arctic_leggings_3d.png"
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
        textures={"0": "rustcraft:item/arctic_leggings_3d", "particle": "rustcraft:item/arctic_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — arctic_leggings",
    )
    uv_bl = tex.region_uv("parka_blue", 0.2)
    uv_bk = tex.region_uv("thermal_black", 0.2)
    uv_sl = tex.region_uv("slate_grey", 0.2)
    uv_rf = tex.region_uv("reflective", 0.2)
    uv_rp = tex.region_uv("rope_yellow", 0.2)
    uv_rd = tex.region_uv("red_accent", 0.2)

    mb.box("pelvis",         [3.75, 9.75, 5.80],  [12.25, 12.60, 10.20], uv_bk)
    mb.box("waist_belt",     [3.45, 12.25, 5.45], [12.55, 14.00, 10.55], uv_sl)
    mb.box("belt_buckle",    [6.80, 12.40, 5.10], [9.20, 13.85, 5.65],   uv_rf)
    mb.box("carabiner_l",    [3.00, 11.10, 6.95], [3.65, 12.90, 8.65],   uv_rd)
    mb.box("rope_loop_l",    [2.85, 9.70, 7.15],  [3.70, 11.45, 8.85],   uv_rp)
    mb.box("rear_pouch",     [5.65, 11.55, 10.25],[10.35, 13.85, 11.35], uv_bk)
    mb.box("rear_refl",      [6.30, 12.35, 11.20],[9.70, 13.00, 11.50],  uv_rf)
    mb.box("hip_clip_r",     [12.35, 11.55, 7.20],[13.05, 13.15, 8.80],  uv_rf)

    for side, x0, x1, osign in [("l", 3.65, 7.55, -1), ("r", 8.45, 12.35, 1)]:
        mb.box(f"thigh_{side}",    [x0, 5.80, 5.90], [x1, 10.20, 10.10], uv_bk)
        mb.box(f"shin_{side}",     [x0 + 0.08, 1.85, 6.00], [x1 - 0.08, 6.00, 10.00], uv_sl)
        mb.box(f"knee_pad_{side}", [x0 + 0.25, 4.85, 5.25], [x1 - 0.25, 7.45, 6.15], uv_sl)
        mb.box(f"knee_bar_{side}", [x0 + 0.60, 5.65, 5.05], [x1 - 0.60, 6.65, 5.45], uv_bk)
        mb.box(f"ankle_gait_{side}",[x0 - 0.05, 1.55, 5.85],[x1 + 0.05, 2.70, 10.15], uv_bk)
        mb.box(f"ankle_refl_{side}",[x0 - 0.10, 2.55, 5.80],[x1 + 0.10, 3.10, 10.20], uv_rf)
        ox0 = (x0 - 0.28) if osign < 0 else (x1 - 0.04)
        ox1 = (x0 + 0.04) if osign < 0 else (x1 + 0.28)
        mb.box(f"blue_pipe_{side}",[ox0, 5.40, 7.45], [ox1, 12.15, 8.55], uv_bl)
        mb.box(f"cargo_{side}",    [ox0 - (0.28 if osign < 0 else 0), 7.10, 6.50],
                                   [ox1 + (0 if osign < 0 else 0.28), 9.65, 9.50], uv_sl)
        mb.box(f"cargo_zip_{side}",[ox0 - (0.35 if osign < 0 else -0.05), 9.05, 6.80],
                                   [ox1 + (-0.05 if osign < 0 else 0.35), 9.50, 9.20], uv_bl)
        mb.box(f"knee_str_{side}", [x0 - 0.12, 5.65, 9.65], [x1 + 0.12, 6.60, 10.28], uv_bk)

    out_json = MODELS_DIR / "arctic_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_boots() -> None:
    tex = _make_arctic_tex(3440)
    tex_path = TEX_ITEM_DIR / "arctic_boots_3d.png"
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
        textures={"0": "rustcraft:item/arctic_boots_3d", "particle": "rustcraft:item/arctic_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — arctic_boots",
    )
    uv_bl = tex.region_uv("parka_blue", 0.2)
    uv_fr = tex.region_uv("fur_trim", 0.2)
    uv_bk = tex.region_uv("thermal_black", 0.2)
    uv_sl = tex.region_uv("slate_grey", 0.2)
    uv_rf = tex.region_uv("reflective", 0.2)
    uv_rd = tex.region_uv("red_accent", 0.2)

    for side, cx, osign in [("l", 4.75, -1), ("r", 11.25, 1)]:
        x0, x1 = cx - 2.35, cx + 2.35
        mb.box(f"sole_{side}",      [x0 - 0.22, 1.35, 3.20], [x1 + 0.22, 2.65, 11.90], uv_bk)
        mb.box(f"grip_rim_{side}",  [x0 - 0.26, 1.85, 3.15], [x1 + 0.26, 2.35, 11.95], uv_rf)
        mb.box(f"cleat_f_{side}",   [x0 - 0.10, 0.90, 3.50], [x1 + 0.10, 1.45, 6.20],  uv_bk)
        mb.box(f"cleat_b_{side}",   [x0 - 0.10, 0.90, 9.25], [x1 + 0.10, 1.45, 11.70], uv_bk)
        mb.box(f"foot_{side}",      [x0, 2.55, 4.05],        [x1, 5.15, 11.55],        uv_sl)
        mb.box(f"toe_bump_{side}",  [x0 + 0.08, 2.60, 3.25], [x1 - 0.08, 4.85, 5.85],  uv_bk)
        mb.box(f"heel_{side}",      [x0 - 0.08, 2.60, 10.35],[x1 + 0.08, 5.75, 11.78], uv_bk)
        mb.box(f"shaft_{side}",     [x0 + 0.05, 4.95, 6.45], [x1 - 0.05, 10.10, 11.45],uv_sl)
        mb.box(f"fur_cuff_{side}",  [x0 - 0.22, 9.85, 6.20], [x1 + 0.22, 11.65, 11.70],uv_fr)
        mb.box(f"blue_band_{side}", [x0 - 0.15, 8.95, 6.30], [x1 + 0.15, 9.95, 11.60], uv_bl)
        mb.box(f"inner_top_{side}", [x0 + 0.55, 11.35, 7.05],[x1 - 0.55, 11.75, 10.85],uv_bk)
        for i, ly in enumerate([5.55, 6.85, 8.15]):
            mb.box(f"lace_{side}_{i}", [cx - 1.05, ly, 6.10], [cx + 1.05, ly + 0.45, 6.55], uv_rf)
        bx0 = (x0 - 0.28) if osign < 0 else (x1 - 0.02)
        bx1 = (x0 + 0.02) if osign < 0 else (x1 + 0.28)
        mb.box(f"side_tag_{side}",  [bx0, 7.20, 7.80], [bx1, 8.40, 9.60], uv_rd)
        mb.box(f"crampon_l_{side}", [bx0, 1.00, 6.80], [bx1, 2.20, 8.60], uv_rf)
        mb.box(f"pull_loop_{side}", [cx - 0.55, 11.10, 11.50],[cx + 0.55, 12.35, 12.05],uv_rd)

    out_json = MODELS_DIR / "arctic_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_all() -> None:
    build_hood()
    build_chestplate()
    build_leggings()
    build_boots()


if __name__ == "__main__":
    build_all()
