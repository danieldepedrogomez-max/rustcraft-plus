"""
Model #26: rocket_launcher — Rust-style Salvaged Military Rocket Launcher (RPG-7 / Lanzacohetes)
Dedicated 64x64 pixel-art texture + ~46 3D elements:
- Octagonal military olive-drab & gunmetal launch tube spanning shoulder-mounted profile
- Flared hollow rear exhaust venturi cone (4-wall opening) + hazard backblast band
- Heat-shield wooden/ribbed mid-barrel jacket with steel retaining clamps
- Angled pistol grip with hollow trigger guard + front vertical grip
- Side-mounted optical iron sight with glowing green reticle dot
- Loaded red-tipped warhead nose protruding from the hollow front muzzle
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2601, bg=(24, 24, 28, 255))

    # (0, 0, 24, 24): Military olive-drab painted tube with wear & scratches
    c.register("olive_tube", 0, 0, 24, 24)
    c.paint_metal_plate(0, 0, 24, 24, base=(78, 92, 62), rust_amount=0.18, scratches=6, bevel=True, brushed_dir="h", rivets=True)

    # (24, 0, 20, 24): Dark gunmetal steel collars, sights & exhaust cone
    c.register("gunmetal", 24, 0, 20, 24)
    c.paint_metal_plate(24, 0, 20, 24, base=(50, 54, 62), rust_amount=0.14, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (44, 0, 20, 24): Scorched rear exhaust steel
    c.register("scorched", 44, 0, 20, 24)
    c.paint_metal_plate(44, 0, 20, 24, base=(72, 64, 68), rust_amount=0.22, scratches=4, bevel=True, brushed_dir="h", rivets=False)

    # (0, 24, 20, 16): Hazard warning stripes (backblast zone)
    c.register("hazard", 0, 24, 20, 16)
    c.paint_hazard(0, 24, 20, 16, stripe_w=3)
    c.add_noise(0, 24, 20, 16, strength=9.0)

    # (20, 24, 20, 16): Ribbed wooden heat-shield jacket
    c.register("wood_guard", 20, 24, 20, 16)
    c.paint_wood(20, 24, 20, 16, base=(126, 76, 42), grain_dir="h", plank_lines=2)
    c.bevel_rect(20, 24, 20, 16, 1.12, 0.78)

    # (40, 24, 24, 16): Dark rubber grip wrap
    c.register("rubber", 40, 24, 24, 16)
    c.paint_leather_wrap(40, 24, 24, 16, base=(42, 44, 48), band_pitch=3, diagonal=True)

    # (0, 40, 20, 24): Warhead tactical red/orange nose cone
    c.register("warhead_red", 0, 40, 20, 24)
    c.paint_metal_plate(0, 40, 20, 24, base=(182, 46, 32), rust_amount=0.08, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (20, 40, 20, 24): Brass fuse tip & sight dials
    c.register("brass", 20, 40, 20, 24)
    c.paint_metal_plate(20, 40, 20, 24, base=(198, 148, 62), rust_amount=0.05, scratches=2, bevel=True, brushed_dir="h", rivets=False)

    # (40, 40, 24, 24): Glowing green optical sight lens
    c.register("optic_green", 40, 40, 24, 24)
    c.fill_rect(40, 40, 24, 24, (24, 34, 28))
    c.fill_rect(44, 44, 16, 16, (54, 212, 92))
    c.fill_rect(49, 49, 6, 6, (170, 255, 185))
    c.bevel_rect(42, 42, 20, 20, 0.65, 1.25)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "rocket_launcher_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.5, 1.2], "scale": [0.95, 0.95, 0.95]},
        "thirdperson_lefthand":  {"rotation": [0, 0, 0], "translation": [0, 2.5, 1.2], "scale": [0.95, 0.95, 0.95]},
        "firstperson_righthand": {"rotation": [0, -6, 0], "translation": [2.2, 2.2, -0.8], "scale": [0.85, 0.85, 0.85]},
        "firstperson_lefthand":  {"rotation": [0, 6, 0], "translation": [2.2, 2.2, -0.8], "scale": [0.85, 0.85, 0.85]},
        "gui":                   {"rotation": [22, 132, 0], "translation": [0.0, 0.2, 0], "scale": [0.68, 0.68, 0.68]},
        "ground":                {"rotation": [0, 0, 0], "translation": [0, 2.2, 0], "scale": [0.58, 0.58, 0.58]},
        "fixed":                 {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.82, 0.82, 0.82]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/rocket_launcher_3d", "particle": "rustcraft:item/rocket_launcher_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — rocket_launcher",
    )

    uv_olive = tex.region_uv("olive_tube", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_scorch = tex.region_uv("scorched", 0.2)
    uv_haz = tex.uv(0.2, 26.0, 19.6, 6.0)
    uv_wood = tex.region_uv("wood_guard", 0.2)
    uv_rub = tex.region_uv("rubber", 0.2)
    uv_red = tex.region_uv("warhead_red", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_optic = tex.region_uv("optic_green", 0.2)

    # ── 1. MAIN OCTAGONAL LAUNCH TUBE (-Z front to +Z rear) ──────────────
    mb.box("tube_main_v",    [6.55, 6.10, -1.20], [9.45, 9.90, 14.80], uv_olive)
    mb.box("tube_main_h",    [6.10, 6.55, -1.20], [9.90, 9.45, 14.80], uv_olive)

    # Wooden heat-shield mid jacket (Z=4.2..11.2) + steel clamps
    mb.box("heat_guard_v",   [6.35, 5.88, 4.40],  [9.65, 10.12, 11.20], uv_wood)
    mb.box("heat_guard_h",   [5.88, 6.35, 4.40],  [10.12, 9.65, 11.20], uv_wood)
    for idx, z0 in enumerate([4.15, 7.55, 10.95]):
        mb.box(f"clamp_ring_{idx}", [5.80, 5.80, z0], [10.20, 10.20, z0 + 0.50], uv_gun)

    # Hazard backblast band near rear
    mb.box("hazard_band",    [5.98, 6.43, 12.10], [10.02, 9.57, 13.55], uv_haz)

    # ── 2. REAR VENTURI EXHAUST CONE (+Z, hollow opening) ────────────────
    mb.box("exhaust_collar", [6.15, 6.15, 14.60], [9.85, 9.85, 15.65], uv_gun)
    mb.box("exhaust_top",    [5.85, 9.45, 15.55], [10.15, 10.15, 17.55], uv_scorch)
    mb.box("exhaust_bot",    [5.85, 5.85, 15.55], [10.15, 6.55, 17.55], uv_scorch)
    mb.box("exhaust_left",   [5.85, 6.55, 15.55], [6.55, 9.45, 17.55], uv_scorch)
    mb.box("exhaust_right",  [9.45, 6.55, 15.55], [10.15, 9.45, 17.55], uv_scorch)

    # ── 3. FRONT MUZZLE COLLAR & LOADED WARHEAD (-Z) ─────────────────────
    mb.box("muzzle_ring",    [5.95, 5.95, -2.10], [10.05, 10.05, -0.95], uv_gun)
    # Tapered RPG warhead protruding forward
    mb.box("warhead_neck",   [6.75, 6.75, -3.10], [9.25, 9.25, -1.95], uv_olive)
    mb.box("warhead_bulge_v",[6.30, 5.85, -5.20], [9.70, 10.15, -3.05], uv_olive)
    mb.box("warhead_bulge_h",[5.85, 6.30, -5.20], [10.15, 9.70, -3.05], uv_olive)
    mb.box("warhead_stripe", [5.95, 6.40, -5.45], [10.05, 9.60, -4.65], uv_red)
    mb.box("warhead_cone_1", [6.60, 6.60, -6.55], [9.40, 9.40, -5.15], uv_red)
    mb.box("warhead_cone_2", [7.15, 7.15, -7.55], [8.85, 8.85, -6.45], uv_red)
    mb.box("warhead_fuse",   [7.55, 7.55, -8.30], [8.45, 8.45, -7.50], uv_brass)

    # ── 4. DUAL GRIPS, TRIGGER & SHOULDER REST ───────────────────────────
    # Rear pistol grip + trigger guard
    mb.box("grip_housing",   [7.10, 5.20, 4.95],  [8.90, 6.10, 8.20], uv_gun)
    mb.box("pistol_grip",    [7.32, 2.05, 6.85],  [8.68, 5.45, 8.25], uv_rub,
           rot=([8.0, 5.30, 7.35], "x", -22.5))
    mb.box("pistol_cap",     [7.22, 1.65, 6.75],  [8.78, 2.10, 8.35], uv_gun,
           rot=([8.0, 5.30, 7.35], "x", -22.5))
    mb.box("trig_guard_b",   [7.55, 3.65, 4.95],  [8.45, 4.02, 7.45], uv_gun)
    mb.box("trig_guard_f",   [7.55, 3.65, 4.95],  [8.45, 5.40, 5.32], uv_gun)
    mb.box("trigger_blade",  [7.80, 4.20, 6.00],  [8.20, 5.20, 6.40], uv_brass,
           rot=([8.0, 5.10, 6.20], "x", 22.5))
    # Front support grip
    mb.box("fore_grip",      [7.35, 2.65, 1.15],  [8.65, 6.00, 2.55], uv_rub)
    mb.box("fore_cap",       [7.22, 2.25, 1.05],  [8.78, 2.70, 2.65], uv_gun)
    # Padded shoulder rest under rear tube
    mb.box("shoulder_pad",   [6.70, 5.10, 10.60], [9.30, 6.05, 13.80], uv_rub)

    # ── 5. IRON SIGHTS & SIDE OPTICAL SCOPE ──────────────────────────────
    mb.box("front_sight_l",  [7.40, 10.00, -1.65],[7.72, 11.45, -1.25], uv_gun)
    mb.box("front_sight_r",  [8.28, 10.00, -1.65],[8.60, 11.45, -1.25], uv_gun)
    mb.box("front_sight_t",  [7.40, 11.20, -1.65],[8.60, 11.55, -1.25], uv_gun)
    mb.box("front_post",     [7.86, 10.05, -1.55],[8.14, 11.00, -1.35], uv_brass)
    # Side-mounted tactical optic on left side of tube
    mb.box("optic_mount",    [5.10, 7.60, 2.20],  [6.15, 8.55, 4.10], uv_gun)
    mb.box("optic_arm",      [4.55, 8.20, 2.40],  [5.30, 9.80, 3.90], uv_gun)
    mb.box("optic_body",     [4.15, 9.45, 0.90],  [5.65, 10.95, 5.10], uv_gun)
    mb.box("optic_lens_f",   [4.30, 9.60, 0.70],  [5.50, 10.80, 0.95], uv_optic, shade=False)
    mb.box("optic_lens_b",   [4.30, 9.60, 5.05],  [5.50, 10.80, 5.30], uv_optic, shade=False)
    mb.box("optic_dial",     [4.65, 10.95, 2.65], [5.15, 11.35, 3.15], uv_brass)

    out_json = MODELS_DIR / "rocket_launcher.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
