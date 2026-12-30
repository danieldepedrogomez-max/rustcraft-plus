"""
Model #2: rust_cleaver — Salvaged Rust Cleaver / Breacher Axe
Dedicated 64x64 pixel-art texture + ~42 3D elements:
- Reinforced hardwood & steel-strapped shaft with wrapped cloth/leather grip & hazard band
- Heavy bolted socket collar with through-bolts and hex top cap
- Angled rear breacher pick/spike with collar
- Broad cleaver blade with REAL hollow hook hole, riveted cheek plates, and beveled notched razor edge
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=202, bg=(24, 24, 28, 255))

    # (0, 0, 22, 36): Heavy cleaver forged blade face (dark oxidized spine -> honed bevel)
    c.register("blade_body", 0, 0, 22, 36)
    c.paint_blade_steel(0, 0, 22, 36, spine_side="left", base_spine=(64, 68, 76), base_edge=(198, 206, 218), rust_amount=0.34)
    # Grime/blood-rust staining near lower edge
    for y in range(22, 34):
        for x in range(10, 20):
            if (x + y * 3) % 5 == 0:
                c.blend_px(x, y, (112, 38, 22), 0.55)

    # (22, 0, 12, 36): Razor edge strip (gleaming honed steel)
    c.register("blade_edge", 22, 0, 12, 36)
    c.paint_blade_steel(22, 0, 12, 36, spine_side="left", base_spine=(152, 160, 172), base_edge=(238, 244, 252), rust_amount=0.05)

    # (34, 0, 15, 24): Heavily rusted industrial scrap plate (socket cheeks & blade gusset)
    c.register("rust_plate", 34, 0, 15, 24)
    c.paint_metal_plate(34, 0, 15, 24, base=(128, 82, 58), rust_amount=0.60, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (49, 0, 15, 24): Dark cast iron / gunmetal (socket, spike collar, straps)
    c.register("cast_iron", 49, 0, 15, 24)
    c.paint_metal_plate(49, 0, 15, 24, base=(58, 62, 70), rust_amount=0.18, scratches=4, bevel=True, brushed_dir="v", rivets=True)

    # (34, 24, 15, 24): Weathered hardwood axe shaft
    c.register("wood_shaft", 34, 24, 15, 24)
    c.paint_wood(34, 24, 15, 24, base=(118, 78, 46), grain_dir="v", plank_lines=0)
    c.bevel_rect(34, 24, 15, 24, 1.12, 0.78)

    # (49, 24, 15, 24): Worn leather/rag grip wrap
    c.register("grip_wrap", 49, 24, 15, 24)
    c.paint_leather_wrap(49, 24, 15, 24, base=(96, 56, 36), band_pitch=4, diagonal=True)

    # (0, 36, 16, 28): Dark dirty cloth strap wrap (secondary bands)
    c.register("cloth_wrap", 0, 36, 16, 28)
    c.paint_leather_wrap(0, 36, 16, 28, base=(68, 58, 48), band_pitch=3, diagonal=False)

    # (16, 36, 18, 14): Hazard warning strip (45 deg stripes)
    c.register("hazard", 16, 36, 18, 14)
    c.paint_hazard(16, 36, 18, 14, stripe_w=3)
    c.add_noise(16, 36, 18, 14, strength=10.0)

    # (16, 50, 18, 14): Brass / bronze bolts & collar rings
    c.register("brass", 16, 50, 18, 14)
    c.paint_metal_plate(16, 50, 18, 14, base=(182, 138, 64), rust_amount=0.06, scratches=2, bevel=True, brushed_dir="h", rivets=False)

    # (34, 48, 30, 16): Breacher spike steel (dark base -> bright tip)
    c.register("spike_steel", 34, 48, 30, 16)
    c.paint_blade_steel(34, 48, 30, 16, spine_side="left", base_spine=(62, 66, 74), base_edge=(215, 224, 236), rust_amount=0.14)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "rust_cleaver_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 3.2, 0.8], "scale": [0.95, 0.95, 0.95]},
        "thirdperson_lefthand":  {"rotation": [0, 180, 0], "translation": [0, 3.2, 0.8], "scale": [0.95, 0.95, 0.95]},
        "firstperson_righthand": {"rotation": [-12, 0, 0], "translation": [1.5, 2.8, 0.5], "scale": [0.85, 0.85, 0.85]},
        "firstperson_lefthand":  {"rotation": [-12, 180, 0], "translation": [1.5, 2.8, 0.5], "scale": [0.85, 0.85, 0.85]},
        "gui":                   {"rotation": [0, 90, -35], "translation": [0.4, -0.6, 0], "scale": [0.85, 0.85, 0.85]},
        "ground":                {"rotation": [0, 0, 45], "translation": [0, 3.0, 0], "scale": [0.60, 0.60, 0.60]},
        "fixed":                 {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.92, 0.92, 0.92]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/rust_cleaver_3d", "particle": "rustcraft:item/rust_cleaver_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — rust_cleaver",
    )

    uv_blade = tex.region_uv("blade_body", 0.2)
    uv_blade_w = [uv_blade[2], uv_blade[1], uv_blade[0], uv_blade[3]]
    uv_edge = tex.region_uv("blade_edge", 0.2)
    uv_edge_w = [uv_edge[2], uv_edge[1], uv_edge[0], uv_edge[3]]
    uv_rust = tex.region_uv("rust_plate", 0.2)
    uv_iron = tex.region_uv("cast_iron", 0.2)
    uv_wood = tex.region_uv("wood_shaft", 0.2)
    uv_grip = tex.region_uv("grip_wrap", 0.2)
    uv_cloth = tex.region_uv("cloth_wrap", 0.2)
    uv_haz = tex.uv(16.2, 38.0, 17.6, 6.0)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_spike = tex.region_uv("spike_steel", 0.2)

    uv_b = {"east": uv_blade, "west": uv_blade_w, "default": uv_blade}
    uv_e = {"east": uv_edge, "west": uv_edge_w, "default": uv_edge}

    # ── 1. POMMEL & WRAPPED GRIP (10 elements) ───────────────────────────
    mb.box("pommel_base",    [7.05, -0.40, 7.05], [8.95, 0.70, 8.95], uv_iron)
    mb.box("pommel_bolt",    [7.40, -0.85, 7.40], [8.60, -0.40, 8.60], uv_brass)
    mb.box("pommel_ring",    [7.72, -0.50, 8.95], [8.28, 0.35, 9.55], uv_iron)
    mb.box("grip_core",      [7.36, 0.70, 7.26],  [8.64, 5.45, 8.74], uv_grip)
    for i, y0 in enumerate([1.05, 1.90, 2.75, 3.60, 4.45]):
        mb.box(
            f"grip_band_{i}",
            [7.24, y0, 7.14],
            [8.76, y0 + 0.50, 8.86],
            uv_cloth if i % 2 == 0 else uv_grip,
            rot=([8.0, y0 + 0.25, 8.0], "x", 22.5 if i % 2 == 0 else -22.5),
        )
    mb.box("grip_collar",    [7.20, 5.25, 7.10],  [8.80, 5.75, 8.90], uv_iron)

    # ── 2. REINFORCED SHAFT & STRAPS (5 elements) ────────────────────────
    mb.box("wood_shaft",     [7.42, 5.75, 7.36],  [8.58, 15.20, 8.64], uv_wood)
    # Metal langets (side reinforcement strips running down from socket)
    mb.box("shaft_strap_f",  [7.60, 7.10, 7.20],  [8.40, 10.30, 7.42], uv_iron)
    mb.box("shaft_strap_b",  [7.60, 7.10, 8.58],  [8.40, 10.30, 8.80], uv_iron)
    # Hazard band around middle of shaft
    mb.box("hazard_collar",  [7.28, 7.80, 7.22],  [8.72, 8.85, 8.78], uv_haz)
    # Brass bolt through langets
    mb.box("strap_bolt",     [7.24, 7.28, 7.80],  [8.76, 7.68, 8.20], uv_brass)

    # ── 3. HEAVY BOLTED SOCKET HEAD (6 elements) ─────────────────────────
    mb.box("socket_main",    [7.02, 10.10, 6.95], [8.98, 15.10, 9.05], uv_iron)
    mb.box("socket_cheek_l", [6.86, 10.65, 7.20], [7.06, 14.55, 8.80], uv_rust)
    mb.box("socket_cheek_r", [8.94, 10.65, 7.20], [9.14, 14.55, 8.80], uv_rust)
    mb.box("socket_bolt_1",  [6.72, 11.20, 7.75], [9.28, 11.65, 8.25], uv_brass)
    mb.box("socket_bolt_2",  [6.72, 13.55, 7.75], [9.28, 14.00, 8.25], uv_brass)
    mb.box("top_cap",        [7.16, 15.10, 7.10], [8.84, 15.95, 8.90], uv_iron)
    mb.box("top_nut",        [7.55, 15.95, 7.55], [8.45, 16.35, 8.45], uv_brass)

    # ── 4. REAR BREACHER PICK / SPIKE (+Z, 5 elements) ───────────────────
    mb.box("rear_collar",    [7.26, 11.55, 8.95], [8.74, 13.65, 9.70], uv_iron)
    mb.box("rear_lug",       [7.44, 11.85, 9.60], [8.56, 13.35, 11.05], uv_rust)
    # Downward-hooked breacher spike (+22.5 around X leans +Z slightly downward)
    mb.box("rear_spike_1",   [7.60, 12.00, 10.65], [8.40, 13.10, 12.15], uv_spike,
           rot=([8.0, 12.55, 10.75], "x", 22.5))
    mb.box("rear_spike_tip", [7.78, 11.75, 11.75], [8.22, 12.55, 13.05], uv_spike,
           rot=([8.0, 12.25, 11.80], "x", 22.5))
    mb.box("rear_rivet",     [7.20, 12.40, 10.05], [8.80, 12.80, 10.45], uv_brass)

    # ── 5. CLEAVER BLADE WITH REAL HOLLOW HOOK HOLE (15 elements) ────────
    # Thick rear blade root attached to socket (Z=5.1..7.05)
    mb.box("blade_root",     [7.42, 9.60, 5.10],  [8.58, 15.10, 7.05], uv_b)
    # Riveted heavy scrap cheek plates clamping the blade root
    mb.box("blade_clamp",    [7.22, 10.75, 4.75], [8.78, 13.85, 6.95], uv_rust)
    mb.box("blade_bolt_1",   [7.08, 11.20, 5.30], [8.92, 11.65, 5.75], uv_brass)
    mb.box("blade_bolt_2",   [7.08, 12.95, 5.30], [8.92, 13.40, 5.75], uv_brass)
    mb.box("blade_bolt_3",   [7.08, 12.08, 6.20], [8.92, 12.52, 6.65], uv_brass)

    # Mid blade body split AROUND A REAL THROUGH-HOLE at Y=13.2..14.3, Z=3.1..4.2!
    mb.box("blade_mid_lo",   [7.56, 9.10, 2.75],  [8.44, 13.20, 5.15], uv_b)
    mb.box("blade_hole_top", [7.56, 14.30, 2.85], [8.44, 15.25, 5.15], uv_b)
    mb.box("blade_hole_bck", [7.56, 13.20, 4.20], [8.44, 14.30, 5.15], uv_b)
    mb.box("blade_hole_frt", [7.56, 13.20, 2.75], [8.44, 14.30, 3.25], uv_b)

    # Heavy forged top spine rail along blade top
    mb.box("blade_spine_top",[7.40, 14.85, 2.95], [8.60, 15.55, 7.15], uv_iron)

    # Stepped beveled razor edge (-Z side, Z=1.55..2.80) with combat notch at Y=11.0..11.55
    mb.box("edge_main_lo",   [7.80, 8.70, 1.55],  [8.20, 11.00, 2.85], uv_e)
    mb.box("edge_main_hi",   [7.80, 11.55, 1.55], [8.20, 14.65, 2.85], uv_e)
    mb.box("edge_notch_in",  [7.76, 10.95, 2.05], [8.24, 11.60, 2.85], uv_iron)

    # Clean beveled lower heel & upper cleaver nose
    mb.box("blade_heel_ang", [7.78, 8.65, 2.20],  [8.22, 9.60, 3.70], uv_e,
           rot=([8.0, 9.10, 2.25], "x", -22.5))
    mb.box("blade_nose_ang", [7.78, 14.25, 1.85], [8.22, 15.35, 3.25], uv_e,
           rot=([8.0, 14.70, 2.25], "x", 22.5))

    out_json = MODELS_DIR / "rust_cleaver.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
