"""
Model #25: clan_hammer — Industrial RustCraft+ Clan Building & Maintenance Hammer (3D)
Dedicated 64x64 pixel-art texture + ~36 3D elements:
- Reinforced hardwood handle with diagonal leather grip wrap, pommel ring & brass end cap
- Steel langet straps with hazard warning collar and through-bolts
- Heavy forged cast-iron sledge head with beveled steel striking face & riveted cheek plates
- Twin forked steel nail-puller claw curving backward (+Z)
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=2501, bg=(24, 24, 28, 255))

    # (0, 0, 24, 24): Heavy forged cast-iron hammer head
    c.register("iron_head", 0, 0, 24, 24)
    c.paint_metal_plate(0, 0, 24, 24, base=(62, 66, 74), rust_amount=0.22, scratches=6, bevel=True, brushed_dir="h", rivets=True)

    # (24, 0, 20, 24): Polished steel striking face & claw tips
    c.register("steel_face", 24, 0, 20, 24)
    c.paint_blade_steel(24, 0, 20, 24, spine_side="left", base_spine=(122, 130, 142), base_edge=(222, 228, 238), rust_amount=0.06)

    # (44, 0, 20, 24): Rusted industrial cheek plates
    c.register("rust_plate", 44, 0, 20, 24)
    c.paint_metal_plate(44, 0, 20, 24, base=(134, 82, 54), rust_amount=0.52, scratches=5, bevel=True, brushed_dir="v", rivets=True)

    # (0, 24, 20, 24): Weathered hardwood shaft
    c.register("wood_shaft", 0, 24, 20, 24)
    c.paint_wood(0, 24, 20, 24, base=(128, 84, 48), grain_dir="v", plank_lines=0)
    c.bevel_rect(0, 24, 20, 24, 1.12, 0.80)

    # (20, 24, 20, 24): Worn dark leather grip wrap
    c.register("grip_wrap", 20, 24, 20, 24)
    c.paint_leather_wrap(20, 24, 20, 24, base=(92, 54, 34), band_pitch=4, diagonal=True)

    # (40, 24, 24, 16): Hazard warning stripes (clan tool marking)
    c.register("hazard", 40, 24, 24, 16)
    c.paint_hazard(40, 24, 24, 16, stripe_w=3)
    c.add_noise(40, 24, 24, 16, strength=9.0)

    # (40, 40, 24, 24): Brass bolts, collar & pommel cap
    c.register("brass", 40, 40, 24, 24)
    c.paint_metal_plate(40, 40, 24, 24, base=(196, 146, 62), rust_amount=0.05, scratches=2, bevel=True, brushed_dir="h", rivets=False)

    # (0, 48, 40, 16): Dark rubber/cloth strap bands
    c.register("cloth_wrap", 0, 48, 40, 16)
    c.paint_leather_wrap(0, 48, 40, 16, base=(56, 50, 44), band_pitch=3, diagonal=False)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "clan_hammer_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0.8], "scale": [0.92, 0.92, 0.92]},
        "thirdperson_lefthand":  {"rotation": [0, 180, 0], "translation": [0, 3.0, 0.8], "scale": [0.92, 0.92, 0.92]},
        "firstperson_righthand": {"rotation": [-12, 0, 0], "translation": [1.5, 2.6, 0.4], "scale": [0.84, 0.84, 0.84]},
        "firstperson_lefthand":  {"rotation": [-12, 180, 0], "translation": [1.5, 2.6, 0.4], "scale": [0.84, 0.84, 0.84]},
        "gui":                   {"rotation": [0, 90, -35], "translation": [0.2, -0.4, 0], "scale": [0.90, 0.90, 0.90]},
        "ground":                {"rotation": [0, 0, 45], "translation": [0, 3.0, 0], "scale": [0.62, 0.62, 0.62]},
        "fixed":                 {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.92, 0.92, 0.92]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/clan_hammer_3d", "particle": "rustcraft:item/clan_hammer_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — clan_hammer",
    )

    uv_iron = tex.region_uv("iron_head", 0.2)
    uv_steel = tex.region_uv("steel_face", 0.2)
    uv_rust = tex.region_uv("rust_plate", 0.2)
    uv_wood = tex.region_uv("wood_shaft", 0.2)
    uv_grip = tex.region_uv("grip_wrap", 0.2)
    uv_cloth = tex.region_uv("cloth_wrap", 0.2)
    uv_haz = tex.uv(40.2, 26.0, 23.6, 6.0)
    uv_brass = tex.region_uv("brass", 0.2)

    # ── 1. POMMEL & WRAPPED GRIP ─────────────────────────────────────────
    mb.box("pommel_cap",     [7.05, 0.20, 7.05], [8.95, 1.15, 8.95], uv_iron)
    mb.box("pommel_bolt",    [7.40, -0.25, 7.40], [8.60, 0.20, 8.60], uv_brass)
    mb.box("pommel_loop",    [7.72, 0.05, 8.95], [8.28, 0.85, 9.50], uv_iron)
    mb.box("grip_core",      [7.36, 1.15, 7.26], [8.64, 5.85, 8.74], uv_grip)
    for i, y0 in enumerate([1.50, 2.35, 3.20, 4.05, 4.90]):
        mb.box(
            f"grip_band_{i}",
            [7.24, y0, 7.14],
            [8.76, y0 + 0.48, 8.86],
            uv_cloth if i % 2 == 0 else uv_grip,
            rot=([8.0, y0 + 0.24, 8.0], "x", 22.5 if i % 2 == 0 else -22.5),
        )
    mb.box("grip_collar",    [7.18, 5.65, 7.08], [8.82, 6.15, 8.92], uv_iron)

    # ── 2. REINFORCED HARDWOOD SHAFT & HAZARD COLLAR ─────────────────────
    mb.box("wood_shaft",     [7.42, 6.15, 7.36], [8.58, 14.30, 8.64], uv_wood)
    mb.box("langet_front",   [7.58, 7.60, 7.18], [8.42, 11.20, 7.42], uv_iron)
    mb.box("langet_back",    [7.58, 7.60, 8.58], [8.42, 11.20, 8.82], uv_iron)
    mb.box("hazard_band",    [7.26, 8.40, 7.20], [8.74, 9.40, 8.80], uv_haz)
    mb.box("langet_bolt",    [7.20, 7.90, 7.80], [8.80, 8.30, 8.20], uv_brass)

    # ── 3. HEAVY HAMMER HEAD & STRIKING FACE (-Z) ────────────────────────
    # Central eye socket
    mb.box("head_socket",    [6.55, 11.10, 6.65], [9.45, 14.35, 9.35], uv_iron)
    mb.box("head_cheek_l",   [6.35, 11.55, 6.95], [6.60, 13.90, 9.05], uv_rust)
    mb.box("head_cheek_r",   [9.40, 11.55, 6.95], [9.65, 13.90, 9.05], uv_rust)
    mb.box("head_bolt_1",    [6.22, 12.50, 7.75], [9.78, 12.95, 8.25], uv_brass)
    mb.box("head_top_wedge", [7.15, 14.35, 7.15], [8.85, 14.95, 8.85], uv_brass)

    # Forward neck + massive beveled sledge striking head (-Z)
    mb.box("strike_neck",    [6.90, 11.55, 4.75], [9.10, 13.90, 6.70], uv_iron)
    mb.box("strike_collar",  [6.65, 11.30, 4.15], [9.35, 14.15, 4.85], uv_rust)
    mb.box("strike_block_v", [6.60, 10.95, 2.75], [9.40, 14.50, 4.20], uv_iron)
    mb.box("strike_block_h", [6.20, 11.35, 2.75], [9.80, 14.10, 4.20], uv_iron)
    # Polished hardened steel striking face plate
    mb.box("strike_face_v",  [6.75, 11.10, 2.25], [9.25, 14.35, 2.80], uv_steel)
    mb.box("strike_face_h",  [6.35, 11.50, 2.25], [9.65, 13.95, 2.80], uv_steel)
    mb.box("strike_rivet_1", [6.10, 12.50, 3.25], [9.90, 12.95, 3.70], uv_brass)

    # ── 4. FORKED NAIL-PULLER CLAW (+Z) ──────────────────────────────────
    mb.box("claw_base",      [6.85, 11.75, 9.30], [9.15, 13.75, 10.45], uv_iron)
    # Left & right curved claw prongs with REAL central V-slot gap!
    mb.box("claw_l_mid",     [6.90, 11.95, 10.25], [7.68, 13.40, 11.85], uv_steel,
           rot=([7.30, 12.70, 10.35], "x", 22.5))
    mb.box("claw_r_mid",     [8.32, 11.95, 10.25], [9.10, 13.40, 11.85], uv_steel,
           rot=([8.70, 12.70, 10.35], "x", 22.5))
    mb.box("claw_l_tip",     [7.02, 11.35, 11.45], [7.60, 12.40, 12.95], uv_steel,
           rot=([7.30, 11.90, 11.50], "x", 45.0))
    mb.box("claw_r_tip",     [8.40, 11.35, 11.45], [8.98, 12.40, 12.95], uv_steel,
           rot=([8.70, 11.90, 11.50], "x", 45.0))

    out_json = MODELS_DIR / "clan_hammer.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
