"""
Model #19: hazmat_chestplate — Industrial NBC Hazmat Chestplate (Peto Hazmat)
Dedicated 64x64 pixel-art texture + ~42 3D elements matching m06_hazmat_mask.py:
- Sculpted weathered yellow rubberized torso & angled sleeves with heat-welded seams
- Ribbed black rubber neck seal collar & front zipper storm-flap
- Dual vertical harness straps with brushed steel buckles & recessed chest dosimeter box (glowing green LED)
- Shoulder radiation trefoil patches & black chemical gauntlet cuffs with steel wrist rings
- Rear dual-cylinder NBC scrubber air-pack with yellow chemical rating stripe & red pressure valve
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1901, bg=(24, 24, 28, 255))

    # (0, 0, 28, 28): Industrial hazmat yellow rubberized fabric with heat-welded seam & grime
    c.register("suit_yellow", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(222, 174, 34), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="v", rivets=False)
    for y in range(2, 26):
        c.blend_px(14, y, (98, 74, 20), 0.58)
        c.blend_px(15, y, (248, 214, 86), 0.32)
    for y in range(21, 28):
        for x in range(0, 28):
            c.blend_px(x, y, (68, 56, 26), (y - 20) * 0.05)

    # (28, 0, 18, 28): Radiation trefoil shoulder badge on yellow
    c.register("rad_badge", 28, 0, 18, 28)
    c.paint_metal_plate(28, 0, 18, 28, base=(228, 180, 36), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v", rivets=False)
    c.bevel_rect(29, 1, 16, 26, 0.72, 0.72)
    cx, cy = 37, 14
    black = (24, 24, 28)
    c.fill_rect(cx - 1, cy - 1, 2, 2, black)
    c.fill_rect(cx - 5, cy - 6, 4, 4, black)
    c.fill_rect(cx + 1, cy - 6, 4, 4, black)
    c.fill_rect(cx - 2, cy + 2, 4, 4, black)

    # (46, 0, 18, 28): Heavy matte black rubber harness, belt & gauntlets
    c.register("rubber_black", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(40, 44, 50), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (0, 28, 22, 18): Olive-charcoal NBC air tank cylinder with yellow chemical stripe
    c.register("tank_olive", 0, 28, 22, 18)
    c.paint_metal_plate(0, 28, 22, 18, base=(56, 66, 54), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=False)
    c.fill_rect(1, 35, 20, 4, (226, 178, 32))
    c.add_noise(1, 35, 20, 4, strength=8.0)

    # (22, 28, 20, 18): Brushed steel buckles, wrist rings & clasps
    c.register("steel", 22, 28, 20, 18)
    c.paint_metal_plate(22, 28, 20, 18, base=(128, 136, 146), rust_amount=0.0, scratches=3, bevel=True)

    # (42, 28, 22, 18): Ribbed black rubber neck collar / storm flap
    c.register("collar_rib", 42, 28, 22, 18)
    c.paint_leather_wrap(42, 28, 22, 18, base=(44, 48, 54), band_pitch=3, diagonal=False)

    # (0, 46, 18, 18): Front zipper seam strip on darker yellow
    c.register("zipper", 0, 46, 18, 18)
    c.paint_metal_plate(0, 46, 18, 18, base=(186, 142, 26), rust_amount=0.0, scratches=2, bevel=True)
    for zy in range(47, 63, 2):
        c.fill_rect(7, zy, 4, 1, (36, 38, 42))
        c.fill_rect(8, zy + 1, 2, 1, (150, 158, 168))

    # (18, 46, 16, 18): Red pressure valve cap & warning pip
    c.register("valve_red", 18, 46, 16, 18)
    c.paint_metal_plate(18, 46, 16, 18, base=(186, 54, 38), rust_amount=0.0, scratches=2, bevel=True)

    # (34, 46, 14, 18): Glowing green dosimeter LED
    c.register("led_green", 34, 46, 14, 18)
    c.fill_rect(34, 46, 14, 18, (48, 232, 92))
    c.fill_rect(37, 49, 8, 12, (168, 255, 182))

    # (48, 46, 16, 18): Dark recessed telemetry screen glass
    c.register("screen_dark", 48, 46, 16, 18)
    c.paint_glass(48, 46, 16, 18, base=(24, 52, 62), frame=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "hazmat_chestplate_3d.png"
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
        textures={"0": "rustcraft:item/hazmat_chestplate_3d", "particle": "rustcraft:item/hazmat_chestplate_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — hazmat_chestplate",
    )

    uv_suit = tex.region_uv("suit_yellow", 0.2)
    uv_rad = tex.region_uv("rad_badge", 0.2)
    uv_rub = tex.region_uv("rubber_black", 0.2)
    uv_tank = tex.region_uv("tank_olive", 0.2)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_rib = tex.region_uv("collar_rib", 0.2)
    uv_zip = tex.region_uv("zipper", 0.2)
    uv_red = tex.region_uv("valve_red", 0.2)
    uv_led = tex.region_uv("led_green", 0.2)
    uv_scr = tex.region_uv("screen_dark", 0.2)

    # ── 1. SCULPTED HAZMAT TORSO & NECK COLLAR (7 elements) ──────────────
    mb.box("torso_core",     [3.80, 2.10, 5.65],  [12.20, 13.00, 10.35], uv_suit)
    mb.box("chest_contour",  [4.30, 6.80, 5.10],  [11.70, 12.20, 5.85],  uv_suit)
    mb.box("zipper_flap",    [7.20, 2.90, 4.92],  [8.80, 12.40, 5.30],   uv_zip)
    # Sealed ribbed neck collar ring
    mb.box("neck_collar",    [5.35, 12.80, 5.95], [10.65, 14.25, 10.05], uv_rib)
    mb.box("neck_lock_ring", [5.05, 12.50, 5.65], [10.95, 13.15, 10.35], uv_rub)
    # Sealed bottom rubber belt & central buckle
    mb.box("waist_belt",     [3.55, 1.75, 5.35],  [12.45, 3.25, 10.65],  uv_rub)
    mb.box("waist_buckle",   [6.95, 1.90, 5.05],  [9.05, 3.10, 5.55],    uv_steel)

    # ── 2. FRONT HARNESS STRAPS & DOSIMETER TELEMETRY BOX (11 elements) ──
    mb.box("strap_front_l",  [4.85, 3.10, 4.82],  [6.15, 13.15, 5.45],   uv_rub)
    mb.box("strap_front_r",  [9.85, 3.10, 4.82],  [11.15, 13.15, 5.45],  uv_rub)
    mb.box("strap_top_l",    [4.85, 12.85, 5.20], [6.15, 13.35, 10.80],  uv_rub)
    mb.box("strap_top_r",    [9.85, 12.85, 5.20], [11.15, 13.35, 10.80], uv_rub)
    mb.box("buckle_top_l",   [4.72, 10.10, 4.66], [6.28, 11.10, 5.20],   uv_steel)
    mb.box("buckle_top_r",   [9.72, 10.10, 4.66], [11.28, 11.10, 5.20],  uv_steel)
    # Recessed chest dosimeter console
    mb.box("dosi_housing",   [5.65, 6.95, 4.45],  [10.35, 9.65, 5.30],   uv_rub)
    mb.box("dosi_screen",    [6.15, 7.45, 4.30],  [9.85, 9.15, 4.65],    uv_scr)
    mb.box("dosi_led_green", [6.45, 7.90, 4.18],  [8.10, 8.65, 4.42],    uv_led, shade=False)
    mb.box("dosi_led_red",   [8.75, 7.95, 4.18],  [9.45, 8.60, 4.42],    uv_red)
    mb.box("chest_bridge",   [5.80, 7.80, 4.72],  [10.20, 8.75, 5.25],   uv_rub)

    # ── 3. SLEEVES, SHOULDER RAD BADGES & GAUNTLET CUFFS (12 elements) ───
    # Left sleeve (-X) angled slightly outward (-22.5 deg around Z flares bottom toward -X)
    orig_l = [3.40, 11.40, 8.00]
    mb.box("shldr_cap_l",    [1.10, 10.10, 5.95], [4.10, 13.00, 10.05],  uv_suit)
    mb.box("sleeve_l",       [1.00, 5.35, 6.20],  [3.85, 10.60, 9.80],   uv_suit, rot=(orig_l, "z", -22.5))
    mb.box("wrist_ring_l",   [0.85, 4.70, 6.05],  [4.00, 5.45, 9.95],    uv_steel,rot=(orig_l, "z", -22.5))
    mb.box("gauntlet_l",     [0.95, 3.05, 6.15],  [3.90, 4.80, 9.85],    uv_rub,  rot=(orig_l, "z", -22.5))
    mb.box("rad_patch_l",    [0.72, 7.60, 6.75],  [1.12, 9.90, 9.25],    {"west": uv_rad, "default": uv_rub}, rot=(orig_l, "z", -22.5))
    mb.box("shldr_band_l",   [1.05, 12.75, 7.20], [4.20, 13.22, 8.80],   uv_rub)

    # Right sleeve (+X) angled slightly outward (+22.5 deg around Z flares bottom toward +X)
    orig_r = [12.60, 11.40, 8.00]
    mb.box("shldr_cap_r",    [11.90, 10.10, 5.95],[14.90, 13.00, 10.05], uv_suit)
    mb.box("sleeve_r",       [12.15, 5.35, 6.20], [15.00, 10.60, 9.80],  uv_suit, rot=(orig_r, "z", 22.5))
    mb.box("wrist_ring_r",   [12.00, 4.70, 6.05], [15.15, 5.45, 9.95],   uv_steel,rot=(orig_r, "z", 22.5))
    mb.box("gauntlet_r",     [12.10, 3.05, 6.15], [15.05, 4.80, 9.85],   uv_rub,  rot=(orig_r, "z", 22.5))
    mb.box("rad_patch_r",    [14.88, 7.60, 6.75], [15.28, 9.90, 9.25],   {"east": uv_rad, "default": uv_rub}, rot=(orig_r, "z", 22.5))
    mb.box("shldr_band_r",   [11.80, 12.75, 7.20],[14.95, 13.22, 8.80],  uv_rub)

    # ── 4. REAR DUAL-CYLINDER NBC AIR PACK & VALVES (11 elements) ────────
    mb.box("back_strap_l",   [4.95, 3.10, 10.20], [6.15, 13.10, 10.75],  uv_rub)
    mb.box("back_strap_r",   [9.85, 3.10, 10.20], [11.05, 13.10, 10.75], uv_rub)
    mb.box("pack_mount",     [5.10, 5.00, 10.25], [10.90, 11.70, 11.05], uv_rub)
    # Left & right olive NBC scrubber cylinders
    mb.box("tank_l",         [5.40, 5.30, 10.95], [7.80, 11.35, 12.95],  uv_tank)
    mb.box("tank_r",         [8.20, 5.30, 10.95], [10.60, 11.35, 12.95], uv_tank)
    mb.box("tank_clamp_top", [5.15, 9.80, 10.85], [10.85, 10.55, 13.15], uv_steel)
    mb.box("tank_clamp_bot", [5.15, 6.10, 10.85], [10.85, 6.85, 13.15],  uv_steel)
    # Valve manifold & red pressure cap on top of cylinders
    mb.box("tank_manifold",  [6.00, 11.30, 11.35],[10.00, 12.25, 12.60], uv_steel)
    mb.box("tank_valve_red", [7.35, 12.15, 11.55],[8.65, 13.05, 12.45],  uv_red)
    mb.box("back_hose_l",    [5.60, 11.40, 10.10],[6.45, 12.75, 11.65],  uv_rib)
    mb.box("back_hose_r",    [9.55, 11.40, 10.10],[10.40, 12.75, 11.65], uv_rib)

    out_json = MODELS_DIR / "hazmat_chestplate.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
