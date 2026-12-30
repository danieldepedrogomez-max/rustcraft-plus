"""
Model #10: padlock_3d — Armored Industrial Code Padlock (Candado 3D)
Dedicated 64x64 pixel-art texture + ~33 3D elements (upgraded from 2 solid boxes!):
- TRUE HOLLOW hardened steel U-shackle with angled beveled shoulders & rubber dust seals
- Heavy layered steel/brass armor body with side grip bumper bands & 4 corner rivets
- Recessed front keypad bay with 9 individual 3D numeric keys + glowing status LEDs (green + red)
- Lower brass backup keyhole cylinder with recessed slot & reinforced rear mounting plate
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1010, bg=(24, 24, 28, 255))

    # (0, 0, 26, 28): Dark armored charcoal gunmetal lock body
    c.register("body_dark", 0, 0, 26, 28)
    c.paint_metal_plate(0, 0, 26, 28, base=(52, 58, 66), rust_amount=0.12, scratches=6, bevel=True, brushed_dir="v", rivets=True)

    # (26, 0, 20, 28): Brushed hardened chrome-steel U-shackle
    c.register("shackle", 26, 0, 20, 28)
    c.paint_metal_plate(26, 0, 20, 28, base=(168, 178, 190), rust_amount=0.05, scratches=5, bevel=True, brushed_dir="v", rivets=False)

    # (46, 0, 18, 28): Heavy aged industrial brass armor trim & keyhole cylinder
    c.register("brass", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(186, 144, 62), rust_amount=0.14, scratches=4, bevel=True, brushed_dir="h", rivets=False)

    # (0, 28, 24, 18): Ribbed rubber side shock bumpers
    c.register("rubber", 0, 28, 24, 18)
    c.paint_leather_wrap(0, 28, 24, 18, base=(36, 38, 44), band_pitch=3, diagonal=False)

    # (24, 28, 20, 18): Recessed dark keypad backplate
    c.register("keypad_bg", 24, 28, 20, 18)
    c.paint_metal_plate(24, 28, 20, 18, base=(32, 36, 42), rust_amount=0.04, scratches=2, bevel=True)

    # (44, 28, 20, 18): Light steel/ivory numeric keypad buttons
    c.register("key_cap", 44, 28, 20, 18)
    c.paint_metal_plate(44, 28, 20, 18, base=(184, 190, 198), rust_amount=0.0, scratches=1, bevel=True)

    # (0, 46, 16, 18): Glowing emerald-green unlocked/armed status LED
    c.register("led_green", 0, 46, 16, 18)
    c.fill_rect(0, 46, 16, 18, (36, 224, 88))
    c.fill_rect(3, 49, 10, 12, (148, 255, 172))
    c.bevel_rect(0, 46, 16, 18, 0.72, 0.72)

    # (16, 46, 16, 18): Glowing crimson-red lock status LED
    c.register("led_red", 16, 46, 16, 18)
    c.fill_rect(16, 46, 16, 18, (226, 40, 34))
    c.fill_rect(19, 49, 10, 12, (255, 118, 96))
    c.bevel_rect(16, 46, 16, 18, 0.72, 0.72)

    # (32, 46, 16, 18): Keyhole face (brass disc with dark vertical keyhole slit)
    c.register("keyhole", 32, 46, 16, 18)
    c.paint_metal_plate(32, 46, 16, 18, base=(184, 140, 58), rust_amount=0.05, scratches=2, bevel=True)
    c.fill_rect(38, 49, 4, 4, (16, 16, 20))
    c.fill_rect(39, 53, 2, 7, (16, 16, 20))

    # (48, 46, 16, 18): Weathered rust plate accent (backplate)
    c.register("rust_back", 48, 46, 16, 18)
    c.paint_metal_plate(48, 46, 16, 18, base=(118, 76, 52), rust_amount=0.44, scratches=4, bevel=True, rivets=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "padlock_3d_hd.png"
    tex.save(tex_path)

    display = {
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "gui":    {"rotation": [20, 215, 0], "translation": [0, -0.5, 0], "scale": [0.90, 0.90, 0.90]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.60, 0.60, 0.60]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/padlock_3d_hd", "particle": "rustcraft:block/padlock_3d_hd"},
        display=display,
        credit="RustCraft+ HD 3D Model — padlock_3d",
    )

    uv_body = tex.region_uv("body_dark", 0.2)
    uv_shack = tex.region_uv("shackle", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_rub = tex.region_uv("rubber", 0.2)
    uv_kbg = tex.region_uv("keypad_bg", 0.2)
    uv_key = tex.region_uv("key_cap", 0.2)
    uv_green = tex.region_uv("led_green", 0.2)
    uv_red = tex.region_uv("led_red", 0.2)
    uv_khole = tex.region_uv("keyhole", 0.2)
    uv_rust = tex.region_uv("rust_back", 0.2)

    # ── 1. TRUE HOLLOW HARDENED STEEL U-SHACKLE (7 elements) ─────────────
    # Rubber dust collars where shackle enters top of body
    mb.box("collar_l",       [4.85, 10.65, 6.85], [6.55, 11.45, 9.15], uv_rub)
    mb.box("collar_r",       [9.45, 10.65, 6.85], [11.15, 11.45, 9.15], uv_rub)
    # Left & right vertical shackle legs (real open gap between X=6.30 and X=9.70!)
    mb.box("shackle_leg_l",  [5.10, 11.35, 7.25], [6.30, 14.70, 8.75], uv_shack)
    mb.box("shackle_leg_r",  [9.70, 11.35, 7.25], [10.90, 14.70, 8.75], uv_shack)
    # Clean chamfered shackle crown shoulders (zero inward poke)
    mb.box("shackle_bend_l", [5.35, 14.35, 7.28], [6.65, 15.40, 8.72], uv_shack)
    mb.box("shackle_bend_r", [9.35, 14.35, 7.28], [10.65, 15.40, 8.72], uv_shack)
    mb.box("shackle_top",    [6.00, 14.65, 7.25], [10.00, 15.80, 8.75], uv_shack)

    # ── 2. LAYERED ARMOR BODY, BUMPERS & RIVETS (9 elements) ─────────────
    mb.box("body_core",      [3.90, 2.00, 5.40],  [12.10, 10.80, 10.60], uv_body)
    # Heavy brass top & bottom armor plates
    mb.box("armor_top",      [3.65, 10.10, 5.15], [12.35, 11.00, 10.85], uv_brass)
    mb.box("armor_bot",      [3.65, 1.55, 5.15],  [12.35, 2.45, 10.85], uv_brass)
    # Side rubber shock bumper grips
    mb.box("bumper_l",       [3.45, 2.85, 5.65],  [4.00, 9.75, 10.35], uv_rub)
    mb.box("bumper_r",       [12.00, 2.85, 5.65], [12.55, 9.75, 10.35], uv_rub)
    # Rear rusted armored access plate
    mb.box("rear_plate",     [4.60, 2.95, 10.55], [11.40, 9.65, 11.05], uv_rust)
    # 4 corner bolts on front & back armor
    for nm, bx, by in [
        ("bolt_tl", 4.10, 9.35), ("bolt_tr", 11.40, 9.35),
        ("bolt_bl", 4.10, 2.75), ("bolt_br", 11.40, 2.75),
    ]:
        mb.box(nm, [bx, by, 5.05], [bx + 0.50, by + 0.50, 10.95], uv_shack)

    # ── 3. FRONT RECESSED CODE-LOCK KEYPAD & LEDS (-Z, 16 elements) ──────
    # Keypad bezel frame (top, bottom, left, right) around recessed backplate
    mb.box("kpad_bg",        [5.00, 3.85, 5.10],  [11.00, 9.25, 5.50], uv_kbg)
    mb.box("kpad_frame_t",   [4.65, 9.10, 4.75],  [11.35, 9.65, 5.45], uv_body)
    mb.box("kpad_frame_b",   [4.65, 3.45, 4.75],  [11.35, 4.00, 5.45], uv_body)
    mb.box("kpad_frame_l",   [4.65, 4.00, 4.75],  [5.15, 9.10, 5.45], uv_body)
    mb.box("kpad_frame_r",   [10.85, 4.00, 4.75], [11.35, 9.10, 5.45], uv_body)

    # Status LEDs at top of keypad (glowing green + glowing red!)
    mb.box("led_green",      [5.55, 8.20, 4.82],  [7.65, 8.85, 5.20], uv_green, shade=False)
    mb.box("led_red",        [8.35, 8.20, 4.82],  [10.45, 8.85, 5.20], uv_red, shade=False)

    # 3x3 real 3D protruding keypad buttons!
    for r, ky in enumerate([7.05, 5.80, 4.55]):
        for col, kx in enumerate([5.55, 7.50, 9.45]):
            mb.box(f"btn_{r}_{col}", [kx, ky, 4.72], [kx + 1.00, ky + 0.85, 5.18], uv_key)

    # Lower brass backup keyhole cylinder protruding below keypad
    mb.box("keyhole_cyl",    [6.95, 2.25, 4.85],  [9.05, 3.55, 5.45], {"north": uv_khole, "default": uv_brass})

    out_json = MODELS_DIR / "padlock_3d.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
