"""
Model #8: c4_planted — Timed Satchel / C4 Explosive Charge (C4 Plantado)
Dedicated 64x64 pixel-art texture + ~42 3D elements:
- Dual strapped C4 olive-beige demolition bricks with recessed center seam & wrapped plastic sheen
- Two heavy black tactical binding straps with metal tension buckles & hazard side label
- Top armored electronic detonator housing with recessed glowing red countdown LCD ("00:08")
- Real 3D protruding keypad buttons (3x3 grid + red arm button)
- Multi-colored insulated detonator wires (red, blue, yellow) routed into brass blasting caps
- Vertical receiver antenna with glowing red armed beacon tip
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=808, bg=(24, 24, 28, 255))

    # (0, 0, 26, 24): Olive-tan C4 plastic explosive brick with printed military stencil & wrap creases
    c.register("c4_brick", 0, 0, 26, 24)
    c.paint_metal_plate(0, 0, 26, 24, base=(164, 152, 118), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="h", rivets=False)
    # Subtle dark olive military stencil band ("C4 M112")
    for x in range(4, 22):
        if x % 4 != 0:
            c.blend_px(x, 10, (56, 60, 44), 0.72)
            c.blend_px(x, 11, (56, 60, 44), 0.72)
    c.fill_rect(4, 14, 18, 1, (68, 72, 54))

    # (26, 0, 20, 24): Dark matte tactical casing (detonator module & strap)
    c.register("casing", 26, 0, 20, 24)
    c.paint_metal_plate(26, 0, 20, 24, base=(44, 48, 56), rust_amount=0.06, scratches=4, bevel=True, brushed_dir="h", rivets=True)

    # (46, 0, 18, 24): Heavy ribbed black nylon strap / duct tape wrap
    c.register("strap_black", 46, 0, 18, 24)
    c.paint_leather_wrap(46, 0, 18, 24, base=(34, 36, 40), band_pitch=3, diagonal=False)

    # (0, 24, 26, 16): Glowing red 7-segment countdown timer LCD ("00:08")
    c.register("lcd_timer", 0, 24, 26, 16)
    c.fill_rect(0, 24, 26, 16, (18, 10, 12))
    c.bevel_rect(0, 24, 26, 16, 0.55, 1.35)
    red_hi = (255, 62, 48)
    red_glow = (175, 22, 18)

    def draw_digit(ox: int, oy: int, d: str):
        # 4x7 crisp 7-segment digit
        segs = {
            "0": [(0,0,4,1),(0,6,4,1),(0,0,1,7),(3,0,1,7)],
            "8": [(0,0,4,1),(0,3,4,1),(0,6,4,1),(0,0,1,7),(3,0,1,7)],
        }[d]
        for sx, sy, sw, sh in segs:
            c.fill_rect(ox + sx, oy + sy, sw, sh, red_hi)

    # Subtle red glow behind digits
    c.fill_rect(2, 27, 22, 10, (46, 12, 14))
    draw_digit(3, 28, "0")
    draw_digit(8, 28, "0")
    # Colon
    c.fill_rect(13, 30, 1, 1, red_hi)
    c.fill_rect(13, 33, 1, 1, red_hi)
    draw_digit(15, 28, "0")
    draw_digit(20, 28, "8")
    _ = red_glow

    # (26, 24, 20, 16): Green PCB circuit board with copper traces & IC chips
    c.register("pcb", 26, 24, 20, 16)
    c.fill_rect(26, 24, 20, 16, (28, 86, 46))
    for tx in range(28, 44, 3):
        c.fill_rect(tx, 26, 1, 12, (62, 152, 82))
    for ty in range(27, 38, 4):
        c.fill_rect(28, ty, 16, 1, (192, 158, 68))
    c.fill_rect(31, 29, 5, 5, (24, 26, 30))
    c.fill_rect(38, 28, 4, 7, (24, 26, 30))
    c.bevel_rect(26, 24, 20, 16, 1.15, 0.72)

    # (46, 24, 18, 16): Hazard warning strip
    c.register("hazard", 46, 24, 18, 16)
    c.paint_hazard(46, 24, 18, 16, stripe_w=3)
    c.add_noise(46, 24, 18, 16, strength=8.0)

    # (0, 40, 16, 24): Brushed steel / buckles / blasting caps / antenna
    c.register("steel", 0, 40, 16, 24)
    c.paint_metal_plate(0, 40, 16, 24, base=(142, 150, 160), rust_amount=0.05, scratches=3, bevel=True)

    # (16, 40, 12, 24): Bright red wire & glowing armed LED
    c.register("wire_red", 16, 40, 12, 24)
    c.fill_rect(16, 40, 12, 24, (226, 44, 36))
    c.fill_rect(19, 43, 6, 18, (255, 92, 72))
    c.bevel_rect(16, 40, 12, 24, 1.18, 0.72)

    # (28, 40, 12, 24): Insulated blue wire
    c.register("wire_blue", 28, 40, 12, 24)
    c.fill_rect(28, 40, 12, 24, (44, 118, 212))
    c.bevel_rect(28, 40, 12, 24, 1.20, 0.70)

    # (40, 40, 12, 24): Insulated yellow wire & brass cap
    c.register("wire_yellow", 40, 40, 12, 24)
    c.fill_rect(40, 40, 12, 24, (226, 182, 42))
    c.bevel_rect(40, 40, 12, 24, 1.20, 0.70)

    # (52, 40, 12, 24): Light grey rubber keypad buttons
    c.register("key_btn", 52, 40, 12, 24)
    c.paint_metal_plate(52, 40, 12, 24, base=(168, 174, 182), rust_amount=0.0, scratches=1, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "c4_planted_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [55, 35, 0], "translation": [0, 2.5, 1.0], "scale": [0.55, 0.55, 0.55]},
        "thirdperson_lefthand":  {"rotation": [55, 35, 0], "translation": [0, 2.5, 1.0], "scale": [0.55, 0.55, 0.55]},
        "firstperson_righthand": {"rotation": [12, 145, 0], "translation": [0.5, 3.0, 0.5], "scale": [0.58, 0.58, 0.58]},
        "firstperson_lefthand":  {"rotation": [12, 145, 0], "translation": [0.5, 3.0, 0.5], "scale": [0.58, 0.58, 0.58]},
        "gui":                   {"rotation": [32, 225, 0], "translation": [0, 1.2, 0], "scale": [0.78, 0.78, 0.78]},
        "ground":                {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/c4_planted_3d", "particle": "rustcraft:block/c4_planted_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — c4_planted",
    )

    uv_c4 = tex.region_uv("c4_brick", 0.2)
    uv_case = tex.region_uv("casing", 0.2)
    uv_strap = tex.region_uv("strap_black", 0.2)
    uv_lcd = tex.region_uv("lcd_timer", 0.2)
    uv_pcb = tex.region_uv("pcb", 0.2)
    uv_haz = tex.uv(46.2, 26.0, 17.6, 5.0)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_wred = tex.region_uv("wire_red", 0.2)
    uv_wblu = tex.region_uv("wire_blue", 0.2)
    uv_wyel = tex.region_uv("wire_yellow", 0.2)
    uv_btn = tex.region_uv("key_btn", 0.2)

    # Shifted down so strap underside sits flush at Y=0.0 (zero floating when planted!)
    dy = -1.75

    # ── 1. DUAL STRAPPED C4 DEMOLITION BRICKS (8 elements) ───────────────
    mb.box("c4_pack_north",  [1.80, 2.00 + dy, 2.80],  [14.20, 8.20 + dy, 7.80], uv_c4)
    mb.box("c4_pack_south",  [1.80, 2.00 + dy, 8.20],  [14.20, 8.20 + dy, 13.20], uv_c4)
    mb.box("c4_pack_seam",   [2.10, 2.30 + dy, 7.75],  [13.90, 7.90 + dy, 8.25], uv_strap)
    mb.box("strap_left",     [3.20, 1.75 + dy, 2.55],  [4.60, 8.45 + dy, 13.45], uv_strap)
    mb.box("strap_right",    [11.40, 1.75 + dy, 2.55], [12.80, 8.45 + dy, 13.45], uv_strap)
    mb.box("buckle_left",    [3.05, 4.40 + dy, 2.35],  [4.75, 6.00 + dy, 2.85], uv_steel)
    mb.box("buckle_right",   [11.25, 4.40 + dy, 2.35], [12.95, 6.00 + dy, 2.85], uv_steel)
    mb.box("side_hazard",    [1.62, 4.20 + dy, 4.20],  [1.88, 6.10 + dy, 11.80], uv_haz)

    # ── 2. TOP DETONATOR CONSOLE, PCB & GLOWING LCD (8 elements) ─────────
    mb.box("pcb_board",      [4.55, 8.20 + dy, 4.20],  [11.45, 8.85 + dy, 11.80], uv_pcb)
    mb.box("det_housing",    [4.85, 8.80 + dy, 4.55],  [11.15, 10.35 + dy, 11.45], uv_case)
    mb.box("lcd_screen",     [5.55, 10.15 + dy, 5.15], [10.45, 10.45 + dy, 7.65], {"up": uv_lcd, "default": uv_case}, shade=False)
    mb.box("lcd_bezel_n",    [5.20, 10.25 + dy, 4.80], [10.80, 10.65 + dy, 5.20], uv_case)
    mb.box("lcd_bezel_s",    [5.20, 10.25 + dy, 7.60], [10.80, 10.65 + dy, 8.00], uv_case)
    mb.box("lcd_bezel_w",    [5.20, 10.25 + dy, 5.20], [5.60, 10.65 + dy, 7.60], uv_case)
    mb.box("lcd_bezel_e",    [10.40, 10.25 + dy, 5.20],[10.80, 10.65 + dy, 7.60], uv_case)
    mb.box("det_status_led", [10.10, 10.35 + dy, 8.35],[10.75, 10.75 + dy, 9.00], uv_wred, shade=False)

    # ── 3. REAL 3D PROTRUDING KEYPAD BUTTONS (10 elements) ───────────────
    for r, kz in enumerate([8.35, 9.25, 10.15]):
        for col, kx in enumerate([5.55, 6.75, 7.95]):
            mb.box(f"key_{r}_{col}", [kx, 10.32 + dy, kz], [kx + 0.80, 10.72 + dy, kz + 0.62], uv_btn)
    mb.box("key_arm_red",    [9.25, 10.32 + dy, 9.55], [10.65, 10.78 + dy, 10.80], uv_wred)

    # ── 4. BLASTING CAPS & COLOR-CODED DETONATOR WIRES (10 elements) ─────
    mb.box("cap_north",      [12.85, 8.10 + dy, 4.75], [13.75, 9.05 + dy, 5.65], uv_steel)
    mb.box("cap_south",      [12.85, 8.10 + dy, 10.35],[13.75, 9.05 + dy, 11.25], uv_steel)
    mb.box("wire_r_1",       [11.10, 9.30 + dy, 5.10], [13.45, 9.72 + dy, 5.52], uv_wred)
    mb.box("wire_r_2",       [13.05, 8.85 + dy, 5.05], [13.50, 9.65 + dy, 5.50], uv_wred)
    mb.box("wire_b_1",       [11.10, 9.30 + dy, 10.50],[13.45, 9.72 + dy, 10.92], uv_wblu)
    mb.box("wire_b_2",       [13.05, 8.85 + dy, 10.55],[13.50, 9.65 + dy, 11.00], uv_wblu)
    mb.box("wire_y_1",       [2.60, 8.20 + dy, 6.20],  [4.95, 8.62 + dy, 6.62], uv_wyel)
    mb.box("wire_y_2",       [2.60, 8.20 + dy, 6.20],  [3.02, 8.62 + dy, 9.80], uv_wyel)
    mb.box("wire_y_3",       [2.60, 8.20 + dy, 9.38],  [4.95, 8.62 + dy, 9.80], uv_wyel)
    mb.box("cap_left",       [2.35, 7.90 + dy, 7.55],  [3.25, 8.85 + dy, 8.45], uv_steel)

    # ── 5. RECEIVER ANTENNA WITH ARMED BEACON TIP (3 elements) ───────────
    mb.box("ant_base",       [5.10, 10.35 + dy, 4.70], [5.90, 11.05 + dy, 5.50], uv_steel)
    mb.box("ant_rod",        [5.35, 11.00 + dy, 4.95], [5.65, 14.35 + dy, 5.25], uv_steel)
    mb.box("ant_tip_led",    [5.20, 14.25 + dy, 4.80], [5.80, 14.95 + dy, 5.40], uv_wred, shade=False)

    out_json = MODELS_DIR / "c4_planted.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
