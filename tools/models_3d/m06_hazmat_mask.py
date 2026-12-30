"""
Model #6: hazmat_mask — Industrial NBC Hazmat Gas Mask & Hood (Máscara Hazmat)
Dedicated 64x64 pixel-art texture + ~46 3D elements:
- Contoured multi-layered weathered yellow hazmat hood with taped seams, sealed neck collar & rad-symbol accents
- Deep recessed panoramic tinted visor inside a thick bolted rubber gasket bezel
- Side green dosimeter LED indicator (unshaded glow)
- Sculpted rubber respirator snout with metal exhalation grille & membrane valve
- Dual angled octagonal NBC filter canisters (+22.5/-22.5 deg) with yellow hazard bands & perforated end grilles
- Side harness straps with metallic buckles running back around the hood
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=606, bg=(24, 24, 28, 255))

    # (0, 0, 28, 28): Weathered industrial hazmat yellow rubberized fabric with seams & subtle grime (no orange rust!)
    c.register("hood_yellow", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(222, 174, 34), rust_amount=0.0, scratches=3, bevel=True, brushed_dir="v", rivets=False)
    # Dark vertical/horizontal heat-welded seam line
    for y in range(2, 26):
        c.blend_px(14, y, (98, 74, 20), 0.60)
        c.blend_px(15, y, (248, 214, 86), 0.35)
    # Subtle soot/grime near bottom edge
    for y in range(21, 28):
        for x in range(0, 28):
            c.blend_px(x, y, (68, 56, 26), (y - 20) * 0.055)

    # (28, 0, 18, 28): Side ear badge with crisp black radiation trefoil icon on yellow!
    c.register("hood_rad", 28, 0, 18, 28)
    c.paint_metal_plate(28, 0, 18, 28, base=(226, 178, 36), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v", rivets=False)
    c.bevel_rect(29, 1, 16, 26, 0.72, 0.72)
    # Draw crisp stylized rad emblem centered at (37, 14)
    cx, cy = 37, 14
    black = (24, 24, 28)
    c.fill_rect(cx - 1, cy - 1, 2, 2, black)  # center dot
    # 3 bold trefoil blades
    c.fill_rect(cx - 5, cy - 6, 4, 4, black)  # top-left
    c.fill_rect(cx + 1, cy - 6, 4, 4, black)  # top-right
    c.fill_rect(cx - 2, cy + 2, 4, 4, black)  # bottom

    # (46, 0, 18, 28): Heavy matte black rubber mask/gasket/straps
    c.register("rubber_black", 46, 0, 18, 28)
    c.paint_metal_plate(46, 0, 18, 28, base=(40, 44, 50), rust_amount=0.03, scratches=4, bevel=True, brushed_dir="h", rivets=False)

    # (0, 28, 24, 18): Panoramic NBC visor glass (deep cyan-teal reflective polycarbonate)
    c.register("visor_glass", 0, 28, 24, 18)
    c.paint_glass(0, 28, 24, 18, base=(38, 138, 164), frame=True)

    # (24, 28, 20, 18): Olive/charcoal filter canister shell with yellow chemical ring
    c.register("canister_body", 24, 28, 20, 18)
    c.paint_metal_plate(24, 28, 20, 18, base=(56, 66, 54), rust_amount=0.08, scratches=3, bevel=True, brushed_dir="h", rivets=False)
    # Crisp yellow NBC chemical rating stripe across canister
    c.fill_rect(25, 35, 18, 4, (226, 178, 32))
    c.add_noise(25, 35, 18, 4, strength=8.0)

    # (44, 28, 20, 18): Perforated metallic intake grille (filter front & voice diaphragm)
    c.register("grille", 44, 28, 20, 18)
    c.paint_metal_plate(44, 28, 20, 18, base=(78, 84, 92), rust_amount=0.06, scratches=2, bevel=True)
    for gy in range(30, 44, 2):
        for gx in range(46, 62, 2):
            c.set_px(gx, gy, (18, 20, 24))
            c.blend_px(gx + 1, gy + 1, (145, 152, 162), 0.45)

    # (0, 46, 18, 18): Brushed steel clamps, buckles & filter collars
    c.register("steel", 0, 46, 18, 18)
    c.paint_metal_plate(0, 46, 18, 18, base=(128, 136, 146), rust_amount=0.10, scratches=3, bevel=True)

    # (18, 46, 16, 18): Red-orange exhalation valve cap & warning accent
    c.register("valve_red", 18, 46, 16, 18)
    c.paint_metal_plate(18, 46, 16, 18, base=(186, 54, 38), rust_amount=0.04, scratches=2, bevel=True)

    # (34, 46, 14, 18): Glowing green dosimeter LED
    c.register("led_green", 34, 46, 14, 18)
    c.fill_rect(34, 46, 14, 18, (48, 232, 92))
    c.fill_rect(37, 49, 8, 12, (168, 255, 182))

    # (48, 46, 16, 18): Ribbed black rubber hose / neck collar
    c.register("collar_rib", 48, 46, 16, 18)
    c.paint_leather_wrap(48, 46, 16, 18, base=(44, 46, 52), band_pitch=3, diagonal=False)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "hazmat_mask_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "thirdperson_lefthand":  {"rotation": [75, 135, 0], "translation": [0, 2.5, 0], "scale": [0.48, 0.48, 0.48]},
        "firstperson_righthand": {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "firstperson_lefthand":  {"rotation": [0, 135, 0], "translation": [0.5, 1.8, 0], "scale": [0.46, 0.46, 0.46]},
        "gui":                   {"rotation": [20, 205, 0], "translation": [0, 0.2, 0], "scale": [0.85, 0.85, 0.85]},
        "head":                  {"rotation": [0, 0, 0], "translation": [0, 0.6, 0], "scale": [1.62, 1.62, 1.62]},
        "ground":                {"rotation": [0, 180, 0], "translation": [0, 2.0, 0], "scale": [0.55, 0.55, 0.55]},
        "fixed":                 {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": [0.90, 0.90, 0.90]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/hazmat_mask_3d", "particle": "rustcraft:item/hazmat_mask_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — hazmat_mask",
    )

    uv_hood = tex.region_uv("hood_yellow", 0.2)
    uv_rad = tex.region_uv("hood_rad", 0.2)
    uv_rub = tex.region_uv("rubber_black", 0.2)
    uv_glass = tex.region_uv("visor_glass", 0.2)
    uv_can = tex.region_uv("canister_body", 0.2)
    uv_grille = tex.region_uv("grille", 0.2)
    uv_steel = tex.region_uv("steel", 0.2)
    uv_red = tex.region_uv("valve_red", 0.2)
    uv_led = tex.region_uv("led_green", 0.2)
    uv_rib = tex.region_uv("collar_rib", 0.2)

    # ── 1. CONTOURED YELLOW HAZMAT HOOD (9 elements) ─────────────────────
    # Main hood volume + side acoustic rad-badge pods
    mb.box("hood_core",      [3.10, 3.30, 3.40],  [12.90, 12.60, 12.80], uv_hood)
    # Stepped rounded crown & top taped seam spine
    mb.box("hood_crown",     [3.80, 12.60, 3.90], [12.20, 13.55, 12.20], uv_hood)
    mb.box("hood_seam_top",  [7.35, 13.20, 3.55], [8.65, 13.75, 12.55], uv_rub)
    # Rear hood drape & nape seam
    mb.box("hood_back_pad",  [3.70, 3.60, 12.60], [12.30, 12.10, 13.35], uv_hood)
    mb.box("hood_seam_back", [7.35, 3.50, 12.95], [8.65, 12.65, 13.55], uv_rub)
    # Sealed ribbed rubber neck collar & locking ring
    mb.box("neck_collar",    [3.65, 2.05, 3.95],  [12.35, 3.35, 12.25], uv_rib)
    mb.box("neck_ring",      [3.40, 2.95, 3.70],  [12.60, 3.55, 12.50], uv_rub)
    # Side acoustic ear badges with bold radiation trefoil emblem!
    mb.box("ear_cap_l",      [2.65, 6.20, 6.40],  [3.20, 9.80, 10.00], {"west": uv_rad, "default": uv_rub})
    mb.box("ear_cap_r",      [12.80, 6.20, 6.40], [13.35, 9.80, 10.00], {"east": uv_rad, "default": uv_rub})

    # ── 2. DEEP RECESSED PANORAMIC VISOR & GASKET BEZEL (10 elements) ────
    # Recessed tinted glass sitting inside the frame
    mb.box("visor_glass",    [4.25, 7.20, 2.55],  [11.75, 11.10, 3.35], uv_glass)
    # Thick molded rubber bezel framing the glass (4 walls = real recess depth, zero z-fighting!)
    mb.box("bezel_top",      [3.55, 11.00, 2.02], [12.45, 11.85, 3.63], uv_rub)
    mb.box("bezel_bot",      [3.75, 6.45, 2.02],  [12.25, 7.25, 3.63], uv_rub)
    mb.box("bezel_left",     [3.45, 7.25, 2.07],  [4.30, 11.00, 3.58], uv_rub)
    mb.box("bezel_right",    [11.70, 7.25, 2.07], [12.55, 11.00, 3.58], uv_rub)
    # 4 steel gasket locking clips around bezel corners
    for nm, cx, cy in [
        ("clip_tl", 3.65, 11.15), ("clip_tr", 11.65, 11.15),
        ("clip_bl", 3.82, 6.55),  ("clip_br", 11.48, 6.55),
    ]:
        mb.box(nm, [cx, cy, 1.88], [cx + 0.70, cy + 0.55, 2.40], uv_steel)
    # Forehead brow visor ridge + side glowing green dosimeter LED
    mb.box("brow_ridge",     [4.20, 11.75, 2.30], [11.80, 12.35, 3.55], uv_hood)
    mb.box("dosimeter_box",  [11.95, 9.60, 2.25], [13.05, 10.85, 3.45], uv_rub)
    mb.box("dosimeter_led",  [12.15, 9.85, 2.10], [12.85, 10.60, 2.32], uv_led, shade=False)

    # ── 3. SCULPTED RESPIRATOR SNOUT & EXHALATION VALVE (7 elements) ─────
    mb.box("snout_main",     [5.90, 3.45, 1.55],  [10.10, 6.65, 3.55], uv_rub)
    mb.box("snout_bridge",   [6.85, 6.35, 1.85],  [9.15, 7.45, 2.85], uv_rub)
    mb.box("snout_chin",     [6.35, 2.85, 2.05],  [9.65, 3.60, 3.75], uv_rub)
    # Circular-stepped voice diaphragm / exhalation grille
    mb.box("valve_ring",     [6.55, 4.10, 1.15],  [9.45, 6.20, 1.70], uv_steel)
    mb.box("valve_grille",   [6.90, 4.45, 0.98],  [9.10, 5.85, 1.25], uv_grille)
    mb.box("valve_cap_red",  [7.55, 4.85, 0.85],  [8.45, 5.45, 1.10], uv_red)
    # Lower drain port
    mb.box("chin_vent",      [7.35, 3.30, 1.35],  [8.65, 3.95, 1.80], uv_steel)

    # ── 4. DUAL ANGLED OCTAGONAL NBC FILTER CANISTERS (12 elements) ──────
    # Left canister (-X, angled outward -22.5 around Y)
    orig_l = [5.85, 4.95, 2.25]
    mb.box("filt_l_neck",    [4.95, 4.35, 1.65],  [6.10, 5.55, 2.85], uv_steel, rot=(orig_l, "y", -22.5))
    mb.box("filt_l_body_v",  [3.15, 3.65, 0.95],  [5.15, 6.25, 2.65], uv_can,   rot=(orig_l, "y", -22.5))
    mb.box("filt_l_body_h",  [2.75, 4.05, 0.95],  [5.55, 5.85, 2.65], uv_can,   rot=(orig_l, "y", -22.5))
    mb.box("filt_l_rim",     [2.95, 3.85, 0.72],  [5.35, 6.05, 1.05], uv_rub,   rot=(orig_l, "y", -22.5))
    mb.box("filt_l_grille",  [3.25, 4.15, 0.58],  [5.05, 5.75, 0.85], uv_grille,rot=(orig_l, "y", -22.5))

    # Right canister (+X, angled outward +22.5 around Y)
    orig_r = [10.15, 4.95, 2.25]
    mb.box("filt_r_neck",    [9.90, 4.35, 1.65],  [11.05, 5.55, 2.85], uv_steel, rot=(orig_r, "y", 22.5))
    mb.box("filt_r_body_v",  [10.85, 3.65, 0.95], [12.85, 6.25, 2.65], uv_can,   rot=(orig_r, "y", 22.5))
    mb.box("filt_r_body_h",  [10.45, 4.05, 0.95], [13.25, 5.85, 2.65], uv_can,   rot=(orig_r, "y", 22.5))
    mb.box("filt_r_rim",     [10.65, 3.85, 0.72], [13.05, 6.05, 1.05], uv_rub,   rot=(orig_r, "y", 22.5))
    mb.box("filt_r_grille",  [10.95, 4.15, 0.58], [12.75, 5.75, 0.85], uv_grille,rot=(orig_r, "y", 22.5))

    # ── 5. HARNESS STRAPS & BUCKLES WRAPPING SIDES (6 elements) ──────────
    mb.box("strap_side_l",   [2.92, 8.65, 3.20],  [3.22, 9.55, 12.95], uv_rub)
    mb.box("strap_side_r",   [12.78, 8.65, 3.20], [13.08, 9.55, 12.95], uv_rub)
    mb.box("strap_back",     [3.00, 8.65, 13.05], [13.00, 9.55, 13.52], uv_rub)
    mb.box("buckle_l",       [2.78, 8.52, 4.80],  [3.28, 9.68, 5.65], uv_steel)
    mb.box("buckle_r",       [12.72, 8.52, 4.80], [13.22, 9.68, 5.65], uv_steel)
    mb.box("rear_buckle",    [7.20, 8.50, 13.30], [8.80, 9.70, 13.68], uv_steel)

    out_json = MODELS_DIR / "hazmat_mask.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
