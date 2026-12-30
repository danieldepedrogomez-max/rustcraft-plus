"""
Set Fallout #2: Traje del Refugio 111 (vault_visor, vault_chestplate, vault_leggings, vault_boots)
4 HD 3D models (64x64 dedicated texture + 30-42 elements each) matching build_armor_layers_ext.py.
- vault_visor: Retro-industrial Pip-Tech forehead goggles perched high so the player's face stays visible!
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def _make_vault_tex(seed: int) -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=seed, bg=(20, 28, 46, 255))

    # (0, 0, 28, 30): Cobalt blue Vault-Tec jumpsuit fabric with vertical seam & subtle wear
    c.register("vault_blue", 0, 0, 28, 30)
    c.paint_metal_plate(0, 0, 28, 30, base=(46, 86, 162), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="v")
    for y in range(2, 28):
        c.blend_px(14, y, (24, 46, 96), 0.55)
        c.blend_px(15, y, (94, 138, 214), 0.30)

    # (28, 0, 18, 30): Golden-yellow Vault stripe & '111' trim
    c.register("vault_gold", 28, 0, 18, 30)
    c.paint_metal_plate(28, 0, 18, 30, base=(216, 174, 46), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="v")
    for y in range(2, 28, 2):
        c.blend_px(37, y, (112, 86, 22), 0.65)

    # (46, 0, 18, 30): Back Vault '111' emblem on cobalt blue!
    c.register("back_111", 46, 0, 18, 30)
    c.paint_metal_plate(46, 0, 18, 30, base=(46, 86, 162), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v")
    gold = (224, 182, 48)
    for dx in (49, 54, 59):
        c.fill_rect(dx, 9, 2, 12, gold)
        c.set_px(dx - 1, 10, gold)
        c.fill_rect(dx - 1, 21, 4, 2, gold)

    # (0, 30, 22, 18): Dark brown leather cuffs, straps & combat boots
    c.register("leather", 0, 30, 22, 18)
    c.paint_leather_wrap(0, 30, 22, 18, base=(74, 54, 40), band_pitch=3, diagonal=False)

    # (22, 30, 20, 18): Brushed steel Vault buckles, Pip-Boy frame & goggle rims
    c.register("steel", 22, 30, 20, 18)
    c.paint_metal_plate(22, 30, 20, 18, base=(126, 132, 142), rust_amount=0.03, scratches=3, bevel=True)

    # (42, 30, 22, 18): Deep cyan-teal Pip-Tech goggle lens glass
    c.register("lens_glass", 42, 30, 22, 18)
    c.paint_glass(42, 30, 22, 18, base=(52, 174, 192), frame=True)

    # (0, 48, 22, 16): Darker padded cobalt blue (kneepads & seams)
    c.register("blue_dark", 0, 48, 22, 16)
    c.paint_metal_plate(0, 48, 22, 16, base=(30, 58, 114), rust_amount=0.0, scratches=2, bevel=True)

    # (22, 48, 20, 16): Glowing Pip-Boy phosphor green screen LED
    c.register("pip_green", 22, 48, 20, 16)
    c.fill_rect(22, 48, 20, 16, (56, 232, 102))
    c.fill_rect(25, 51, 14, 10, (162, 255, 184))

    # (42, 48, 22, 16): Dark charcoal boot sole & Pip-Boy housing
    c.register("charcoal", 42, 48, 22, 16)
    c.paint_metal_plate(42, 48, 22, 16, base=(36, 38, 42), rust_amount=0.0, scratches=2, bevel=True)

    return c


def build_visor() -> None:
    """Vault Pip-Tech forehead goggles & tactical headband (keeps player face visible!)."""
    tex = _make_vault_tex(3210)
    tex_path = TEX_ITEM_DIR / "vault_visor_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [20, 205, 0], "translation": [0, -1.8, 0], "scale": [0.92, 0.92, 0.92]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, 0.2, 0], "scale": [1.62, 1.62, 1.62]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.58, 0.58, 0.58]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, -1.5, 0], "scale": [0.94, 0.94, 0.94]},
    }
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vault_visor_3d", "particle": "rustcraft:item/vault_visor_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — vault_visor",
    )
    uv_bl = tex.region_uv("vault_blue", 0.2)
    uv_gd = tex.region_uv("vault_gold", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_gl = tex.region_uv("lens_glass", 0.2)
    uv_pg = tex.region_uv("pip_green", 0.2)
    uv_ch = tex.region_uv("charcoal", 0.2)

    # Perched on forehead (y=9.8..12.8) wrapping cleanly around player head (4..12) with hollow interior!
    # 1. Wrap-around leather goggle strap (4 thin outer walls, zero corner z-fighting!)
    mb.box("strap_front",    [3.35, 10.20, 3.35], [12.65, 11.95, 3.90], uv_lt)
    mb.box("strap_back",     [3.35, 10.20, 12.10],[12.65, 11.95, 12.65],uv_lt)
    mb.box("strap_left",     [3.35, 10.20, 3.90], [3.90, 11.95, 12.10], uv_lt)
    mb.box("strap_right",    [12.10, 10.20, 3.90],[12.65, 11.95, 12.10],uv_lt)
    # Vault blue/gold center top cross-strap + rear adjuster buckle
    mb.box("top_strap_blue", [6.85, 12.15, 3.65], [9.15, 12.65, 12.35], uv_bl)
    mb.box("top_strap_gold", [7.55, 12.28, 3.55], [8.45, 12.75, 12.45], uv_gd)
    mb.box("rear_buckle",    [6.90, 10.05, 12.30],[9.10, 12.10, 12.95], uv_st)

    # 2. Left & Right deep-bezel retro-futuristic Pip-Tech goggles (zero coplanar z-fighting!)
    for side, x0, x1 in [("l", 4.10, 7.50), ("r", 8.50, 11.90)]:
        mb.box(f"cup_top_{side}",   [x0, 11.75, 2.02], [x1, 12.45, 3.68], uv_st)
        mb.box(f"cup_bot_{side}",   [x0, 9.75, 2.02],  [x1, 10.45, 3.68], uv_st)
        mb.box(f"cup_out_{side}",   [x0 + 0.04, 10.45, 2.06], [x0 + 0.62, 11.75, 3.64], uv_st)
        mb.box(f"cup_in_{side}",    [x1 - 0.62, 10.45, 2.06], [x1 - 0.04, 11.75, 3.64], uv_st)
        mb.box(f"lens_{side}",      [x0 + 0.62, 10.45, 2.40], [x1 - 0.62, 11.75, 3.20], uv_gl)
        mb.box(f"pad_{side}",       [x0 - 0.10, 9.85, 3.20], [x1 + 0.10, 12.35, 3.78], uv_ch)
        mb.box(f"gold_ring_{side}", [x0 + 0.15, 12.15, 1.95], [x1 - 0.15, 12.55, 2.45], uv_gd)
        mb.box(f"bolt_{side}",      [x0 + 0.15, 10.90, 1.90], [x0 + 0.55, 11.30, 2.25], uv_gd)

    # 3. Center nose bridge, right-side Pip-Tech scanner pod, glowing LED & ear clamps (9 els)
    mb.box("nose_bridge",    [7.25, 10.65, 2.35], [8.75, 11.65, 3.55], uv_lt)
    mb.box("bridge_stud",    [7.65, 10.85, 2.15], [8.35, 11.45, 2.55], uv_gd)
    mb.box("scanner_box",    [12.15, 9.95, 3.85], [13.55, 12.15, 6.45],uv_ch)
    mb.box("scanner_trim",   [12.05, 11.60, 3.70],[13.65, 12.25, 6.60],uv_gd)
    mb.box("scanner_led",    [12.35, 10.45, 3.62],[13.30, 11.35, 4.00],uv_pg, shade=False)
    mb.box("scanner_ant",    [12.75, 12.15, 5.45],[13.20, 14.35, 5.95],uv_st)
    mb.box("side_clamp_l",   [3.05, 10.05, 5.20], [3.95, 12.10, 6.80], uv_st)
    mb.box("side_clamp_r",   [12.05, 10.05, 7.20],[12.95, 12.10, 8.80],uv_st)
    mb.box("badge_l",        [2.90, 10.45, 5.55], [3.20, 11.65, 6.45], uv_gd)

    out_json = MODELS_DIR / "vault_visor.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_chestplate() -> None:
    tex = _make_vault_tex(3220)
    tex_path = TEX_ITEM_DIR / "vault_chestplate_3d.png"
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
        textures={"0": "rustcraft:item/vault_chestplate_3d", "particle": "rustcraft:item/vault_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — vault_chestplate",
    )
    uv_bl = tex.region_uv("vault_blue", 0.2)
    uv_dk = tex.region_uv("blue_dark", 0.2)
    uv_gd = tex.region_uv("vault_gold", 0.2)
    uv_111 = tex.region_uv("back_111", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_pg = tex.region_uv("pip_green", 0.2)
    uv_ch = tex.region_uv("charcoal", 0.2)

    # 1. Cobalt Vault jumpsuit torso, golden collar, center zipper band & back '111' (14 els)
    mb.box("torso_core",     [3.90, 2.15, 5.75],  [12.10, 12.90, 10.25], uv_bl)
    mb.box("chest_contour",  [4.35, 7.20, 5.25],  [11.65, 12.35, 5.95],  uv_bl)
    mb.box("gold_stripe_f",  [6.90, 2.50, 5.05],  [9.10, 12.75, 5.55],   uv_gd)
    mb.box("zipper_pull",    [7.65, 11.40, 4.88], [8.35, 12.35, 5.25],   uv_st)
    mb.box("collar_blue",    [5.35, 12.75, 5.95], [10.65, 14.15, 10.05], uv_dk)
    mb.box("collar_gold",    [5.05, 12.50, 5.65], [10.95, 13.45, 10.35], uv_gd)
    # Vault-Tec chest plug + subtle wire
    mb.box("chest_plug",     [9.65, 9.25, 4.75],  [11.15, 11.10, 5.55],  uv_st)
    mb.box("chest_wire",     [10.20, 10.85, 5.10],[11.85, 12.65, 5.70],  uv_ch)
    mb.box("chest_pin_l",    [4.95, 10.05, 4.95], [5.85, 10.85, 5.45],   uv_st)
    # Golden waist belt & steel Vault clasp
    mb.box("waist_gold",     [3.65, 1.80, 5.45],  [12.35, 3.15, 10.55],  uv_gd)
    mb.box("waist_buckle",   [7.05, 1.90, 5.15],  [8.95, 3.05, 5.65],    uv_st)
    # Back '111' plaque + spine seam
    mb.box("back_111_panel", [4.65, 4.50, 10.10], [11.35, 11.85, 10.60], {"south": uv_111, "default": uv_bl})
    mb.box("side_seam_l",    [3.68, 3.20, 7.60],  [4.02, 12.20, 8.40],   uv_dk)
    mb.box("side_seam_r",    [11.98, 3.20, 7.60], [12.32, 12.20, 8.40],  uv_dk)

    # 2. Sleeves, golden shoulder stripes, leather bracers & Pip-Boy on left wrist! (18 els)
    orig_l = [3.40, 11.40, 8.00]
    mb.box("shldr_l",        [1.20, 10.10, 6.05], [4.15, 12.95, 9.95],   uv_bl)
    mb.box("shldr_gold_l",   [1.15, 12.70, 7.35], [4.25, 13.18, 8.65],   uv_gd)
    mb.box("sleeve_l",       [1.05, 5.80, 6.25],  [3.80, 10.60, 9.75],   uv_bl, rot=(orig_l, "z", -22.5))
    mb.box("stripe_arm_l",   [0.92, 6.00, 7.45],  [1.28, 10.45, 8.55],   uv_gd, rot=(orig_l, "z", -22.5))
    mb.box("cuff_l",         [0.85, 3.15, 6.05],  [3.95, 6.00, 9.95],    uv_lt, rot=(orig_l, "z", -22.5))
    # Mini Pip-Boy unit mounted on left wrist!
    mb.box("pipboy_body",    [0.35, 3.90, 6.45],  [1.30, 5.85, 9.55],    uv_ch, rot=(orig_l, "z", -22.5))
    mb.box("pipboy_screen",  [0.20, 4.25, 6.95],  [0.55, 5.50, 8.65],    uv_pg, rot=(orig_l, "z", -22.5), shade=False)
    mb.box("pipboy_dial",    [0.22, 4.35, 8.85],  [0.65, 5.35, 9.35],    uv_st, rot=(orig_l, "z", -22.5))
    mb.box("glove_rim_l",    [0.95, 2.75, 6.15],  [3.85, 3.30, 9.85],    uv_ch, rot=(orig_l, "z", -22.5))

    orig_r = [12.60, 11.40, 8.00]
    mb.box("shldr_r",        [11.85, 10.10, 6.05],[14.80, 12.95, 9.95],  uv_bl)
    mb.box("shldr_gold_r",   [11.75, 12.70, 7.35],[14.85, 13.18, 8.65],  uv_gd)
    mb.box("sleeve_r",       [12.20, 5.80, 6.25], [14.95, 10.60, 9.75],  uv_bl, rot=(orig_r, "z", 22.5))
    mb.box("stripe_arm_r",   [14.72, 6.00, 7.45], [15.08, 10.45, 8.55],  uv_gd, rot=(orig_r, "z", 22.5))
    mb.box("cuff_r",         [12.05, 3.15, 6.05], [15.15, 6.00, 9.95],   uv_lt, rot=(orig_r, "z", 22.5))
    mb.box("cuff_strap_r",   [11.95, 4.95, 5.95], [15.25, 5.55, 10.05],  uv_ch, rot=(orig_r, "z", 22.5))
    mb.box("cuff_buck_r",    [14.95, 4.85, 7.45], [15.42, 5.65, 8.55],   uv_st, rot=(orig_r, "z", 22.5))
    mb.box("glove_rim_r",    [12.15, 2.75, 6.15], [15.05, 3.30, 9.85],   uv_ch, rot=(orig_r, "z", 22.5))
    mb.box("elbow_pad_r",    [12.10, 7.20, 9.45], [15.05, 8.60, 10.05],  uv_dk, rot=(orig_r, "z", 22.5))

    out_json = MODELS_DIR / "vault_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_leggings() -> None:
    tex = _make_vault_tex(3230)
    tex_path = TEX_ITEM_DIR / "vault_leggings_3d.png"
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
        textures={"0": "rustcraft:item/vault_leggings_3d", "particle": "rustcraft:item/vault_leggings_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — vault_leggings",
    )
    uv_bl = tex.region_uv("vault_blue", 0.2)
    uv_dk = tex.region_uv("blue_dark", 0.2)
    uv_gd = tex.region_uv("vault_gold", 0.2)
    uv_lt = tex.region_uv("leather", 0.2)
    uv_st = tex.region_uv("steel", 0.2)

    mb.box("pelvis",         [3.85, 9.75, 5.90],  [12.15, 12.60, 10.10], uv_bl)
    mb.box("waist_gold",     [3.55, 12.35, 5.60], [12.45, 13.95, 10.40], uv_gd)
    mb.box("belt_clasp",     [6.90, 12.45, 5.25], [9.10, 13.85, 5.75],   uv_st)
    mb.box("hip_pouch_l",    [3.15, 11.40, 6.70], [3.85, 13.40, 9.30],   uv_lt)
    mb.box("hip_pouch_r",    [12.15, 11.40, 6.70],[12.85, 13.40, 9.30],  uv_lt)
    mb.box("hip_snap_l",     [2.98, 12.45, 7.65], [3.25, 13.00, 8.35],   uv_st)
    mb.box("hip_snap_r",     [12.75, 12.45, 7.65],[13.02, 13.00, 8.35],  uv_st)
    mb.box("rear_belt_tag",  [6.70, 12.30, 10.25],[9.30, 13.90, 10.75],  uv_lt)

    for side, x0, x1, osign in [("l", 3.75, 7.50, -1), ("r", 8.50, 12.25, 1)]:
        mb.box(f"leg_up_{side}",   [x0, 5.85, 6.00], [x1, 10.10, 10.00], uv_bl)
        mb.box(f"leg_lo_{side}",   [x0 + 0.12, 1.85, 6.12], [x1 - 0.12, 6.05, 9.88], uv_bl)
        mb.box(f"knee_pad_{side}", [x0 + 0.30, 4.95, 5.45], [x1 - 0.30, 7.35, 6.20], uv_dk)
        mb.box(f"knee_rim_{side}", [x0 + 0.65, 5.45, 5.25], [x1 - 0.65, 6.85, 5.65], uv_bl)
        mb.box(f"ankle_rib_{side}",[x0 + 0.02, 1.60, 5.98], [x1 - 0.02, 2.55, 10.02], uv_dk)
        mb.box(f"calf_pad_{side}", [x0 + 0.35, 3.00, 9.65], [x1 - 0.35, 5.30, 10.15], uv_dk)
        sx0 = (x0 - 0.20) if osign < 0 else (x1 - 0.04)
        sx1 = (x0 + 0.04) if osign < 0 else (x1 + 0.20)
        mb.box(f"gold_piping_{side}", [sx0, 2.55, 7.45], [sx1, 12.30, 8.55], uv_gd)
        mb.box(f"thigh_seam_{side}",  [x0 - 0.06, 8.20, 5.88], [x1 + 0.06, 8.75, 10.12], uv_dk)
        mb.box(f"thigh_pocket_{side}",[sx0 - (0.25 if osign < 0 else 0.0), 7.20, 6.60],
                                      [sx1 + (0.0 if osign < 0 else 0.25), 9.45, 9.40], uv_dk)
        mb.box(f"pocket_zip_{side}",  [sx0 - (0.32 if osign < 0 else -0.05), 8.95, 6.85],
                                      [sx1 + (-0.05 if osign < 0 else 0.32), 9.30, 9.15], uv_gd)

    out_json = MODELS_DIR / "vault_leggings.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_boots() -> None:
    tex = _make_vault_tex(3240)
    tex_path = TEX_ITEM_DIR / "vault_boots_3d.png"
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
        textures={"0": "rustcraft:item/vault_boots_3d", "particle": "rustcraft:item/vault_boots_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — vault_boots",
    )
    uv_lt = tex.region_uv("leather", 0.2)
    uv_ch = tex.region_uv("charcoal", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_gd = tex.region_uv("vault_gold", 0.2)
    uv_bl = tex.region_uv("vault_blue", 0.2)

    for side, cx, osign in [("l", 4.75, -1), ("r", 11.25, 1)]:
        x0, x1 = cx - 2.25, cx + 2.25
        mb.box(f"sole_{side}",      [x0 - 0.18, 1.35, 3.30], [x1 + 0.18, 2.60, 11.80], uv_ch)
        mb.box(f"tread_f_{side}",   [x0 - 0.08, 0.95, 3.55], [x1 + 0.08, 1.45, 6.20],  uv_ch)
        mb.box(f"tread_b_{side}",   [x0 - 0.08, 0.95, 9.25], [x1 + 0.08, 1.45, 11.60], uv_ch)
        mb.box(f"foot_{side}",      [x0, 2.55, 4.10],        [x1, 5.05, 11.50],        uv_lt)
        mb.box(f"toe_{side}",       [x0 + 0.12, 2.60, 3.35], [x1 - 0.12, 4.75, 5.75],  uv_lt)
        mb.box(f"heel_{side}",      [x0 - 0.06, 2.60, 10.40],[x1 + 0.06, 5.60, 11.68], uv_ch)
        mb.box(f"shaft_{side}",     [x0 + 0.05, 4.90, 6.50], [x1 - 0.05, 11.10, 11.40],uv_lt)
        mb.box(f"tongue_{side}",    [cx - 1.10, 4.85, 6.18], [cx + 1.10, 10.80, 6.70], uv_ch)
        for i, ly in enumerate([5.55, 6.95, 8.35, 9.75]):
            mb.box(f"lace_{side}_{i}", [cx - 0.95, ly, 6.02], [cx + 0.95, ly + 0.42, 6.32], uv_st)
        mb.box(f"cuff_trim_{side}", [x0 - 0.10, 10.55, 6.35],[x1 + 0.10, 11.45, 11.55],uv_bl)
        mb.box(f"cuff_gold_{side}", [x0 - 0.14, 10.25, 6.30],[x1 + 0.14, 10.65, 11.60],uv_gd)
        mb.box(f"inner_top_{side}", [x0 + 0.50, 11.20, 7.05],[x1 - 0.50, 11.58, 10.85],uv_ch)
        bx0 = (x0 - 0.25) if osign < 0 else (x1 - 0.02)
        bx1 = (x0 + 0.02) if osign < 0 else (x1 + 0.25)
        mb.box(f"side_buck_{side}", [bx0, 8.55, 7.90], [bx1, 9.55, 9.50], uv_st)
        mb.box(f"pull_tab_{side}",  [cx - 0.55, 11.00, 11.40],[cx + 0.55, 12.15, 11.90],uv_lt)

    out_json = MODELS_DIR / "vault_boots.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_all() -> None:
    build_visor()
    build_chestplate()
    build_leggings()
    build_boots()


if __name__ == "__main__":
    build_all()
