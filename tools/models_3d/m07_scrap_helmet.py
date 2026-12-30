"""
Model #7: scrap_helmet — Welded Salvaged Scrap Helmet (Casco de Chatarra)
Dedicated 64x64 pixel-art texture + ~46 3D elements:
- Multi-plate riveted steel dome with stepped crown, dorsal mohawk crest & angled nape guard
- Heavy welder's face-plate with REAL recessed horizontal eye-slit, amber tinted weld-glass & center nose bar
- Weathered hazard forehead brow plate & hinged side pivot bolts
- Angled bolted jaw guard with 3D vertical respirator grille slats
- Side ear-armor pods with side-mounted scrap headlamp (glowing warm lens) & riveted leather neck liner
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=707, bg=(24, 24, 28, 255))

    # (0, 0, 26, 28): Dark hammered scrap steel dome with dents, welds & moderate rust
    c.register("dome_steel", 0, 0, 26, 28)
    c.paint_metal_plate(0, 0, 26, 28, base=(78, 84, 92), rust_amount=0.22, scratches=8, bevel=True, brushed_dir="h", rivets=True)

    # (26, 0, 20, 28): Heavy oxidized orange-brown welded scrap patch plates
    c.register("rust_plate", 26, 0, 20, 28)
    c.paint_metal_plate(26, 0, 20, 28, base=(126, 80, 56), rust_amount=0.58, scratches=6, bevel=True, brushed_dir="v", rivets=True)
    # Weld bead line down middle
    for y in range(2, 26):
        c.set_px(35, y, (46, 36, 32))
        c.set_px(36, y, (180, 146, 108) if y % 2 == 0 else (112, 82, 58))

    # (46, 0, 18, 28): Darker gunmetal iron (visor frame, jaw guard, hinges)
    c.register("gunmetal", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(52, 56, 64), rust_amount=0.14, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (0, 28, 24, 16): Amber-gold tinted welder's visor glass (warm ominous glow reflection)
    c.register("weld_glass", 0, 28, 24, 16)
    c.paint_glass(0, 28, 24, 16, base=(198, 122, 34), frame=True)

    # (24, 28, 20, 16): Weathered yellow/black hazard brow plate
    c.register("hazard", 24, 28, 20, 16)
    c.paint_hazard(24, 28, 20, 16, stripe_w=3)
    c.add_noise(24, 28, 20, 16, strength=12.0)

    # (44, 28, 20, 16): Worn stitched brown leather neck liner & inner padding
    c.register("leather", 44, 28, 20, 16)
    c.paint_leather_wrap(44, 28, 20, 16, base=(96, 56, 34), band_pitch=4, diagonal=False)

    # (0, 44, 18, 20): Brass / copper bolts, hinges & ear discs
    c.register("brass", 0, 44, 18, 20)
    c.paint_metal_plate(0, 44, 18, 20, base=(184, 138, 60), rust_amount=0.08, scratches=3, bevel=True)

    # (18, 44, 18, 20): Perforated dark breathing vent / acoustic mesh
    c.register("vent_mesh", 18, 44, 18, 20)
    c.paint_metal_plate(18, 44, 18, 20, base=(48, 52, 58), rust_amount=0.10, scratches=2, bevel=True)
    for gy in range(46, 62, 2):
        for gx in range(20, 34, 2):
            c.set_px(gx, gy, (16, 18, 22))

    # (36, 44, 14, 20): Warm headlamp glowing lens
    c.register("lamp_glow", 36, 44, 14, 20)
    c.fill_rect(36, 44, 14, 20, (255, 228, 138))
    c.fill_rect(39, 48, 8, 12, (255, 250, 220))
    c.bevel_rect(36, 44, 14, 20, 0.72, 0.72)

    # (50, 44, 14, 20): Bright honed steel ridge / nose bar / crest highlights
    c.register("bright_steel", 50, 44, 14, 20)
    c.paint_metal_plate(50, 44, 14, 20, base=(142, 150, 162), rust_amount=0.06, scratches=4, bevel=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "scrap_helmet_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [20, 205, 0], "translation": [0, 0.2, 0], "scale": [0.85, 0.85, 0.85]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, 0.2, 0], "scale": [1.62, 1.62, 1.62]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/scrap_helmet_3d", "particle": "rustcraft:item/scrap_helmet_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — scrap_helmet",
    )

    uv_dome = tex.region_uv("dome_steel", 0.2)
    uv_rust = tex.region_uv("rust_plate", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_glass = tex.region_uv("weld_glass", 0.2)
    uv_haz = tex.uv(24.2, 30.0, 19.6, 5.0)
    uv_leath = tex.region_uv("leather", 0.2)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_vent = tex.region_uv("vent_mesh", 0.2)
    uv_lamp = tex.region_uv("lamp_glow", 0.2)
    uv_bright = tex.region_uv("bright_steel", 0.2)

    # ── 1. MULTI-PLATE RIVETED DOME & DORSAL CREST (11 elements) ─────────
    mb.box("dome_core",      [3.05, 3.90, 3.25],  [12.95, 12.65, 12.95], uv_dome)
    mb.box("dome_crown",     [3.85, 12.65, 3.85], [12.15, 13.55, 12.25], uv_dome)
    # Welded overlapping side armor patches
    mb.box("side_patch_l",   [2.75, 5.40, 4.40],  [3.12, 11.40, 11.50], uv_rust)
    mb.box("side_patch_r",   [12.88, 5.40, 4.40], [13.25, 11.40, 11.50], uv_rust)
    # Rear plate + flared angled nape guard (+22.5 around X flares bottom back toward +Z)
    mb.box("back_plate",     [3.80, 5.20, 12.85], [12.20, 11.80, 13.45], uv_rust)
    mb.box("nape_guard",     [3.60, 2.35, 12.45], [12.40, 5.30, 13.35], uv_gun,
           rot=([8.0, 5.20, 12.90], "x", -22.5))
    # Heavy welded dorsal mohawk crest with 3 notched armor fins
    mb.box("crest_spine",    [7.20, 13.40, 3.60], [8.80, 14.35, 12.40], uv_gun)
    for i, cz in enumerate([4.30, 7.10, 9.90]):
        mb.box(f"crest_fin_{i}", [7.48, 14.20, cz], [8.52, 14.95, cz + 1.90], uv_bright)
    # Padded leather neck liner collar
    mb.box("leather_collar", [3.45, 2.40, 3.65],  [12.55, 3.95, 12.55], uv_leath)

    # ── 2. WELDER'S VISOR WITH REAL RECESSED EYE-SLIT (12 elements) ──────
    # Recessed amber welding lens behind the slit (zero z-fighting!)
    mb.box("visor_lens",     [4.45, 7.65, 2.25],  [11.55, 9.45, 3.15], uv_glass)
    # Heavy 4-wall visor plate framing the recessed slit (real depth, zero z-fighting!)
    mb.box("visor_top",      [3.35, 9.45, 1.62],  [12.65, 11.35, 3.38], uv_gun)
    mb.box("visor_bot",      [3.55, 6.25, 1.62],  [12.45, 7.65, 3.38], uv_gun)
    mb.box("visor_left",     [3.39, 7.65, 1.66],  [4.45, 9.45, 3.34], uv_gun)
    mb.box("visor_right",    [11.55, 7.65, 1.66], [12.61, 9.45, 3.34], uv_gun)
    # Center vertical nasal reinforcement bar splitting the slit
    mb.box("visor_nose_bar", [7.62, 7.45, 1.50],  [8.38, 9.65, 2.35], uv_bright)
    # Angled upper blast brow shield overhanging visor
    mb.box("brow_overhang",  [3.45, 11.20, 1.25], [12.55, 12.15, 3.30], uv_rust,
           rot=([8.0, 11.50, 3.15], "x", 22.5))
    # Weathered hazard caution stripe on forehead
    mb.box("brow_hazard",    [4.40, 10.10, 1.50], [11.60, 11.05, 1.78], uv_haz)
    # 4 corner brass rivets on visor faceplate
    for nm, rx, ry in [
        ("v_riv_tl", 3.65, 10.55), ("v_riv_tr", 11.95, 10.55),
        ("v_riv_bl", 3.80, 6.55),  ("v_riv_br", 11.80, 6.55),
    ]:
        mb.box(nm, [rx, ry, 1.45], [rx + 0.42, ry + 0.42, 1.72], uv_brass)

    # ── 3. BOLTED JAW GUARD & RESPIRATOR GRILLE (7 elements) ─────────────
    mb.box("jaw_plate",      [5.00, 3.20, 1.75],  [11.00, 6.35, 3.40], uv_rust)
    mb.box("jaw_vent_bg",    [5.85, 3.70, 1.58],  [10.15, 5.75, 1.90], uv_vent)
    # 3 protruding vertical steel grille slats over mouth vent
    for i, vx in enumerate([6.45, 7.82, 9.20]):
        mb.box(f"jaw_slat_{i}", [vx, 3.65, 1.38], [vx + 0.36, 5.80, 1.70], uv_bright)
    # Chin guard bottom lip + side bolts
    mb.box("jaw_chin_lip",   [5.40, 2.65, 2.15],  [10.60, 3.30, 3.65], uv_gun)
    mb.box("jaw_bolt_l",     [4.65, 4.45, 2.20],  [5.15, 4.95, 2.70], uv_brass)
    mb.box("jaw_bolt_r",     [10.85, 4.45, 2.20], [11.35, 4.95, 2.70], uv_brass)

    # ── 4. EAR ARMOR PODS, VISOR HINGES & SIDE HEADLAMP (11 elements) ────
    # Left & right ear armor pods with brass pivot hubs
    mb.box("ear_pod_l",      [2.15, 6.20, 6.35],  [3.05, 9.80, 9.95], uv_gun)
    mb.box("ear_hub_l",      [1.85, 7.20, 7.35],  [2.25, 8.80, 8.95], uv_brass)
    mb.box("ear_hinge_l",    [2.35, 8.20, 2.65],  [3.25, 9.20, 7.45], uv_bright)

    mb.box("ear_pod_r",      [12.95, 6.20, 6.35], [13.85, 9.80, 9.95], uv_gun)
    mb.box("ear_hub_r",      [13.75, 7.20, 7.35], [14.15, 8.80, 8.95], uv_brass)
    mb.box("ear_hinge_r",    [12.75, 8.20, 2.65], [13.65, 9.20, 7.45], uv_bright)

    # Side-mounted salvaged miner headlamp on right temple (+X)
    mb.box("lamp_mount",     [12.85, 10.10, 4.80],[13.80, 11.32, 6.90], uv_gun)
    mb.box("lamp_barrel",    [13.35, 10.00, 2.95],[14.85, 11.55, 5.75], uv_rust)
    mb.box("lamp_bezel",     [13.25, 9.90, 2.55], [14.95, 11.65, 3.05], uv_brass)
    mb.box("lamp_lens",      [13.50, 10.15, 2.40],[14.70, 11.40, 2.65], uv_lamp, shade=False)
    # Rear battery pack clipped to back of dome
    mb.box("rear_battery",   [6.40, 6.50, 13.30], [9.60, 9.60, 14.35], uv_gun)

    out_json = MODELS_DIR / "scrap_helmet.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
