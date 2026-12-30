"""
Model #5: riot_shield — Ballistic Salvaged Riot Shield (Escudo Antidisturbios)
Dedicated 64x64 pixel-art texture + ~44 3D elements:
- Contoured ballistic main armor plate with angled wrap-around side wings (+22.5/-22.5 deg)
- Heavy riveted perimeter bumper frame with corner gussets & 3D protruding bolts
- Recessed ballistic cyan viewport with thick bolted bezel & 3D steel protective grate bars
- Mounted tactical LED strobe lamp beside viewport (unshaded glow)
- Central heavy impact boss plate with ribs, weathered hazard lower strip, and combat dents/scratches
- Rear padded forearm cushion, real hollow tubular steel handle & buckled arm strap
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=505, bg=(22, 24, 28, 255))

    # (0, 0, 28, 36): Dark ballistic charcoal/slate armor plate with bullet dents & scratches
    c.register("armor_main", 0, 0, 28, 36)
    c.paint_metal_plate(0, 0, 28, 36, base=(52, 58, 68), rust_amount=0.14, scratches=9, bevel=True, brushed_dir="v", rivets=True)
    # Paint subtle white/grey tactical stencil bars ("RIOT" aesthetic bands)
    for x in range(6, 22):
        if x not in (10, 14, 18):
            c.blend_px(x, 15, (210, 214, 220), 0.55)
            c.blend_px(x, 16, (210, 214, 220), 0.55)
    # Bullet impact craters (dark pit + bright scraped metal ring)
    for bx, by in [(8, 8), (20, 24), (13, 28)]:
        c.set_px(bx, by, (18, 20, 24))
        c.set_px(bx + 1, by, (28, 30, 36))
        c.blend_px(bx - 1, by - 1, (198, 206, 216), 0.75)
        c.blend_px(bx + 1, by + 1, (185, 194, 206), 0.65)

    # (28, 0, 18, 24): Heavy brushed steel frame & protective grate bars
    c.register("frame_steel", 28, 0, 18, 24)
    c.paint_metal_plate(28, 0, 18, 24, base=(86, 94, 106), rust_amount=0.16, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (46, 0, 18, 24): Rusted scrap welded boss plate (center impact plate)
    c.register("boss_plate", 46, 0, 18, 24)
    c.paint_metal_plate(46, 0, 18, 24, base=(108, 76, 58), rust_amount=0.42, scratches=6, bevel=True, brushed_dir="h", rivets=True)

    # (28, 24, 20, 16): Armored cyan ballistic glass viewport with crisp diagonal shine
    c.register("visor_glass", 28, 24, 20, 16)
    c.paint_glass(28, 24, 20, 16, base=(44, 154, 188), frame=True)

    # (48, 24, 16, 16): Tactical bright white-amber strobe flashlight lens
    c.register("strobe_lens", 48, 24, 16, 16)
    c.fill_rect(48, 24, 16, 16, (255, 248, 210))
    c.fill_rect(51, 27, 10, 10, (255, 255, 245))
    c.bevel_rect(48, 24, 16, 16, 0.72, 0.72)

    # (0, 36, 28, 14): Weathered yellow/black hazard bumper strip
    c.register("hazard", 0, 36, 28, 14)
    c.paint_hazard(0, 36, 28, 14, stripe_w=3)
    c.add_noise(0, 36, 28, 14, strength=10.0)

    # (28, 40, 20, 24): Padded black tactical foam / rubber rear cushion & grip
    c.register("pad_rubber", 28, 40, 20, 24)
    c.paint_leather_wrap(28, 40, 20, 24, base=(42, 44, 50), band_pitch=4, diagonal=False)
    c.bevel_rect(28, 40, 20, 24, 1.15, 0.70)

    # (0, 50, 14, 14): Brass / gold bolts & strap buckle
    c.register("brass", 0, 50, 14, 14)
    c.paint_metal_plate(0, 50, 14, 14, base=(182, 138, 60), rust_amount=0.05, scratches=2, bevel=True)

    # (14, 50, 14, 14): Olive tactical forearm webbing strap
    c.register("strap", 14, 50, 14, 14)
    c.paint_leather_wrap(14, 50, 14, 14, base=(74, 84, 62), band_pitch=3, diagonal=False)

    # (48, 40, 16, 24): Dark recessed interior metal behind visor & handle mounts
    c.register("dark_metal", 48, 40, 16, 24)
    c.paint_metal_plate(48, 40, 16, 24, base=(36, 40, 46), rust_amount=0.08, scratches=3, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "riot_shield_3d.png"
    tex.save(tex_path)

    # Model front face (visor, boss plate, hazard strip) faces -Z; rear handle/strap faces +Z.
    # Rotate Y by 180 deg vs previous transforms so front faces outward in hand/GUI/item-frames!
    display = {
        "thirdperson_righthand": {"rotation": [0, -90, 0], "translation": [2.0, -2.5, 0.5], "scale": [1.0, 1.0, 1.0]},
        "thirdperson_lefthand":  {"rotation": [0, -90, 0], "translation": [2.0, -2.5, 0.5], "scale": [1.0, 1.0, 1.0]},
        "firstperson_righthand": {"rotation": [0, -15, 5], "translation": [-1.5, 1.0, 0.5], "scale": [0.95, 0.95, 0.95]},
        "firstperson_lefthand":  {"rotation": [0, -15, 5], "translation": [-1.5, 1.0, 0.5], "scale": [0.95, 0.95, 0.95]},
        "gui":                   {"rotation": [15, 205, 0], "translation": [0, 0, 0], "scale": [0.76, 0.76, 0.76]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 3.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/riot_shield_3d", "particle": "rustcraft:item/riot_shield_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — riot_shield",
    )

    uv_armor = tex.region_uv("armor_main", 0.2)
    uv_frame = tex.region_uv("frame_steel", 0.2)
    uv_boss = tex.region_uv("boss_plate", 0.2)
    uv_glass = tex.region_uv("visor_glass", 0.2)
    uv_strobe = tex.region_uv("strobe_lens", 0.2)
    uv_haz = tex.uv(0.2, 38.0, 27.6, 5.5)
    uv_pad = tex.region_uv("pad_rubber", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_strap = tex.region_uv("strap", 0.2)
    uv_dark = tex.region_uv("dark_metal", 0.2)

    # ── 1. CONTOURED BALLISTIC BODY + ANGLED WRAP-AROUND WINGS (5 elems) ─
    # Main central armor core (split around recessed viewport at Y=10.8..13.4)
    mb.box("plate_lower",    [2.60, 0.85, 7.25],  [13.40, 10.85, 8.45], uv_armor)
    mb.box("plate_upper",    [2.60, 13.35, 7.25], [13.40, 15.15, 8.45], uv_armor)
    mb.box("plate_side_l",   [2.60, 10.85, 7.25], [4.10, 13.35, 8.45], uv_armor)
    mb.box("plate_side_r",   [11.90, 10.85, 7.25],[13.40, 13.35, 8.45], uv_armor)

    # Wrap-around angled side wings sweeping back toward +Z (+22.5/-22.5 around Y!)
    mb.box("wing_left",      [1.10, 0.65, 7.15],  [2.80, 15.35, 8.45], uv_frame,
           rot=([2.70, 8.00, 7.80], "y", 22.5))
    mb.box("wing_right",     [13.20, 0.65, 7.15], [14.90, 15.35, 8.45], uv_frame,
           rot=([13.30, 8.00, 7.80], "y", -22.5))

    # ── 2. HEAVY PERIMETER BUMPER FRAME & CORNER BOLTS (10 elements) ─────
    mb.box("bumper_top",     [2.20, 15.00, 6.85], [13.80, 16.10, 8.75], uv_frame)
    mb.box("bumper_bot",     [2.20, -0.10, 6.85], [13.80, 1.00, 8.75], uv_frame)
    # Corner reinforced gussets
    mb.box("gusset_tl",      [2.10, 13.90, 6.72], [3.60, 16.18, 8.82], uv_dark)
    mb.box("gusset_tr",      [12.40, 13.90, 6.72],[13.90, 16.18, 8.82], uv_dark)
    mb.box("gusset_bl",      [2.10, -0.18, 6.72], [3.60, 2.10, 8.82], uv_dark)
    mb.box("gusset_br",      [12.40, -0.18, 6.72],[13.90, 2.10, 8.82], uv_dark)
    # 4 protruding front corner bolts
    for nm, bx, by in [
        ("bolt_tl", 2.65, 15.35), ("bolt_tr", 12.95, 15.35),
        ("bolt_bl", 2.65, 0.25),  ("bolt_br", 12.95, 0.25),
    ]:
        mb.box(nm, [bx, by, 6.48], [bx + 0.45, by + 0.45, 6.80], uv_brass)

    # ── 3. RECESSED VIEWPORT, BEZEL & 3D PROTECTIVE GRATE (10 elements) ──
    # Recessed ballistic glass sitting inside the aperture
    mb.box("visor_glass",    [4.05, 10.90, 7.45], [11.95, 13.30, 8.15], uv_glass)
    # Thick protruding bezel around viewport (top, bottom, left, right = real depth frame!)
    mb.box("visor_top",      [3.50, 13.25, 6.65], [12.50, 13.95, 7.65], uv_dark)
    mb.box("visor_bot",      [3.50, 10.25, 6.65], [12.50, 10.95, 7.65], uv_dark)
    mb.box("visor_left",     [3.50, 10.95, 6.65], [4.15, 13.25, 7.65], uv_dark)
    mb.box("visor_right",    [11.85, 10.95, 6.65],[12.50, 13.25, 7.65], uv_dark)
    # 3 vertical steel protective grate bars standing in front of the glass!
    for i, gx in enumerate([5.85, 7.80, 9.75]):
        mb.box(f"visor_bar_{i}", [gx, 10.85, 6.75], [gx + 0.40, 13.35, 7.20], uv_frame)
    # Horizontal mid crossbar on grate
    mb.box("visor_crossbar", [4.10, 11.92, 6.80], [11.90, 12.28, 7.15], uv_frame)

    # Tactical LED strobe lamp mounted top-right of visor
    mb.box("strobe_housing", [11.75, 13.55, 6.10],[13.25, 14.85, 7.35], uv_dark)
    mb.box("strobe_bulb",    [11.95, 13.75, 5.95],[13.05, 14.65, 6.18], uv_strobe, shade=False)

    # ── 4. CENTRAL IMPACT BOSS PLATE, RIBS & HAZARD STRIP (8 elements) ───
    mb.box("center_boss",    [4.40, 5.20, 6.65],  [11.60, 9.35, 7.35], uv_boss)
    # Two horizontal shock ribs across the boss
    mb.box("boss_rib_top",   [3.30, 8.65, 6.45],  [12.70, 9.25, 7.25], uv_frame)
    mb.box("boss_rib_bot",   [3.30, 5.30, 6.45],  [12.70, 5.90, 7.25], uv_frame)
    # 4 brass bolts fastening the impact boss
    for nm, bx, by in [
        ("boss_b1", 4.85, 8.15), ("boss_b2", 10.75, 8.15),
        ("boss_b3", 4.85, 6.00), ("boss_b4", 10.75, 6.00),
    ]:
        mb.box(nm, [bx, by, 6.40], [bx + 0.42, by + 0.42, 6.72], uv_brass)
    # Lower weathered hazard caution bumper strip
    mb.box("hazard_strip",   [3.20, 2.00, 6.80],  [12.80, 3.65, 7.35], uv_haz)

    # ── 5. REAR ERGONOMIC PAD, HOLLOW HANDLE & ARM STRAP (8 elements) ────
    mb.box("rear_pad",       [5.40, 4.40, 8.40],  [10.60, 10.60, 9.05], uv_pad)
    # Real hollow tubular handle (top bracket, bottom bracket, vertical bar)
    mb.box("handle_top_lug", [7.35, 9.30, 8.95],  [8.65, 10.10, 10.85], uv_dark)
    mb.box("handle_bot_lug", [7.35, 5.10, 8.95],  [8.65, 5.90, 10.85], uv_dark)
    mb.box("handle_grip",    [7.40, 5.35, 10.25], [8.60, 9.85, 11.20], uv_pad)
    # Olive forearm retention strap loop on left back side + brass buckle
    mb.box("arm_strap_top",  [3.60, 8.40, 8.40],  [5.50, 9.20, 10.45], uv_strap)
    mb.box("arm_strap_bot",  [3.60, 5.80, 8.40],  [5.50, 6.60, 10.45], uv_strap)
    mb.box("arm_strap_loop", [3.60, 5.80, 9.95],  [4.25, 9.20, 10.55], uv_strap)
    mb.box("arm_buckle",     [3.45, 7.05, 9.85],  [4.38, 7.95, 10.65], uv_brass)

    out_json = MODELS_DIR / "riot_shield.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
