"""
Model #14: loot_crate_military — Tactical NATO Military Supply Crate (Caja Militar)
Dedicated 64x64 pixel-art texture + ~42 3D elements (upgraded from 2 flat boxes!):
- Olive-drab armored tactical crate on dual skid runners with 8 gunmetal corner guards
- Molded vertical & horizontal structural ribs on sides and top lid
- Recessed front military stencil panel (yellow NATO star & ammo stripes) + dual steel draw-latches + center lock hasp
- Dual black webbing tie-down straps with brass buckles
- Real HOLLOW steel side ammo-box carry handles (left & right) + top pressure purge valve
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1414, bg=(22, 26, 20, 255))

    # (0, 0, 28, 28): Weathered military olive-drab steel/polymer crate walls
    c.register("olive_main", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(72, 86, 56), rust_amount=0.14, scratches=7, bevel=True, brushed_dir="h", rivets=True)

    # (28, 0, 20, 28): Front stencil panel (olive with crisp yellow military star & ammo bars!)
    c.register("mil_stencil", 28, 0, 20, 28)
    c.paint_metal_plate(28, 0, 20, 28, base=(64, 78, 50), rust_amount=0.10, scratches=5, bevel=True, brushed_dir="h", rivets=True)
    yel = (224, 188, 56)
    # Yellow tactical star / chevron centered at (38, 12)
    c.fill_rect(37, 7, 2, 10, yel)
    c.fill_rect(33, 11, 10, 2, yel)
    c.fill_rect(35, 9, 6, 6, yel)
    c.fill_rect(37, 11, 2, 2, (64, 78, 50))
    # Stencil text lines underneath
    c.fill_rect(31, 20, 14, 2, yel)
    c.fill_rect(33, 23, 10, 1, yel)

    # (48, 0, 16, 28): Darker olive-grey reinforced structural ribs & lid trim
    c.register("olive_dark", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(52, 62, 44), rust_amount=0.10, scratches=4, bevel=True, brushed_dir="v", rivets=False)

    # (0, 28, 22, 18): Dark matte tactical charcoal corner bumpers & rear hinges
    c.register("charcoal", 0, 28, 22, 18)
    c.paint_metal_plate(0, 28, 22, 18, base=(40, 44, 48), rust_amount=0.08, scratches=4, bevel=True, rivets=True)

    # (22, 28, 22, 18): Brushed gunmetal steel draw-latches, carry handles & lock hasp
    c.register("steel", 22, 28, 22, 18)
    c.paint_metal_plate(22, 28, 22, 18, base=(134, 142, 152), rust_amount=0.08, scratches=4, bevel=True)

    # (44, 28, 20, 18): Black ribbed nylon tie-down strap
    c.register("webbing", 44, 28, 20, 18)
    c.paint_leather_wrap(44, 28, 20, 18, base=(36, 38, 42), band_pitch=3, diagonal=False)

    # (0, 46, 20, 18): Aged brass latch pins, buckles & pressure valve knob
    c.register("brass", 0, 46, 20, 18)
    c.paint_metal_plate(0, 46, 20, 18, base=(186, 144, 62), rust_amount=0.06, scratches=2, bevel=True)

    # (20, 46, 22, 18): Top military lid deck with stencil bars
    c.register("lid_top", 20, 46, 22, 18)
    c.paint_metal_plate(20, 46, 22, 18, base=(78, 92, 60), rust_amount=0.12, scratches=5, bevel=True, brushed_dir="h", rivets=True)
    c.fill_rect(25, 53, 12, 2, (214, 178, 52))
    c.fill_rect(27, 57, 8, 1, (214, 178, 52))

    # (42, 46, 22, 18): Amber tactical ammo-grade stripe accent
    c.register("amber_tag", 42, 46, 22, 18)
    c.paint_hazard(42, 46, 22, 18, stripe_w=3)
    c.add_noise(42, 46, 22, 18, strength=10.0)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_BLOCK_DIR / "loot_crate_military_3d.png"
    tex.save(tex_path)

    display = {
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "gui":    {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:block/loot_crate_military_3d", "particle": "rustcraft:block/loot_crate_military_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — loot_crate_military",
    )

    uv_ol = tex.region_uv("olive_main", 0.2)
    uv_st = tex.region_uv("mil_stencil", 0.2)
    uv_od = tex.region_uv("olive_dark", 0.2)
    uv_ch = tex.region_uv("charcoal", 0.2)
    uv_sl = tex.region_uv("steel", 0.2)
    uv_wb = tex.region_uv("webbing", 0.2)
    uv_br = tex.region_uv("brass", 0.2)
    uv_tp = tex.region_uv("lid_top", 0.2)
    uv_hz = tex.uv(42.2, 48.0, 21.6, 5.0)

    # ── 1. TACTICAL SKID RUNNERS, ARMORED BODY & OVERLAPPING LID (6 el) ──
    mb.box("skid_l",         [1.00, 0.00, 0.50],  [3.60, 0.90, 15.50], uv_ch)
    mb.box("skid_r",         [12.40, 0.00, 0.50], [15.00, 0.90, 15.50], uv_ch)
    mb.box("crate_body",     [0.65, 0.85, 0.65],  [15.35, 12.20, 15.35],
           {"north": uv_st, "south": uv_st, "default": uv_ol})
    mb.box("lid_seal",       [0.95, 12.20, 0.95], [15.05, 12.95, 15.05], uv_ch)
    mb.box("lid_main",       [0.35, 12.95, 0.35], [15.65, 15.40, 15.65],
           {"up": uv_tp, "default": uv_ol})
    # Top parallel structural reinforcement ribs on lid
    mb.box("lid_rib_1",      [1.80, 15.40, 1.60], [3.40, 16.10, 14.40], uv_od)
    mb.box("lid_rib_2",      [12.60, 15.40, 1.60],[14.20, 16.10, 14.40], uv_od)

    # ── 2. 8 CHARCOAL ARMOR CORNER GUARDS (8 elements) ───────────────────
    for nm, x0, y0, z0 in [
        ("cg_bnw", 0.15, 0.70, 0.15),   ("cg_bne", 13.55, 0.70, 0.15),
        ("cg_bsw", 0.15, 0.70, 13.55),  ("cg_bse", 13.55, 0.70, 13.55),
        ("cg_tnw", 0.00, 12.85, 0.00),  ("cg_tne", 13.50, 12.85, 0.00),
        ("cg_tsw", 0.00, 12.85, 13.50), ("cg_tse", 13.50, 12.85, 13.50),
    ]:
        mb.box(nm, [x0, y0, z0], [x0 + 2.40, y0 + 2.65, z0 + 2.40], uv_ch)

    # ── 3. MOLDED SIDE STRUCTURAL RIBS & TIE-DOWN STRAPS (10 elements) ───
    for i, zpos in enumerate([3.50, 11.30]):
        mb.box(f"rib_w_{i}", [0.25, 2.20, zpos], [0.75, 12.00, zpos + 1.20], uv_od)
        mb.box(f"rib_e_{i}", [15.25, 2.20, zpos],[15.75, 12.00, zpos + 1.20], uv_od)
    # Dual black webbing tie-down straps wrapping over lid & front/back
    mb.box("strap_l",        [4.15, 1.20, 0.20],  [5.45, 15.75, 15.80], uv_wb)
    mb.box("strap_r",        [10.55, 1.20, 0.20], [11.85, 15.75, 15.80], uv_wb)
    # Brass strap tension buckles on front & top
    mb.box("buckle_fl",      [4.00, 6.20, -0.05], [5.60, 7.60, 0.45], uv_br)
    mb.box("buckle_fr",      [10.40, 6.20, -0.05],[12.00, 7.60, 0.45], uv_br)
    # Hazard ammo warning plate tucked on lower front
    mb.box("front_haz",      [5.70, 1.55, 0.35],  [10.30, 2.95, 0.72], uv_hz)

    # ── 4. FRONT DRAW-LATCHES, LOCK HASP, HINGES & PURGE VALVE (9 elems) ─
    mb.box("latch_l",        [2.35, 10.75, -0.10],[3.75, 14.55, 0.65], uv_sl)
    mb.box("latch_r",        [12.25, 10.75, -0.10],[13.65, 14.55, 0.65], uv_sl)
    mb.box("latch_pin_l",    [2.60, 11.15, -0.32],[3.50, 11.85, 0.00], uv_br)
    mb.box("latch_pin_r",    [12.50, 11.15, -0.32],[13.40, 11.85, 0.00], uv_br)
    # Center padlock hasp loop
    mb.box("center_hasp",    [7.20, 11.30, -0.20],[8.80, 14.15, 0.55], uv_ch)
    # Rear heavy hinges
    mb.box("hinge_l",        [2.40, 11.40, 15.35],[4.10, 14.40, 16.05], uv_ch)
    mb.box("hinge_r",        [11.90, 11.40, 15.35],[13.60, 14.40, 16.05], uv_ch)
    # Top pressure equalization purge valve
    mb.box("valve_base",     [6.80, 15.40, 2.20], [9.20, 15.85, 4.40], uv_ch)
    mb.box("valve_knob",     [7.35, 15.85, 2.75], [8.65, 16.30, 3.85], uv_br)

    # ── 5. REAL HOLLOW STEEL SIDE AMMO-BOX HANDLES (6 elements) ──────────
    # West side hollow handle
    mb.box("hdl_w_n",        [-0.55, 6.90, 5.45], [0.65, 7.65, 6.20], uv_sl)
    mb.box("hdl_w_s",        [-0.55, 6.90, 9.80], [0.65, 7.65, 10.55], uv_sl)
    mb.box("hdl_w_bar",      [-0.75, 6.80, 5.45], [-0.05, 7.75, 10.55], uv_ch)
    # East side hollow handle
    mb.box("hdl_e_n",        [15.35, 6.90, 5.45], [16.55, 7.65, 6.20], uv_sl)
    mb.box("hdl_e_s",        [15.35, 6.90, 9.80], [16.55, 7.65, 10.55], uv_sl)
    mb.box("hdl_e_bar",      [16.05, 6.80, 5.45], [16.75, 7.75, 10.55], uv_ch)

    # Wrap cleanly outside underlying 0..16 vanilla Barrel/Chest
    mb.scale_all(1.12, 1.06, 1.12, origin=(8.0, 0.0, 8.0))

    out_json = MODELS_DIR / "loot_crate_military.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
