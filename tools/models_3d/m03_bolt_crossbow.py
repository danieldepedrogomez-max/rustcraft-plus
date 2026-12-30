"""
Model #3: bolt_crossbow — Heavy Tactical Bolt Crossbow (Ballesta de Cerrojo)
Dedicated 64x64 pixel-art texture + ~46 3D elements:
- Tactically contoured wood & rubber-padded buttstock with hollow cut-out
- Angled pistol grip, hollow trigger guard with trigger, and foregrip
- Heavy gunmetal receiver, Picatinny channeled rail, side bolt-action handle & front stirrup
- Swept-back compound limbs (+22.5/-22.5 deg), octagonal cams with brass axles & V-drawn bowstring
- Elevated telescopic scope with cyan reflective lenses and adjustment turrets
- Loaded heavy broadhead bolt with red fletching fins
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=303, bg=(24, 24, 28, 255))

    # (0, 0, 20, 20): Oiled walnut rifle stock wood
    c.register("wood_stock", 0, 0, 20, 20)
    c.paint_wood(0, 0, 20, 20, base=(108, 66, 38), grain_dir="h", plank_lines=0)
    c.bevel_rect(0, 0, 20, 20, 1.15, 0.75)

    # (20, 0, 22, 20): Tactical dark gunmetal receiver with rivets & scratches
    c.register("gunmetal", 20, 0, 22, 20)
    c.paint_metal_plate(20, 0, 22, 20, base=(56, 60, 68), rust_amount=0.08, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (42, 0, 22, 20): Brushed steel / rail / bolt handle
    c.register("steel", 42, 0, 22, 20)
    c.paint_metal_plate(42, 0, 22, 20, base=(118, 126, 136), rust_amount=0.10, scratches=5, bevel=True, brushed_dir="h", rivets=False)

    # (0, 20, 20, 20): Olive military composite limbs (tactical green weathered)
    c.register("olive_limb", 0, 20, 20, 20)
    c.paint_metal_plate(0, 20, 20, 20, base=(68, 82, 58), rust_amount=0.12, scratches=4, bevel=True, brushed_dir="h", rivets=False)

    # (20, 20, 20, 20): Ribbed dark rubber (buttpad, grip, forend)
    c.register("rubber", 20, 20, 20, 20)
    c.paint_leather_wrap(20, 20, 20, 20, base=(42, 44, 48), band_pitch=3, diagonal=False)

    # (40, 20, 24, 20): Weathered rust/scrap accent plates
    c.register("rust_trim", 40, 20, 24, 20)
    c.paint_metal_plate(40, 20, 24, 20, base=(128, 78, 52), rust_amount=0.45, scratches=4, bevel=True, brushed_dir="h", rivets=True)

    # (0, 40, 16, 24): Scope optic lens (reflective cyan glass)
    c.register("lens", 0, 40, 16, 24)
    c.paint_glass(0, 40, 16, 24, base=(42, 162, 198), frame=True)

    # (16, 40, 16, 24): Brass axles, cams center, screws, bolt tip collar
    c.register("brass", 16, 40, 16, 24)
    c.paint_metal_plate(16, 40, 16, 24, base=(186, 144, 62), rust_amount=0.05, scratches=2, bevel=True, brushed_dir="h", rivets=False)

    # (32, 40, 16, 24): Crimson tactical fletching & scope red accent
    c.register("fletching", 32, 40, 16, 24)
    c.paint_metal_plate(32, 40, 16, 24, base=(188, 44, 38), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="h", rivets=False)

    # (48, 40, 16, 24): Bright forged broadhead steel & bowstring cable
    c.register("broadhead", 48, 40, 16, 24)
    c.paint_blade_steel(48, 40, 16, 24, spine_side="left", base_spine=(125, 134, 146), base_edge=(234, 242, 250), rust_amount=0.04)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "bolt_crossbow_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [-80, 0, 0], "translation": [0, 1.5, 1.0], "scale": [0.88, 0.88, 0.88]},
        "thirdperson_lefthand":  {"rotation": [-80, 0, 0], "translation": [0, 1.5, 1.0], "scale": [0.88, 0.88, 0.88]},
        "firstperson_righthand": {"rotation": [0, -10, 0], "translation": [1.5, 1.8, -0.5], "scale": [0.85, 0.85, 0.85]},
        "firstperson_lefthand":  {"rotation": [0, 10, 0], "translation": [1.5, 1.8, -0.5], "scale": [0.85, 0.85, 0.85]},
        "gui":                   {"rotation": [30, 135, 0], "translation": [0.2, 0.0, 0], "scale": [0.76, 0.76, 0.76]},
        "ground":                {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.58, 0.58, 0.58]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.88, 0.88, 0.88]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/bolt_crossbow_3d", "particle": "rustcraft:item/bolt_crossbow_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — bolt_crossbow",
    )

    uv_wood = tex.region_uv("wood_stock", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_olive = tex.region_uv("olive_limb", 0.2)
    uv_rub = tex.region_uv("rubber", 0.2)
    uv_rust = tex.region_uv("rust_trim", 0.2)
    uv_lens = tex.region_uv("lens", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_red = tex.region_uv("fletching", 0.2)
    uv_bh = tex.region_uv("broadhead", 0.2)

    # ── 1. TACTICAL BUTTSTOCK WITH HOLLOW CUT-OUT (6 elements) ───────────
    mb.box("buttpad",        [6.85, 4.95, 15.25], [9.15, 8.65, 16.05], uv_rub)
    mb.box("stock_upper",    [7.05, 7.05, 10.75], [8.95, 8.45, 15.30], uv_wood)
    mb.box("stock_cheek",    [7.20, 8.35, 11.80], [8.80, 8.85, 14.90], uv_rub)
    mb.box("stock_lower",    [7.20, 5.10, 12.20], [8.80, 5.95, 15.30], uv_wood)
    mb.box("stock_strut",    [7.25, 5.85, 11.45], [8.75, 7.20, 12.45], uv_wood,
           rot=([8.0, 6.40, 12.0], "x", 22.5))
    mb.box("stock_collar",   [6.88, 6.25, 10.45], [9.12, 8.55, 11.15], uv_gun)

    # ── 2. ANGLED PISTOL GRIP, HOLLOW TRIGGER GUARD & TRIGGER (6 elems) ──
    # -22.5 around X leans bottom (-Y) backward toward +Z (ergonomic rifle grip)
    mb.box("pistol_grip",    [7.32, 3.10, 9.60],  [8.68, 6.45, 11.05], uv_rub,
           rot=([8.0, 6.30, 10.10], "x", -22.5))
    mb.box("grip_pommel",    [7.22, 2.65, 9.48],  [8.78, 3.15, 11.18], uv_gun,
           rot=([8.0, 6.30, 10.10], "x", -22.5))
    # Hollow trigger guard (bottom bar + front vertical bar)
    mb.box("trig_guard_bot", [7.55, 4.65, 7.45],  [8.45, 5.05, 10.20], uv_gun)
    mb.box("trig_guard_frt", [7.55, 4.65, 7.45],  [8.45, 6.35, 7.85], uv_gun)
    # Actual inner trigger
    mb.box("trigger_blade",  [7.80, 5.25, 8.65],  [8.20, 6.30, 9.05], uv_steel,
           rot=([8.0, 6.20, 8.85], "x", 22.5))
    # Angled tactical foregrip
    mb.box("foregrip",       [7.22, 5.45, 3.70],  [8.78, 6.45, 6.85], uv_wood)

    # ── 3. RECEIVER CHASSIS, CHANNELED RAIL & BOLT HANDLE (10 elements) ──
    mb.box("receiver_core",  [6.85, 6.35, 2.55],  [9.15, 8.35, 10.60], uv_gun)
    # Recessed side accent plates with rivets
    mb.box("receiver_side_l",[6.68, 6.65, 4.00],  [6.90, 8.05, 9.20], uv_rust)
    mb.box("receiver_side_r",[9.10, 6.65, 4.00],  [9.32, 8.05, 9.20], uv_rust)
    # Split channeled rail (left wall + right wall forming REAL groove for bolt!)
    mb.box("rail_left",      [7.12, 8.35, 2.30],  [7.68, 8.95, 10.30], uv_steel)
    mb.box("rail_right",     [8.32, 8.35, 2.30],  [8.88, 8.95, 10.30], uv_steel)
    mb.box("rail_floor",     [7.68, 8.35, 2.30],  [8.32, 8.65, 10.30], uv_gun)
    # Side bolt-action cocking lever (+X side)
    mb.box("bolt_lever_stem",[9.15, 7.50, 8.50],  [10.25, 7.95, 8.95], uv_steel)
    mb.box("bolt_lever_knob",[10.05, 7.35, 8.35], [10.65, 8.10, 9.10], uv_brass)
    # Front loading stirrup loop (-Z)
    mb.box("stirrup_bar",    [6.65, 6.20, 0.35],  [9.35, 6.65, 0.80], uv_gun)
    mb.box("stirrup_side_l", [6.65, 6.20, 0.75],  [7.10, 6.65, 2.20], uv_gun)
    mb.box("stirrup_side_r", [8.90, 6.20, 0.75],  [9.35, 6.65, 2.20], uv_gun)

    # ── 4. COMPOUND BOW LIMBS, CAMS & V-STRING (13 elements) ─────────────
    mb.box("riser_block",    [6.15, 6.15, 1.65],  [9.85, 8.65, 3.55], uv_gun)
    mb.box("riser_cap_top",  [6.55, 8.65, 1.85],  [9.45, 9.05, 3.35], uv_rust)
    # Swept-back split limbs (upper & lower thin leaves for compound crossbow depth!)
    # Left limbs (-X, rotated +22.5 around Y so outer tip sweeps back toward +Z)
    mb.box("limb_l_upper",   [1.15, 7.75, 2.05],  [6.45, 8.30, 3.20], uv_olive,
           rot=([6.45, 8.00, 2.60], "y", 22.5))
    mb.box("limb_l_lower",   [1.15, 6.55, 2.05],  [6.45, 7.10, 3.20], uv_olive,
           rot=([6.45, 6.80, 2.60], "y", 22.5))
    # Right limbs (+X, rotated -22.5 around Y so outer tip sweeps back toward +Z)
    mb.box("limb_r_upper",   [9.55, 7.75, 2.05],  [14.85, 8.30, 3.20], uv_olive,
           rot=([9.55, 8.00, 2.60], "y", -22.5))
    mb.box("limb_r_lower",   [9.55, 6.55, 2.05],  [14.85, 7.10, 3.20], uv_olive,
           rot=([9.55, 6.80, 2.60], "y", -22.5))

    # Compound cams/pulleys at swept limb tips (approx X=1.4/14.6, Z=4.6)
    mb.box("cam_l_wheel",    [0.75, 6.60, 4.05],  [2.15, 8.25, 5.45], uv_gun)
    mb.box("cam_l_axle",     [1.20, 6.25, 4.50],  [1.70, 8.60, 5.00], uv_brass)
    mb.box("cam_r_wheel",    [13.85, 6.60, 4.05], [15.25, 8.25, 5.45], uv_gun)
    mb.box("cam_r_axle",     [14.30, 6.25, 4.50], [14.80, 8.60, 5.00], uv_brass)

    # Drawn V-bowstring from cams back to latch at (8.0, 8.8, 7.9)
    # Left half: from (1.45, 4.95) to (8.0, 7.8) -> dx=6.55, dz=2.85 -> angle = +22.5 around Y
    mb.box("string_left",    [1.45, 8.68, 4.82],  [8.45, 8.92, 5.08], uv_bh,
           rot=([1.45, 8.80, 4.95], "y", -22.5))
    mb.box("string_right",   [7.55, 8.68, 4.82],  [14.55, 8.92, 5.08], uv_bh,
           rot=([14.55, 8.80, 4.95], "y", 22.5))
    # Latch claw holding the string
    mb.box("string_latch",   [7.55, 8.55, 7.45],  [8.45, 9.25, 8.15], uv_brass)

    # ── 5. ELEVATED TELESCOPIC SCOPE (6 elements) ────────────────────────
    mb.box("scope_mount_f",  [7.55, 8.95, 6.10],  [8.45, 9.95, 6.65], uv_gun)
    mb.box("scope_mount_b",  [7.55, 8.95, 8.75],  [8.45, 9.95, 9.30], uv_gun)
    mb.box("scope_tube",     [7.40, 9.80, 5.60],  [8.60, 10.95, 10.10], uv_gun)
    # Front flared objective bell + reflective cyan lens
    mb.box("scope_bell",     [7.22, 9.65, 4.55],  [8.78, 11.10, 5.65], uv_gun)
    mb.box("scope_lens_f",   [7.42, 9.85, 4.42],  [8.58, 10.90, 4.62], uv_lens)
    # Top elevation turret
    mb.box("scope_turret",   [7.68, 10.95, 7.35], [8.32, 11.45, 8.00], uv_brass)

    # ── 6. LOADED HEAVY BROADHEAD BOLT (5 elements) ──────────────────────
    mb.box("bolt_shaft",     [7.78, 8.70, -0.30], [8.22, 9.14, 7.55], uv_gun)
    # Red fletching vanes near rear of bolt
    mb.box("bolt_fletch_l",  [7.32, 8.86, 5.55],  [7.80, 9.04, 7.20], uv_red)
    mb.box("bolt_fletch_r",  [8.20, 8.86, 5.55],  [8.68, 9.04, 7.20], uv_red)
    # Broadhead steel tip (-Z)
    mb.box("bolt_head_core", [7.62, 8.62, -1.65], [8.38, 9.22, -0.25], uv_bh)
    mb.box("bolt_head_wings",[7.25, 8.80, -1.25], [8.75, 9.04, -0.15], uv_bh)

    out_json = MODELS_DIR / "bolt_crossbow.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
