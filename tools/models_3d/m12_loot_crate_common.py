"""
Model #12: loot_crate_common — Salvaged Wooden Scrap Loot Crate (Caja de Loot Común)
Dedicated 64x64 pixel-art texture + ~36 3D elements (upgraded from 1 flat cube!):
- Recessed weathered wooden plank panels on all sides inside a thick protruding timber frame (real 3D depth!)
- Diagonal wooden cross-braces on front & back faces (+45 deg)
- 8 rusted bolted steel corner brackets wrapping all 8 cube corners
- Reinforced slatted top lid with 2 rear iron hinges, 2 front metal latch clasps & stamped shipping stencil plate
- Side recessed rope/steel carry handles
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1212, bg=(26, 20, 14, 255))

    # (0, 0, 28, 28): Recessed horizontal weathered pine planks with dark seams & nail dots
    c.register("wood_panel", 0, 0, 28, 28)
    c.paint_wood(0, 0, 28, 28, base=(132, 92, 54), grain_dir="h", plank_lines=4)
    c.bevel_rect(0, 0, 28, 28, 0.78, 1.12)
    # Dark nail heads along left & right ends of planks
    for ny in (3, 10, 17, 24):
        c.draw_bolt_small(2, ny, (62, 56, 52))
        c.draw_bolt_small(24, ny, (62, 56, 52))

    # (28, 0, 20, 28): Heavier framing lumber beams (slightly darker aged oak)
    c.register("wood_frame", 28, 0, 20, 28)
    c.paint_wood(28, 0, 20, 28, base=(106, 70, 38), grain_dir="v", plank_lines=0)
    c.bevel_rect(28, 0, 20, 28, 1.18, 0.72)

    # (48, 0, 16, 28): Rusted bolted iron corner brackets & latches
    c.register("rust_iron", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(108, 72, 52), rust_amount=0.46, scratches=5, bevel=True, brushed_dir="v", rivets=True)

    # (0, 28, 28, 18): Top wooden lid slats with "SCRAP" cargo stencil mark
    c.register("wood_lid", 0, 28, 28, 18)
    c.paint_wood(0, 28, 28, 18, base=(140, 98, 58), grain_dir="h", plank_lines=3)
    c.bevel_rect(0, 28, 28, 18, 1.16, 0.74)
    # Subtle black cargo stencil markings (up-arrows + bar)
    for sx in (6, 20):
        c.fill_rect(sx, 33, 2, 7, (38, 30, 22))
        c.fill_rect(sx - 1, 34, 4, 2, (38, 30, 22))
    c.fill_rect(10, 36, 8, 2, (38, 30, 22))

    # (28, 28, 20, 18): Dark forged iron hinges, handles & padlock hasp
    c.register("dark_iron", 28, 28, 20, 18)
    c.paint_metal_plate(28, 28, 20, 18, base=(58, 62, 68), rust_amount=0.22, scratches=4, bevel=True, rivets=True)

    # (48, 28, 16, 18): Stamped brass/tan shipping manifest tag
    c.register("manifest_tag", 48, 28, 16, 18)
    c.paint_metal_plate(48, 28, 16, 18, base=(196, 178, 134), rust_amount=0.06, scratches=2, bevel=True)
    # Tiny dark printed text lines & red stamp
    for ty in (31, 34, 37):
        c.fill_rect(50, ty, 10, 1, (48, 42, 36))
    c.fill_rect(56, 40, 5, 3, (176, 48, 36))

    # (0, 46, 32, 18): Diagonal wood brace beam
    c.register("wood_brace", 0, 46, 32, 18)
    c.paint_wood(0, 46, 32, 18, base=(118, 80, 44), grain_dir="h", plank_lines=0)
    c.bevel_rect(0, 46, 32, 18, 1.15, 0.74)

    # (32, 46, 32, 18): Brass rivets & latch pins
    c.register("brass", 32, 46, 32, 18)
    c.paint_metal_plate(32, 46, 32, 18, base=(178, 138, 62), rust_amount=0.08, scratches=2, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "loot_crate_common_3d.png"
    tex.save(tex_path)

    display = {
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "gui":    {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/loot_crate_common_3d", "particle": "rustcraft:block/loot_crate_common_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — loot_crate_common",
    )

    uv_wp = tex.region_uv("wood_panel", 0.2)
    uv_wf = tex.region_uv("wood_frame", 0.2)
    uv_ri = tex.region_uv("rust_iron", 0.2)
    uv_lid = tex.region_uv("wood_lid", 0.2)
    uv_di = tex.region_uv("dark_iron", 0.2)
    uv_tag = tex.region_uv("manifest_tag", 0.2)
    uv_wb = tex.region_uv("wood_brace", 0.2)
    uv_br = tex.region_uv("brass", 0.2)

    # ── 1. RECESSED WOODEN PLANK CORE (1 element) ────────────────────────
    mb.box("plank_core",     [1.10, 0.90, 1.10],  [14.90, 14.30, 14.90],
           {"up": uv_lid, "down": uv_wp, "default": uv_wp})

    # ── 2. 12-EDGE PROTRUDING TIMBER FRAME (12 elements -> REAL DEPTH!) ──
    # 4 vertical corner posts
    for nm, x0, z0 in [
        ("post_nw", 0.0, 0.0), ("post_ne", 14.0, 0.0),
        ("post_sw", 0.0, 14.0), ("post_se", 14.0, 14.0),
    ]:
        mb.box(nm, [x0, 0.0, z0], [x0 + 2.0, 14.2, z0 + 2.0], uv_wf)
    # 4 bottom rails
    mb.box("bot_n", [2.0, 0.0, 0.0],  [14.0, 1.9, 1.9], uv_wb)
    mb.box("bot_s", [2.0, 0.0, 14.1], [14.0, 1.9, 16.0], uv_wb)
    mb.box("bot_w", [0.0, 0.0, 2.0],  [1.9, 1.9, 14.0], uv_wb)
    mb.box("bot_e", [14.1, 0.0, 2.0], [16.0, 1.9, 14.0], uv_wb)
    # 4 top collar rails (under lid)
    mb.box("top_n", [2.0, 12.6, 0.0],  [14.0, 14.2, 1.9], uv_wb)
    mb.box("top_s", [2.0, 12.6, 14.1], [14.0, 14.2, 16.0], uv_wb)
    mb.box("top_w", [0.0, 12.6, 2.0],  [1.9, 14.2, 14.0], uv_wb)
    mb.box("top_e", [14.1, 12.6, 2.0], [16.0, 14.2, 14.0], uv_wb)

    # ── 3. DIAGONAL WOODEN CROSS-BRACES ON ALL 4 SIDES (4 elements) ──────
    mb.box("brace_n", [2.6, 6.45, 0.45],  [13.4, 8.15, 1.25], uv_wb, rot=([8.0, 7.3, 0.85], "z", 45.0))
    mb.box("brace_s", [2.6, 6.45, 14.75], [13.4, 8.15, 15.55], uv_wb, rot=([8.0, 7.3, 15.15], "z", -45.0))
    mb.box("brace_w", [0.45, 6.45, 2.6],  [1.25, 8.15, 13.4], uv_wb, rot=([0.85, 7.3, 8.0], "x", 45.0))
    mb.box("brace_e", [14.75, 6.45, 2.6], [15.55, 8.15, 13.4], uv_wb, rot=([15.15, 7.3, 8.0], "x", -45.0))

    # ── 4. TOP SLATTED LID, BATTENS, HINGES & CLASPS (9 elements) ──────────
    mb.box("lid_main",       [0.35, 14.20, 0.35], [15.65, 15.65, 15.65], uv_lid)
    # 2 raised battens across lid top
    mb.box("lid_batten_l",   [2.20, 15.60, 0.15], [4.10, 16.25, 15.85], uv_wb)
    mb.box("lid_batten_r",   [11.90, 15.60, 0.15],[13.80, 16.25, 15.85], uv_wb)
    # Front iron clasp latches (-Z) + brass hasp pins
    mb.box("clasp_l",        [2.50, 11.75, -0.25],[3.80, 15.25, 0.45], uv_di)
    mb.box("clasp_r",        [12.20, 11.75, -0.25],[13.50, 15.25, 0.45], uv_di)
    mb.box("clasp_pin_l",    [2.75, 12.15, -0.45],[3.55, 12.95, -0.15], uv_br)
    mb.box("clasp_pin_r",    [12.45, 12.15, -0.45],[13.25, 12.95, -0.15], uv_br)
    # Rear heavy hinges (+Z)
    mb.box("hinge_l",        [2.40, 12.65, 15.55],[3.90, 15.35, 16.25], uv_di)
    mb.box("hinge_r",        [12.10, 12.65, 15.55],[13.60, 15.35, 16.25], uv_di)

    # ── 5. RUSTED CORNER BRACKETS, MANIFEST TAG & SIDE HANDLES (11 elems) ─
    for nm, x0, y0, z0 in [
        ("brk_bnw", -0.18, -0.02, -0.18), ("brk_bne", 13.78, -0.02, -0.18),
        ("brk_bsw", -0.18, -0.02, 13.78), ("brk_bse", 13.78, -0.02, 13.78),
        ("brk_tnw", -0.18, 13.40, -0.18), ("brk_tne", 13.78, 13.40, -0.18),
        ("brk_tsw", -0.18, 13.40, 13.78), ("brk_tse", 13.78, 13.40, 13.78),
    ]:
        mb.box(nm, [x0, y0, z0], [x0 + 2.40, y0 + 2.40, z0 + 2.40], uv_ri)

    # Shipping manifest tag nailed onto front recessed panel (clear of diagonal brace!)
    mb.box("manifest_tag",   [2.45, 8.60, 0.85],  [6.05, 11.80, 1.20], {"north": uv_tag, "default": uv_di})
    # Side recessed steel grab handles (West & East)
    mb.box("handle_w",       [-0.25, 8.60, 5.80], [0.55, 9.60, 10.20], uv_di)
    mb.box("handle_e",       [15.45, 8.60, 5.80], [16.25, 9.60, 10.20], uv_di)

    # Wrap cleanly outside underlying 0..16 vanilla Barrel/Chest so vanilla wood never pokes through
    mb.scale_all(1.18, 1.05, 1.18, origin=(8.0, 0.0, 8.0))

    out_json = MODELS_DIR / "loot_crate_common.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
