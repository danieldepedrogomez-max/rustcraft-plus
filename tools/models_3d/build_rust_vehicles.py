"""
PipirodMC / RustCraft+ Custom 3D Rust Vehicle Fleet Generator.
Generates 6 custom 3D Minecraft models + 128x128 procedural weathered Rust pixel-art textures:
  1. scrap_buggy      (Buggy de Chatarra - 2-seat wasteland dune buggy)
  2. wasteland_moto   (Moto del Yermo - 1-seat aggressive scrap dirtbike)
  3. armored_pickup   (Pickup Blindada - 2-seat armored raid truck with spiked ram & cargo bed)
  4. convoy_truck     (Camion Convoy 4x4 - 4-seat heavy military/scrap clan APC)
  5. scrap_minicopter (Minicoptero de Chatarra - 2-seat iconic Rust tubular minicopter)
  6. rust_rotor       (Helice de Chatarra - custom 2-blade spinning rotor for the minicopter)

Orientation convention for MTVehicles ArmorStand head slot:
  - head.rotation = [0, -90, 0] -> model -X is FRONT, +X is REAR, +Y is UP, Z=8 is CENTER.
  - Ground contact at model Y = 0.0 -> head.translation.y = 8.0 * scale - 44.0.
  - All coordinates strictly within Minecraft [-16, 32] bounds and angles in {-45, -22.5, 0, 22.5, 45}.
"""
from __future__ import annotations

import json
import math
import sys
from pathlib import Path
from typing import Dict, List, Optional, Sequence, Tuple

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import (
    ModelBuilder,
    RP_ROOT,
    TEX_ITEM_DIR,
    TextureCanvas,
    _clamp8,
    lerp_color,
    shade_color,
)

VEHICLE_MODELS_DIR = RP_ROOT / "models" / "vehicle"
PREVIEWS_DIR = Path(__file__).resolve().parent / "previews" / "vehicles"


def make_vehicle_display(scale: float, trans_x: float = 0.0, trans_z: float = 0.0,
                         gui_scale: float = 0.42, gui_rot: Sequence[float] = (28, 130, 0),
                         rot_y: float = -90.0, trans_y_override: Optional[float] = None) -> Dict[str, dict]:
    """Compute exact ArmorStand head display transform so minY=0 sits flush on the ground."""
    ty = round(8.0 * scale - 44.0, 2) if trans_y_override is None else trans_y_override
    return {
        "head": {
            "rotation": [0, rot_y, 0],
            "translation": [round(trans_x, 2), ty, round(trans_z, 2)],
            "scale": [scale, scale, scale],
        },
        "gui": {
            "rotation": list(gui_rot),
            "translation": [0, -0.5, 0],
            "scale": [gui_scale, gui_scale, gui_scale],
        },
        "ground": {
            "translation": [0, 3, 0],
            "scale": [0.35, 0.35, 0.35],
        },
        "fixed": {
            "rotation": [0, 90, 0],
            "translation": [0, 0, 0],
            "scale": [0.5, 0.5, 0.5],
        },
        "thirdperson_righthand": {
            "rotation": [65, 45, 0],
            "translation": [0, 2, 0],
            "scale": [0.3, 0.3, 0.3],
        },
        "firstperson_righthand": {
            "rotation": [0, 120, 0],
            "translation": [0, 2, 0],
            "scale": [0.3, 0.3, 0.3],
        },
    }


def paint_rust_vehicle_atlas(
    seed: int,
    primary_body: Tuple[int, int, int],
    secondary_body: Tuple[int, int, int],
    accent_color: Tuple[int, int, int],
    rust_level: float = 0.28,
) -> TextureCanvas:
    """
    Create a rich 128x128 pixel-art texture atlas with standardized named material regions:
      - body       (0, 0, 48, 48)    : Primary painted/rusted armor plating with rivets & scratches
      - body2      (48, 0, 40, 48)   : Secondary welded scrap steel panels
      - dark_steel (88, 0, 40, 48)   : Dark gunmetal chassis / roll cage / frame bars
      - tire_tread (0, 48, 32, 32)   : Chunky off-road black rubber tire tread
      - rim        (32, 48, 32, 32)  : Tire sidewall + rusted steel wheel rim + lug nuts
      - leather    (64, 48, 32, 32)  : Worn stitched brown/dark leather seats
      - hazard     (96, 48, 32, 32)  : Weathered yellow/black hazard warning stripes
      - fuel_red   (0, 80, 32, 32)   : Weathered crimson red fuel tank / jerrycan
      - exhaust    (32, 80, 32, 32)  : Scorched copper/rust exhaust pipe & engine metal
      - glass      (64, 80, 32, 24)  : Armored tinted windshield glass with specular & grime
      - grille     (64, 104, 32, 24) : Dark slatted radiator / mesh armor grille
      - wood_crate (96, 80, 32, 24)  : Weathered military cargo crate wood planks
      - headlight  (96, 104, 16, 24) : Warm glowing amber/white headlight lens
      - taillight  (112, 104, 16, 24): Deep glowing crimson taillight lens
      - accent     (0, 112, 64, 16)  : Accent paint stripe / military trim
    """
    c = TextureCanvas(128, 128, seed=seed, bg=(26, 26, 30, 255))

    # 1. Primary body plating (48x48) with welded seam lines & subtle authentic rust
    c.register("body", 0, 0, 48, 48)
    c.paint_metal_plate(0, 0, 48, 48, base=primary_body, rust_amount=rust_level * 0.22, scratches=8, bevel=True, rivets=True)
    # Welded cross seam
    for i in range(2, 46):
        c.blend_px(i, 24, (20, 18, 18), 0.55)
        c.blend_px(i, 25, shade_color(primary_body, 1.25), 0.40)
        c.blend_px(24, i, (20, 18, 18), 0.55)
    for rx, ry in [(6, 21), (18, 21), (30, 21), (42, 21), (6, 27), (18, 27), (30, 27), (42, 27)]:
        c.draw_bolt_small(rx, ry, shade_color(primary_body, 1.35))

    # 2. Secondary welded scrap steel (40x48) - slightly more weathered for contrast
    c.register("body2", 48, 0, 40, 48)
    c.paint_metal_plate(48, 0, 40, 48, base=secondary_body, rust_amount=rust_level * 0.35, scratches=7, bevel=True, brushed_dir="v", rivets=True)
    for rx in range(52, 85, 8):
        c.draw_bolt_small(rx, 4, (175, 178, 182))
        c.draw_bolt_small(rx, 42, (175, 178, 182))

    # 3. Dark structural gunmetal steel / roll-cage / chassis (40x48) - crisp dark matte charcoal!
    c.register("dark_steel", 88, 0, 40, 48)
    c.paint_metal_plate(88, 0, 40, 48, base=(42, 46, 52), rust_amount=0.015, scratches=5, bevel=True)

    # 4. Off-road tire tread (32x32)
    c.register("tire_tread", 0, 48, 32, 32)
    c.fill_rect(0, 48, 32, 32, (24, 24, 27))
    for py in range(32):
        rib = (py % 4) in (0, 1)
        for px in range(32):
            notch = ((px + (py // 4) * 3) % 6) < 4
            val = 36 if (rib and notch) else 19
            mud = (72, 54, 38) if (c.rng.random() < 0.09 and not rib) else None
            if mud:
                c.set_px(px, 48 + py, mud)
            else:
                n = int(c.rng.normal(0, 3))
                c.set_px(px, 48 + py, (_clamp8(val + n), _clamp8(val + n), _clamp8(val + 2 + n)))

    # 5. Wheel sidewall + rusty steel rim + hubcap (32x32)
    c.register("rim", 32, 48, 32, 32)
    cx, cy = 48.0, 64.0
    for py in range(32):
        for px in range(32):
            dx, dy = (32 + px) - cx + 0.5, (48 + py) - cy + 0.5
            r = math.hypot(dx, dy)
            n = float(c.rng.normal(0, 4))
            if r > 13.5:
                col = (24, 24, 28)
            elif r > 10.2:
                # Rubber sidewall with subtle mud ring
                col = (34, 34, 39) if r > 11.5 else (44, 42, 42)
            elif r > 8.6:
                # Outer rusty steel rim lip
                col = (128, 86, 62) if (dx + dy) < 0 else (84, 56, 42)
            elif r > 3.6:
                # Steel rim spokes / dish
                ang = math.atan2(dy, dx)
                spoke = (math.cos(ang * 5.0) > 0.25)
                col = (102, 104, 110) if spoke else (46, 48, 52)
            else:
                # Center hubcap
                col = (142, 92, 52) if r > 2.0 else (165, 168, 172)
            c.set_px(32 + px, 48 + py, (_clamp8(col[0] + n), _clamp8(col[1] + n), _clamp8(col[2] + n)))
    for bx, by in [(48, 59), (53, 64), (48, 69), (43, 64)]:
        c.draw_bolt_small(bx, by, (185, 188, 192))

    # 6. Worn stitched leather seats (32x32)
    c.register("leather", 64, 48, 32, 32)
    c.paint_metal_plate(64, 48, 32, 32, base=(92, 56, 36), rust_amount=0.05, scratches=5, bevel=True)
    for y_rib in range(53, 78, 6):
        for px in range(66, 94):
            c.blend_px(px, y_rib, (42, 22, 12), 0.72)
            c.blend_px(px, y_rib + 1, (132, 88, 58), 0.35)

    # 7. Hazard stripes (32x32)
    c.register("hazard", 96, 48, 32, 32)
    c.paint_hazard(96, 48, 32, 32, stripe_w=4)
    # Grime over hazard
    c.add_noise(96, 48, 32, 32, strength=10.0)

    # 8. Red weathered fuel tank / jerrycan (32x32)
    c.register("fuel_red", 0, 80, 32, 32)
    c.paint_metal_plate(0, 80, 32, 32, base=(168, 36, 30), rust_amount=0.18, scratches=5, bevel=True)
    # X embossing on jerrycan
    for i in range(6, 26):
        c.blend_px(i, 80 + i, (90, 18, 15), 0.65)
        c.blend_px(31 - i, 80 + i, (90, 18, 15), 0.65)

    # 9. Scorched exhaust / engine metal (32x32)
    c.register("exhaust", 32, 80, 32, 32)
    c.paint_metal_plate(32, 80, 32, 32, base=(128, 108, 92), rust_amount=0.07, scratches=6, bevel=True, brushed_dir="v")
    for py in range(80, 112, 3):
        for px in range(34, 62):
            c.blend_px(px, py, (36, 26, 22), 0.45)

    # 10. Armored framed see-through glass (32x24) - alpha=0 center so ArmorStand cutout renders crystal clear in 1st person!
    c.register("glass", 64, 80, 32, 24)
    c.fill_rect(64, 80, 32, 24, (0, 0, 0, 0))
    # Crisp 2px dark steel window gasket border
    for px in range(64, 96):
        c.set_px(px, 80, (36, 40, 46, 255))
        c.set_px(px, 81, (54, 60, 68, 255))
        c.set_px(px, 102, (54, 60, 68, 255))
        c.set_px(px, 103, (30, 34, 40, 255))
    for py in range(80, 104):
        c.set_px(64, py, (36, 40, 46, 255))
        c.set_px(65, py, (54, 60, 68, 255))
        c.set_px(94, py, (54, 60, 68, 255))
        c.set_px(95, py, (30, 34, 40, 255))
    # Subtle corner glass glint pixels (visible from outside, zero obstruction in 1st person!)
    for d in range(2, 6):
        c.set_px(66 + d, 82 + (5 - d), (185, 225, 238, 255))
        c.set_px(92 - d, 101 - (5 - d), (160, 205, 220, 255))

    # 11. Slatted radiator / armor mesh grille (32x24)
    c.register("grille", 64, 104, 32, 24)
    c.fill_rect(64, 104, 32, 24, (22, 24, 28))
    for py in range(106, 126, 3):
        c.fill_rect(66, py, 28, 2, (74, 78, 84))
        c.fill_rect(66, py + 1, 28, 1, (42, 44, 48))
    c.bevel_rect(64, 104, 32, 24, 1.2, 0.65)

    # 12. Military wooden cargo crate (32x24)
    c.register("wood_crate", 96, 80, 32, 24)
    c.paint_metal_plate(96, 80, 32, 24, base=(116, 84, 48), rust_amount=0.04, scratches=4, bevel=True)
    for py in range(86, 102, 6):
        c.fill_rect(97, py, 30, 1, (56, 36, 18))
    c.bevel_rect(96, 80, 32, 24, 1.15, 0.72, thickness=2)

    # 13. Glowing headlight (16x24)
    c.register("headlight", 96, 104, 16, 24)
    c.fill_rect(96, 104, 16, 24, (238, 214, 134))
    c.fill_rect(99, 107, 10, 18, (255, 246, 206))
    c.fill_rect(101, 110, 6, 12, (255, 255, 240))
    c.bevel_rect(96, 104, 16, 24, 0.55, 0.55, thickness=2)

    # 14. Glowing red taillight (16x24)
    c.register("taillight", 112, 104, 16, 24)
    c.fill_rect(112, 104, 16, 24, (186, 24, 22))
    c.fill_rect(115, 107, 10, 18, (245, 58, 42))
    c.fill_rect(117, 110, 6, 12, (255, 115, 88))
    c.bevel_rect(112, 104, 16, 24, 0.5, 0.5, thickness=2)

    # 15. Accent paint trim (32x16) + Illuminated dashboard gauges & switches (32x16)
    c.register("accent", 0, 112, 32, 16)
    c.paint_metal_plate(0, 112, 32, 16, base=accent_color, rust_amount=0.05, scratches=4, bevel=True)

    c.register("gauges", 32, 112, 32, 16)
    c.fill_rect(32, 112, 32, 16, (26, 28, 32))
    c.bevel_rect(32, 112, 32, 16, 1.2, 0.65)
    # Left dial (speedometer - glowing amber/green ring + red needle)
    for dy in range(-4, 5):
        for dx in range(-4, 5):
            r = math.hypot(dx, dy)
            if 3.2 <= r <= 4.3:
                c.set_px(39 + dx, 120 + dy, (120, 130, 136))
            elif r < 3.2:
                c.set_px(39 + dx, 120 + dy, (18, 36, 28))
    c.set_px(39, 120, (240, 210, 90))
    c.set_px(40, 119, (235, 65, 45))
    c.set_px(41, 118, (235, 65, 45))
    # Middle dial (fuel gauge - glowing yellow/red)
    for dy in range(-3, 4):
        for dx in range(-3, 4):
            r = math.hypot(dx, dy)
            if 2.4 <= r <= 3.5:
                c.set_px(49 + dx, 120 + dy, (116, 122, 128))
            elif r < 2.4:
                c.set_px(49 + dx, 120 + dy, (22, 26, 32))
    c.set_px(49, 120, (235, 195, 70))
    c.set_px(48, 119, (240, 75, 45))
    c.set_px(48, 121, (220, 165, 40))
    # Right warning LEDs & toggle switches
    c.fill_rect(55, 115, 2, 2, (70, 230, 95))
    c.fill_rect(58, 115, 2, 2, (245, 185, 40))
    c.fill_rect(61, 115, 2, 2, (235, 55, 45))
    for sx in (55, 58, 61):
        c.fill_rect(sx, 120, 2, 4, (148, 154, 162))
        c.set_px(sx, 120, (215, 220, 225))

    return c


def add_wheel(mb: ModelBuilder, c: TextureCanvas, prefix: str,
              cx: float, cy: float, z0: float, z1: float, radius: float) -> None:
    """Build a crisp 3D chamfered/octagonal off-road wheel (2 crossed boxes + hub) touching Y = cy - radius."""
    r = radius
    ri = r * 0.72  # inscribed octagon shoulder
    tread_uv = c.region_uv("tire_tread", inset=0.5)
    rim_uv = c.region_uv("rim", inset=0.5)
    wheel_uv = {
        "north": rim_uv,
        "south": rim_uv,
        "east": tread_uv,
        "west": tread_uv,
        "up": tread_uv,
        "down": tread_uv,
    }
    # Vertical core block
    mb.box(f"{prefix}_v", [cx - ri, cy - r, z0], [cx + ri, cy + r, z1], wheel_uv)
    # Horizontal wide block
    mb.box(f"{prefix}_h", [cx - r, cy - ri, z0 + 0.04], [cx + r, cy + ri, z1 - 0.04], wheel_uv)
    # Diagonal rotated octagonal ring (45 deg)
    d = r * 0.74
    mb.box(f"{prefix}_d", [cx - d, cy - d, z0 + 0.08], [cx + d, cy + d, z1 - 0.08], wheel_uv,
           rot=([cx, cy, (z0 + z1) / 2.0], "z", 45.0))
    # Protruding rusty steel hubcap on outer & inner faces
    hub_r = r * 0.36
    mb.box(f"{prefix}_hub", [cx - hub_r, cy - hub_r, z0 - 0.25], [cx + hub_r, cy + hub_r, z1 + 0.25],
           c.region_uv("dark_steel", inset=1.0))


# ==============================================================================
# 1. SCRAP BUGGY (Buggy de Chatarra - 2 plazas, ligero, jaula tubular)
# ==============================================================================
def build_scrap_buggy() -> Tuple[Path, Path]:
    c = paint_rust_vehicle_atlas(
        seed=101,
        primary_body=(156, 108, 48),   # Ochre / scorched desert rust
        secondary_body=(96, 88, 80),   # Scrap weathered steel
        accent_color=(186, 92, 34),    # Rust orange trim
        rust_level=0.34,
    )
    tex_path = TEX_ITEM_DIR / "vehicle_scrap_buggy.png"
    c.save(tex_path)

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vehicle_scrap_buggy", "particle": "rustcraft:item/vehicle_scrap_buggy"},
        display=make_vehicle_display(scale=3.0, trans_x=0.0, trans_z=-6.0, gui_scale=0.44),
        credit="PipirodMC RustCraft+ Custom 3D - Buggy de Chatarra",
    )

    body = c.region_uv("body", 0.5)
    body2 = c.region_uv("body2", 0.5)
    steel = c.region_uv("dark_steel", 0.5)
    leather = c.region_uv("leather", 0.5)
    hazard = c.region_uv("hazard", 0.5)
    fuel = c.region_uv("fuel_red", 0.5)
    exhaust = c.region_uv("exhaust", 0.5)
    grille = c.region_uv("grille", 0.5)
    hl = c.region_uv("headlight", 0.5)
    tl = c.region_uv("taillight", 0.5)
    accent = c.region_uv("accent", 0.5)

    # 4 chunky dune-buggy tires (radius 3.2 -> touches Y=0.0)
    add_wheel(mb, c, "whl_fl", cx=-4.5, cy=3.2, z0=-1.2, z1=2.2, radius=3.2)
    add_wheel(mb, c, "whl_fr", cx=-4.5, cy=3.2, z0=13.8, z1=17.2, radius=3.2)
    add_wheel(mb, c, "whl_rl", cx=18.5, cy=3.5, z0=-1.6, z1=2.4, radius=3.5)
    add_wheel(mb, c, "whl_rr", cx=18.5, cy=3.5, z0=13.6, z1=17.6, radius=3.5)

    # Axles & suspension struts
    mb.box("axle_f", [-5.2, 2.5, 1.5], [-3.8, 3.8, 14.5], steel)
    mb.box("axle_r", [17.7, 2.7, 1.5], [19.3, 4.2, 14.5], steel)
    mb.box("chassis_l", [-8.5, 2.8, 2.6], [22.0, 4.0, 4.0], steel)
    mb.box("chassis_r", [-8.5, 2.8, 12.0], [22.0, 4.0, 13.4], steel)
    mb.box("floor_pan", [-7.5, 2.8, 3.5], [21.0, 3.7, 12.5], body2)

    # Front bullbar / scrap ram bumper (-X is FRONT)
    mb.box("bumper_main", [-11.2, 3.2, 1.8], [-9.2, 5.2, 14.2], hazard)
    mb.box("bullbar_l", [-11.5, 4.8, 3.2], [-10.3, 8.2, 4.3], steel)
    mb.box("bullbar_r", [-11.5, 4.8, 11.7], [-10.3, 8.2, 12.8], steel)
    mb.box("bullbar_top", [-11.5, 7.6, 3.2], [-10.3, 8.6, 12.8], steel)

    # Front grille & glowing headlights
    mb.box("grille_front", [-9.5, 3.8, 4.0], [-8.4, 7.8, 12.0], grille)
    mb.box("hl_l", [-9.9, 6.2, 2.2], [-8.6, 8.0, 4.0], hl, shade=False)
    mb.box("hl_r", [-9.9, 6.2, 12.0], [-8.6, 8.0, 13.8], hl, shade=False)

    # Sloped rusted hood & fenders
    mb.box("hood_base", [-9.2, 4.0, 3.0], [1.5, 8.2, 13.0], body)
    mb.box("hood_patch", [-7.5, 8.0, 4.2], [-0.5, 8.8, 11.8], body2)
    mb.box("hood_scoop", [-4.5, 8.6, 6.2], [-0.5, 9.8, 9.8], steel)
    mb.box("fender_fl", [-8.2, 6.8, -0.6], [-0.6, 7.8, 3.2], accent)
    mb.box("fender_fr", [-8.2, 6.8, 12.8], [-0.6, 7.8, 16.6], accent)
    mb.box("fender_rl", [14.2, 7.3, -1.0], [22.6, 8.4, 3.2], accent)
    mb.box("fender_rr", [14.2, 7.3, 12.8], [22.6, 8.4, 17.0], accent)

    # Side armored sills & low scrap door rails
    mb.box("side_l", [0.8, 3.7, 2.2], [14.8, 7.2, 3.4], body)
    mb.box("side_r", [0.8, 3.7, 12.6], [14.8, 7.2, 13.8], body)
    mb.box("step_l", [1.5, 2.5, 1.4], [13.5, 3.4, 2.6], steel)
    mb.box("step_r", [1.5, 2.5, 13.4], [13.5, 3.4, 14.6], steel)

    # Dashboard, illuminated gauges, gear shifter & LEFT-SIDE steering wheel (driver sits on +Z side!)
    gauges = c.region_uv("gauges", 0.3)
    mb.box("dash", [0.6, 7.0, 3.2], [2.8, 9.2, 12.8], steel)
    mb.box("dash_gauges", [2.6, 7.5, 8.6], [3.0, 9.0, 12.4], gauges, shade=False)
    mb.box("dash_radio", [2.4, 7.6, 4.0], [3.1, 8.9, 7.2], body2)
    # Sculpted 3D steering wheel on DRIVER side (Z = 9.4..12.2)
    mb.box("steer_col", [2.4, 7.7, 10.4], [4.6, 8.5, 11.2], steel, rot=([2.8, 8.1, 10.8], "z", -22.5))
    mb.box("steer_top", [4.1, 9.4, 9.4], [4.8, 10.0, 12.2], leather, rot=([4.5, 8.5, 10.8], "z", -22.5))
    mb.box("steer_bot", [4.1, 7.1, 9.4], [4.8, 7.7, 12.2], leather, rot=([4.5, 8.5, 10.8], "z", -22.5))
    mb.box("steer_l", [4.1, 7.7, 11.6], [4.8, 9.4, 12.2], leather, rot=([4.5, 8.5, 10.8], "z", -22.5))
    mb.box("steer_r", [4.1, 7.7, 9.4], [4.8, 9.4, 10.0], leather, rot=([4.5, 8.5, 10.8], "z", -22.5))
    mb.box("steer_spoke", [4.2, 8.2, 9.9], [4.7, 8.8, 11.7], steel, rot=([4.5, 8.5, 10.8], "z", -22.5))
    # Center gear shifter + handbrake
    mb.box("shifter_base", [3.6, 3.7, 7.2], [6.2, 5.0, 8.8], steel)
    mb.box("shifter_rod", [4.5, 4.9, 7.8], [5.1, 7.6, 8.4], body2, rot=([4.8, 5.0, 8.1], "z", 22.5))
    mb.box("shifter_knob", [4.1, 7.3, 7.6], [5.2, 8.3, 8.6], fuel)

    # 2 bucket seats (leather)
    mb.box("seat_l_base", [6.2, 3.7, 3.6], [11.2, 5.3, 7.4], leather)
    mb.box("seat_l_back", [10.0, 5.0, 3.6], [11.6, 10.6, 7.4], leather, rot=([10.8, 5.0, 5.5], "z", -22.5))
    mb.box("seat_r_base", [6.2, 3.7, 8.6], [11.2, 5.3, 12.4], leather)
    mb.box("seat_r_back", [10.0, 5.0, 8.6], [11.6, 10.6, 12.4], leather, rot=([10.8, 5.0, 10.5], "z", -22.5))

    # Iconic open tubular Roll-Cage (raised to Y=17.4 so driver head sits cleanly inside with wide 1st-person view!)
    mb.box("cage_al", [1.0, 8.0, 2.45], [2.05, 17.2, 3.45], steel, rot=([1.5, 8.0, 2.95], "z", -22.5))
    mb.box("cage_ar", [1.0, 8.0, 12.55], [2.05, 17.2, 13.55], steel, rot=([1.5, 8.0, 13.05], "z", -22.5))
    mb.box("cage_bl", [12.85, 7.0, 2.45], [13.95, 16.4, 3.45], steel)
    mb.box("cage_br", [12.85, 7.0, 12.55], [13.95, 16.4, 13.55], steel)
    mb.box("cage_top_l", [4.2, 16.4, 2.4], [14.0, 17.4, 3.5], steel)
    mb.box("cage_top_r", [4.2, 16.4, 12.5], [14.0, 17.4, 13.6], steel)
    mb.box("cage_front_bar", [4.25, 16.45, 3.5], [5.25, 17.35, 12.5], steel)
    mb.box("cage_rear_bar", [12.85, 16.45, 3.5], [13.95, 17.35, 12.5], steel)
    mb.box("cage_diag_l", [13.2, 10.0, 2.6], [14.2, 16.6, 3.4], steel, rot=([13.5, 16.4, 3.0], "z", 45.0))
    mb.box("cage_diag_r", [13.2, 10.0, 12.6], [14.2, 16.6, 13.4], steel, rot=([13.5, 16.4, 13.0], "z", 45.0))
    # Roof floodlights mounted on raised front roll bar (well above eye-line)
    mb.box("roof_lt_l", [3.6, 17.4, 4.5], [5.0, 18.6, 6.3], hl, shade=False)
    mb.box("roof_lt_r", [3.6, 17.4, 9.7], [5.0, 18.6, 11.5], hl, shade=False)

    # Rear exposed engine bay, twin exhaust pipes, red strapped jerrycan & spare tire
    mb.box("rear_deck", [13.5, 3.8, 3.2], [22.8, 7.6, 12.8], body)
    mb.box("engine_blk", [15.0, 7.2, 5.2], [20.5, 10.6, 10.8], exhaust)
    mb.box("exhaust_l", [14.2, 7.4, 3.2], [15.5, 14.2, 4.5], exhaust)
    mb.box("exhaust_r", [14.2, 7.4, 11.5], [15.5, 14.2, 12.8], exhaust)
    mb.box("rear_jerrycan", [20.6, 7.6, 3.4], [23.2, 11.6, 6.2], fuel)
    mb.box("rear_crate", [20.2, 7.6, 7.0], [23.0, 10.8, 12.2], c.region_uv("wood_crate", 0.5))
    # Rear bumper & taillights
    mb.box("bumper_r", [22.4, 3.6, 2.2], [23.8, 5.4, 13.8], hazard)
    mb.box("tl_l", [22.6, 5.8, 2.6], [23.6, 7.2, 4.6], tl, shade=False)
    mb.box("tl_r", [22.6, 5.8, 11.4], [23.6, 7.2, 13.4], tl, shade=False)

    model_path = VEHICLE_MODELS_DIR / "scrap_buggy.json"
    mb.save(model_path)
    return model_path, tex_path


# ==============================================================================
# 2. WASTELAND MOTO (Moto del Yermo - 1 plaza, rapida, estilo scrambler Rust)
# ==============================================================================
def build_wasteland_moto() -> Tuple[Path, Path]:
    c = paint_rust_vehicle_atlas(
        seed=202,
        primary_body=(172, 74, 32),    # Burnt rust orange tank/fenders
        secondary_body=(88, 92, 98),   # Brushed scrap steel
        accent_color=(196, 142, 44),   # Worn ochre stripe
        rust_level=0.30,
    )
    tex_path = TEX_ITEM_DIR / "vehicle_wasteland_moto.png"
    c.save(tex_path)

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vehicle_wasteland_moto", "particle": "rustcraft:item/vehicle_wasteland_moto"},
        display=make_vehicle_display(scale=2.6, trans_x=0.0, trans_z=-5.0, gui_scale=0.52),
        credit="PipirodMC RustCraft+ Custom 3D - Moto del Yermo",
    )

    body = c.region_uv("body", 0.5)
    body2 = c.region_uv("body2", 0.5)
    steel = c.region_uv("dark_steel", 0.5)
    leather = c.region_uv("leather", 0.5)
    fuel = c.region_uv("fuel_red", 0.5)
    exhaust = c.region_uv("exhaust", 0.5)
    hl = c.region_uv("headlight", 0.5)
    tl = c.region_uv("taillight", 0.5)
    hazard = c.region_uv("hazard", 0.5)

    # 2 chunky knobby dirtbike wheels (centered Z=6.3..9.7, radius 3.8 -> touches Y=0.0)
    add_wheel(mb, c, "whl_f", cx=-4.5, cy=3.8, z0=6.3, z1=9.7, radius=3.8)
    add_wheel(mb, c, "whl_r", cx=18.5, cy=3.8, z0=6.1, z1=9.9, radius=3.8)

    # Front telescopic forks (angled -22.5 toward front axle)
    mb.box("fork_l", [-3.0, 3.4, 5.4], [-1.7, 13.6, 6.4], body2, rot=([-2.4, 3.8, 5.9], "z", -22.5))
    mb.box("fork_r", [-3.0, 3.4, 9.6], [-1.7, 13.6, 10.6], body2, rot=([-2.4, 3.8, 10.1], "z", -22.5))
    mb.box("triple_clamp", [-0.6, 11.4, 5.2], [1.4, 12.8, 10.8], steel)
    # High motocross front mudguard
    mb.box("fender_f", [-7.8, 8.2, 6.0], [-0.4, 9.2, 10.0], body, rot=([-2.0, 8.6, 8.0], "z", 22.5))

    # Wide handlebars + grips + caged headlight + scrap visor
    mb.box("hbar_main", [0.4, 12.8, 2.2], [1.7, 13.9, 13.8], steel)
    mb.box("grip_l", [0.3, 12.6, 1.0], [1.8, 14.1, 3.4], leather)
    mb.box("grip_r", [0.3, 12.6, 12.6], [1.8, 14.1, 15.0], leather)
    mb.box("hl_housing", [-2.2, 9.8, 6.3], [0.2, 12.4, 9.7], steel)
    mb.box("hl_lens", [-2.6, 10.1, 6.6], [-2.0, 12.1, 9.4], hl, shade=False)
    mb.box("visor_plate", [-1.6, 12.2, 5.8], [0.4, 14.4, 10.2], hazard, rot=([-0.6, 12.4, 8.0], "z", -22.5))

    # Exposed welded tubular main frame & skidplate
    mb.box("frame_top", [0.6, 9.2, 7.1], [11.5, 10.6, 8.9], steel)
    mb.box("frame_down", [0.4, 3.8, 7.1], [2.0, 10.2, 8.9], steel, rot=([1.2, 10.0, 8.0], "z", 22.5))
    mb.box("frame_bot", [2.6, 3.0, 6.4], [11.8, 4.3, 9.6], steel)
    mb.box("swingarm_l", [10.6, 3.2, 5.2], [19.2, 4.6, 6.2], steel)
    mb.box("swingarm_r", [10.6, 3.2, 9.8], [19.2, 4.6, 10.8], steel)
    mb.box("shock_rear", [11.8, 4.2, 7.2], [14.6, 9.4, 8.8], body, rot=([13.0, 6.8, 8.0], "z", -22.5))

    # Detailed central engine + radiator + side exhaust muffler
    mb.box("engine_core", [3.6, 4.0, 5.4], [10.2, 8.6, 10.6], exhaust)
    mb.box("engine_cyl", [4.8, 8.2, 6.2], [8.8, 10.0, 9.8], body2)
    mb.box("footpeg_l", [7.6, 3.2, 3.8], [8.8, 4.1, 6.2], steel)
    mb.box("footpeg_r", [7.6, 3.2, 9.8], [8.8, 4.1, 12.2], steel)
    mb.box("exhaust_pipe", [7.5, 4.4, 10.2], [17.8, 5.8, 11.4], exhaust)
    mb.box("muffler", [14.5, 6.0, 10.1], [21.6, 8.2, 11.8], exhaust, rot=([15.0, 6.5, 10.9], "z", 22.5))

    # Sculpted rusted orange fuel tank + leather saddle + rear rack + strapped fuel flask
    mb.box("tank_main", [1.6, 9.4, 5.6], [8.6, 12.6, 10.4], body)
    mb.box("tank_cap", [3.6, 12.5, 7.2], [5.2, 13.3, 8.8], steel)
    mb.box("saddle", [8.0, 8.8, 5.8], [16.8, 10.8, 10.2], leather)
    mb.box("rear_fender", [15.5, 8.4, 6.1], [22.8, 9.6, 9.9], body, rot=([16.0, 9.0, 8.0], "z", 22.5))
    mb.box("rear_rack", [16.6, 9.6, 5.4], [21.8, 10.6, 10.6], steel)
    mb.box("side_flask", [14.5, 6.6, 4.2], [18.8, 9.6, 6.0], fuel)
    mb.box("tl_rear", [21.8, 8.8, 7.0], [22.8, 10.2, 9.0], tl, shade=False)

    model_path = VEHICLE_MODELS_DIR / "wasteland_moto.json"
    mb.save(model_path)
    return model_path, tex_path


# ==============================================================================
# 3. ARMORED PICKUP (Pickup Blindada - 2 plazas, ariete pinchos, caja de carga)
# ==============================================================================
def build_armored_pickup() -> Tuple[Path, Path]:
    c = paint_rust_vehicle_atlas(
        seed=303,
        primary_body=(78, 84, 90),     # Dark gunmetal weathered steel
        secondary_body=(114, 78, 56),  # Welded rust-brown armor patches
        accent_color=(168, 118, 42),   # Industrial yellow-ochre trim
        rust_level=0.32,
    )
    tex_path = TEX_ITEM_DIR / "vehicle_armored_pickup.png"
    c.save(tex_path)

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vehicle_armored_pickup", "particle": "rustcraft:item/vehicle_armored_pickup"},
        display=make_vehicle_display(scale=3.2, trans_x=0.0, trans_z=-7.0, gui_scale=0.40),
        credit="PipirodMC RustCraft+ Custom 3D - Pickup Blindada",
    )

    body = c.region_uv("body", 0.5)
    body2 = c.region_uv("body2", 0.5)
    steel = c.region_uv("dark_steel", 0.5)
    hazard = c.region_uv("hazard", 0.5)
    fuel = c.region_uv("fuel_red", 0.5)
    exhaust = c.region_uv("exhaust", 0.5)
    glass = c.region_uv("glass", 0.5)
    grille = c.region_uv("grille", 0.5)
    crate = c.region_uv("wood_crate", 0.5)
    hl = c.region_uv("headlight", 0.5)
    tl = c.region_uv("taillight", 0.5)

    # 4 heavy off-road tires (radius 3.4 -> touches Y=0.0)
    add_wheel(mb, c, "whl_fl", cx=-4.5, cy=3.4, z0=-0.8, z1=2.4, radius=3.4)
    add_wheel(mb, c, "whl_fr", cx=-4.5, cy=3.4, z0=13.6, z1=16.8, radius=3.4)
    add_wheel(mb, c, "whl_rl", cx=18.5, cy=3.4, z0=-0.8, z1=2.4, radius=3.4)
    add_wheel(mb, c, "whl_rr", cx=18.5, cy=3.4, z0=13.6, z1=16.8, radius=3.4)

    # Heavy chassis frame
    mb.box("chassis_base", [-9.5, 2.6, 2.2], [24.2, 4.4, 13.8], steel)

    # Brutal front spiked ram plow (-X FRONT)
    mb.box("ram_plow", [-12.2, 2.2, 0.2], [-9.6, 6.2, 15.8], hazard, rot=([-10.5, 4.2, 8.0], "z", 22.5))
    for i, sz in enumerate([1.4, 5.2, 10.0, 13.8]):
        mb.box(f"spike_{i}", [-13.4, 3.0, sz], [-11.5, 4.4, sz + 1.0], steel)

    # Armored front grille & caged headlights
    mb.box("grille_f", [-10.0, 4.4, 3.2], [-8.8, 8.8, 12.8], grille)
    mb.box("hl_l", [-10.2, 6.4, 0.8], [-9.0, 8.6, 3.0], hl, shade=False)
    mb.box("hl_r", [-10.2, 6.4, 13.0], [-9.0, 8.6, 15.2], hl, shade=False)

    # Heavy riveted hood + engine intake scoop + wide flared wheel arches
    mb.box("hood_main", [-9.6, 4.4, 0.8], [1.6, 9.4, 15.2], body)
    mb.box("hood_armor_plate", [-8.2, 9.2, 2.0], [0.8, 10.0, 14.0], body2)
    mb.box("hood_blower", [-5.4, 9.8, 6.0], [-1.0, 11.4, 10.0], exhaust)
    mb.box("arch_fl", [-8.8, 6.8, -1.0], [-0.2, 8.0, 1.4], steel)
    mb.box("arch_fr", [-8.8, 6.8, 14.6], [-0.2, 8.0, 17.0], steel)
    mb.box("arch_rl", [14.2, 6.8, -1.0], [22.8, 8.0, 1.4], steel)
    mb.box("arch_rr", [14.2, 6.8, 14.6], [22.8, 8.0, 17.0], steel)

    # Hollow Armored Cab (X=1.2..12.4, Y=4.2..17.6 - full Rust interior + clear 1st-person windshield view!)
    leather = c.region_uv("leather", 0.5)
    gauges = c.region_uv("gauges", 0.3)
    mb.box("cab_floor", [1.2, 4.2, 0.8], [12.4, 5.2, 15.2], steel)
    mb.box("cab_dash", [1.2, 5.2, 1.4], [3.6, 9.5, 14.6], steel)
    mb.box("cab_dash_top", [1.4, 9.4, 1.5], [3.8, 9.9, 14.5], body2)
    # Illuminated instrument cluster + CB radio + center console + gear stick + pedals
    mb.box("cab_gauges", [3.4, 7.6, 9.0], [3.8, 9.3, 13.4], gauges, shade=False)
    mb.box("cab_radio", [3.2, 7.4, 5.6], [4.0, 9.2, 8.4], body2)
    mb.box("cab_glovebox", [3.3, 6.6, 1.8], [3.8, 8.8, 5.2], body)
    mb.box("cab_console", [3.6, 5.2, 6.8], [9.8, 6.8, 9.2], steel)
    mb.box("cab_shifter_rod", [4.6, 6.7, 7.6], [5.2, 9.6, 8.2], body2, rot=([4.9, 6.8, 7.9], "z", 22.5))
    mb.box("cab_shifter_knob", [4.1, 9.3, 7.4], [5.3, 10.3, 8.4], fuel)
    mb.box("cab_handbrake", [6.8, 6.7, 8.3], [8.8, 7.5, 8.9], steel, rot=([7.0, 6.8, 8.6], "z", -22.5))
    mb.box("cab_pedal_gas", [2.6, 5.3, 10.0], [3.4, 6.5, 10.8], body2)
    mb.box("cab_pedal_brk", [2.6, 5.3, 11.4], [3.4, 6.5, 12.4], body2)
    # Sculpted 3D steering wheel on DRIVER LEFT side (Z = 9.6..12.8)
    mb.box("p_steer_col", [3.4, 8.0, 10.8], [5.4, 8.8, 11.6], steel, rot=([3.6, 8.4, 11.2], "z", -22.5))
    mb.box("p_steer_top", [4.9, 9.9, 9.6], [5.6, 10.5, 12.8], leather, rot=([5.3, 8.9, 11.2], "z", -22.5))
    mb.box("p_steer_bot", [4.9, 7.3, 9.6], [5.6, 7.9, 12.8], leather, rot=([5.3, 8.9, 11.2], "z", -22.5))
    mb.box("p_steer_l", [4.9, 7.9, 12.2], [5.6, 9.9, 12.8], leather, rot=([5.3, 8.9, 11.2], "z", -22.5))
    mb.box("p_steer_r", [4.9, 7.9, 9.6], [5.6, 9.9, 10.2], leather, rot=([5.3, 8.9, 11.2], "z", -22.5))
    mb.box("p_steer_spoke", [5.0, 8.6, 10.1], [5.5, 9.2, 12.3], steel, rot=([5.3, 8.9, 11.2], "z", -22.5))
    # 2 Stitched leather bucket seats (Driver left Z=9.4..13.8, Passenger right Z=2.2..6.6)
    mb.box("p_seat_dl_b", [5.4, 5.2, 9.4], [10.0, 6.8, 13.8], leather)
    mb.box("p_seat_dl_k", [9.2, 6.6, 9.4], [10.6, 12.4, 13.8], leather)
    mb.box("p_seat_dl_h", [9.4, 12.4, 10.4], [10.5, 14.0, 12.8], steel)
    mb.box("p_seat_pr_b", [5.4, 5.2, 2.2], [10.0, 6.8, 6.6], leather)
    mb.box("p_seat_pr_k", [9.2, 6.6, 2.2], [10.6, 12.4, 6.6], leather)
    mb.box("p_seat_pr_h", [9.4, 12.4, 3.2], [10.5, 14.0, 5.6], steel)
    # Interior door panels & rear cab shelf
    mb.box("cab_door_l", [1.2, 4.4, 0.5], [12.4, 9.4, 1.5], body)
    mb.box("cab_door_r", [1.2, 4.4, 14.5], [12.4, 9.4, 15.5], body)
    mb.box("door_plate_l", [2.4, 4.8, 0.2], [11.2, 8.8, 0.7], body2)
    mb.box("door_plate_r", [2.4, 4.8, 15.3], [11.2, 8.8, 15.8], body2)
    # Cab pillars & clear framed windshield (top sun-visor louver only so eye-level is 100% open!)
    mb.box("windshield_glass", [1.4, 9.4, 1.6], [2.0, 16.2, 14.4], glass)
    mb.box("louver_visor", [0.9, 15.4, 1.4], [1.8, 16.4, 14.6], steel)
    mb.box("pillar_fl", [1.2, 9.4, 0.6], [2.6, 16.6, 1.6], steel)
    mb.box("pillar_fr", [1.2, 9.4, 14.4], [2.6, 16.6, 15.4], steel)
    mb.box("cab_back", [11.2, 5.2, 0.6], [12.4, 16.6, 15.4], body)
    mb.box("cab_medkit", [10.6, 10.4, 6.4], [11.3, 13.0, 9.6], fuel)
    # Clear framed side windows
    mb.box("win_l_glass", [2.6, 9.6, 0.8], [11.2, 16.0, 1.3], glass)
    mb.box("win_r_glass", [2.6, 9.6, 14.7], [11.2, 16.0, 15.2], glass)
    # Raised armored roof (Y=16.6..17.8) + roof lightbar -> player head never pokes through!
    mb.box("cab_roof", [1.0, 16.6, 0.4], [12.6, 17.8, 15.6], body2)
    mb.box("lightbar_base", [1.6, 17.8, 3.0], [3.0, 18.8, 13.0], steel)
    mb.box("lightbar_l", [1.2, 17.9, 3.6], [2.0, 18.7, 6.2], hl, shade=False)
    mb.box("lightbar_r", [1.2, 17.9, 9.8], [2.0, 18.7, 12.4], hl, shade=False)
    # Twin vertical exhaust stacks behind cab
    mb.box("stack_l", [12.2, 6.0, 0.2], [13.6, 18.6, 1.6], exhaust)
    mb.box("stack_r", [12.2, 6.0, 14.4], [13.6, 18.6, 15.8], exhaust)

    # Reinforced pickup truck bed (X=12.4..25.0)
    mb.box("bed_floor", [12.4, 4.2, 0.8], [25.0, 5.4, 15.2], steel)
    mb.box("bed_wall_l", [12.4, 4.4, 0.6], [25.0, 9.6, 2.0], body)
    mb.box("bed_wall_r", [12.4, 4.4, 14.0], [25.0, 9.6, 15.4], body)
    mb.box("bed_tailgate", [23.8, 4.4, 0.6], [25.2, 9.6, 15.4], body2)
    mb.box("bed_rail_l", [12.6, 9.6, 0.8], [24.6, 11.4, 1.6], steel)
    mb.box("bed_rail_r", [12.6, 9.6, 14.4], [24.6, 11.4, 15.2], steel)
    # Cargo inside the pickup bed: wooden supply crate + red fuel drum + ammo box
    mb.box("cargo_crate", [13.4, 5.4, 2.4], [19.4, 10.6, 8.6], crate)
    mb.box("cargo_drum", [13.6, 5.4, 9.4], [17.8, 11.2, 13.4], fuel)
    mb.box("cargo_box2", [19.6, 5.4, 9.0], [23.4, 8.8, 13.4], body2)
    # Rear bumper & taillights
    mb.box("bumper_r", [24.8, 3.6, 0.8], [26.0, 5.4, 15.2], hazard)
    mb.box("tl_l", [24.8, 6.2, 0.8], [25.6, 8.6, 2.4], tl, shade=False)
    mb.box("tl_r", [24.8, 6.2, 13.6], [25.6, 8.6, 15.2], tl, shade=False)

    model_path = VEHICLE_MODELS_DIR / "armored_pickup.json"
    mb.save(model_path)
    return model_path, tex_path


# ==============================================================================
# 4. CONVOY TRUCK 4x4 (Camion Convoy 4x4 - 4 plazas, blindado militar de clan)
# ==============================================================================
def build_convoy_truck() -> Tuple[Path, Path]:
    c = paint_rust_vehicle_atlas(
        seed=404,
        primary_body=(78, 92, 62),     # Military olive drab weathered armor
        secondary_body=(62, 66, 68),   # Dark bolted armor steel
        accent_color=(162, 132, 54),   # Faded desert khaki stencil stripe
        rust_level=0.25,
    )
    tex_path = TEX_ITEM_DIR / "vehicle_convoy_truck.png"
    c.save(tex_path)

    # trans_z=+24.0 places the ArmorStand origin right under the front windshield/nose so
    # vanilla frustum culling NEVER hides the truck while driving in 1st person!
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vehicle_convoy_truck", "particle": "rustcraft:item/vehicle_convoy_truck"},
        display=make_vehicle_display(scale=3.4, trans_x=0.0, trans_z=24.0, gui_scale=0.38),
        credit="PipirodMC RustCraft+ Custom 3D - Camion Convoy 4x4",
    )

    body = c.region_uv("body", 0.5)
    body2 = c.region_uv("body2", 0.5)
    steel = c.region_uv("dark_steel", 0.5)
    hazard = c.region_uv("hazard", 0.5)
    fuel = c.region_uv("fuel_red", 0.5)
    exhaust = c.region_uv("exhaust", 0.5)
    glass = c.region_uv("glass", 0.5)
    grille = c.region_uv("grille", 0.5)
    crate = c.region_uv("wood_crate", 0.5)
    hl = c.region_uv("headlight", 0.5)
    tl = c.region_uv("taillight", 0.5)
    accent = c.region_uv("accent", 0.5)

    # 4 massive armored truck wheels mounted cleanly OUTSIDE the cab/hull walls (zero interior clipping!)
    add_wheel(mb, c, "whl_fl", cx=-4.2, cy=3.8, z0=-2.6, z1=0.1, radius=3.8)
    add_wheel(mb, c, "whl_fr", cx=-4.2, cy=3.8, z0=15.9, z1=18.6, radius=3.8)
    add_wheel(mb, c, "whl_rl", cx=19.2, cy=3.8, z0=-2.6, z1=0.1, radius=3.8)
    add_wheel(mb, c, "whl_rr", cx=19.2, cy=3.8, z0=15.9, z1=18.6, radius=3.8)

    # Heavy chassis (top at Y=5.0 -> zero z-fighting with cab_floor at Y=5.0..5.8) + underbelly fuel tanks
    mb.box("chassis_main", [-9.5, 3.2, 2.2], [25.6, 5.0, 13.8], steel)
    mb.box("tank_side_l", [2.6, 3.2, 0.2], [11.8, 5.6, 2.6], fuel)
    mb.box("tank_side_r", [2.6, 3.2, 13.4], [11.8, 5.6, 15.8], fuel)

    # Heavy front bullbar + winch + grille + twin headlights (-X FRONT)
    mb.box("bumper_f", [-11.8, 3.2, -0.2], [-9.4, 5.8, 16.2], hazard)
    mb.box("bullbar_l", [-12.0, 5.6, 2.0], [-10.8, 9.8, 3.2], steel)
    mb.box("bullbar_r", [-12.0, 5.6, 12.8], [-10.8, 9.8, 14.0], steel)
    mb.box("bullbar_mid", [-12.0, 8.8, 2.0], [-10.8, 9.8, 14.0], steel)
    # Hollow Flat-Nose Armored Cab (X=-10.2..4.0, Y=5.0..17.6) -> FULL military interior + 100% clear 1st-person view!
    leather = c.region_uv("leather", 0.5)
    gauges = c.region_uv("gauges", 0.3)
    mb.box("nose_lower", [-10.2, 5.0, 0.2], [-8.0, 10.6, 15.8], body)
    mb.box("grille_f", [-10.5, 5.6, 3.4], [-9.8, 9.6, 12.6], grille)
    mb.box("hl_l", [-10.6, 6.2, 0.8], [-9.8, 8.4, 2.8], hl, shade=False)
    mb.box("hl_r", [-10.6, 6.2, 13.2], [-9.8, 8.4, 15.2], hl, shade=False)
    mb.box("cab_floor", [-8.2, 5.0, 0.4], [4.0, 5.8, 15.6], steel)
    # Military truck dashboard, illuminated gauges, radio, console, gear stick & pedals
    mb.box("cab_dash", [-8.4, 5.8, 1.2], [-6.0, 10.6, 14.8], steel)
    mb.box("cab_dash_pad", [-8.2, 10.5, 1.3], [-5.8, 11.0, 14.7], body2)
    mb.box("t_gauges", [-6.2, 8.6, 9.2], [-5.7, 10.4, 13.8], gauges, shade=False)
    mb.box("t_radio_box", [-6.4, 8.2, 5.8], [-5.4, 10.4, 8.6], body2)
    mb.box("t_switch_pnl", [-6.2, 8.4, 2.0], [-5.8, 10.2, 5.2], grille)
    mb.box("t_console", [-6.0, 5.8, 6.6], [1.8, 7.8, 9.4], steel)
    mb.box("t_shifter_rod", [-4.6, 7.7, 7.7], [-4.1, 10.6, 8.2], body2, rot=([-4.3, 7.8, 8.0], "z", 22.5))
    mb.box("t_shifter_knob", [-5.0, 10.4, 7.5], [-4.2, 11.2, 8.4], steel)
    # Footwell pedals positioned cleanly behind dashboard (zero clipping/z-fighting!)
    mb.box("t_pedal_l", [-5.7, 5.9, 10.2], [-4.9, 6.9, 11.0], body2, rot=([-5.3, 6.0, 10.6], "z", 22.5))
    mb.box("t_pedal_r", [-5.7, 5.9, 11.8], [-4.9, 6.9, 12.6], body2, rot=([-5.3, 6.0, 12.2], "z", 22.5))
    # Refined angled 3D truck steering wheel on DRIVER LEFT side (Z = 9.6..13.0)
    mb.box("t_steer_col", [-6.0, 8.9, 11.0], [-4.1, 9.5, 11.6], steel, rot=([-5.6, 9.2, 11.3], "z", -22.5))
    mb.box("t_steer_top", [-4.4, 10.8, 9.6], [-4.0, 11.3, 13.0], leather, rot=([-4.2, 9.8, 11.3], "z", -22.5))
    mb.box("t_steer_bot", [-4.4, 8.3, 9.6], [-4.0, 8.8, 13.0], leather, rot=([-4.2, 9.8, 11.3], "z", -22.5))
    mb.box("t_steer_l", [-4.4, 8.8, 12.5], [-4.0, 10.8, 13.0], leather, rot=([-4.2, 9.8, 11.3], "z", -22.5))
    mb.box("t_steer_r", [-4.4, 8.8, 9.6], [-4.0, 10.8, 10.1], leather, rot=([-4.2, 9.8, 11.3], "z", -22.5))
    mb.box("t_steer_spoke", [-4.35, 9.55, 10.1], [-4.05, 10.05, 12.5], steel, rot=([-4.2, 9.8, 11.3], "z", -22.5))
    # 2 Heavy armored leather front captain seats (clean air gap from cab doors!)
    mb.box("t_seat_dl_b", [-3.6, 5.8, 9.6], [1.0, 7.6, 13.8], leather)
    mb.box("t_seat_dl_k", [0.2, 7.4, 9.6], [1.6, 13.6, 13.8], leather)
    mb.box("t_seat_dl_h", [0.4, 13.6, 10.6], [1.5, 15.2, 12.8], steel)
    mb.box("t_seat_pr_b", [-3.6, 5.8, 2.2], [1.0, 7.6, 6.4], leather)
    mb.box("t_seat_pr_k", [0.2, 7.4, 2.2], [1.6, 13.6, 6.4], leather)
    mb.box("t_seat_pr_h", [0.4, 13.6, 3.2], [1.5, 15.2, 5.4], steel)
    # Bulkhead side pillars with center pass-through into troop compartment
    mb.box("t_bulkhead_l", [3.0, 5.8, 1.2], [4.2, 17.4, 5.6], body2)
    mb.box("t_bulkhead_r", [3.0, 5.8, 10.4], [4.2, 17.4, 14.8], body2)
    mb.box("t_bulkhead_top", [3.0, 14.6, 5.6], [4.2, 17.4, 10.4], body2)
    # Thin A-pillars + center divider + clear framed split windshield (Y=10.6..16.8)
    mb.box("cab_pillar_fl", [-9.4, 10.4, 0.2], [-8.0, 17.4, 1.4], body)
    mb.box("cab_pillar_fr", [-9.4, 10.4, 14.6], [-8.0, 17.4, 15.8], body)
    mb.box("cab_pillar_mid", [-9.4, 10.4, 7.6], [-8.2, 17.4, 8.4], steel)
    mb.box("cab_header_f", [-9.4, 16.4, 1.4], [-8.0, 17.4, 14.6], body)
    mb.box("windshield_l", [-9.2, 10.6, 1.4], [-8.6, 16.4, 7.6], glass)
    mb.box("windshield_r", [-9.2, 10.6, 8.4], [-8.6, 16.4, 14.6], glass)
    # Hollow cab side doors (lower solid, upper clear framed window)
    mb.box("cab_door_l", [-8.2, 5.2, 0.2], [4.0, 10.8, 1.2], body)
    mb.box("cab_door_r", [-8.2, 5.2, 14.8], [4.0, 10.8, 15.8], body)
    mb.box("cab_pillar_bl", [2.8, 10.8, 0.2], [4.0, 17.4, 1.4], body)
    mb.box("cab_pillar_br", [2.8, 10.8, 14.6], [4.0, 17.4, 15.8], body)
    mb.box("cab_win_l", [-8.0, 10.8, 0.4], [2.8, 16.4, 1.0], glass)
    mb.box("cab_win_r", [-8.0, 10.8, 15.0], [2.8, 16.4, 15.6], glass)
    # Amber roof marker lights
    for i, mz in enumerate([3.0, 7.4, 11.8]):
        mb.box(f"marker_{i}", [-9.4, 17.4, mz], [-8.2, 18.3, mz + 1.4], hl, shade=False)

    # Twin tall vertical exhaust stacks between cab and troop hull
    mb.box("stack_l", [3.6, 6.0, -0.4], [5.0, 19.4, 1.0], exhaust)
    mb.box("stack_r", [3.6, 6.0, 15.0], [5.0, 19.4, 16.4], exhaust)

    # Hollow armored troop/cargo hull (X=4.4..26.0, Y=5.2..17.6) with interior troop benches & cargo crates!
    mb.box("hull_floor", [4.4, 5.2, 0.4], [25.8, 6.0, 15.6], steel)
    mb.box("hull_wall_l", [4.4, 5.2, 0.0], [26.0, 17.4, 1.2], body)
    mb.box("hull_wall_r", [4.4, 5.2, 14.8], [26.0, 17.4, 16.0], body)
    mb.box("hull_back_wall", [24.8, 5.2, 1.2], [26.0, 17.4, 14.8], body)
    # Interior troop benches (left & right walls) + strapped interior supply crate & jerrycan
    mb.box("troop_bench_l", [5.6, 6.0, 1.2], [18.4, 7.8, 5.0], leather)
    mb.box("troop_back_l", [5.6, 7.8, 1.2], [18.4, 12.2, 2.2], leather)
    mb.box("troop_bench_r", [5.6, 6.0, 11.0], [18.4, 7.8, 14.8], leather)
    mb.box("troop_back_r", [5.6, 7.8, 13.8], [18.4, 12.2, 14.8], leather)
    mb.box("int_crate", [19.4, 6.0, 1.6], [24.4, 10.6, 7.4], crate)
    mb.box("int_jerrycan", [20.4, 6.0, 11.2], [24.2, 11.2, 14.4], fuel)
    mb.box("int_medkit", [10.4, 12.6, 1.2], [14.2, 15.0, 2.0], fuel)
    mb.box("hull_armor_l", [5.2, 6.0, -0.5], [25.2, 11.2, 0.4], body2)
    mb.box("hull_armor_r", [5.2, 6.0, 15.6], [25.2, 11.2, 16.5], body2)
    mb.box("hull_stripe_l", [5.4, 11.2, -0.3], [25.0, 12.6, 0.2], accent)
    mb.box("hull_stripe_r", [5.4, 11.2, 15.8], [25.0, 12.6, 16.3], accent)
    # Armored side viewport slits
    for i, vx in enumerate([8.0, 14.5, 20.5]):
        mb.box(f"slit_l_{i}", [vx, 13.4, -0.3], [vx + 3.4, 15.2, 0.3], glass)
        mb.box(f"slit_r_{i}", [vx, 13.4, 15.7], [vx + 3.4, 15.2, 16.3], glass)

    # Raised armored roof cap (Y=17.4..18.6 -> 2.47 blocks tall!) + roof rack + crates
    mb.box("roof_cap", [-9.0, 17.4, 0.4], [25.6, 18.6, 15.6], body2)
    mb.box("rack_l", [5.6, 18.6, 1.0], [24.4, 20.0, 1.8], steel)
    mb.box("rack_r", [5.6, 18.6, 14.2], [24.4, 20.0, 15.0], steel)
    mb.box("rack_f", [5.6, 18.6, 1.0], [6.4, 20.0, 15.0], steel)
    mb.box("rack_b", [23.6, 18.6, 1.0], [24.4, 20.0, 15.0], steel)
    mb.box("roof_crate_1", [7.4, 18.6, 2.4], [14.2, 21.6, 8.8], crate)
    mb.box("roof_crate_2", [15.4, 18.6, 2.4], [22.4, 21.0, 7.6], body2)
    mb.box("roof_fuel", [15.6, 18.6, 9.0], [22.0, 21.2, 13.4], fuel)

    # Rear blast doors, hazard bumper, spare tire & taillights
    mb.box("rear_door_frame", [25.8, 5.8, 1.4], [26.6, 15.6, 14.6], body2)
    mb.box("rear_spare", [26.2, 7.6, 4.8], [28.4, 14.0, 11.2], c.region_uv("rim", 0.5))
    mb.box("bumper_r", [25.6, 3.6, 0.4], [26.8, 5.4, 15.6], hazard)
    mb.box("tl_l", [25.8, 6.2, 0.4], [26.6, 8.8, 1.8], tl, shade=False)
    mb.box("tl_r", [25.8, 6.2, 14.2], [26.6, 8.8, 15.6], tl, shade=False)

    model_path = VEHICLE_MODELS_DIR / "convoy_truck.json"
    mb.save(model_path)
    return model_path, tex_path


# ==============================================================================
# 5. SCRAP MINICOPTER (Minicoptero de Chatarra - 2 plazas, icónico de Rust)
# ==============================================================================
def build_scrap_minicopter() -> Tuple[Path, Path]:
    c = paint_rust_vehicle_atlas(
        seed=505,
        primary_body=(124, 92, 62),    # Welded scrap pipe brown-steel
        secondary_body=(86, 92, 96),   # Bare galvanized / rusted metal
        accent_color=(188, 64, 32),    # Industrial red-rust accent
        rust_level=0.35,
    )
    tex_path = TEX_ITEM_DIR / "vehicle_scrap_minicopter.png"
    c.save(tex_path)

    # Scale 3.4, translation [0, -16.8, 0] -> zero horizontal offset so rotor mast at (8, Y, 8)
    # aligns DEAD CENTER with the spinning rust_rotor entity!
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vehicle_scrap_minicopter", "particle": "rustcraft:item/vehicle_scrap_minicopter"},
        display=make_vehicle_display(scale=3.4, trans_x=0.0, trans_z=0.0, gui_scale=0.38),
        credit="PipirodMC RustCraft+ Custom 3D - Minicoptero de Chatarra",
    )

    body = c.region_uv("body", 0.5)
    body2 = c.region_uv("body2", 0.5)
    steel = c.region_uv("dark_steel", 0.5)
    leather = c.region_uv("leather", 0.5)
    hazard = c.region_uv("hazard", 0.5)
    fuel = c.region_uv("fuel_red", 0.5)
    exhaust = c.region_uv("exhaust", 0.5)
    hl = c.region_uv("headlight", 0.5)
    tl = c.region_uv("taillight", 0.5)

    # Dual metal landing skids touching Y = 0.0
    mb.box("skid_l", [-8.0, 0.0, 1.4], [14.5, 1.1, 2.7], steel)
    mb.box("skid_r", [-8.0, 0.0, 13.3], [14.5, 1.1, 14.6], steel)
    # Curved skid front tips
    mb.box("skid_tip_l", [-10.2, 0.8, 1.4], [-7.4, 1.9, 2.7], steel, rot=([-8.0, 0.8, 2.0], "z", -22.5))
    mb.box("skid_tip_r", [-10.2, 0.8, 13.3], [-7.4, 1.9, 14.6], steel, rot=([-8.0, 0.8, 14.0], "z", -22.5))
    # Crossbars & 4 angled support struts up to main frame (Y=3.2)
    mb.box("skid_strut_fl", [-3.2, 0.9, 1.8], [-2.0, 3.8, 3.2], steel, rot=([-2.6, 1.0, 2.4], "x", 22.5))
    mb.box("skid_strut_fr", [-3.2, 0.9, 12.8], [-2.0, 3.8, 14.2], steel, rot=([-2.6, 1.0, 13.6], "x", -22.5))
    mb.box("skid_strut_rl", [8.8, 0.9, 1.8], [10.0, 3.8, 3.2], steel, rot=([9.4, 1.0, 2.4], "x", 22.5))
    mb.box("skid_strut_rr", [8.8, 0.9, 12.8], [10.0, 3.8, 14.2], steel, rot=([9.4, 1.0, 13.6], "x", -22.5))
    mb.box("skid_cross_f", [-3.2, 2.6, 2.4], [-2.0, 3.6, 13.6], steel)
    mb.box("skid_cross_r", [8.8, 2.6, 2.4], [10.0, 3.6, 13.6], steel)

    # Open skeletal tubular cockpit floor & front nose footrest (-X FRONT)
    mb.box("floor_main", [-7.0, 3.0, 4.4], [11.2, 4.0, 11.6], body2)
    mb.box("nose_plate", [-9.4, 3.4, 5.2], [-6.6, 6.2, 10.8], hazard, rot=([-7.0, 3.6, 8.0], "z", 22.5))
    mb.box("nose_light", [-9.6, 4.2, 6.8], [-8.4, 5.8, 9.2], hl, shade=False)
    # Instrument panel & cyclic flight stick
    mb.box("dash_box", [-6.4, 6.0, 5.8], [-4.6, 7.8, 10.2], steel)
    mb.box("cyclic_stick", [-4.0, 4.0, 7.6], [-3.2, 8.6, 8.4], steel, rot=([-3.6, 4.0, 8.0], "z", -22.5))

    # 2 tandem seats (Front pilot + Rear passenger, classic Rust Minicopter!)
    mb.box("seat_front_b", [-2.2, 4.0, 5.4], [1.8, 5.2, 10.6], leather)
    mb.box("seat_front_k", [1.0, 5.0, 5.4], [2.2, 9.6, 10.6], leather)
    mb.box("seat_rear_b", [2.6, 4.0, 5.4], [6.6, 5.2, 10.6], leather)
    mb.box("seat_rear_k", [5.8, 5.0, 5.4], [7.0, 9.8, 10.6], leather)

    # Open tubular side safety bars (keep front sightline 100% clear for 1st-person flying!)
    mb.box("pipe_l_low", [-6.8, 3.6, 4.0], [10.8, 4.5, 4.8], body)
    mb.box("pipe_r_low", [-6.8, 3.6, 11.2], [10.8, 4.5, 12.0], body)
    mb.box("pipe_al", [-6.2, 4.2, 4.2], [-5.2, 10.6, 5.0], body, rot=([-5.7, 4.2, 4.6], "z", -45.0))
    mb.box("pipe_ar", [-6.2, 4.2, 11.0], [-5.2, 10.6, 11.8], body, rot=([-5.7, 4.2, 11.4], "z", -45.0))
    mb.box("pipe_top_l", [-0.6, 8.8, 4.2], [8.6, 9.6, 5.0], body)
    mb.box("pipe_top_r", [-0.6, 8.8, 11.0], [8.6, 9.6, 11.8], body)
    mb.box("pipe_post_l", [7.6, 4.2, 4.2], [8.6, 15.6, 5.0], steel)
    mb.box("pipe_post_r", [7.6, 4.2, 11.0], [8.6, 15.6, 11.8], steel)
    mb.box("pipe_top_hub_bar", [7.4, 15.2, 4.2], [8.6, 16.2, 11.8], steel)

    # Exposed rear scrap engine + red cylindrical fuel tank + twin exhausts + RAISED CENTRAL ROTOR MAST (top Y=19.2!)
    mb.box("engine_blk", [7.0, 4.0, 5.4], [12.0, 8.8, 10.6], exhaust)
    mb.box("fuel_tank_red", [8.0, 8.6, 5.0], [11.6, 11.6, 11.0], fuel)
    mb.box("exhaust_l", [10.4, 5.4, 3.8], [13.8, 6.8, 5.2], exhaust)
    mb.box("exhaust_r", [10.4, 5.4, 10.8], [13.8, 6.8, 12.2], exhaust)
    # Central Rotor Mast (X=7.2..8.8, Z=7.2..8.8, top at Y=19.2 so spinning rotor sits cleanly above pilot helmet!)
    mb.box("rotor_mast", [7.2, 8.4, 7.2], [8.8, 18.6, 8.8], steel)
    mb.box("rotor_collar", [6.6, 17.4, 6.6], [9.4, 19.2, 9.4], body2)

    # Skeletal welded truss tail boom (X=11.6..29.0) + vertical scrap tail fin + mini tail rotor
    mb.box("boom_top_l", [11.4, 8.4, 6.6], [28.4, 9.2, 7.3], body)
    mb.box("boom_top_r", [11.4, 8.4, 8.7], [28.4, 9.2, 9.4], body)
    mb.box("boom_bot", [11.4, 5.6, 7.5], [28.4, 6.5, 8.5], steel)
    for i, bx in enumerate([14.0, 18.0, 22.0, 26.0]):
        mb.box(f"boom_rib_{i}", [bx, 6.0, 6.8], [bx + 0.8, 9.0, 9.2], steel)
    # Vertical scrap tail fin with hazard stripes & red beacon light
    mb.box("tail_fin", [26.0, 6.2, 7.5], [29.8, 13.4, 8.5], hazard)
    mb.box("tail_horiz", [25.6, 7.6, 4.4], [27.8, 8.4, 11.6], body2)
    mb.box("tail_beacon", [27.4, 13.4, 7.4], [28.8, 14.6, 8.6], tl, shade=False)
    # Small side tail-rotor blades (static detail)
    mb.box("tail_rotor_hub", [27.4, 9.2, 8.5], [28.8, 10.6, 9.8], steel)
    mb.box("tail_rotor_b1", [27.7, 7.0, 9.3], [28.5, 12.8, 9.9], body2)
    mb.box("tail_rotor_b2", [25.2, 9.5, 9.3], [31.0, 10.3, 9.9], body2)

    model_path = VEHICLE_MODELS_DIR / "scrap_minicopter.json"
    mb.save(model_path)
    return model_path, tex_path


# ==============================================================================
# 6. RUST ROTOR (Helice custom giratoria para el Minicoptero, itemDamage 1058)
# ==============================================================================
def build_rust_rotor() -> Tuple[Path, Path]:
    c = paint_rust_vehicle_atlas(
        seed=606,
        primary_body=(72, 76, 82),
        secondary_body=(124, 92, 62),
        accent_color=(224, 174, 34),
        rust_level=0.30,
    )
    tex_path = TEX_ITEM_DIR / "vehicle_rust_rotor.png"
    c.save(tex_path)

    # Rotor sits centered at (8, 8, 8) -> head translation.y = +22.0 aligns flush on raised mast top (Y=19.2 -> +21.3)!
    mb = ModelBuilder(
        textures={"0": "rustcraft:item/vehicle_rust_rotor", "particle": "rustcraft:item/vehicle_rust_rotor"},
        display=make_vehicle_display(
            scale=3.8, trans_x=0.0, trans_z=0.0, gui_scale=0.36,
            gui_rot=(65, 45, 0), rot_y=0.0, trans_y_override=22.0
        ),
        credit="PipirodMC RustCraft+ Custom 3D - Helice de Chatarra",
    )

    steel = c.region_uv("dark_steel", 0.5)
    body = c.region_uv("body", 0.5)
    hazard = c.region_uv("hazard", 0.5)

    # Central bolted rotor hub
    mb.box("hub_cap", [6.2, 7.0, 6.2], [9.8, 9.2, 9.8], steel)
    mb.box("hub_nut", [7.0, 9.2, 7.0], [9.0, 10.0, 9.0], body)
    # Main 2-blade wide scrap steel rotor spanning X = -15.5 .. +31.5 (47 units -> ~7 blocks wingspan!)
    mb.box("blade_west", [-13.5, 7.7, 6.6], [6.4, 8.5, 9.4], body)
    mb.box("blade_east", [9.6, 7.7, 6.6], [29.5, 8.5, 9.4], body)
    # Yellow-black hazard safety tips on both ends of the blades!
    mb.box("tip_west", [-15.8, 7.7, 6.6], [-13.5, 8.5, 9.4], hazard)
    mb.box("tip_east", [29.5, 7.7, 6.6], [31.8, 8.5, 9.4], hazard)
    # Counterweight stabilizer bar perpendicular to main blades (classic gyrocopter detail!)
    mb.box("stab_bar", [7.5, 8.4, -2.0], [8.5, 9.0, 18.0], steel)
    mb.box("stab_w1", [7.0, 8.2, -3.5], [9.0, 9.3, -1.8], body)
    mb.box("stab_w2", [7.0, 8.2, 17.8], [9.0, 9.3, 19.5], body)

    model_path = VEHICLE_MODELS_DIR / "rust_rotor.json"
    mb.save(model_path)
    return model_path, tex_path


def wire_diamond_hoe() -> None:
    """Update diamond_hoe.json thresholds to point our 5 custom Rust vehicles + custom rotor."""
    dh_path = RP_ROOT.parent / "minecraft" / "items" / "diamond_hoe.json"
    data = json.loads(dh_path.read_text(encoding="utf-8"))
    entries = data["model"]["on_false"]["entries"]

    # Map existing MTVehicles damage slots -> our custom rustcraft:vehicle/* models
    replacements = {
        "minecraft:custom/vehicles/jeep_gold": "rustcraft:vehicle/scrap_buggy",          # itemDamage 1074
        "minecraft:custom/vehicles/motor_green": "rustcraft:vehicle/wasteland_moto",     # itemDamage 1037
        "minecraft:custom/vehicles/hotrod_army": "rustcraft:vehicle/armored_pickup",     # itemDamage 1164
        "minecraft:custom/vehicles/suv_brown": "rustcraft:vehicle/convoy_truck",         # itemDamage 1133
        "minecraft:custom/vehicles/apache_leaves": "rustcraft:vehicle/scrap_minicopter", # itemDamage 1182
        "minecraft:custom/vehicles/wieken_groot": "rustcraft:vehicle/rust_rotor",        # itemDamage 1058
        # Idempotency if already wired
        "rustcraft:vehicle/scrap_buggy": "rustcraft:vehicle/scrap_buggy",
        "rustcraft:vehicle/wasteland_moto": "rustcraft:vehicle/wasteland_moto",
        "rustcraft:vehicle/armored_pickup": "rustcraft:vehicle/armored_pickup",
        "rustcraft:vehicle/convoy_truck": "rustcraft:vehicle/convoy_truck",
        "rustcraft:vehicle/scrap_minicopter": "rustcraft:vehicle/scrap_minicopter",
        "rustcraft:vehicle/rust_rotor": "rustcraft:vehicle/rust_rotor",
    }

    matched = set()
    for entry in entries:
        cur = entry["model"]["model"]
        if cur in replacements:
            target = replacements[cur]
            entry["model"]["model"] = target
            matched.add(target)

    expected = {
        "rustcraft:vehicle/scrap_buggy",
        "rustcraft:vehicle/wasteland_moto",
        "rustcraft:vehicle/armored_pickup",
        "rustcraft:vehicle/convoy_truck",
        "rustcraft:vehicle/scrap_minicopter",
        "rustcraft:vehicle/rust_rotor",
    }
    missing = expected - matched
    if missing:
        raise RuntimeError(f"Missing expected slots in diamond_hoe.json: {missing}")

    dh_path.write_text(json.dumps(data, indent=4, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"Wired all 6 custom Rust vehicle models into {dh_path.name}")


def _read_rgba_png(path: Path) -> np.ndarray:
    """Minimal reader for uncompressed-filter-0 8-bit RGBA PNG written by model_lib.save_png."""
    import struct, zlib
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n"
    pos = 8
    w = h = 0
    idat = bytearray()
    while pos < len(data):
        length = struct.unpack(">I", data[pos:pos + 4])[0]
        ctype = data[pos + 4:pos + 8]
        chunk = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if ctype == b"IHDR":
            w, h = struct.unpack(">II", chunk[:8])
        elif ctype == b"IDAT":
            idat.extend(chunk)
        elif ctype == b"IEND":
            break
    raw = zlib.decompress(bytes(idat))
    stride = w * 4 + 1
    arr = np.zeros((h, w, 4), dtype=np.uint8)
    for y in range(h):
        row = raw[y * stride + 1:(y + 1) * stride]
        arr[y] = np.frombuffer(row, dtype=np.uint8).reshape((w, 4))
    return arr


def build_burnt_variant(vehicle_id: str, model_path: Path, tex_path: Path) -> None:
    """Create a charred-black wreck texture, model JSON, and 1.21.4+ item definition."""
    from model_lib import save_png

    # 1. Charred soot texture (preserve alpha=0 on clear windows!)
    arr = _read_rgba_png(tex_path).astype(np.float32)
    rng = np.random.default_rng(abs(hash(vehicle_id)) % 10000)
    rgb = arr[:, :, :3]
    alpha = arr[:, :, 3]
    luma = (0.299 * rgb[:, :, 0] + 0.587 * rgb[:, :, 1] + 0.114 * rgb[:, :, 2])
    charred = luma * 0.18 + 6.0 + rng.normal(0.0, 4.0, size=luma.shape)
    out = np.zeros_like(arr, dtype=np.uint8)
    out[:, :, 0] = np.clip(charred + 3.0, 0, 255).astype(np.uint8)   # tiny warm soot tint
    out[:, :, 1] = np.clip(charred, 0, 255).astype(np.uint8)
    out[:, :, 2] = np.clip(charred, 0, 255).astype(np.uint8)
    out[:, :, 3] = alpha.astype(np.uint8)

    # Subtle glowing ember flecks on opaque panels
    ember_mask = (alpha > 200) & (rng.random(size=luma.shape) < 0.012)
    out[ember_mask, 0] = 215
    out[ember_mask, 1] = 88
    out[ember_mask, 2] = 24

    burnt_tex = TEX_ITEM_DIR / f"vehicle_{vehicle_id}_burnt.png"
    save_png(burnt_tex, out)

    # 2. Burnt model JSON pointing to burnt texture
    data = json.loads(model_path.read_text(encoding="utf-8"))
    tex_ref = f"rustcraft:item/vehicle_{vehicle_id}_burnt"
    data["textures"] = {"0": tex_ref, "particle": tex_ref}
    data["credit"] = f"PipirodMC RustCraft+ Burnt Wreck - {vehicle_id}"
    burnt_model = VEHICLE_MODELS_DIR / f"{vehicle_id}_burnt.json"
    burnt_model.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    # 3. Item model definition for ItemMeta#setItemModel(new NamespacedKey("rustcraft", "<id>_burnt"))
    items_dir = RP_ROOT / "items"
    items_dir.mkdir(parents=True, exist_ok=True)
    item_def = {"model": {"type": "model", "model": f"rustcraft:vehicle/{vehicle_id}_burnt"}}
    (items_dir / f"{vehicle_id}_burnt.json").write_text(
        json.dumps(item_def, indent=2, ensure_ascii=False) + "\n", encoding="utf-8"
    )
    print(f"Built burnt wreck: {burnt_model.name} + {burnt_tex.name}")


def main() -> None:
    builders = [
        ("scrap_buggy", build_scrap_buggy),
        ("wasteland_moto", build_wasteland_moto),
        ("armored_pickup", build_armored_pickup),
        ("convoy_truck", build_convoy_truck),
        ("scrap_minicopter", build_scrap_minicopter),
        ("rust_rotor", build_rust_rotor),
    ]
    for vid, fn in builders:
        mp, tp = fn()
        data = json.loads(mp.read_text(encoding="utf-8"))
        print(f"Built {mp.name:24s} ({len(data['elements']):3d} elements) + {tp.name}")
        if vid != "rust_rotor":
            build_burnt_variant(vid, mp, tp)
    wire_diamond_hoe()


if __name__ == "__main__":
    main()
