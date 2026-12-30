"""
Model #1: scrap_blade — Salvaged Scrap Sword (Espada de Chatarra)
Dedicated 64x64 pixel-art texture + ~37 3D elements with real bevels, serrated spine,
notched blade edge, riveted scrap plates, wrapped leather grip, and industrial guard.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas, lerp_color, shade_color


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=101, bg=(26, 26, 30, 255))

    # Layout 64x64 atlas:
    # (0,  0, 20, 44): Main blade forged steel (spine left -> bright razor edge right)
    c.register("blade_face", 0, 0, 20, 44)
    c.paint_blade_steel(0, 0, 20, 44, spine_side="left", base_spine=(72, 78, 88), base_edge=(214, 224, 236), rust_amount=0.22)
    # Fuller groove along x=6..8
    for y in range(4, 34):
        for x in (6, 7):
            c.blend_px(x, y, (28, 32, 38), 0.55)
        c.blend_px(8, y, (185, 195, 208), 0.30)

    # (20, 0, 12, 44): Blade razor edge strip (gleaming honed steel with tiny combat nicks)
    c.register("blade_edge", 20, 0, 12, 44)
    c.paint_blade_steel(20, 0, 12, 44, spine_side="left", base_spine=(148, 158, 170), base_edge=(234, 242, 250), rust_amount=0.06)

    # (32, 0, 16, 24): Dark forged spine & guard steel (heavy weathered iron)
    c.register("dark_steel", 32, 0, 16, 24)
    c.paint_metal_plate(32, 0, 16, 24, base=(74, 80, 88), rust_amount=0.24, scratches=6, bevel=True, brushed_dir="v", rivets=True)

    # (48, 0, 16, 24): Heavy rusted scrap reinforcement plate (warm rust + bolted steel)
    c.register("scrap_plate", 48, 0, 16, 24)
    c.paint_metal_plate(48, 0, 16, 24, base=(124, 92, 74), rust_amount=0.52, scratches=5, bevel=True, brushed_dir="h", rivets=True)
    # Weld seam across middle
    for x in range(49, 63):
        c.set_px(x, 11, (54, 42, 36))
        c.set_px(x, 12, (176, 132, 92) if x % 2 == 0 else (112, 78, 54))
        c.set_px(x, 13, (46, 36, 32))

    # (32, 24, 16, 20): Wrapped leather grip (warm worn brown straps)
    c.register("leather_grip", 32, 24, 16, 20)
    c.paint_leather_wrap(32, 24, 16, 20, base=(116, 66, 36), band_pitch=4, diagonal=True)

    # (48, 24, 16, 20): Darker leather wrap accents (cloth/tape secondary bands)
    c.register("leather_dark", 48, 24, 16, 20)
    c.paint_leather_wrap(48, 24, 16, 20, base=(76, 46, 28), band_pitch=3, diagonal=False)

    # (0, 44, 16, 20): Brass / copper bolts, wire & pommel nut
    c.register("brass", 0, 44, 16, 20)
    c.paint_metal_plate(0, 44, 16, 20, base=(178, 134, 62), rust_amount=0.08, scratches=3, bevel=True, brushed_dir="h", rivets=False)
    # Hex bolt detail in top half
    c.draw_rivet(4, 48, (206, 162, 82))
    c.draw_rivet(10, 48, (206, 162, 82))

    # (16, 44, 16, 20): Worn yellow/black hazard accent strip
    c.register("hazard", 16, 44, 16, 20)
    c.paint_hazard(16, 44, 16, 20, stripe_w=3)
    # Add dirt/rust wear on hazard
    c.add_noise(16, 44, 16, 20, strength=10.0)

    # (32, 44, 16, 20): Serrated spine teeth steel (dark oxidized + bright tips)
    c.register("teeth", 32, 44, 16, 20)
    c.paint_blade_steel(32, 44, 16, 20, spine_side="right", base_spine=(62, 66, 74), base_edge=(198, 206, 214), rust_amount=0.18)

    # (48, 44, 16, 20): Gunmetal dark trim / bolts / inner pommel
    c.register("gunmetal", 48, 44, 16, 20)
    c.paint_metal_plate(48, 44, 16, 20, base=(52, 56, 64), rust_amount=0.12, scratches=4, bevel=True, brushed_dir="v", rivets=False)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "scrap_blade_3d.png"
    tex.save(tex_path)

    # Preserve exact in-hand / GUI orientation from existing model, fine-tuned for new silhouette
    display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3.0, 0.8], "scale": [0.92, 0.92, 0.92]},
        "thirdperson_lefthand":  {"rotation": [0, 180, 0], "translation": [0, 3.0, 0.8], "scale": [0.92, 0.92, 0.92]},
        "firstperson_righthand": {"rotation": [-12, 0, 0], "translation": [1.5, 2.5, 0.4], "scale": [0.82, 0.82, 0.82]},
        "firstperson_lefthand":  {"rotation": [-12, 180, 0], "translation": [1.5, 2.5, 0.4], "scale": [0.82, 0.82, 0.82]},
        "gui":                   {"rotation": [0, 90, -40], "translation": [-0.3, -0.8, 0], "scale": [0.78, 0.78, 0.78]},
        "ground":                {"rotation": [0, 0, 45], "translation": [0, 3.0, 0], "scale": [0.58, 0.58, 0.58]},
        "fixed":                 {"rotation": [0, 90, 0], "translation": [0, -0.5, 0], "scale": [0.88, 0.88, 0.88]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/scrap_blade_3d", "particle": "rustcraft:item/scrap_blade_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — scrap_blade",
    )

    uv_blade = tex.region_uv("blade_face", 0.2)
    uv_edge = tex.region_uv("blade_edge", 0.2)
    uv_dark = tex.region_uv("dark_steel", 0.2)
    uv_scrap = tex.region_uv("scrap_plate", 0.2)
    uv_grip = tex.region_uv("leather_grip", 0.2)
    uv_grip_d = tex.region_uv("leather_dark", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_hazard = tex.region_uv("hazard", 0.2)
    uv_teeth = tex.region_uv("teeth", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)

    # Blade UV helper: on East (+X), north(-Z) is RIGHT -> blade_face has spine left, edge right -> matches!
    # On West (-X), north(-Z) is LEFT -> flip U so edge is still towards -Z!
    uv_blade_east = uv_blade
    uv_blade_west = [uv_blade[2], uv_blade[1], uv_blade[0], uv_blade[3]]
    uv_edge_east = uv_edge
    uv_edge_west = [uv_edge[2], uv_edge[1], uv_edge[0], uv_edge[3]]

    # ── 1. POMMEL (4 elements) ───────────────────────────────────────────
    mb.box("pommel_cap",     [7.15, -0.35, 6.95], [8.85, 0.65, 9.05], uv_dark)
    mb.box("pommel_nut",     [7.45, -0.85, 7.45], [8.55, -0.35, 8.55], uv_brass)
    mb.box("pommel_collar",  [7.25, 0.65, 7.15],  [8.75, 1.15, 8.85], uv_gun)
    mb.box("pommel_lug",     [7.70, -0.60, 9.05], [8.30, 0.35, 9.65], uv_gun)

    # ── 2. WRAPPED LEATHER GRIP (8 elements) ─────────────────────────────
    mb.box("grip_core",      [7.40, 1.15, 7.25],  [8.60, 4.75, 8.75], uv_grip)
    # Raised physical leather strap rings with slight alternating tilt for tactile 3D depth
    for i, y0 in enumerate([1.40, 2.15, 2.90, 3.65]):
        uv_band = uv_grip_d if i % 2 == 0 else uv_grip
        mb.box(
            f"grip_strap_{i}",
            [7.28, y0, 7.15],
            [8.72, y0 + 0.48, 8.85],
            uv_band,
            rot=([8.0, y0 + 0.24, 8.0], "x", 22.5 if i % 2 == 0 else -22.5),
        )
    # Upper grip ferrule + rivets
    mb.box("grip_ferrule",   [7.22, 4.45, 7.08],  [8.78, 4.90, 8.92], uv_gun)
    mb.box("grip_rivet_l",   [7.08, 4.55, 7.80],  [7.24, 4.82, 8.20], uv_brass)
    mb.box("grip_rivet_r",   [8.76, 4.55, 7.80],  [8.92, 4.82, 8.20], uv_brass)

    # Hazard strip UV cropped to aspect ratio (16x4 px) so diagonal stripes stay crisp 45 deg
    uv_hazard_strip = tex.uv(16.2, 46.0, 15.6, 4.0)

    # ── 3. INDUSTRIAL SCRAP CROSSGUARD (7 elements) ──────────────────────
    mb.box("guard_main",     [6.85, 4.90, 5.30],  [9.15, 5.85, 10.45], uv_dark)
    # Hazard accent strip inlaid along the sides of the guard
    mb.box("guard_hazard",   [6.78, 5.12, 6.10],  [9.22, 5.64, 9.65], uv_hazard_strip)
    # Angled front knuckle lip towards -Z
    mb.box("guard_lip_f",    [7.00, 4.75, 4.65],  [9.00, 5.55, 5.50], uv_scrap,
           rot=([8.0, 5.25, 5.35], "x", 22.5))
    # Rear upturned scrap lug towards +Z
    mb.box("guard_lug_b",    [7.05, 5.20, 10.25], [8.95, 6.05, 11.20], uv_scrap,
           rot=([8.0, 5.60, 10.40], "x", -22.5))
    # Heavy through-bolts on guard sides
    mb.box("guard_bolt_f",   [6.60, 5.15, 6.40],  [9.40, 5.62, 6.90], uv_brass)
    mb.box("guard_bolt_b",   [6.60, 5.15, 9.00],  [9.40, 5.62, 9.50], uv_brass)
    # Blade collar (habaki / weld flange where blade meets guard)
    mb.box("blade_collar",   [7.20, 5.85, 6.40],  [8.80, 6.65, 9.55], uv_gun)

    # ── 4. LAYERED BEVELED BLADE (11 elements) ───────────────────────────
    # Heavy forged spine (+Z side, thicker X = 1.12)
    mb.box("spine_lower",    [7.44, 6.65, 8.35],  [8.56, 17.40, 9.45], uv_dark)
    # Recessed mid blade body (X = 0.78) with custom east/west UVs
    uv_mid = {"east": uv_blade_east, "west": uv_blade_west, "default": uv_blade}
    mb.box("blade_body_lo",  [7.61, 6.65, 6.35],  [8.39, 12.60, 8.40], uv_mid)
    mb.box("blade_body_hi",  [7.61, 12.60, 6.50], [8.39, 16.95, 8.40], uv_mid)

    # Honed thin razor edge (-Z side, X = 0.36) WITH REAL BATTLE NOTCH GAP at Y=12.1..12.8
    uv_ed = {"east": uv_edge_east, "west": uv_edge_west, "default": uv_edge}
    mb.box("edge_lower",     [7.82, 6.20, 5.45],  [8.18, 12.05, 6.45], uv_ed)
    mb.box("edge_upper",     [7.82, 12.75, 5.60], [8.18, 16.45, 6.55], uv_ed)
    # Recessed dark notch cheek inside the combat nick
    mb.box("edge_notch",     [7.78, 12.00, 5.90], [8.22, 12.80, 6.55], uv_dark)

    # Clean, sharp tapered Tanto / Salvaged Sword tip (+22.5 around X leans +Y towards +Z spine)
    mb.box("tip_body_1",     [7.66, 16.90, 6.75], [8.34, 18.30, 9.25], uv_mid)
    mb.box("tip_edge_1",     [7.82, 16.40, 5.65], [8.18, 18.60, 6.90], uv_ed,
           rot=([8.0, 16.45, 5.75], "x", 22.5))
    mb.box("tip_body_2",     [7.72, 18.25, 7.60], [8.28, 19.45, 9.25], uv_mid)
    mb.box("tip_edge_2",     [7.83, 18.25, 6.65], [8.17, 20.15, 7.75], uv_ed,
           rot=([8.0, 18.30, 6.75], "x", 22.5))
    mb.box("tip_spine_cap",  [7.58, 17.35, 8.45], [8.42, 19.65, 9.40], uv_dark)
    mb.box("tip_apex",       [7.84, 19.40, 7.85], [8.16, 20.70, 9.15], uv_ed,
           rot=([8.0, 19.45, 9.10], "x", -22.5))

    # ── 5. RIVETED SCRAP REINFORCEMENT PLATES & BOLTS (6 elements) ───────
    mb.box("scrap_plate_lo", [7.34, 6.95, 7.25],  [8.66, 10.15, 8.95], uv_scrap)
    mb.box("scrap_bolt_1",   [7.20, 7.45, 7.65],  [8.80, 7.87, 8.08], uv_brass)
    mb.box("scrap_bolt_2",   [7.20, 9.25, 8.10],  [8.80, 9.67, 8.52], uv_brass)
    # Second smaller welded patch higher up the spine
    mb.box("scrap_plate_hi", [7.38, 10.95, 7.80], [8.62, 12.75, 9.52], uv_scrap)
    mb.box("scrap_bolt_3",   [7.24, 11.65, 8.40], [8.76, 12.07, 8.82], uv_brass)
    # Copper wire wrap binding the lower scrap plate around the spine
    mb.box("wire_wrap",      [7.28, 10.15, 7.15], [8.72, 10.48, 9.58], uv_brass)

    # ── 6. INDIVIDUAL SERRATED SPINE TEETH (4 angled elements) ───────────
    for i, ty in enumerate([13.25, 14.20, 15.15, 16.10]):
        mb.box(
            f"spine_tooth_{i}",
            [7.66, ty, 9.25],
            [8.34, ty + 0.62, 10.15],
            uv_teeth,
            rot=([8.0, ty + 0.30, 9.45], "x", -22.5),
        )

    out_json = MODELS_DIR / "scrap_blade.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
