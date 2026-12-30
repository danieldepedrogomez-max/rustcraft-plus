"""
Set Fallout #1: Servoarmadura T-60 (power_t60_helmet, power_t60_chestplate, power_t60_leggings, power_t60_boots)
4 HD 3D models (64x64 dedicated texture + 36-46 elements each) matching build_armor_layers_ext.py.
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def _make_t60_tex(seed: int) -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=seed, bg=(24, 26, 30, 255))

    # (0, 0, 26, 28): Gunmetal blue-grey T-60 armor steel
    c.register("steel", 0, 0, 26, 28)
    c.paint_metal_plate(0, 0, 26, 28, base=(92, 100, 114), rust_amount=0.0, scratches=7, bevel=True, brushed_dir="h", rivets=True)

    # (26, 0, 20, 28): Lighter beveled chrome-steel highlight armor slabs
    c.register("light_steel", 26, 0, 20, 28)
    c.paint_metal_plate(26, 0, 20, 28, base=(144, 154, 168), rust_amount=0.0, scratches=5, bevel=True, brushed_dir="v", rivets=True)

    # (46, 0, 18, 28): Dark hydraulic chassis, grilles & actuators
    c.register("dark_frame", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(40, 44, 52), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="h")

    # (0, 28, 22, 18): Signature T-60 khaki/tan bolted corner plates
    c.register("khaki", 0, 28, 22, 18)
    c.paint_metal_plate(0, 28, 22, 18, base=(158, 146, 122), rust_amount=0.0, scratches=4, bevel=True, rivets=True)

    # (22, 28, 22, 18): Ribbed hydraulic hoses (copper-brown rubber)
    c.register("hydr", 22, 28, 22, 18)
    c.paint_leather_wrap(22, 28, 22, 18, base=(112, 74, 52), band_pitch=3, diagonal=False)

    # (44, 28, 20, 18): Dark reflective T-60 visor glass
    c.register("visor", 44, 28, 20, 18)
    c.paint_glass(44, 28, 20, 18, base=(32, 46, 62), frame=True)

    # (0, 46, 22, 18): Perforated intake vent / respirator grille
    c.register("grille", 0, 46, 22, 18)
    c.paint_metal_plate(0, 46, 22, 18, base=(52, 56, 64), rust_amount=0.02, scratches=2, bevel=True)
    for gy in range(48, 62, 2):
        for gx in range(2, 20, 2):
            c.set_px(gx, gy, (14, 16, 20))

    # (22, 46, 20, 18): Glowing cold-white tactical headlamp / fusion core glow
    c.register("lamp_glow", 22, 46, 20, 18)
    c.fill_rect(22, 46, 20, 18, (196, 232, 255))
    c.fill_rect(25, 49, 14, 12, (242, 250, 255))
    c.bevel_rect(22, 46, 20, 18, 0.75, 0.75)

    # (42, 46, 22, 18): Fusion core yellow casing band
    c.register("fusion_gold", 42, 46, 22, 18)
    c.paint_metal_plate(42, 46, 22, 18, base=(212, 168, 40), rust_amount=0.02, scratches=3, bevel=True)

    return c


def build_helmet() -> None:
    tex = _make_t60_tex(3110)
    tex_path = TEX_ITEM_DIR / "power_t60_helmet_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [20, 205, 0], "translation": [0, 0.2, 0], "scale": [0.85, 0.85, 0.85]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, 0.4, 0], "scale": [1.62, 1.62, 1.62]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/power_t60_helmet_3d", "particle": "rustcraft:item/power_t60_helmet_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — power_t60_helmet",
    )
    uv_st = tex.region_uv("steel", 0.2)
    uv_lt = tex.region_uv("light_steel", 0.2)
    uv_dk = tex.region_uv("dark_frame", 0.2)
    uv_kh = tex.region_uv("khaki", 0.2)
    uv_hy = tex.region_uv("hydr", 0.2)
    uv_vi = tex.region_uv("visor", 0.2)
    uv_gr = tex.region_uv("grille", 0.2)
    uv_gl = tex.region_uv("lamp_glow", 0.2)

    # 1. Heavy sculpted T-60 armored dome & dorsal ridge (10 els)
    mb.box("dome_core",      [3.10, 3.60, 3.30],  [12.90, 12.60, 12.80], uv_st)
    mb.box("dome_crown",     [3.90, 12.55, 3.90], [12.10, 13.65, 12.20], uv_lt)
    mb.box("crown_ridge",    [6.90, 13.30, 3.40], [9.10, 14.20, 12.60],  uv_st)
    mb.box("rear_shell",     [3.70, 4.10, 12.60], [12.30, 12.10, 13.55], uv_st)
    mb.box("rear_vent_l",    [4.40, 6.20, 13.35], [7.20, 10.60, 14.10],  uv_dk)
    mb.box("rear_vent_r",    [8.80, 6.20, 13.35], [11.60, 10.60, 14.10], uv_dk)
    mb.box("neck_ring",      [3.50, 2.25, 3.70],  [12.50, 3.75, 12.40],  uv_dk)
    mb.box("cheek_plate_l",  [2.55, 4.60, 2.75],  [4.30, 8.20, 8.40],    uv_lt)
    mb.box("cheek_plate_r",  [11.70, 4.60, 2.75], [13.45, 8.20, 8.40],   uv_lt)
    mb.box("brow_armor",     [3.40, 10.35, 1.90], [12.60, 12.45, 3.60],  uv_lt)

    # 2. Recessed T-60 angular split visor & nose ridge (zero z-fighting!)
    mb.box("visor_glass",    [4.35, 7.80, 2.35],  [11.65, 9.85, 3.30],  uv_vi)
    mb.box("visor_frame_t",  [3.60, 9.85, 1.85],  [12.40, 10.60, 3.48],  uv_dk)
    mb.box("visor_frame_b",  [3.80, 7.05, 1.92],  [12.20, 7.80, 3.48],   uv_dk)
    mb.box("visor_frame_l",  [3.50, 7.80, 1.98],  [4.35, 9.85, 3.42],   uv_dk)
    mb.box("visor_frame_r",  [11.65, 7.80, 1.98], [12.50, 9.85, 3.42],  uv_dk)
    mb.box("nose_bridge",    [7.40, 6.20, 1.55],  [8.60, 10.20, 2.65],   uv_lt)
    # Glowing T-60 forehead tactical headlamp (top-right +X) + left sensor cylinder
    mb.box("lamp_body",      [11.20, 11.40, 1.60],[13.35, 13.45, 4.40],  uv_dk)
    mb.box("lamp_lens",      [11.45, 11.65, 1.40],[13.10, 13.20, 1.75],  uv_gl, shade=False)
    mb.box("sensor_l",       [2.65, 11.45, 1.95], [4.65, 13.25, 4.30],   uv_dk)

    # 3. Iconic T-60 snout respirator, circular filter & side cheek pods (12 els)
    mb.box("snout_base",     [5.35, 3.20, 1.35],  [10.65, 7.15, 3.55],   uv_st)
    mb.box("snout_ring",     [6.15, 3.65, 0.85],  [9.85, 6.45, 1.65],    uv_dk)
    mb.box("snout_grille",   [6.55, 4.05, 0.68],  [9.45, 6.05, 1.05],    uv_gr)
    mb.box("snout_hub",      [7.45, 4.65, 0.55],  [8.55, 5.45, 0.82],    uv_lt)
    # Dual angled cheek intake vents
    mb.box("intake_l",       [3.50, 3.80, 1.65],  [5.40, 6.00, 3.45],    uv_dk, rot=([5.2, 4.9, 2.5], "y", -22.5))
    mb.box("intake_l_gr",    [3.70, 4.05, 1.45],  [5.15, 5.75, 1.80],    uv_gr, rot=([5.2, 4.9, 2.5], "y", -22.5))
    mb.box("intake_r",       [10.60, 3.80, 1.65], [12.50, 6.00, 3.45],   uv_dk, rot=([10.8, 4.9, 2.5], "y", 22.5))
    mb.box("intake_r_gr",    [10.85, 4.05, 1.45], [12.30, 5.75, 1.80],   uv_gr, rot=([10.8, 4.9, 2.5], "y", 22.5))
    # Side hydraulic breathing hoses wrapping jaw to ear pods
    mb.box("hose_l",         [2.35, 3.45, 3.20],  [3.45, 4.65, 10.60],   uv_hy)
    mb.box("hose_r",         [12.55, 3.45, 3.20], [13.65, 4.65, 10.60],  uv_hy)
    mb.box("ear_pod_l",      [2.10, 6.30, 6.40],  [3.15, 9.80, 10.20],   uv_dk)
    mb.box("ear_pod_r",      [12.85, 6.30, 6.40], [13.90, 9.80, 10.20],  uv_dk)

    # 4. Side antenna, khaki cheek plates & bolts (7 els)
    mb.box("antenna_base",   [2.15, 9.60, 8.20],  [3.05, 12.60, 9.10],   uv_lt)
    mb.box("antenna_tip",    [2.35, 12.50, 8.40], [2.85, 15.20, 8.90],   uv_dk)
    mb.box("temple_kh_l",    [2.85, 8.40, 3.80],  [3.35, 10.40, 6.20],   uv_kh)
    mb.box("temple_kh_r",    [12.65, 8.40, 3.80], [13.15, 10.40, 6.20],  uv_kh)
    mb.box("jaw_chin",       [5.90, 2.50, 1.95],  [10.10, 3.35, 3.80],   uv_dk)
    mb.box("ear_hub_l",      [1.85, 7.20, 7.40],  [2.25, 8.90, 9.20],    uv_lt)
    mb.box("ear_hub_r",      [13.75, 7.20, 7.40], [14.15, 8.90, 9.20],   uv_lt)

    out_json = MODELS_DIR / "power_t60_helmet.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_chestplate() -> None:
    tex = _make_t60_tex(3120)
    tex_path = TEX_ITEM_DIR / "power_t60_chestplate_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 150, 0], "translation": [0, 2.2, 0.5], "scale": [0.45, 0.45, 0.45]},
        "thirdperson_lefthand":  {"rotation": [65, 150, 0], "translation": [0, 2.2, 0.5], "scale": [0.45, 0.45, 0.45]},
        "firstperson_righthand": {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.43, 0.43, 0.43]},
        "firstperson_lefthand":  {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.43, 0.43, 0.43]},
        "gui":                   {"rotation": [18, 200, 0], "translation": [0, 0.0, 0], "scale": [0.78, 0.78, 0.78]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.2, 0], "scale": [0.52, 0.52, 0.52]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0.2, 0], "scale": [0.86, 0.86, 0.86]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/power_t60_chestplate_3d", "particle": "rustcraft:item/power_t60_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — power_t60_chestplate",
    )
    uv_st = tex.region_uv("steel", 0.2)
    uv_lt = tex.region_uv("light_steel", 0.2)
    uv_dk = tex.region_uv("dark_frame", 0.2)
    uv_kh = tex.region_uv("khaki", 0.2)
    uv_hy = tex.region_uv("hydr", 0.2)
    uv_gr = tex.region_uv("grille", 0.2)
    uv_gl = tex.region_uv("lamp_glow", 0.2)
    uv_fg = tex.region_uv("fusion_gold", 0.2)

    # 1. Exo-frame torso & angular T-60 cuirass (13 els)
    mb.box("torso_frame",    [4.10, 2.10, 5.75],  [11.90, 12.80, 10.25], uv_dk)
    mb.box("gorget_ring",    [4.90, 12.40, 5.50], [11.10, 14.15, 10.50], uv_st)
    mb.box("gorget_inner",   [5.60, 13.40, 6.20], [10.40, 14.35, 9.80],  uv_kh)
    mb.box("chest_slab",     [4.05, 7.20, 4.30],  [11.95, 12.30, 5.85],  uv_st)
    mb.box("chest_bevel",    [4.90, 8.00, 3.85],  [11.10, 11.70, 4.65],  uv_lt)
    mb.box("chest_kh_l",     [3.85, 7.60, 4.45],  [5.20, 10.40, 5.65],   uv_kh)
    mb.box("chest_kh_r",     [10.80, 7.60, 4.45], [12.15, 10.40, 5.65],  uv_kh)
    mb.box("chest_vent_l",   [4.75, 6.75, 4.40],  [7.30, 7.55, 5.45],    uv_gr)
    mb.box("chest_vent_r",   [8.70, 6.75, 4.40],  [11.25, 7.55, 5.45],   uv_gr)
    # Exposed hydraulic abdomen & copper hoses
    mb.box("abs_spine",      [6.45, 2.95, 4.75],  [9.55, 7.10, 5.95],    uv_dk)
    mb.box("abs_hose_l",     [4.15, 3.25, 5.05],  [6.35, 6.95, 6.25],    uv_hy)
    mb.box("abs_hose_r",     [9.65, 3.25, 5.05],  [11.85, 6.95, 6.25],   uv_hy)
    mb.box("pelvic_plate",   [4.20, 1.70, 4.80],  [11.80, 3.25, 10.70],  uv_st)

    # 2. Massive sculpted T-60 pauldrons & armored gauntlets (18 els)
    orig_l = [3.35, 11.40, 8.00]
    mb.box("pauldron_l_main",[0.05, 9.60, 5.10],  [4.30, 14.05, 10.90],  uv_st)
    mb.box("pauldron_l_cap", [0.45, 13.40, 5.65], [3.85, 14.65, 10.35],  uv_lt)
    mb.box("pauldron_l_vent",[1.35, 9.95, 4.65],  [3.45, 12.05, 5.35],   uv_gr)
    mb.box("pauldron_l_rim", [-0.15, 9.20, 5.00], [4.10, 9.95, 11.00],   uv_dk)
    mb.box("elbow_l",        [1.10, 6.50, 6.35],  [3.65, 9.75, 9.65],    uv_hy, rot=(orig_l, "z", -22.5))
    mb.box("bracer_l",       [0.65, 3.85, 5.95],  [4.05, 7.20, 10.05],   uv_st, rot=(orig_l, "z", -22.5))
    mb.box("bracer_l_kh",    [0.55, 4.30, 6.30],  [1.10, 6.80, 9.70],    uv_kh, rot=(orig_l, "z", -22.5))
    mb.box("gauntlet_l",     [0.75, 2.35, 6.10],  [3.95, 4.10, 9.90],    uv_dk, rot=(orig_l, "z", -22.5))
    mb.box("knuckle_l",      [0.60, 2.65, 5.85],  [4.10, 3.45, 6.35],    uv_lt, rot=(orig_l, "z", -22.5))

    orig_r = [12.65, 11.40, 8.00]
    mb.box("pauldron_r_main",[11.70, 9.60, 5.10], [15.95, 14.05, 10.90], uv_st)
    mb.box("pauldron_r_cap", [12.15, 13.40, 5.65],[15.55, 14.65, 10.35], uv_lt)
    mb.box("pauldron_r_vent",[12.55, 9.95, 4.65], [14.65, 12.05, 5.35],  uv_gr)
    mb.box("pauldron_r_rim", [11.90, 9.20, 5.00], [16.15, 9.95, 11.00],  uv_dk)
    mb.box("elbow_r",        [12.35, 6.50, 6.35], [14.90, 9.75, 9.65],   uv_hy, rot=(orig_r, "z", 22.5))
    mb.box("bracer_r",       [11.95, 3.85, 5.95], [15.35, 7.20, 10.05],  uv_st, rot=(orig_r, "z", 22.5))
    mb.box("bracer_r_kh",    [14.90, 4.30, 6.30], [15.45, 6.80, 9.70],   uv_kh, rot=(orig_r, "z", 22.5))
    mb.box("gauntlet_r",     [12.05, 2.35, 6.10], [15.25, 4.10, 9.90],   uv_dk, rot=(orig_r, "z", 22.5))
    mb.box("knuckle_r",      [11.90, 2.65, 5.85], [15.40, 3.45, 6.35],   uv_lt, rot=(orig_r, "z", 22.5))

    # 3. Rear Fusion Core housing, turbine wheel & hydraulic pistons (11 els)
    mb.box("back_housing",   [4.60, 4.10, 10.10], [11.40, 12.50, 12.10], uv_st)
    mb.box("back_turbine",   [5.70, 9.00, 11.80], [10.30, 12.15, 13.05], uv_dk)
    mb.box("back_valve_ring",[6.35, 9.55, 12.75], [9.65, 11.65, 13.35],  uv_lt)
    mb.box("fusion_cage",    [6.30, 4.55, 11.75], [9.70, 8.70, 13.00],   uv_dk)
    mb.box("fusion_body",    [6.85, 5.05, 12.25], [9.15, 8.20, 13.30],   uv_fg)
    mb.box("fusion_glow",    [7.25, 5.55, 13.05], [8.75, 7.75, 13.45],   uv_gl, shade=False)
    mb.box("back_strut_l",   [4.15, 3.80, 10.65], [5.15, 12.90, 11.85],  uv_lt)
    mb.box("back_strut_r",   [10.85, 3.80, 10.65],[11.85, 12.90, 11.85], uv_lt)
    mb.box("exhaust_l",      [4.95, 12.30, 10.60],[6.45, 14.30, 12.05],  uv_dk)
    mb.box("exhaust_r",      [9.55, 12.30, 10.60],[11.05, 14.30, 12.05], uv_dk)
    mb.box("back_waist_cap", [5.20, 2.30, 10.30], [10.80, 4.25, 11.40],  uv_dk)

    out_json = MODELS_DIR / "power_t60_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_leggings() -> None:
    tex = _make_t60_tex(3130)
    tex_path = TEX_ITEM_DIR / "power_t60_leggings_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 150, 0], "translation": [0, 2.0, 0.5], "scale": [0.46, 0.46, 0.46]},
        "thirdperson_lefthand":  {"rotation": [65, 150, 0], "translation": [0, 2.0, 0.5], "scale": [0.46, 0.46, 0.46]},
        "firstperson_righthand": {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.44, 0.44, 0.44]},
        "firstperson_lefthand":  {"rotation": [0, 145, 0], "translation": [0.8, 1.5, 0], "scale": [0.44, 0.44, 0.44]},
        "gui":                   {"rotation": [18, 200, 0], "translation": [0, 0.0, 0], "scale": [0.84, 0.84, 0.84]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.54, 0.54, 0.54]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0.0, 0], "scale": [0.88, 0.88, 0.88]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/power_t60_leggings_3d", "particle": "rustcraft:item/power_t60_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — power_t60_leggings",
    )
    uv_st = tex.region_uv("steel", 0.2)
    uv_lt = tex.region_uv("light_steel", 0.2)
    uv_dk = tex.region_uv("dark_frame", 0.2)
    uv_kh = tex.region_uv("khaki", 0.2)
    uv_hy = tex.region_uv("hydr", 0.2)

    # Pelvis & hydraulic hip frame (8 els)
    mb.box("pelvis_frame",   [3.65, 9.70, 5.65],  [12.35, 13.80, 10.35], uv_dk)
    mb.box("waist_armor",    [3.35, 12.15, 5.30], [12.65, 14.05, 10.70], uv_st)
    mb.box("codpiece",       [6.45, 9.10, 4.95],  [9.55, 13.40, 5.95],   uv_lt)
    mb.box("groin_hose_l",   [4.20, 10.20, 5.15], [6.40, 12.20, 6.00],   uv_hy)
    mb.box("groin_hose_r",   [9.60, 10.20, 5.15], [11.80, 12.20, 6.00],  uv_hy)
    mb.box("hip_plate_l",    [2.95, 10.10, 6.10], [3.85, 13.40, 9.90],   uv_lt)
    mb.box("hip_plate_r",    [12.15, 10.10, 6.10],[13.05, 13.40, 9.90],  uv_lt)
    mb.box("rear_pelvis",    [4.45, 10.00, 10.05],[11.55, 13.30, 11.10], uv_st)

    # Heavy T-60 legs, slotted mechanical kneepads & rear pistons (28 els = 14 each)
    for side, x0, x1, osign in [("l", 3.45, 7.55, -1), ("r", 8.45, 12.55, 1)]:
        cx = (x0 + x1) * 0.5
        mb.box(f"thigh_armor_{side}", [x0, 5.85, 5.75], [x1, 10.30, 10.25], uv_st)
        mb.box(f"thigh_bevel_{side}", [x0 + 0.35, 7.55, 5.20], [x1 - 0.35, 10.10, 6.05], uv_lt)
        mb.box(f"shin_armor_{side}",  [x0 + 0.10, 1.70, 5.90], [x1 - 0.10, 6.00, 10.10], uv_st)
        mb.box(f"shin_front_{side}",  [x0 + 0.45, 2.00, 5.35], [x1 - 0.45, 5.10, 6.10], uv_lt)
        # Slotted mechanical kneepad with 3 armored ribs
        mb.box(f"knee_box_{side}",    [x0 + 0.25, 4.70, 4.95], [x1 - 0.25, 7.65, 6.15], uv_dk)
        for i, ky in enumerate([5.05, 5.95, 6.85]):
            mb.box(f"knee_rib_{side}_{i}", [x0 + 0.55, ky, 4.65], [x1 - 0.55, ky + 0.48, 5.20], uv_lt)
        # Outer servo disc + khaki plate
        ox0 = (x0 - 0.55) if osign < 0 else (x1 - 0.05)
        ox1 = (x0 + 0.05) if osign < 0 else (x1 + 0.55)
        mb.box(f"knee_servo_{side}",  [ox0, 5.35, 6.85], [ox1, 7.35, 9.15], uv_dk)
        mb.box(f"servo_cap_{side}",   [ox0 - 0.12 if osign < 0 else ox1 - 0.12, 5.85, 7.40],
                                      [ox0 + 0.12 if osign < 0 else ox1 + 0.12, 6.85, 8.60], uv_kh)
        mb.box(f"outer_guard_{side}", [ox0, 7.60, 6.45], [ox1, 9.80, 9.55], uv_lt)
        # Rear hydraulic leg piston
        mb.box(f"rear_piston_{side}", [cx - 0.75, 2.80, 9.95], [cx + 0.75, 8.90, 11.15], uv_dk)
        mb.box(f"rear_rod_{side}",    [cx - 0.38, 4.10, 10.75],[cx + 0.38, 7.80, 11.45], uv_hy)
        mb.box(f"ankle_ring_{side}",  [x0 - 0.08, 1.50, 5.75], [x1 + 0.08, 2.35, 10.25], uv_dk)
        mb.box(f"calf_guard_{side}",  [x0 + 0.30, 2.50, 9.65], [x1 - 0.30, 5.40, 10.45], uv_st)

    out_json = MODELS_DIR / "power_t60_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_boots() -> None:
    tex = _make_t60_tex(3140)
    tex_path = TEX_ITEM_DIR / "power_t60_boots_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [65, 145, 0], "translation": [0, 2.2, 0.5], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [65, 145, 0], "translation": [0, 2.2, 0.5], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 140, 0], "translation": [0.8, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 140, 0], "translation": [0.8, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [22, 208, 0], "translation": [0, 1.2, 0], "scale": [0.90, 0.90, 0.90]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.56, 0.56, 0.56]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 1.0, 0], "scale": [0.92, 0.92, 0.92]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/power_t60_boots_3d", "particle": "rustcraft:item/power_t60_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — power_t60_boots",
    )
    uv_st = tex.region_uv("steel", 0.2)
    uv_lt = tex.region_uv("light_steel", 0.2)
    uv_dk = tex.region_uv("dark_frame", 0.2)
    uv_kh = tex.region_uv("khaki", 0.2)

    # Pair of massive T-60 mechanical exo-boots (18 els each = 36 total)
    for side, cx, osign in [("l", 4.65, -1), ("r", 11.35, 1)]:
        x0, x1 = cx - 2.55, cx + 2.55
        mb.box(f"sole_{side}",       [x0 - 0.25, 1.15, 2.75], [x1 + 0.25, 2.65, 12.25], uv_dk)
        mb.box(f"cleat_f_{side}",    [x0 - 0.10, 0.75, 3.00], [x1 + 0.10, 1.25, 6.20],  uv_dk)
        mb.box(f"cleat_b_{side}",    [x0 - 0.10, 0.75, 9.20], [x1 + 0.10, 1.25, 12.00], uv_dk)
        mb.box(f"foot_base_{side}",  [x0, 2.55, 3.80],        [x1, 5.45, 11.80],        uv_st)
        # Signature T-60 3-ribbed heavy armored toe bumper
        mb.box(f"toe_housing_{side}",[x0 + 0.05, 2.60, 2.85], [x1 - 0.05, 5.10, 5.75],  uv_dk)
        for i, rx in enumerate([cx - 1.55, cx - 0.35, cx + 0.85]):
            mb.box(f"toe_rib_{side}_{i}", [rx, 2.75, 2.55], [rx + 0.70, 5.35, 5.85], uv_lt)
        # Upper mechanical shin cuff + T-60 front ankle roll-bar!
        mb.box(f"shaft_{side}",      [x0 + 0.05, 5.20, 6.20], [x1 - 0.05, 10.60, 11.65], uv_st)
        mb.box(f"collar_{side}",     [x0 - 0.18, 9.60, 6.00], [x1 + 0.18, 11.35, 11.85], uv_lt)
        mb.box(f"inner_top_{side}",  [x0 + 0.55, 11.15, 6.80],[x1 - 0.55, 11.55, 11.05], uv_dk)
        mb.box(f"rollbar_t_{side}",  [x0 - 0.25, 7.60, 4.95], [x1 + 0.25, 8.30, 5.75],   uv_lt)
        mb.box(f"rollbar_l_{side}",  [x0 - 0.25, 5.40, 5.05], [x0 + 0.35, 8.20, 6.50],   uv_dk)
        mb.box(f"rollbar_r_{side}",  [x1 - 0.35, 5.40, 5.05], [x1 + 0.25, 8.20, 6.50],   uv_dk)
        # Outer ankle servo disc & rear hydraulic heel stabilizer
        ox0 = (x0 - 0.50) if osign < 0 else (x1 - 0.05)
        ox1 = (x0 + 0.05) if osign < 0 else (x1 + 0.50)
        mb.box(f"servo_{side}",      [ox0, 4.20, 7.40], [ox1, 7.20, 10.40], uv_dk)
        mb.box(f"servo_cap_{side}",  [ox0 - 0.12 if osign < 0 else ox1 - 0.12, 5.00, 8.20],
                                     [ox0 + 0.12 if osign < 0 else ox1 + 0.12, 6.40, 9.60], uv_kh)
        mb.box(f"heel_stab_{side}",  [cx - 1.20, 2.50, 11.55],[cx + 1.20, 6.20, 12.60], uv_dk)
        mb.box(f"heel_pad_{side}",   [cx - 0.85, 6.00, 11.45],[cx + 0.85, 9.60, 12.25], uv_lt)

    out_json = MODELS_DIR / "power_t60_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_all() -> None:
    build_helmet()
    build_chestplate()
    build_leggings()
    build_boots()


if __name__ == "__main__":
    build_all()
