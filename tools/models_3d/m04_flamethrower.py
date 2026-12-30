"""
Model #4: flamethrower — Industrial Salvaged Flamethrower (Lanzallamas)
Dedicated 64x64 pixel-art texture + ~48 3D elements:
- Octagonal chamfered pressurized fuel tank with straps, hazard band, dome cap, wheel valve & pressure gauge
- Side braided fuel hose with brass fittings connecting tank to receiver
- Heavy steel receiver with top carry-handle, angled pistol grip with hollow trigger guard & wrapped foregrip
- Caged vented heat-shroud around heat-blued inner barrel (real ventilation gaps)
- Flared scorched nozzle, lower copper igniter tube, and glowing dual-layer 3D pilot flame
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=404, bg=(24, 24, 28, 255))

    # (0, 0, 24, 24): Weathered industrial red-orange propane tank paint with scratches & rust
    c.register("tank_red", 0, 0, 24, 24)
    c.paint_metal_plate(0, 0, 24, 24, base=(178, 58, 32), rust_amount=0.22, scratches=6, bevel=True, brushed_dir="h", rivets=False)
    # Paint chip bare steel line
    for x in range(3, 21):
        if x % 3 != 0:
            c.blend_px(x, 12, (52, 22, 16), 0.55)

    # (24, 0, 20, 24): Dark scorched gunmetal receiver & barrel
    c.register("gunmetal", 24, 0, 20, 24)
    c.paint_metal_plate(24, 0, 20, 24, base=(54, 58, 66), rust_amount=0.14, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (44, 0, 20, 24): Heat-blued / scorched steel nozzle & heat shroud
    c.register("scorched", 44, 0, 20, 24)
    c.paint_metal_plate(44, 0, 20, 24, base=(78, 72, 82), rust_amount=0.18, scratches=5, bevel=True, brushed_dir="h", rivets=False)
    # Heat-tempering discoloration band (violet/amber tint on one end)
    for y in range(2, 22):
        for x in range(46, 52):
            c.blend_px(x, y, (112, 68, 128), 0.32)
        for x in range(52, 57):
            c.blend_px(x, y, (172, 118, 48), 0.28)

    # (0, 24, 20, 16): Hazard warning stripes (45 deg)
    c.register("hazard", 0, 24, 20, 16)
    c.paint_hazard(0, 24, 20, 16, stripe_w=3)
    c.add_noise(0, 24, 20, 16, strength=9.0)

    # (20, 24, 20, 16): Brass / copper valves, fittings & igniter pipe
    c.register("brass", 20, 24, 20, 16)
    c.paint_metal_plate(20, 24, 20, 16, base=(192, 134, 58), rust_amount=0.06, scratches=3, bevel=True, brushed_dir="h", rivets=False)

    # (40, 24, 24, 16): Ribbed rubber grips & braided fuel hose
    c.register("rubber", 40, 24, 24, 16)
    c.paint_leather_wrap(40, 24, 24, 16, base=(44, 46, 50), band_pitch=3, diagonal=True)

    # (0, 40, 16, 24): Pressure gauge dial face (crisp white face, red danger zone, black needle)
    c.register("gauge", 0, 40, 16, 24)
    c.fill_rect(0, 40, 16, 24, (44, 48, 54))
    c.fill_rect(2, 42, 12, 12, (232, 234, 226))
    c.bevel_rect(1, 41, 14, 14, 0.65, 1.25)
    # Red danger arc on right side of dial
    for py in range(43, 49):
        c.set_px(11, py, (215, 42, 34))
        c.set_px(12, py, (215, 42, 34))
    # Tick marks & black needle pointing into red zone
    for px in (4, 7, 10):
        c.set_px(px, 43, (35, 38, 42))
    for k in range(5):
        c.set_px(7 + k, 49 - k, (24, 24, 28))
    c.set_px(7, 49, (215, 42, 34))
    # Lower half of gauge region: red valve wheel metal
    c.paint_metal_plate(0, 55, 16, 9, base=(198, 42, 34), rust_amount=0.05, scratches=1, bevel=True)

    # (16, 40, 16, 24): Pilot flame outer orange-red glow
    c.register("flame_outer", 16, 40, 16, 24)
    for py in range(24):
        for px in range(16):
            t = py / 23.0
            r = int(255)
            g = int(165 - 80 * t)
            b = int(32 - 20 * t)
            c.set_px(16 + px, 40 + py, (r, max(0, g), max(0, b)))
    c.add_noise(16, 40, 16, 24, strength=12.0)

    # (32, 40, 16, 24): Pilot flame inner hot yellow-white core
    c.register("flame_core", 32, 40, 16, 24)
    for py in range(24):
        for px in range(16):
            c.set_px(32 + px, 40 + py, (255, 242, 130))
    c.fill_rect(35, 44, 10, 14, (255, 252, 210))

    # (48, 40, 16, 24): Rusted scrap mounting brackets
    c.register("rust_plate", 48, 40, 16, 24)
    c.paint_metal_plate(48, 40, 16, 24, base=(122, 74, 48), rust_amount=0.50, scratches=4, bevel=True, brushed_dir="v", rivets=True)

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "flamethrower_3d.png"
    tex.save(tex_path)

    display = {
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0.5], "scale": [0.88, 0.88, 0.88]},
        "thirdperson_lefthand":  {"rotation": [0, 0, 0], "translation": [0, 2.0, 0.5], "scale": [0.88, 0.88, 0.88]},
        "firstperson_righthand": {"rotation": [0, -8, 0], "translation": [1.8, 1.8, -0.5], "scale": [0.82, 0.82, 0.82]},
        "firstperson_lefthand":  {"rotation": [0, 8, 0], "translation": [1.8, 1.8, -0.5], "scale": [0.82, 0.82, 0.82]},
        "gui":                   {"rotation": [20, 130, 0], "translation": [0.2, 0.2, 0], "scale": [0.78, 0.78, 0.78]},
        "ground":                {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.60, 0.60, 0.60]},
        "fixed":                 {"rotation": [0, 90, 0], "translation": [0, 0, 0], "scale": [0.88, 0.88, 0.88]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/flamethrower_3d", "particle": "rustcraft:item/flamethrower_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — flamethrower",
    )

    uv_tank = tex.region_uv("tank_red", 0.2)
    uv_gun = tex.region_uv("gunmetal", 0.2)
    uv_scorch = tex.region_uv("scorched", 0.2)
    uv_haz = tex.uv(0.2, 26.0, 19.6, 6.0)
    uv_brass = tex.region_uv("brass", 0.2)
    uv_rub = tex.region_uv("rubber", 0.2)
    uv_dial = tex.uv(1.0, 41.0, 14.0, 14.0)
    uv_valve = tex.uv(1.0, 56.0, 14.0, 7.0)
    uv_fo = tex.region_uv("flame_outer", 0.2)
    uv_fc = tex.region_uv("flame_core", 0.2)
    uv_rust = tex.region_uv("rust_plate", 0.2)

    # ── 1. OCTAGONAL PRESSURIZED FUEL TANK (11 elements) ─────────────────
    # Overlapping tall + wide slabs create a genuine octagonal cylinder profile!
    mb.box("tank_core_v",    [6.15, 5.05, 8.20],  [9.85, 10.15, 14.35], uv_tank)
    mb.box("tank_core_h",    [5.45, 5.75, 8.20],  [10.55, 9.45, 14.35], uv_tank)
    # Domed rear end cap + front bulkhead collar
    mb.box("tank_dome_b1",   [6.05, 5.65, 14.35], [9.95, 9.55, 15.10], uv_tank)
    mb.box("tank_dome_b2",   [6.75, 6.35, 15.10], [9.25, 8.85, 15.55], uv_gun)
    mb.box("tank_collar_f",  [6.05, 5.65, 7.65],  [9.95, 9.55, 8.25], uv_gun)
    # Two heavy steel mounting straps + hazard band around tank
    mb.box("tank_strap_f",   [5.32, 5.62, 8.70],  [10.68, 9.58, 9.35], uv_gun)
    mb.box("tank_strap_b",   [5.32, 5.62, 13.15], [10.68, 9.58, 13.80], uv_gun)
    mb.box("tank_hazard",    [5.36, 5.66, 10.60], [10.64, 9.54, 11.95], uv_haz)
    # Top valve stem, red cross-wheel & side pressure gauge
    mb.box("valve_stem",     [7.55, 10.15, 9.75], [8.45, 10.95, 10.65], uv_brass)
    mb.box("valve_wheel_a",  [6.90, 10.85, 9.95], [9.10, 11.25, 10.45], uv_valve)
    mb.box("valve_wheel_b",  [7.75, 10.85, 9.10], [8.25, 11.25, 11.30], uv_valve)
    # Pressure gauge mounted on left side of top bulkhead (visible in 1st person & side!)
    mb.box("gauge_body",     [5.65, 9.55, 8.35],  [7.05, 10.95, 9.25],
           {"west": uv_dial, "east": uv_dial, "north": uv_dial, "south": uv_dial, "default": uv_brass})

    # ── 2. SIDE BRAIDED FUEL HOSE & BRASS FITTINGS (5 elements) ──────────
    mb.box("hose_fit_b",     [10.40, 7.15, 10.75], [11.35, 8.05, 11.65], uv_brass)
    mb.box("hose_run",       [10.65, 7.25, 5.55],  [11.30, 7.95, 10.85], uv_rub)
    mb.box("hose_fit_f",     [9.40, 7.15, 5.15],   [11.35, 8.05, 5.95], uv_brass)
    # Secondary underside feed pipe
    mb.box("under_pipe",     [7.65, 5.20, 4.40],   [8.35, 5.85, 8.20], uv_brass)
    mb.box("under_clamp",    [7.45, 5.05, 6.20],   [8.55, 6.00, 6.75], uv_gun)

    # ── 3. RECEIVER, CARRY HANDLE & DUAL GRIPS (12 elements) ─────────────
    mb.box("receiver_main",  [6.55, 6.00, 3.85],   [9.45, 9.15, 7.80], uv_gun)
    mb.box("receiver_cheek_l",[6.35, 6.45, 4.35],  [6.60, 8.65, 7.35], uv_rust)
    mb.box("receiver_cheek_r",[9.40, 6.45, 4.35],  [9.65, 8.65, 7.35], uv_rust)
    # Top industrial carry handle with real hollow gap
    mb.box("handle_post_f",  [7.50, 9.15, 4.35],   [8.50, 11.05, 5.05], uv_gun)
    mb.box("handle_post_b",  [7.50, 9.15, 7.00],   [8.50, 11.05, 7.70], uv_gun)
    mb.box("handle_bar",     [7.40, 10.65, 4.25],  [8.60, 11.35, 7.80], uv_rub)
    # Rear ergonomic pistol grip (-22.5 leans bottom backward toward +Z) + hollow guard
    mb.box("rear_grip",      [7.32, 2.35, 8.55],   [8.68, 5.65, 9.95], uv_rub,
           rot=([8.0, 5.50, 9.05], "x", -22.5))
    mb.box("rear_grip_cap",  [7.22, 1.95, 8.45],   [8.78, 2.40, 10.05], uv_gun,
           rot=([8.0, 5.50, 9.05], "x", -22.5))
    mb.box("trig_guard_b",   [7.58, 3.85, 6.75],   [8.42, 4.22, 9.25], uv_gun)
    mb.box("trig_guard_f",   [7.58, 3.85, 6.75],   [8.42, 6.00, 7.12], uv_gun)
    mb.box("trigger_fl",     [7.80, 4.45, 7.75],   [8.20, 5.60, 8.15], uv_brass,
           rot=([8.0, 5.45, 7.95], "x", 22.5))
    # Front wrapped foregrip
    mb.box("fore_grip",      [7.30, 2.95, 4.45],   [8.70, 6.00, 5.85], uv_rub)
    mb.box("fore_grip_cap",  [7.18, 2.60, 4.35],   [8.82, 3.00, 5.95], uv_gun)

    # ── 4. BARREL & CAGED VENTED HEAT SHROUD (11 elements) ───────────────
    mb.box("barrel_inner",   [7.22, 6.82, -0.45],  [8.78, 8.38, 4.05], uv_scorch)
    # 3 shroud rings + 4 skeleton heat-shield rails = REAL visible air gaps around barrel!
    for idx, z0 in enumerate([3.30, 1.95, 0.55]):
        mb.box(f"shroud_ring_{idx}", [6.65, 6.25, z0], [9.35, 8.95, z0 + 0.45], uv_gun)
    mb.box("shroud_rail_tl", [6.70, 8.50, 0.65],   [7.25, 8.92, 3.75], uv_scorch)
    mb.box("shroud_rail_tr", [8.75, 8.50, 0.65],   [9.30, 8.92, 3.75], uv_scorch)
    mb.box("shroud_rail_bl", [6.70, 6.28, 0.65],   [7.25, 6.70, 3.75], uv_scorch)
    mb.box("shroud_rail_br", [8.75, 6.28, 0.65],   [9.30, 6.70, 3.75], uv_scorch)
    # Top iron sight post on shroud
    mb.box("front_sight",    [7.80, 8.95, 0.65],   [8.20, 9.65, 1.05], uv_brass)

    # ── 5. SCORCHED NOZZLE, IGNITER & GLOWING PILOT FLAME (7 elements) ───
    mb.box("nozzle_collar",  [6.90, 6.50, -0.85],  [9.10, 8.70, -0.15], uv_scorch)
    # Flared nozzle muzzle lip (4 thin walls forming a real hollow barrel mouth!)
    mb.box("muzzle_top",     [6.85, 8.35, -1.55],  [9.15, 8.75, -0.80], uv_scorch)
    mb.box("muzzle_bot",     [6.85, 6.45, -1.55],  [9.15, 6.85, -0.80], uv_scorch)
    mb.box("muzzle_left",    [6.85, 6.85, -1.55],  [7.25, 8.35, -0.80], uv_scorch)
    mb.box("muzzle_right",   [8.75, 6.85, -1.55],  [9.15, 8.35, -0.80], uv_scorch)
    # Lower copper igniter pilot tube curving up beneath nozzle
    mb.box("igniter_pipe",   [7.72, 5.75, -1.85],  [8.28, 6.20, 0.70], uv_brass)
    mb.box("igniter_tip",    [7.72, 5.85, -2.05],  [8.28, 6.75, -1.60], uv_brass)
    # Glowing dual-layer 3D pilot flame (unshaded!)
    mb.box("flame_inner",    [7.68, 6.65, -2.25],  [8.32, 7.65, -1.55], uv_fc, shade=False)
    mb.box("flame_outer",    [7.48, 6.55, -2.42],  [8.52, 8.05, -1.42], uv_fo,
           rot=([8.0, 7.30, -1.92], "y", 45.0), shade=False)

    out_json = MODELS_DIR / "flamethrower.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
