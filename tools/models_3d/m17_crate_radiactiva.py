"""
Model #17: crate_radiactiva — Nuclear Containment Lobby Crate (Crate Radiactiva)
Dedicated 64x64 pixel-art texture + ~44 3D elements (upgraded from a flat minecraft:block/cube!):
- Glowing neon-green uranium/isotope core visible behind deep recessed containment windows on all 4 sides
- Heavy charcoal & yellow-hazard containment frame with 4 corner coolant canisters & dark mounting collars
- 3D armored blast grate bars shielding the glowing radioactive core
- Front raised radiation trefoil emblem medallion & steel locking clamps
- Stepped reactor top dome with glowing green isotope core window & dual red pressure valves
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1717, bg=(18, 22, 18, 255))

    # (0, 0, 28, 28): Glowing radioactive uranium-green plasma core with energy bubbles & veins
    c.register("rad_glow", 0, 0, 28, 28)
    for py in range(28):
        for px in range(28):
            dist = ((px - 13.5) ** 2 + (py - 13.5) ** 2) ** 0.5 / 19.0
            r = int(min(255, max(20, 155 - dist * 130)))
            g = int(min(255, max(165, 255 - dist * 65)))
            b = int(min(255, max(24, 96 - dist * 75)))
            c.set_px(px, py, (r, g, b))
    # Bright isotope cells / plasma bubbles
    for bx, by in [(7, 8), (19, 10), (13, 18), (9, 21), (20, 20)]:
        c.fill_rect(bx, by, 3, 3, (218, 255, 168))
        c.set_px(bx + 1, by + 1, (245, 255, 232))
    c.add_noise(0, 0, 28, 28, strength=8.0)

    # (28, 0, 20, 28): Heavy lead-shielded dark slate containment steel
    c.register("lead_steel", 28, 0, 20, 28)
    c.paint_metal_plate(28, 0, 20, 28, base=(44, 48, 54), rust_amount=0.06, scratches=6, bevel=True, brushed_dir="v", rivets=True)

    # (48, 0, 16, 28): Industrial yellow-amber reactor armor plating
    c.register("rad_yellow", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(224, 178, 32), rust_amount=0.05, scratches=4, bevel=True, brushed_dir="h", rivets=True)

    # (0, 28, 26, 18): Crisp 45-degree yellow/black nuclear hazard stripes
    c.register("hazard", 0, 28, 26, 18)
    c.paint_hazard(0, 28, 26, 18, stripe_w=3)
    c.add_noise(0, 28, 26, 18, strength=7.0)

    # (26, 28, 20, 18): Bold radiation trefoil emblem plate (yellow bg + crisp black symbol!)
    c.register("rad_badge", 26, 28, 20, 18)
    c.paint_metal_plate(26, 28, 20, 18, base=(232, 184, 34), rust_amount=0.0, scratches=2, bevel=True)
    c.bevel_rect(27, 29, 18, 16, 0.70, 0.70)
    cx, cy = 36, 37
    blk = (22, 22, 26)
    c.fill_rect(cx - 1, cy - 1, 2, 2, blk)
    c.fill_rect(cx - 5, cy - 5, 4, 4, blk)
    c.fill_rect(cx + 1, cy - 5, 4, 4, blk)
    c.fill_rect(cx - 2, cy + 2, 4, 4, blk)

    # (46, 28, 18, 18): Brushed steel clamps, reactor bolts & blast grate bars
    c.register("steel", 46, 28, 18, 18)
    c.paint_metal_plate(46, 28, 18, 18, base=(126, 134, 144), rust_amount=0.04, scratches=4, bevel=True)

    # (0, 46, 20, 18): Emergency red shutoff valve metal
    c.register("valve_red", 0, 46, 20, 18)
    c.paint_metal_plate(0, 46, 20, 18, base=(204, 42, 36), rust_amount=0.0, scratches=2, bevel=True)

    # (20, 46, 44, 18): Translucent-look coolant tube green glass with specular streak
    c.register("coolant", 20, 46, 44, 18)
    c.paint_glass(20, 46, 44, 18, base=(52, 212, 76), frame=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "crate_radiactiva_3d.png"
    tex.save(tex_path)

    display = {
        "gui":    {"rotation": [30, 225, 0], "translation": [0, -0.3, 0], "scale": [0.60, 0.60, 0.60]},
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.40, 0.40, 0.40]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/crate_radiactiva_3d", "particle": "rustcraft:item/crate_radiactiva_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — crate_radiactiva",
    )

    uv_glow = tex.region_uv("rad_glow", 0.2)
    uv_lead = tex.region_uv("lead_steel", 0.2)
    uv_yel = tex.region_uv("rad_yellow", 0.2)
    uv_haz = tex.uv(0.2, 30.0, 25.6, 5.5)
    uv_bdg = tex.region_uv("rad_badge", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_red = tex.region_uv("valve_red", 0.2)
    uv_cool = tex.region_uv("coolant", 0.2)

    # ── 1. GLOWING URANIUM CORE (deeply recessed inside containment cage) ─
    mb.box("uranium_core",   [2.10, 1.80, 2.10],  [13.90, 13.80, 13.90], uv_glow, shade=False)

    # ── 2. HEAVY CONTAINMENT BASE, TOP DECK & 4 CORNER PILLARS (9 elems) ─
    mb.box("base_plinth",    [0.00, 0.00, 0.00],  [16.00, 2.20, 16.00], uv_lead)
    mb.box("base_haz_band",  [-0.08, 0.55, -0.08],[16.08, 1.75, 16.08], uv_haz)
    mb.box("top_plinth",     [0.00, 13.40, 0.00], [16.00, 15.50, 16.00], uv_lead)
    mb.box("top_haz_band",   [-0.08, 13.90, -0.08],[16.08, 15.05, 16.08], uv_haz)

    # 4 corner lead-shielded armor pillars
    for nm, x0, z0 in [
        ("pil_nw", 0.0, 0.0), ("pil_ne", 13.4, 0.0),
        ("pil_sw", 0.0, 13.4), ("pil_se", 13.4, 13.4),
    ]:
        mb.box(nm, [x0, 2.20, z0], [x0 + 2.6, 13.40, z0 + 2.6], uv_lead)

    # ── 3. 4 EXTERNAL GREEN COOLANT CANISTERS ON CORNERS (8 elements) ────
    for nm, cx, cz in [
        ("can_nw", -0.25, -0.25), ("can_ne", 14.35, -0.25),
        ("can_sw", -0.25, 14.35), ("can_se", 14.35, 14.35),
    ]:
        mb.box(nm, [cx, 3.00, cz], [cx + 1.90, 12.60, cz + 1.90], uv_cool, shade=False)
        mb.box(f"{nm}_cap", [cx - 0.12, 7.20, cz - 0.12], [cx + 2.02, 8.40, cz + 2.02], uv_lead)

    # ── 4. 3D PROTECTIVE BLAST GRATE BARS ON ALL 4 SIDES (12 elements) ───
    # 2 horizontal + 1 center vertical armored bars shielding the glowing green core
    for ybar in (5.00, 9.90):
        mb.box(f"grate_n_{int(ybar)}", [2.50, ybar, 0.85],  [13.50, ybar + 0.85, 1.95], uv_st)
        mb.box(f"grate_s_{int(ybar)}", [2.50, ybar, 14.05], [13.50, ybar + 0.85, 15.15], uv_st)
        mb.box(f"grate_w_{int(ybar)}", [0.85, ybar, 2.50],  [1.95, ybar + 0.85, 13.50], uv_st)
        mb.box(f"grate_e_{int(ybar)}", [14.05, ybar, 2.50], [15.15, ybar + 0.85, 13.50], uv_st)

    # Vertical framing bars on West & East
    mb.box("grate_wv",       [0.80, 2.20, 7.45],  [1.95, 13.40, 8.55], uv_lead)
    mb.box("grate_ev",       [14.05, 2.20, 7.45], [15.20, 13.40, 8.55], uv_lead)

    # ── 5. FRONT & BACK RADIATION EMBLEM MEDALLIONS (4 elements) ─────────
    mb.box("badge_frame_n",  [5.00, 4.90, 0.55],  [11.00, 10.90, 1.90], uv_lead)
    mb.box("badge_face_n",   [5.55, 5.45, 0.32],  [10.45, 10.35, 0.70], {"north": uv_bdg, "default": uv_yel})
    mb.box("badge_frame_s",  [5.00, 4.90, 14.10], [11.00, 10.90, 15.45], uv_lead)
    mb.box("badge_face_s",   [5.55, 5.45, 15.30], [10.45, 10.35, 15.68], {"south": uv_bdg, "default": uv_yel})

    # ── 6. STEPPED REACTOR DOME, GLOWING WINDOW & DUAL RED VALVES (8 el) ─
    mb.box("dome_base",      [2.20, 15.50, 2.20], [13.80, 16.55, 13.80], uv_lead)
    mb.box("dome_ring",      [3.80, 16.55, 3.80], [12.20, 17.35, 12.20], uv_yel)
    mb.box("dome_core_glow", [4.90, 16.95, 4.90], [11.10, 17.75, 11.10], uv_glow, shade=False)
    # Cross protective bars over top reactor core (split -> zero z-fighting)
    mb.box("dome_bar_x",     [4.20, 17.55, 7.55], [11.80, 18.00, 8.45], uv_lead)
    mb.box("dome_bar_zn",    [7.55, 17.55, 4.20], [8.45, 18.00, 7.55], uv_lead)
    mb.box("dome_bar_zs",    [7.55, 17.55, 8.45], [8.45, 18.00, 11.80], uv_lead)
    # Dual red emergency shutoff valve wheels on opposite roof corners
    mb.box("valve_l",        [2.60, 16.55, 2.60], [4.40, 17.55, 4.40], uv_red)
    mb.box("valve_r",        [11.60, 16.55, 11.60],[13.40, 17.55, 13.40], uv_red)

    out_json = MODELS_DIR / "crate_radiactiva.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
