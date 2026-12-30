"""
Model #13: loot_crate_medical — Field Tactical Medical Supply Crate (Caja Médica)
Dedicated 64x64 pixel-art texture + ~38 3D elements (upgraded from 2 flat boxes!):
- Ribbed hard-shell off-white medical polymer crate with recessed perimeter black rubber gasket seal
- 8 black rubber Pelican-style corner shock bumpers
- REAL 3D raised crimson medical crosses on front, back & top lid inside recessed white medallions
- Crimson medical identification stripe band wrapping the lower waist
- Dual brushed steel front compression latches, rear hinges & side carry grips
- Hollow top carry handle bar with red grip + glowing green cold-chain temperature LED badge
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1313, bg=(24, 24, 28, 255))

    # (0, 0, 28, 28): Clean weathered off-white clinical polymer shell with subtle scuffs & seams
    c.register("shell_white", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(222, 224, 220), rust_amount=0.0, scratches=5, bevel=True, brushed_dir="h", rivets=False)
    # Subtle field dirt along bottom
    for y in range(23, 28):
        for x in range(0, 28):
            c.blend_px(x, y, (132, 128, 120), (y - 22) * 0.06)

    # (28, 0, 18, 28): Bold crimson medical red (3D crosses, waist stripe, handle grip)
    c.register("med_red", 28, 0, 18, 28)
    c.paint_metal_plate(28, 0, 18, 28, base=(196, 36, 36), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (46, 0, 18, 28): Heavy matte black rubber corner bumpers & waterproof seal gasket
    c.register("rubber_blk", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(38, 42, 48), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="v", rivets=True)

    # (0, 28, 24, 18): Light clinical grey recessed ribs & medallion plate
    c.register("shell_grey", 0, 28, 24, 18)
    c.paint_metal_plate(0, 28, 24, 18, base=(184, 190, 194), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="h", rivets=True)

    # (24, 28, 20, 18): Brushed stainless steel latches, hinges & lock pins
    c.register("steel", 24, 28, 20, 18)
    c.paint_metal_plate(24, 28, 20, 18, base=(158, 166, 176), rust_amount=0.03, scratches=4, bevel=True)

    # (44, 28, 20, 18): Cold-chain status LCD monitor (dark bg + bright cyan/green temp readout)
    c.register("med_display", 44, 28, 20, 18)
    c.fill_rect(44, 28, 20, 18, (16, 26, 30))
    c.bevel_rect(44, 28, 20, 18, 0.55, 1.35)
    # Heartbeat ECG pulse line in glowing green!
    pts = [(46,37),(47,37),(48,37),(49,35),(50,32),(51,36),(52,41),(53,37),(54,37),(55,36),(56,37),(57,37),(58,34),(59,37),(60,37),(61,37)]
    for px, py in pts:
        c.set_px(px, py, (52, 242, 128))
        c.blend_px(px, py - 1, (148, 255, 186), 0.55)
    c.fill_rect(47, 30, 5, 2, (56, 202, 232))

    # (0, 46, 32, 18): Ribbed rubberized grip handle texture
    c.register("grip_rib", 0, 46, 32, 18)
    c.paint_leather_wrap(0, 46, 32, 18, base=(44, 48, 54), band_pitch=3, diagonal=False)

    # (32, 46, 32, 18): Glowing emerald status LED strip
    c.register("led_green", 32, 46, 32, 18)
    c.fill_rect(32, 46, 32, 18, (36, 224, 108))
    c.fill_rect(36, 50, 24, 10, (162, 255, 198))

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "loot_crate_medical_3d.png"
    tex.save(tex_path)

    display = {
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "gui":    {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/loot_crate_medical_3d", "particle": "rustcraft:block/loot_crate_medical_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — loot_crate_medical",
    )

    uv_wh = tex.region_uv("shell_white", 0.2)
    uv_red = tex.region_uv("med_red", 0.2)
    uv_blk = tex.region_uv("rubber_blk", 0.2)
    uv_gr = tex.region_uv("shell_grey", 0.2)
    uv_st = tex.region_uv("steel", 0.2)
    uv_disp = tex.region_uv("med_display", 0.2)
    uv_rib = tex.region_uv("grip_rib", 0.2)
    uv_led = tex.region_uv("led_green", 0.2)

    # ── 1. HARD-SHELL BODY, GASKET SEAL & CRIMSON WAIST BAND (5 elems) ───
    mb.box("body_lower",     [0.65, 0.40, 0.65],  [15.35, 12.20, 15.35], uv_wh)
    # Crimson medical waist band wrapping around lower crate
    mb.box("red_band",       [0.52, 2.00, 0.52],  [15.48, 3.60, 15.48], uv_red)
    # Waterproof recessed black rubber seal between base and lid
    mb.box("gasket_seal",    [0.95, 12.20, 0.95], [15.05, 13.00, 15.05], uv_blk)
    # Molded overlapping top lid + stepped inner top deck
    mb.box("lid_shell",      [0.45, 13.00, 0.45], [15.55, 15.20, 15.55], uv_wh)
    mb.box("lid_deck",       [1.80, 15.20, 1.80], [14.20, 15.85, 14.20], uv_gr)

    # ── 2. 8 PELICAN-STYLE RUBBER CORNER SHOCK BUMPERS (8 elements) ──────
    for nm, x0, y0, z0 in [
        ("bmp_bnw", 0.0, 0.0, 0.0),    ("bmp_bne", 13.4, 0.0, 0.0),
        ("bmp_bsw", 0.0, 0.0, 13.4),   ("bmp_bse", 13.4, 0.0, 13.4),
        ("bmp_tnw", 0.0, 12.9, 0.0),   ("bmp_tne", 13.4, 12.9, 0.0),
        ("bmp_tsw", 0.0, 12.9, 13.4),  ("bmp_tse", 13.4, 12.9, 13.4),
    ]:
        mb.box(nm, [x0, y0, z0], [x0 + 2.6, y0 + 2.55, z0 + 2.6], uv_blk)

    # ── 3. VERTICAL STRUCTURAL RIBS ON SIDES (4 elements) ────────────────
    mb.box("rib_w1", [0.30, 3.60, 3.80],  [0.75, 12.00, 5.10], uv_gr)
    mb.box("rib_w2", [0.30, 3.60, 10.90], [0.75, 12.00, 12.20], uv_gr)
    mb.box("rib_e1", [15.25, 3.60, 3.80], [15.70, 12.00, 5.10], uv_gr)
    mb.box("rib_e2", [15.25, 3.60, 10.90],[15.70, 12.00, 12.20], uv_gr)

    # ── 4. REAL 3D RAISED CRIMSON MEDICAL CROSSES (zero coplanar z-fighting!) ─
    # Front (-Z) raised medallion + 3D red cross (split horizontal arms so center never overlaps)
    mb.box("med_pad_n",      [4.40, 4.40, 0.35],  [11.60, 11.20, 0.72], uv_gr)
    mb.box("cross_n_v",      [7.10, 5.15, 0.05],  [8.90, 10.45, 0.50], uv_red)
    mb.box("cross_n_hl",     [5.35, 6.90, 0.05],  [7.10, 8.70, 0.50], uv_red)
    mb.box("cross_n_hr",     [8.90, 6.90, 0.05],  [10.65, 8.70, 0.50], uv_red)
    # Back (+Z) 3D red cross
    mb.box("cross_s_v",      [7.10, 5.15, 15.25], [8.90, 10.45, 15.70], uv_red)
    mb.box("cross_s_hl",     [5.35, 6.90, 15.25], [7.10, 8.70, 15.70], uv_red)
    mb.box("cross_s_hr",     [8.90, 6.90, 15.25], [10.65, 8.70, 15.70], uv_red)
    # Top lid 3D red cross
    mb.box("cross_t_v",      [6.90, 15.75, 4.50], [9.10, 16.20, 11.50], uv_red)
    mb.box("cross_t_hl",     [4.50, 15.75, 6.90], [6.90, 16.20, 9.10], uv_red)
    mb.box("cross_t_hr",     [9.10, 15.75, 6.90], [11.50, 16.20, 9.10], uv_red)

    # ── 5. LATCHES, HINGES, BIO-MONITOR & HOLLOW TOP HANDLE (12 elements) ─
    # Dual front steel compression latches bridging lid & base
    mb.box("latch_l",        [2.75, 10.75, 0.00], [4.25, 14.55, 0.75], uv_st)
    mb.box("latch_r",        [11.75, 10.75, 0.00],[13.25, 14.55, 0.75], uv_st)
    # Rear heavy hinges
    mb.box("hinge_l",        [2.75, 11.40, 15.25],[4.45, 14.45, 15.95], uv_blk)
    mb.box("hinge_r",        [11.55, 11.40, 15.25],[13.25, 14.45, 15.95], uv_blk)
    # Side recessed ECG cold-chain display panel on West side + green status LED on front
    mb.box("ecg_panel",      [0.25, 5.60, 5.60],  [0.75, 9.80, 10.40], {"west": uv_disp, "default": uv_blk}, shade=False)
    mb.box("status_led",     [6.80, 13.65, 0.25], [9.20, 14.45, 0.60], uv_led, shade=False)
    # Side steel grab handles
    mb.box("side_hdl_e",     [15.40, 7.30, 5.60], [16.15, 8.45, 10.40], uv_rib)
    # Hollow top folding carry handle at front/back edge of top deck (clear of top cross!)
    mb.box("top_hdl_l",      [5.20, 15.80, 1.90], [6.20, 17.05, 2.90], uv_blk)
    mb.box("top_hdl_r",      [9.80, 15.80, 1.90], [10.80, 17.05, 2.90], uv_blk)
    mb.box("top_hdl_bar",    [5.10, 16.75, 1.85], [10.90, 17.55, 2.95], uv_red)

    # Wrap cleanly outside underlying 0..16 vanilla Barrel/Chest
    mb.scale_all(1.12, 1.05, 1.12, origin=(8.0, 0.0, 8.0))

    out_json = MODELS_DIR / "loot_crate_medical.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
