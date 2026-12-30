"""
Model #11 (3 variants): clan_chest_protected, clan_chest_expired, clan_chest_dragon
2-block tall (Y=0..32) Armored Clan Tool Cupboard / Vault with state-specific 64x64 textures & ~46 elements:
- Heavy armored lower vault (Y=0..16) with corner bumpers, recessed door panels, hinges, handle, side cooling louvers
- Recessed upper control tower (Y=16..27.5) with glowing state monitor screen (front & back), status lightbars,
  keypad controls & side conduit pipes
- Roof overhang with ventilation radiator unit & corner telemetry antenna with glowing state beacon (Y=27.5..32)
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_BLOCK_DIR, ModelBuilder, TextureCanvas, shade_color

VARIANTS = {
    "protected": {
        "seed": 1101,
        "tex_name": "tc_protected_3d",
        "chassis": (74, 82, 92),
        "chassis_rust": 0.14,
        "trim": (126, 134, 144),
        "accent": (184, 142, 62),  # brass
        "panel": (52, 58, 66),
        "glow_outer": (34, 214, 96),
        "glow_inner": (162, 255, 192),
        "screen_bg": (10, 34, 20),
        "screen_fg": (56, 245, 118),
        "hazard": True,
        "icon": "shield",
    },
    "expired": {
        "seed": 1102,
        "tex_name": "tc_expired_3d",
        "chassis": (98, 72, 58),
        "chassis_rust": 0.56,
        "trim": (118, 78, 56),
        "accent": (132, 82, 48),  # rusted iron
        "panel": (62, 46, 40),
        "glow_outer": (228, 38, 32),
        "glow_inner": (255, 128, 96),
        "screen_bg": (38, 10, 12),
        "screen_fg": (255, 62, 48),
        "hazard": True,
        "icon": "alert",
    },
    "dragon": {
        "seed": 1103,
        "tex_name": "tc_dragon_3d",
        "chassis": (38, 34, 48),
        "chassis_rust": 0.0,
        "trim": (208, 166, 62),  # gilded gold trim!
        "accent": (228, 184, 72),
        "panel": (26, 22, 36),
        "glow_outer": (176, 56, 242),
        "glow_inner": (236, 168, 255),
        "screen_bg": (28, 10, 42),
        "screen_fg": (214, 92, 255),
        "hazard": False,
        "icon": "dragon",
    },
}


def build_texture(vkey: str, cfg: dict) -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=cfg["seed"], bg=(20, 20, 24, 255))

    # (0, 0, 26, 26): Main vault steel/obsidian chassis with rivets & wear
    c.register("chassis", 0, 0, 26, 26)
    c.paint_metal_plate(0, 0, 26, 26, base=cfg["chassis"], rust_amount=cfg["chassis_rust"], scratches=7, bevel=True, brushed_dir="v", rivets=True)

    # (26, 0, 20, 26): Corner trim / door frame / roof cornice
    c.register("trim", 26, 0, 20, 26)
    c.paint_metal_plate(26, 0, 20, 26, base=cfg["trim"], rust_amount=cfg["chassis_rust"] * 0.5, scratches=5, bevel=True, brushed_dir="h", rivets=True)

    # (46, 0, 18, 26): Dark recessed vault door & cooling louver background
    c.register("panel", 46, 0, 18, 26)
    c.paint_metal_plate(46, 0, 18, 26, base=cfg["panel"], rust_amount=cfg["chassis_rust"] * 0.4, scratches=4, bevel=True, brushed_dir="v", rivets=True)
    # Recessed horizontal reinforcement ribs
    for ry in (6, 13, 19):
        c.fill_rect(48, ry, 14, 1, shade_color(cfg["panel"], 0.6))
        c.fill_rect(48, ry + 1, 14, 1, shade_color(cfg["panel"], 1.3))

    # (0, 26, 26, 18): Glowing state telemetry screen (shield / alert ! / dragon eye)
    c.register("screen", 0, 26, 26, 18)
    c.fill_rect(0, 26, 26, 18, cfg["screen_bg"])
    # Subtle scanlines
    for sy in range(27, 43, 2):
        c.fill_rect(1, sy, 24, 1, shade_color(cfg["screen_bg"], 1.45))
    c.bevel_rect(0, 26, 26, 18, 0.55, 1.35)
    fg = cfg["screen_fg"]
    fg_hi = cfg["glow_inner"]

    if cfg["icon"] == "shield":
        # Crisp shield emblem on left + status bars on right
        c.fill_rect(4, 29, 8, 6, fg)
        c.fill_rect(5, 35, 6, 3, fg)
        c.fill_rect(6, 38, 4, 2, fg)
        c.fill_rect(7, 40, 2, 1, fg)
        c.fill_rect(6, 31, 4, 4, fg_hi)
        # Right status bars (full green)
        for by in (30, 33, 36, 39):
            c.fill_rect(15, by, 7, 2, fg)
    elif cfg["icon"] == "alert":
        # Warning triangle / bold exclamation + empty critical bar
        c.fill_rect(6, 29, 4, 7, fg_hi)
        c.fill_rect(6, 38, 4, 3, fg_hi)
        # Flashing red bars & X
        c.fill_rect(14, 30, 8, 2, fg)
        c.fill_rect(14, 34, 5, 2, fg)
        c.fill_rect(14, 38, 3, 2, fg_hi)
    else:
        # Dragon glowing diamond eye + twin power runes
        c.fill_rect(8, 30, 10, 10, fg)
        c.fill_rect(6, 32, 14, 6, fg)
        c.fill_rect(10, 32, 6, 6, fg_hi)
        c.fill_rect(12, 31, 2, 8, (28, 10, 42))  # vertical dragon pupil slit!
        # Side rune dots
        for ry in (30, 34, 38):
            c.fill_rect(3, ry, 2, 2, fg_hi)
            c.fill_rect(21, ry, 2, 2, fg_hi)

    # (26, 26, 18, 18): Glowing state LED / beacon / lightbar
    c.register("glow", 26, 26, 18, 18)
    c.fill_rect(26, 26, 18, 18, cfg["glow_outer"])
    c.fill_rect(29, 29, 12, 12, cfg["glow_inner"])
    c.bevel_rect(26, 26, 18, 18, 0.78, 0.78)

    # (44, 26, 20, 18): Hazard stripe (for protected/expired) OR ornate gold-amethyst band (for dragon)
    c.register("base_band", 44, 26, 20, 18)
    if cfg["hazard"]:
        c.paint_hazard(44, 26, 20, 18, stripe_w=3)
        c.add_noise(44, 26, 20, 18, strength=10.0)
    else:
        c.paint_metal_plate(44, 26, 20, 18, base=(208, 166, 62), rust_amount=0.0, scratches=2, bevel=True)
        for gx in range(46, 62, 4):
            c.fill_rect(gx, 32, 2, 6, (164, 52, 232))

    # (0, 44, 20, 20): Accent metal (brass / rusted iron / gold)
    c.register("accent", 0, 44, 20, 20)
    c.paint_metal_plate(0, 44, 20, 20, base=cfg["accent"], rust_amount=0.08 if vkey != "expired" else 0.45, scratches=3, bevel=True)

    # (20, 44, 22, 20): Vent grille / radiator louvers
    c.register("grille", 20, 44, 22, 20)
    c.paint_metal_plate(20, 44, 22, 20, base=cfg["panel"], rust_amount=0.08, scratches=2, bevel=True)
    for gy in range(46, 62, 3):
        c.fill_rect(22, gy, 18, 1, (14, 16, 20))
        c.fill_rect(22, gy + 1, 18, 1, shade_color(cfg["trim"], 0.85))

    # (42, 44, 22, 20): Control keypad console buttons
    c.register("keypad", 42, 44, 22, 20)
    c.paint_metal_plate(42, 44, 22, 20, base=cfg["panel"], rust_amount=0.04, scratches=1, bevel=True)
    for ky in range(47, 60, 4):
        for kx in range(45, 60, 4):
            c.fill_rect(kx, ky, 2, 2, (186, 192, 202))
    c.fill_rect(57, 55, 3, 3, cfg["glow_outer"])

    return c


def build_variant(vkey: str, cfg: dict) -> None:
    tex = build_texture(vkey, cfg)
    tex_path = TEX_BLOCK_DIR / f"{cfg['tex_name']}.png"
    tex.save(tex_path)

    display = {
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "gui":    {"rotation": [25, 225, 0], "translation": [0, -3.5, 0], "scale": [0.44, 0.44, 0.44]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 1.0, 0], "scale": [0.35, 0.35, 0.35]},
    }

    tex_ref = f"rustcraft:block/{cfg['tex_name']}"
    mb = ModelBuilder(
        textures={"0": tex_ref, "particle": tex_ref},
        display=display,
        credit=f"RustCraft+ HD 3D Model — clan_chest_{vkey}",
    )

    uv_ch = tex.region_uv("chassis", 0.2)
    uv_tr = tex.region_uv("trim", 0.2)
    uv_pn = tex.region_uv("panel", 0.2)
    uv_scr = tex.region_uv("screen", 0.2)
    uv_glow = tex.region_uv("glow", 0.2)
    uv_band = tex.uv(44.2, 28.0, 19.6, 5.0)
    uv_acc = tex.region_uv("accent", 0.2)
    uv_gr = tex.region_uv("grille", 0.2)
    uv_kp = tex.region_uv("keypad", 0.2)

    # ── 1. LOWER ARMORED VAULT BASE (Y=0..16, WRAPS OUTSIDE [0..16] BARREL! Zero z-fighting!) ─
    # Core wraps completely outside the 0..16 vanilla BARREL (-0.25..16.25) so wood never pokes through!
    mb.box("base_core",      [-0.25, -0.02, -0.25], [16.25, 16.05, 16.25], uv_ch)
    # Bottom plinth & upper collar cleanly split from corner pillars (zero coplanar Y overlap!)
    mb.box("base_plinth",    [-0.48, -0.04, -0.48], [16.48, 1.45, 16.48], uv_tr)
    mb.box("base_collar",    [-0.48, 14.70, -0.48], [16.48, 16.15, 16.48], uv_tr)
    # 4 corner vertical bumpers strictly Y=1.45..14.70 (zero overlap with plinth/collar!)
    for nm, cx, cz in [
        ("bp_nw", -0.48, -0.48), ("bp_ne", 14.78, -0.48),
        ("bp_sw", -0.48, 14.78), ("bp_se", 14.78, 14.78),
    ]:
        mb.box(nm, [cx, 1.45, cz], [cx + 1.70, 14.70, cz + 1.70], uv_tr)

    # Hazard / gold decorative strip sitting proud on front & back (-0.44 / 16.44)
    mb.box("base_band_n",    [1.30, 1.50, -0.44],  [14.70, 2.85, -0.20], uv_band)
    mb.box("base_band_s",    [1.30, 1.50, 16.20],  [14.70, 2.85, 16.44], uv_band)

    # Front (-Z) & Back (+Z) armored vault doors sitting cleanly proud of base_core!
    mb.box("vault_door_n",   [1.80, 3.15, -0.58],  [14.20, 14.15, -0.22], uv_pn)
    mb.box("hinge_n1",       [1.35, 11.40, -0.82], [2.25, 13.10, -0.48], uv_acc)
    mb.box("hinge_n2",       [1.35, 4.40, -0.82],  [2.25, 6.10, -0.48], uv_acc)
    mb.box("handle_n",       [11.90, 7.60, -0.96], [12.90, 10.20, -0.52], uv_acc)

    mb.box("vault_door_s",   [1.80, 3.15, 16.22],  [14.20, 14.15, 16.58], uv_pn)
    mb.box("hinge_s1",       [13.75, 11.40, 16.48],[14.65, 13.10, 16.82], uv_acc)
    mb.box("hinge_s2",       [13.75, 4.40, 16.48], [14.65, 6.10, 16.82], uv_acc)
    mb.box("handle_s",       [3.10, 7.60, 16.52],  [4.10, 10.20, 16.96], uv_acc)

    # Side cooling louver panels (West & East) sitting cleanly proud of base_core!
    mb.box("side_vent_w",    [-0.58, 4.00, 2.40],  [-0.22, 12.80, 13.60], uv_gr)
    mb.box("side_vent_e",    [16.22, 4.00, 2.40],  [16.58, 12.80, 13.60], uv_gr)

    # ── 2. UPPER CONTROL TOWER & GLOWING MONITORS (Y=16.15..27.65, zero z-fighting) ─
    mb.box("upper_core",     [1.45, 16.15, 1.85],  [14.55, 26.20, 14.15], uv_ch)
    # 4 upper corner armor ribs proud of upper_core and strictly Y=16.15..26.20
    for nm, cx, cz in [
        ("up_nw", 1.05, 1.45), ("up_ne", 13.75, 1.45),
        ("up_sw", 1.05, 13.35), ("up_se", 13.75, 13.35),
    ]:
        mb.box(nm, [cx, 16.15, cz], [cx + 1.20, 26.20, cz + 1.20], uv_tr)

    # Front (-Z) recessed telemetry monitor + bezel + keypad
    mb.box("scr_frame_n",    [2.75, 19.65, 1.35],  [13.25, 25.35, 1.90], uv_pn)
    mb.box("scr_glow_n",     [3.45, 20.30, 1.22],  [12.55, 24.70, 1.45], {"north": uv_scr, "default": uv_pn}, shade=False)
    mb.box("console_n",      [3.10, 16.65, 1.20],  [12.90, 19.25, 1.90], {"north": uv_kp, "default": uv_pn})

    # Back (+Z) recessed telemetry monitor + bezel + keypad (visible from both sides!)
    mb.box("scr_frame_s",    [2.75, 19.65, 14.10], [13.25, 25.35, 14.65], uv_pn)
    mb.box("scr_glow_s",     [3.45, 20.30, 14.55], [12.55, 24.70, 14.78], {"south": uv_scr, "default": uv_pn}, shade=False)
    mb.box("console_s",      [3.10, 16.65, 14.10], [12.90, 19.25, 14.80], {"south": uv_kp, "default": uv_pn})

    # Vertical glowing state lightbars on East & West upper walls
    mb.box("lightbar_w",     [1.10, 17.80, 7.10],  [1.50, 24.60, 8.90], uv_glow, shade=False)
    mb.box("lightbar_e",     [14.50, 17.80, 7.10], [14.90, 24.60, 8.90], uv_glow, shade=False)
    # Power conduit pipes bridging base collar -> upper tower on both sides
    mb.box("conduit_w1",     [0.50, 16.15, 3.80],  [1.48, 23.60, 4.90], uv_acc)
    mb.box("conduit_w2",     [0.50, 16.15, 11.10], [1.48, 23.60, 12.20], uv_acc)
    mb.box("conduit_e1",     [14.52, 16.15, 3.80], [15.50, 23.60, 4.90], uv_acc)
    mb.box("conduit_e2",     [14.52, 16.15, 11.10],[15.50, 23.60, 12.20], uv_acc)

    # ── 3. ROOF OVERHANG, RADIATOR & BEACON ANTENNA (Y=26.2..32.0, 9 el) ─
    mb.box("roof_slab",      [0.80, 26.20, 1.20],  [15.20, 27.65, 14.80], uv_tr)
    mb.box("roof_cap",       [1.60, 27.65, 2.00],  [14.40, 28.35, 14.00], uv_ch)
    # Top cooling radiator box with louvers
    mb.box("radiator_box",   [3.20, 28.35, 3.60],  [10.40, 29.75, 12.20], uv_gr)
    mb.box("radiator_rib_1", [3.00, 29.75, 5.20],  [10.60, 30.15, 6.20], uv_tr)
    mb.box("radiator_rib_2", [3.00, 29.75, 9.60],  [10.60, 30.15, 10.60], uv_tr)
    # Corner telemetry antenna mast + brass insulator + glowing state beacon!
    mb.box("ant_pedestal",   [11.60, 28.35, 10.60],[13.80, 29.25, 12.80], uv_tr)
    mb.box("ant_mast",       [12.30, 29.25, 11.30],[13.10, 30.75, 12.10], uv_acc)
    mb.box("ant_beacon",     [11.90, 30.75, 10.90],[13.50, 31.80, 12.50], uv_glow, shade=False)
    mb.box("ant_cap_top",    [12.15, 31.80, 11.15],[13.25, 32.00, 12.25], uv_tr)

    out_json = MODELS_DIR / f"clan_chest_{vkey}.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


def build_all() -> None:
    for vkey, cfg in VARIANTS.items():
        build_variant(vkey, cfg)


if __name__ == "__main__":
    build_all()
