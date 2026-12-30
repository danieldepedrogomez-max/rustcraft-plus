"""
Model #15: loot_crate_elite — Heavy Armored Elite Supply Crate (Caja Élite)
Dedicated 64x64 pixel-art texture + ~44 3D elements (upgraded from 3 plain stacked boxes!):
- Heavy matte-black titanium armored vault body on reinforced industrial corner feet
- 8 gilded amber-gold armored corner guards & top lockdown clamps
- Dual side hydraulic lid-lift pistons (black cylinder + gleaming chrome rod)
- 2-tier stepped armored dome lid (up to Y=18.2) with top encrypted satellite lock pod & glowing amber beacon bar
- Recessed front biometric keypad console with glowing cyan scanner + dual armored latches + amber LED seam strip
- Real hollow side tactical grab handles & rear armored cooling louvers
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1515, bg=(18, 20, 24, 255))

    # (0, 0, 28, 28): Dark tactical titanium-carbon armor plate with subtle hex/seam lines
    c.register("armor_blk", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(36, 40, 48), rust_amount=0.0, scratches=6, bevel=True, brushed_dir="h", rivets=True)
    # Subtle armor seam panel groove
    for x in range(4, 24):
        c.set_px(x, 14, (18, 20, 24))
        c.set_px(x, 15, (64, 70, 82))

    # (28, 0, 20, 28): Gilded tactical amber-gold armored corner plates & elite accents
    c.register("elite_gold", 28, 0, 20, 28)
    c.paint_metal_plate(28, 0, 20, 28, base=(212, 162, 48), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="h", rivets=True)

    # (48, 0, 16, 28): Dark slate gunmetal secondary armor / hinges / piston cylinders
    c.register("gunmetal", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(62, 68, 78), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="v", rivets=True)

    # (0, 28, 22, 18): Gleaming polished chrome piston rods & lock bolts
    c.register("chrome", 0, 28, 22, 18)
    c.paint_blade_steel(0, 28, 22, 18, spine_side="left", base_spine=(148, 158, 172), base_edge=(236, 242, 252), rust_amount=0.0)

    # (22, 28, 22, 18): Biometric front security scanner screen (cyan fingerprint/grid + red lock)
    c.register("bio_screen", 22, 28, 22, 18)
    c.fill_rect(22, 28, 22, 18, (12, 22, 30))
    c.bevel_rect(22, 28, 22, 18, 0.55, 1.35)
    # Cyan biometric scan box on left
    c.fill_rect(25, 31, 8, 12, (24, 96, 128))
    for sy in (33, 36, 39):
        c.fill_rect(26, sy, 6, 1, (82, 232, 255))
    c.fill_rect(28, 32, 2, 10, (148, 248, 255))
    # Right keypad / amber auth bars
    for ky in (31, 35, 39):
        c.fill_rect(35, ky, 6, 2, (245, 178, 42))

    # (44, 28, 20, 18): Glowing elite amber-gold LED strip & top beacon
    c.register("glow_amber", 44, 28, 20, 18)
    c.fill_rect(44, 28, 20, 18, (242, 164, 28))
    c.fill_rect(47, 31, 14, 12, (255, 228, 124))
    c.bevel_rect(44, 28, 20, 18, 0.78, 0.78)

    # (0, 46, 22, 18): Glowing cyan cyber-lock indicator LED
    c.register("glow_cyan", 0, 46, 22, 18)
    c.fill_rect(0, 46, 22, 18, (36, 198, 238))
    c.fill_rect(4, 50, 14, 10, (158, 245, 255))

    # (22, 46, 22, 18): Rear heat-sink cooling louver grille
    c.register("louver", 22, 46, 22, 18)
    c.paint_metal_plate(22, 46, 22, 18, base=(38, 42, 50), rust_amount=0.0, scratches=2, bevel=True)
    for gy in range(48, 62, 3):
        c.fill_rect(24, gy, 18, 1, (12, 14, 18))
        c.fill_rect(24, gy + 1, 18, 1, (88, 96, 110))

    # (44, 46, 20, 18): Elite hazard warning accent (gold/black crisp chevrons)
    c.register("elite_haz", 44, 46, 20, 18)
    c.paint_hazard(44, 46, 20, 18, stripe_w=3)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "loot_crate_elite_3d.png"
    tex.save(tex_path)

    display = {
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "gui":    {"rotation": [30, 225, 0], "translation": [0, -0.5, 0], "scale": [0.60, 0.60, 0.60]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/loot_crate_elite_3d", "particle": "rustcraft:block/loot_crate_elite_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — loot_crate_elite",
    )

    uv_blk = tex.region_uv("armor_blk", 0.2)
    uv_gld = tex.region_uv("elite_gold", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_chr = tex.region_uv("chrome", 0.2)
    uv_bio = tex.region_uv("bio_screen", 0.2)
    uv_amb = tex.region_uv("glow_amber", 0.2)
    uv_cyn = tex.region_uv("glow_cyan", 0.2)
    uv_luv = tex.region_uv("louver", 0.2)
    uv_haz = tex.uv(44.2, 48.0, 19.6, 5.0)

    # ── 1. ARMORED BASE, INDUSTRIAL FEET & GOLD TRIM (8 elements) ────────
    mb.box("vault_core",     [0.60, 0.70, 0.60],  [15.40, 12.60, 15.40], uv_blk)
    # 4 heavy corner feet lifting crate slightly off ground
    for nm, x0, z0 in [
        ("foot_nw", 0.0, 0.0), ("foot_ne", 13.2, 0.0),
        ("foot_sw", 0.0, 13.2), ("foot_se", 13.2, 13.2),
    ]:
        mb.box(nm, [x0, 0.0, z0], [x0 + 2.8, 2.2, z0 + 2.8], uv_gld)
    # Glowing amber gasket seam around upper rim under lid!
    mb.box("amber_seam",     [0.85, 12.60, 0.85], [15.15, 13.25, 15.15], uv_amb, shade=False)
    # Armored skirt plate front & back
    mb.box("front_haz",      [4.20, 1.00, 0.35],  [11.80, 2.40, 0.72], uv_haz)
    mb.box("rear_vent",      [3.20, 3.40, 15.20], [12.80, 10.60, 15.80], uv_luv)

    # ── 2. 2-TIER STEPPED ARMORED LID & TOP LOCK POD (Y=13.2..18.2, 9 el)─
    mb.box("lid_tier1",      [0.35, 13.25, 0.35], [15.65, 15.55, 15.65], uv_blk)
    mb.box("lid_tier2",      [1.45, 15.55, 1.45], [14.55, 16.95, 14.55], uv_gun)
    # 4 upper gilded corner armor guards
    for nm, x0, z0 in [
        ("uc_nw", 0.0, 0.0), ("uc_ne", 13.4, 0.0),
        ("uc_sw", 0.0, 13.4), ("uc_se", 13.4, 13.4),
    ]:
        mb.box(nm, [x0, 13.15, z0], [x0 + 2.6, 15.75, z0 + 2.6], uv_gld)
    # Central top encrypted lock dome (Y=16.95..18.25) with cyan core LED & gold crown!
    mb.box("top_pod_base",   [4.40, 16.95, 4.40], [11.60, 17.85, 11.60], uv_blk)
    mb.box("top_pod_ring",   [5.10, 17.80, 5.10], [10.90, 18.25, 10.90], uv_gld)
    mb.box("top_pod_glow",   [6.20, 17.90, 6.20], [9.80, 18.40, 9.80], uv_cyn, shade=False)

    # ── 3. FRONT BIOMETRIC SECURITY CONSOLE & DUAL LATCHES (10 elements) ─
    mb.box("bio_frame",      [3.70, 4.40, 0.15],  [12.30, 10.80, 0.80], uv_gun)
    mb.box("bio_screen",     [4.35, 5.05, 0.02],  [11.65, 10.15, 0.35], {"north": uv_bio, "default": uv_blk}, shade=False)
    # Dual heavy armored front clamps locking lid to base
    mb.box("clamp_l",        [2.10, 10.60, -0.20],[3.60, 15.10, 0.65], uv_gld)
    mb.box("clamp_r",        [12.40, 10.60, -0.20],[13.90, 15.10, 0.65], uv_gld)
    mb.box("clamp_bolt_l",   [2.45, 11.20, -0.45],[3.25, 12.10, -0.10], uv_chr)
    mb.box("clamp_bolt_r",   [12.75, 11.20, -0.45],[13.55, 12.10, -0.10], uv_chr)
    # Front top amber status bar on lid lip
    mb.box("lid_led_n",      [5.40, 14.00, 0.15], [10.60, 14.80, 0.50], uv_amb, shade=False)
    # Rear heavy armored hinges
    mb.box("hinge_l",        [2.30, 11.10, 15.30],[4.20, 15.00, 16.10], uv_gun)
    mb.box("hinge_r",        [11.80, 11.10, 15.30],[13.70, 15.00, 16.10], uv_gun)

    # ── 4. DUAL SIDE HYDRAULIC PISTONS & HOLLOW HANDLES (14 elements) ────
    # West hydraulic piston (front) & hollow carry handle (mid)
    mb.box("pist_w_cyl",     [0.00, 3.60, 3.10],  [1.05, 9.40, 4.35], uv_gun)
    mb.box("pist_w_rod",     [0.20, 9.40, 3.35],  [0.85, 14.20, 4.10], uv_chr)
    mb.box("pist_w_cap",     [-0.10, 13.70, 2.95],[1.10, 14.70, 4.50], uv_gld)
    mb.box("pist_w_bot",     [-0.10, 3.10, 2.95], [1.10, 4.10, 4.50], uv_gld)

    # East hydraulic piston
    mb.box("pist_e_cyl",     [14.95, 3.60, 3.10], [16.00, 9.40, 4.35], uv_gun)
    mb.box("pist_e_rod",     [15.15, 9.40, 3.35], [15.80, 14.20, 4.10], uv_chr)
    mb.box("pist_e_cap",     [14.90, 13.70, 2.95],[16.10, 14.70, 4.50], uv_gld)
    mb.box("pist_e_bot",     [14.90, 3.10, 2.95], [16.10, 4.10, 4.50], uv_gld)

    # Hollow side grab handles (rear half of West & East walls)
    mb.box("hdl_w_1",        [-0.55, 6.70, 7.60], [0.65, 7.55, 8.35], uv_gld)
    mb.box("hdl_w_2",        [-0.55, 6.70, 12.15],[0.65, 7.55, 12.90], uv_gld)
    mb.box("hdl_w_bar",      [-0.75, 6.60, 7.60], [-0.05, 7.65, 12.90], uv_gun)

    mb.box("hdl_e_1",        [15.35, 6.70, 7.60], [16.55, 7.55, 8.35], uv_gld)
    mb.box("hdl_e_2",        [15.35, 6.70, 12.15],[16.55, 7.55, 12.90], uv_gld)
    mb.box("hdl_e_bar",      [16.05, 6.60, 7.60], [16.75, 7.65, 12.90], uv_gun)

    # Wrap cleanly outside underlying 0..16 vanilla Barrel/Chest
    mb.scale_all(1.11, 1.04, 1.11, origin=(8.0, 0.0, 8.0))

    out_json = MODELS_DIR / "loot_crate_elite.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
