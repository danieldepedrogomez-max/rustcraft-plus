"""
Model #16: crate_chatarra — Industrial Salvaged Scrap Lobby Crate (Crate Chatarra)
Dedicated 64x64 pixel-art texture + ~42 3D elements (upgraded from a flat minecraft:block/cube!):
- Heavy rusted steel I-beam cage frame wrapping all 12 edges with bolted iron corner brackets
- Recessed corrugated scrap-sheet interior walls behind real 3D protective iron cage bars on sides
- Front armored hatch with raised 3D brass gear emblem, heavy latch bar & weathered hazard strip
- Stepped industrial top hatch with brass hand-wheel valve & bolted reinforcement straps
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1616, bg=(26, 20, 18, 255))

    # (0, 0, 28, 28): Corrugated heavily rusted scrap sheet metal interior walls
    c.register("corrugated", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(128, 76, 48), rust_amount=0.58, scratches=6, bevel=True, brushed_dir="v", rivets=False)
    for cx in range(2, 26, 4):
        c.fill_rect(cx, 1, 1, 26, (58, 34, 24))
        c.fill_rect(cx + 1, 1, 1, 26, (176, 114, 72))

    # (28, 0, 20, 28): Heavy dark riveted iron cage beams & corner plates
    c.register("iron_frame", 28, 0, 20, 28)
    c.paint_metal_plate(28, 0, 20, 28, base=(68, 72, 78), rust_amount=0.28, scratches=6, bevel=True, brushed_dir="v", rivets=True)

    # (48, 0, 16, 28): Weathered dark steel grate bars & hinges
    c.register("dark_steel", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(46, 50, 56), rust_amount=0.18, scratches=4, bevel=True, brushed_dir="v", rivets=False)

    # (0, 28, 26, 18): Warm oxidized copper-orange welded front hatch panel
    c.register("hatch_rust", 0, 28, 26, 18)
    c.paint_metal_plate(0, 28, 26, 18, base=(148, 86, 48), rust_amount=0.45, scratches=6, bevel=True, brushed_dir="h", rivets=True)

    # (26, 28, 20, 18): Burnished brass / bronze gear, hand-wheel & bolts
    c.register("brass", 26, 28, 20, 18)
    c.paint_metal_plate(26, 28, 20, 18, base=(196, 148, 62), rust_amount=0.10, scratches=3, bevel=True)

    # (46, 28, 18, 18): Worn industrial yellow/black hazard caution strip
    c.register("hazard", 46, 28, 18, 18)
    c.paint_hazard(46, 28, 18, 18, stripe_w=3)
    c.add_noise(46, 28, 18, 18, strength=12.0)

    # (0, 46, 32, 18): Diamond-plate steel lid deck
    c.register("lid_plate", 0, 46, 32, 18)
    c.paint_metal_plate(0, 46, 32, 18, base=(86, 82, 78), rust_amount=0.32, scratches=6, bevel=True, rivets=True)
    for dy in range(49, 61, 4):
        for dx in range(4, 28, 4):
            c.set_px(dx, dy, (148, 142, 136))
            c.set_px(dx + 1, dy + 1, (42, 38, 36))

    # (32, 46, 32, 18): Glowing warm amber furnace/scrap indicator LED
    c.register("amber_glow", 32, 46, 32, 18)
    c.fill_rect(32, 46, 32, 18, (238, 142, 34))
    c.fill_rect(36, 50, 24, 10, (255, 218, 112))

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "crate_chatarra_3d.png"
    tex.save(tex_path)

    display = {
        "gui":    {"rotation": [30, 225, 0], "translation": [0, -0.3, 0], "scale": [0.60, 0.60, 0.60]},
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.40, 0.40, 0.40]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/crate_chatarra_3d", "particle": "rustcraft:item/crate_chatarra_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — crate_chatarra",
    )

    uv_cor = tex.region_uv("corrugated", 0.2)
    uv_frm = tex.region_uv("iron_frame", 0.2)
    uv_dst = tex.region_uv("dark_steel", 0.2)
    uv_htc = tex.region_uv("hatch_rust", 0.2)
    uv_brs = tex.region_uv("brass", 0.2)
    uv_haz = tex.uv(46.2, 30.0, 17.6, 5.0)
    uv_lid = tex.region_uv("lid_plate", 0.2)
    uv_amb = tex.region_uv("amber_glow", 0.2)

    # ── 1. RECESSED CORRUGATED SCRAP CORE (1 element) ────────────────────
    mb.box("scrap_core",     [1.20, 0.90, 1.20],  [14.80, 14.30, 14.80],
           {"up": uv_lid, "north": uv_htc, "south": uv_htc, "default": uv_cor})

    # ── 2. 12-EDGE INDUSTRIAL STEEL CAGE FRAME (12 elements) ─────────────
    for nm, x0, z0 in [
        ("post_nw", 0.0, 0.0), ("post_ne", 13.8, 0.0),
        ("post_sw", 0.0, 13.8), ("post_se", 13.8, 13.8),
    ]:
        mb.box(nm, [x0, 0.0, z0], [x0 + 2.2, 15.2, z0 + 2.2], uv_frm)
    # 4 bottom rails
    mb.box("bot_n", [2.2, 0.0, 0.0],   [13.8, 2.0, 2.0], uv_frm)
    mb.box("bot_s", [2.2, 0.0, 14.0],  [13.8, 2.0, 16.0], uv_frm)
    mb.box("bot_w", [0.0, 0.0, 2.2],   [2.0, 2.0, 13.8], uv_frm)
    mb.box("bot_e", [14.0, 0.0, 2.2],  [16.0, 2.0, 13.8], uv_frm)
    # 4 top rails
    mb.box("top_n", [2.2, 13.2, 0.0],  [13.8, 15.2, 2.0], uv_frm)
    mb.box("top_s", [2.2, 13.2, 14.0], [13.8, 15.2, 16.0], uv_frm)
    mb.box("top_w", [0.0, 13.2, 2.2],  [2.0, 15.2, 13.8], uv_frm)
    mb.box("top_e", [14.0, 13.2, 2.2], [16.0, 15.2, 13.8], uv_frm)

    # ── 3. SIDE PROTECTIVE IRON CAGE BARS (West & East: 6 elements) ──────
    for i, zp in enumerate([4.35, 7.65, 10.95]):
        mb.box(f"bar_w_{i}", [0.40, 2.00, zp], [1.05, 13.20, zp + 0.70], uv_dst)
        mb.box(f"bar_e_{i}", [14.95, 2.00, zp],[15.60, 13.20, zp + 0.70], uv_dst)

    # ── 4. FRONT ARMORED HATCH, 3D BRASS GEAR & LOCK BAR (-Z, 11 elems) ──
    # Hazard strip along lower front rail
    mb.box("front_haz",      [2.60, 0.35, -0.15], [13.40, 1.65, 0.30], uv_haz)
    # Heavy horizontal iron lock bar across front + latches
    mb.box("front_lockbar",  [1.80, 6.95, 0.25],  [14.20, 8.25, 1.10], uv_dst)
    # Raised 3D brass industrial cog/gear emblem on center of front! (zero z-fighting)
    mb.box("gear_hub",       [6.20, 5.80, 0.05],  [9.80, 9.40, 1.15], uv_brs)
    mb.box("gear_tooth_v",   [7.25, 4.75, 0.12],  [8.75, 10.45, 0.98], uv_brs)
    mb.box("gear_tooth_hl",  [5.15, 6.85, 0.12],  [6.25, 8.35, 0.98], uv_brs)
    mb.box("gear_tooth_hr",  [9.75, 6.85, 0.12],  [10.85, 8.35, 0.98], uv_brs)
    mb.box("gear_core_glow", [7.15, 6.75, -0.08], [8.85, 8.45, 0.22], uv_amb, shade=False)
    # Rear cross-brace bars (+Z)
    mb.box("back_bar_1",     [2.60, 7.00, 14.85], [13.40, 8.40, 15.60], uv_dst,
           rot=([8.0, 7.70, 15.22], "z", 45.0))
    mb.box("back_bar_2",     [2.60, 7.00, 14.90], [13.40, 8.40, 15.55], uv_dst,
           rot=([8.0, 7.70, 15.22], "z", -45.0))
    # Front corner rivets
    mb.box("rivet_fl",       [0.70, 13.80, -0.25],[1.50, 14.60, 0.15], uv_brs)
    mb.box("rivet_fr",       [14.50, 13.80, -0.25],[15.30, 14.60, 0.15], uv_brs)

    # ── 5. TOP INDUSTRIAL HATCH & BRASS VALVE WHEEL (8 elements) ─────────
    mb.box("lid_deck",       [1.60, 14.30, 1.60], [14.40, 15.70, 14.40], uv_lid)
    mb.box("hatch_base",     [4.20, 15.70, 4.20], [11.80, 16.55, 11.80], uv_frm)
    mb.box("hatch_collar",   [5.50, 16.55, 5.50], [10.50, 17.05, 10.50], uv_dst)
    # Raised brass valve stem & cross-wheel on top hatch (split arms -> zero z-fighting)
    mb.box("wheel_stem",     [7.35, 17.05, 7.35], [8.65, 17.85, 8.65], uv_brs)
    mb.box("wheel_bar_x",    [5.60, 17.55, 7.50], [10.40, 18.10, 8.50], uv_brs)
    mb.box("wheel_bar_zn",   [7.50, 17.55, 5.60], [8.50, 18.10, 7.50], uv_brs)
    mb.box("wheel_bar_zs",   [7.50, 17.55, 8.50], [8.50, 18.10, 10.40], uv_brs)
    mb.box("wheel_hub",      [7.15, 17.70, 7.15], [8.85, 18.25, 8.85], uv_amb, shade=False)

    out_json = MODELS_DIR / "crate_chatarra.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
