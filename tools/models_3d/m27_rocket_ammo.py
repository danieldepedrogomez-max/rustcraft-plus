"""
Model #27: rocket_ammo — Salvaged Siege Rocket Warhead (Cohete de Asedio)
Dedicated 64x64 pixel-art texture + ~18 3D elements:
- Tapered military olive-drab & red-tipped warhead with brass impact fuse
- Hazard warning band + gunmetal booster shaft
- 4 stabilizer tail fins around the exhaust nozzle
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2701, bg=(24, 24, 28, 255))

    # (0, 0, 24, 24): Olive-drab warhead casing
    c.register("olive", 0, 0, 24, 24)
    c.paint_metal_plate(0, 0, 24, 24, base=(82, 96, 64), rust_amount=0.14, scratches=4, bevel=True, brushed_dir="h", rivets=True)

    # (24, 0, 20, 24): High-explosive red nose paint
    c.register("warhead_red", 24, 0, 20, 24)
    c.paint_metal_plate(24, 0, 20, 24, base=(192, 48, 34), rust_amount=0.06, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (44, 0, 20, 24): Dark gunmetal booster tube & tail fins
    c.register("gunmetal", 44, 0, 20, 24)
    c.paint_metal_plate(44, 0, 20, 24, base=(52, 56, 64), rust_amount=0.15, scratches=4, bevel=True, brushed_dir="h", rivets=False)

    # (0, 24, 32, 20): Hazard stripes
    c.register("hazard", 0, 24, 32, 20)
    c.paint_hazard(0, 24, 32, 20, stripe_w=3)
    c.add_noise(0, 24, 32, 20, strength=8.0)

    # (32, 24, 32, 40): Brass impact fuse & booster collar
    c.register("brass", 32, 24, 32, 40)
    c.paint_metal_plate(32, 24, 32, 40, base=(202, 152, 64), rust_amount=0.04, scratches=2, bevel=True, brushed_dir="h", rivets=False)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "rocket_ammo_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0.5], "scale": [0.75, 0.75, 0.75]},
        "thirdperson_lefthand":  {"rotation": [0, 0, 0], "translation": [0, 2.0, 0.5], "scale": [0.75, 0.75, 0.75]},
        "firstperson_righthand": {"rotation": [0, -15, 0], "translation": [1.5, 2.0, 0], "scale": [0.72, 0.72, 0.72]},
        "firstperson_lefthand":  {"rotation": [0, 15, 0], "translation": [1.5, 2.0, 0], "scale": [0.72, 0.72, 0.72]},
        "gui":                   {"rotation": [24, 135, 0], "translation": [0.0, 0.0, 0], "scale": [0.95, 0.95, 0.95]},
        "ground":                {"rotation": [0, 0, 0], "translation": [0, 2.5, 0], "scale": [0.65, 0.65, 0.65]},
        "fixed":                 {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.05, 1.05, 1.05]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/rocket_ammo_3d", "particle": "rustcraft:item/rocket_ammo_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — rocket_ammo",
    )

    uv_olive = tex.region_uv("olive", 0.2)
    uv_red = tex.region_uv("warhead_red", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_haz = tex.uv(0.2, 26.0, 31.6, 8.0)
    uv_brass = tex.region_uv("brass", 0.2)

    # Rocket points toward -Z (same orientation as projectile flight)
    mb.box("fuse_tip",       [7.55, 7.55, 0.20],  [8.45, 8.45, 1.30], uv_brass)
    mb.box("nose_cone_1",    [7.05, 7.05, 1.30],  [8.95, 8.95, 2.75], uv_red)
    mb.box("nose_cone_2",    [6.55, 6.55, 2.75],  [9.45, 9.45, 4.35], uv_red)
    mb.box("warhead_body_v", [6.35, 5.95, 4.35],  [9.65, 10.05, 7.65], uv_olive)
    mb.box("warhead_body_h", [5.95, 6.35, 4.35],  [10.05, 9.65, 7.65], uv_olive)
    mb.box("warhead_hazard", [6.05, 6.45, 5.20],  [9.95, 9.55, 6.40], uv_haz)
    mb.box("taper_rear",     [6.75, 6.75, 7.65],  [9.25, 9.25, 8.90], uv_olive)
    mb.box("booster_collar", [6.85, 6.85, 8.90],  [9.15, 9.15, 9.65], uv_brass)
    mb.box("booster_tube",   [7.15, 7.15, 9.65],  [8.85, 8.85, 14.80], uv_gun)
    mb.box("nozzle_ring",    [6.90, 6.90, 14.60], [9.10, 9.10, 15.55], uv_gun)

    # 4 Stabilizer Tail Fins
    mb.box("fin_top",        [7.75, 8.80, 12.10], [8.25, 10.95, 15.10], uv_gun)
    mb.box("fin_bot",        [7.75, 5.05, 12.10], [8.25, 7.20, 15.10], uv_gun)
    mb.box("fin_left",       [5.05, 7.75, 12.10], [7.20, 8.25, 15.10], uv_gun)
    mb.box("fin_right",      [8.80, 7.75, 12.10], [10.95, 8.25, 15.10], uv_gun)

    out_json = MODELS_DIR / "rocket_ammo.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
