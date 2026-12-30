"""
Extended 128x64 (2x HD) humanoid armor layers for the 5 Fallout & Rust sets:
1. power_t60   — Fallout T-60 Power Armor (blue-grey gunmetal steel, khaki trim, hydraulic abdomen, fusion pack)
2. vault_suit  — Fallout Vault 111 Suit (cobalt blue jumpsuit, golden-yellow stripe & back '111', brown leather boots/cuffs)
3. outlaw      — Wasteland Outlaw / The Ghoul (weathered brown duster coat, brass buttons, cartridge bandolier, pinstriped pants)
4. arctic_suit — Rust Arctic Research Suit (cobalt padded parka, fur collar, yellow climbing rope, radio, snow pants & boots)
5. roadsign    — Rust Roadsign Raider (dark hoodie, bolted red STOP sign chestplate, yellow roadsign back/kilt, tactical boots)
"""
from __future__ import annotations

import sys
from pathlib import Path
from typing import Tuple

sys.path.insert(0, str(Path(__file__).resolve().parent))
from build_armor_layers import ArmorCanvas, TEX_EQUIP_HUM, TEX_EQUIP_LEG
from model_lib import shade_color

RGB = Tuple[int, int, int]


# ══════════════════════════════════════════════════════════════════════════════
# 1. SERVOARMADURA T-60 (Fallout)
# ══════════════════════════════════════════════════════════════════════════════

T60_STEEL: RGB = (92, 100, 114)
T60_LIGHT: RGB = (144, 154, 168)
T60_DARK: RGB  = (42, 46, 54)
T60_KHAKI: RGB = (158, 146, 122)
T60_HYDR: RGB  = (112, 74, 52)
T60_GLOW: RGB  = (216, 238, 255)


def build_power_t60_humanoid() -> ArmorCanvas:
    c = ArmorCanvas(seed=3101)

    # Fallback helmet (0..64, 0..32)
    c.paint_metal_plate(16, 0, 16, 16, base=T60_STEEL, rust_amount=0.0, scratches=3, bevel=True)
    c.paint_metal_plate(32, 0, 16, 16, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
    for fx in (0, 16, 32, 48):
        c.paint_metal_plate(fx, 16, 16, 16, base=T60_STEEL, rust_amount=0.0, scratches=3, bevel=True)
    c.fill_rect(18, 21, 12, 3, (22, 26, 34))
    c.fill_rect(22, 25, 4, 5, T60_DARK)
    c.fill_rect(28, 18, 3, 3, T60_GLOW)

    # Torso shoulders & bottom
    c.paint_metal_plate(40, 32, 16, 8, base=T60_STEEL, rust_amount=0.0, scratches=3, bevel=True)
    c.fill_rect(44, 33, 8, 6, T60_DARK)
    c.paint_metal_plate(56, 32, 16, 8, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)

    # Sides (32 & 56): hydraulic frame + pistons + khaki side plates
    for sx in (32, 56):
        c.paint_metal_plate(sx, 40, 8, 24, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)
        c.paint_metal_plate(sx + 1, 41, 6, 9, base=T60_KHAKI, rust_amount=0.0, scratches=2, bevel=True)
        c.draw_rivet(sx + 2, 42, T60_DARK)
        c.draw_rivet(sx + 2, 47, T60_DARK)
        # Hydraulic hoses curving around waist
        c.paint_leather_wrap(sx + 1, 51, 6, 9, base=T60_HYDR, band_pitch=3, diagonal=True)
        c.paint_metal_plate(sx, 60, 8, 4, base=T60_STEEL, rust_amount=0.0, scratches=1, bevel=True)

    # FRONT TORSO (40, 40, 16, 24): Iconic T-60 angular chestplate + hydraulic ribcage
    c.paint_metal_plate(40, 40, 16, 24, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)
    # Recessed tan neck ring
    c.fill_rect(44, 40, 8, 2, T60_KHAKI)
    # Massive T-60 upper sculpted armor cuirass (y=42..51)
    c.paint_metal_plate(41, 42, 14, 9, base=T60_STEEL, rust_amount=0.0, scratches=5, bevel=True, brushed_dir="h")
    c.paint_metal_plate(43, 43, 10, 6, base=T60_LIGHT, rust_amount=0.0, scratches=3, bevel=True)
    # Signature khaki bolted chest-corner cheek plates (from reference!)
    c.paint_metal_plate(40, 45, 3, 5, base=T60_KHAKI, rust_amount=0.0, scratches=1, bevel=True)
    c.paint_metal_plate(53, 45, 3, 5, base=T60_KHAKI, rust_amount=0.0, scratches=1, bevel=True)
    c.set_px(41, 46, T60_DARK)
    c.set_px(41, 48, T60_DARK)
    c.set_px(54, 46, T60_DARK)
    c.set_px(54, 48, T60_DARK)
    # Twin intake vents under chest slab
    c.fill_rect(43, 50, 4, 2, (24, 26, 32))
    c.fill_rect(49, 50, 4, 2, (24, 26, 32))
    # Exposed hydraulic hoses on flanks + ribbed dark spine core in center abdomen (y=52..60)
    c.paint_leather_wrap(40, 52, 4, 8, base=T60_HYDR, band_pitch=3, diagonal=True)
    c.paint_leather_wrap(52, 52, 4, 8, base=T60_HYDR, band_pitch=3, diagonal=True)
    c.paint_metal_plate(45, 52, 6, 9, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
    for ry in (53, 55, 57, 59):
        c.fill_rect(46, ry, 4, 1, T60_STEEL)
    # Lower armored pelvic buckle & clamp
    c.paint_metal_plate(41, 60, 14, 4, base=T60_STEEL, rust_amount=0.0, scratches=2, bevel=True)
    c.fill_rect(46, 61, 4, 3, T60_LIGHT)

    # BACK TORSO (64, 40, 16, 24): Fusion Core housing, twin exhaust turbines & dorsal frame
    c.paint_metal_plate(64, 40, 16, 24, base=T60_STEEL, rust_amount=0.0, scratches=4, bevel=True)
    # Upper turbine wheel / valve ring
    c.paint_metal_plate(67, 42, 10, 8, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)
    c.fill_rect(69, 44, 6, 4, T60_LIGHT)
    c.fill_rect(70, 45, 4, 2, (28, 32, 38))
    # Fusion Core glowing slot (yellow/cyan core locked in center back)
    c.paint_metal_plate(68, 51, 8, 8, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
    c.fill_rect(70, 52, 4, 6, (218, 174, 42))
    c.fill_rect(71, 53, 2, 4, T60_GLOW)
    # Twin chrome dorsal hydraulic struts
    c.fill_rect(65, 44, 2, 16, T60_LIGHT)
    c.fill_rect(77, 44, 2, 16, T60_LIGHT)
    c.paint_metal_plate(64, 60, 16, 4, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)

    # ARMS (UV 80, 32): Massive T-60 pauldrons, khaki inner bracer panels & closed armored gauntlets
    c.paint_metal_plate(88, 32, 8, 8, base=T60_LIGHT, rust_amount=0.0, scratches=3, bevel=True)
    c.paint_metal_plate(96, 32, 8, 8, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
    for idx, ax in enumerate((80, 88, 96, 104)):
        # Massive shoulder pauldron (y=40..49)
        c.paint_metal_plate(ax, 40, 8, 9, base=T60_STEEL, rust_amount=0.0, scratches=3, bevel=True)
        c.fill_rect(ax, 48, 8, 1, T60_DARK)
        if idx == 0:
            c.paint_metal_plate(ax + 1, 41, 6, 5, base=T60_LIGHT, rust_amount=0.0, scratches=2, bevel=True)
            c.draw_rivet(ax + 1, 46, T60_DARK)
            c.draw_rivet(ax + 5, 46, T60_DARK)
        elif idx == 1:
            # Front shoulder circular intake vent (iconic T-60!)
            c.fill_rect(ax + 2, 45, 4, 3, (22, 24, 30))
            c.bevel_rect(ax + 2, 45, 4, 3, 1.3, 0.7)
        # Elbow hydraulic joint (y=49..52)
        c.paint_leather_wrap(ax, 49, 8, 3, base=T60_HYDR if idx != 0 else T60_DARK, band_pitch=2, diagonal=False)
        # Forearm vambrace with khaki trim strip (y=52..59)
        c.paint_metal_plate(ax, 52, 8, 7, base=T60_STEEL, rust_amount=0.0, scratches=2, bevel=True)
        if idx in (0, 1):
            c.fill_rect(ax + 5 if idx == 1 else ax + 1, 53, 2, 5, T60_KHAKI)
        # Closed armored mechanical gauntlet (y=59..64)
        c.paint_metal_plate(ax, 59, 8, 5, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)
        c.fill_rect(ax + 1, 61, 6, 2, T60_STEEL)

    # BOOTS (UV 0, 32): Heavy mechanical exo-boots with ribbed toe armor & ankle roll-bars
    c.paint_metal_plate(16, 32, 8, 8, base=(28, 30, 36), rust_amount=0.0, scratches=2, bevel=True)
    for idx, bx in enumerate((0, 8, 16, 24)):
        # Upper ankle armor bar (y=52..55)
        c.paint_metal_plate(bx, 52, 8, 3, base=T60_LIGHT, rust_amount=0.0, scratches=2, bevel=True)
        c.fill_rect(bx, 54, 8, 1, T60_DARK)
        # Heavy lower greave & armored foot chassis (y=55..61)
        c.paint_metal_plate(bx, 55, 8, 6, base=T60_STEEL, rust_amount=0.0, scratches=2, bevel=True)
        # Thick hydraulic boot tread (y=61..64)
        c.paint_metal_plate(bx, 61, 8, 3, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
        if idx == 1:
            # Ribbed heavy toe toes (3 vertical armor ridges like T-60!)
            for tx in (bx + 1, bx + 3, bx + 5):
                c.fill_rect(tx, 58, 1, 5, T60_LIGHT)
            c.fill_rect(bx + 1, 55, 6, 2, T60_DARK)
        elif idx == 0:
            # Side ankle servo disc
            c.fill_rect(bx + 2, 56, 4, 4, T60_DARK)
            c.fill_rect(bx + 3, 57, 2, 2, T60_LIGHT)

    return c


def build_power_t60_leggings() -> ArmorCanvas:
    c = ArmorCanvas(seed=3102)
    c.paint_metal_plate(56, 32, 16, 8, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        c.paint_metal_plate(bx, 53, bw, 5, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)
        c.paint_metal_plate(bx, 58, bw, 6, base=T60_STEEL, rust_amount=0.0, scratches=2, bevel=True)
    # Front armored codpiece & hydraulic groin pipes
    c.paint_metal_plate(45, 55, 6, 8, base=T60_LIGHT, rust_amount=0.0, scratches=2, bevel=True)
    c.paint_leather_wrap(41, 54, 4, 6, base=T60_HYDR, band_pitch=2, diagonal=False)
    c.paint_leather_wrap(51, 54, 4, 6, base=T60_HYDR, band_pitch=2, diagonal=False)

    # Legs: Heavy T-60 cuisses & slotted mechanical kneepads
    c.paint_metal_plate(8, 32, 8, 8, base=T60_DARK, rust_amount=0.0, scratches=1, bevel=True)
    for idx, lx in enumerate((0, 8, 16, 24)):
        c.paint_metal_plate(lx, 40, 8, 22, base=T60_STEEL, rust_amount=0.0, scratches=4, bevel=True, brushed_dir="v")
        c.fill_rect(lx, 47, 8, 1, T60_DARK)
        if idx == 1:
            # Front sculpted thigh bevel + signature T-60 slotted kneepad (y=48..55)
            c.paint_metal_plate(lx + 1, 41, 6, 6, base=T60_LIGHT, rust_amount=0.0, scratches=2, bevel=True)
            c.paint_metal_plate(lx + 1, 48, 6, 7, base=T60_DARK, rust_amount=0.0, scratches=2, bevel=True)
            for ky in (49, 51, 53):
                c.fill_rect(lx + 2, ky, 4, 1, T60_LIGHT)
        elif idx == 0:
            # Outer circular knee joint pivot + leg actuator
            c.fill_rect(lx + 2, 49, 4, 4, T60_DARK)
            c.fill_rect(lx + 3, 50, 2, 2, T60_KHAKI)
        elif idx == 2:
            c.darken_rect(lx, 40, 8, 22, (16, 18, 24), 0.28)
        elif idx == 3:
            # Back hydraulic knee cylinder
            c.fill_rect(lx + 2, 46, 4, 8, T60_DARK)
            c.fill_rect(lx + 3, 47, 2, 6, T60_HYDR)
    return c


# ══════════════════════════════════════════════════════════════════════════════
# 2. TRAJE DEL REFUGIO 111 (Fallout Vault Suit)
# ══════════════════════════════════════════════════════════════════════════════

VLT_BLUE: RGB    = (46, 86, 162)
VLT_BLUE_DK: RGB = (30, 58, 114)
VLT_GOLD: RGB    = (216, 174, 46)
VLT_LEATH: RGB   = (74, 54, 40)
VLT_METAL: RGB   = (126, 132, 140)


def build_vault_suit_humanoid() -> ArmorCanvas:
    c = ArmorCanvas(seed=3201)

    # Fallback helmet zone: subtle forehead goggles (transparent face!)
    for fx in (0, 16, 32, 48):
        c.fill_rect(fx, 19, 16, 2, VLT_LEATH)
    c.fill_rect(18, 18, 12, 4, VLT_METAL)
    c.paint_glass(19, 19, 4, 2, base=(52, 176, 192), frame=False)
    c.paint_glass(25, 19, 4, 2, base=(52, 176, 192), frame=False)

    # Torso shoulders & bottom
    c.fill_region_shaded(40, 32, 16, 8, VLT_BLUE, noise=3.5)
    c.fill_rect(44, 33, 8, 6, VLT_GOLD)
    c.fill_rect(45, 34, 6, 4, VLT_BLUE_DK)
    c.fill_region_shaded(56, 32, 16, 8, VLT_BLUE_DK, noise=3.0)

    # Sides (32 & 56): Cobalt jumpsuit with golden waist stripe
    for sx in (32, 56):
        c.fill_region_shaded(sx, 40, 8, 24, VLT_BLUE, v_grad=(1.06, 0.84), h_cyl=0.14, noise=3.5, grain_v=1.5)
        c.darken_rect(sx, 40, 8, 4, (16, 30, 62), 0.30)
        c.draw_seam_v(sx + 3, 42, 60, (22, 40, 82), (96, 138, 214))
        c.fill_region_shaded(sx, 60, 8, 3, VLT_GOLD, noise=3.5)

    # FRONT TORSO (40, 40, 16, 24): Iconic golden central zipper stripe + collar + Pip connector
    c.fill_region_shaded(40, 40, 16, 24, VLT_BLUE, v_grad=(1.10, 0.84), h_cyl=0.14, noise=3.5, grain_v=1.5)
    # Golden Vault collar trim
    c.fill_region_shaded(43, 40, 10, 3, VLT_GOLD, noise=3.5)
    c.fill_rect(45, 40, 6, 2, VLT_BLUE_DK)
    # Iconic wide vertical golden center band + dark zipper line
    c.fill_region_shaded(46, 42, 4, 21, VLT_GOLD, v_grad=(1.10, 0.86), noise=4.5)
    for zy in range(42, 62):
        c.set_px(47, zy, (96, 76, 24) if zy % 2 == 0 else (154, 122, 34))
    # Chest Vault-Tec metal plug on left pec & subtle button on right pec
    c.paint_metal_plate(51, 44, 3, 4, base=VLT_METAL, rust_amount=0.04, scratches=1, bevel=True)
    c.set_px(42, 45, VLT_METAL)
    # Anatomical chest/rib seam shading
    c.draw_seam_v(43, 46, 59, (24, 46, 94), (82, 124, 200))
    c.draw_seam_v(51, 49, 59, (24, 46, 94), (82, 124, 200))
    # Golden horizontal waist trim
    c.fill_region_shaded(40, 60, 16, 3, VLT_GOLD, noise=4.0)
    c.bevel_rect(40, 60, 16, 3, 1.15, 0.72)

    # BACK TORSO (64, 40, 16, 24): Crisp golden '111' Vault number!
    c.fill_region_shaded(64, 40, 16, 24, VLT_BLUE, v_grad=(1.08, 0.84), h_cyl=0.14, noise=3.5, grain_v=1.5)
    c.fill_region_shaded(67, 40, 10, 2, VLT_GOLD, noise=3.5)
    # Crisp 3-digit '111' centered at x=66..78, y=45..56
    for dx in (67, 71, 75):
        c.fill_rect(dx, 46, 2, 9, VLT_GOLD)
        c.set_px(dx - 1, 47, VLT_GOLD)
        c.fill_rect(dx - 1, 55, 4, 1, VLT_GOLD)
    c.add_noise(66, 45, 12, 12, strength=6.0)
    c.fill_region_shaded(64, 60, 16, 3, VLT_GOLD, noise=4.0)

    # ARMS (UV 80, 32): Cobalt fitted sleeves + dark brown leather wrist bracers/gloves
    c.fill_region_shaded(88, 32, 8, 8, VLT_BLUE, noise=3.5)
    c.fill_region_shaded(88, 35, 8, 2, VLT_GOLD, noise=3.5)
    c.paint_leather_wrap(96, 32, 8, 8, base=VLT_LEATH, band_pitch=3, diagonal=False)
    for idx, ax in enumerate((80, 88, 96, 104)):
        c.fill_region_shaded(ax, 40, 8, 16, VLT_BLUE, v_grad=(1.10, 0.84), h_cyl=0.15, noise=3.5)
        if idx == 0:
            # Thin golden shoulder stripe
            c.fill_region_shaded(ax + 3, 40, 2, 15, VLT_GOLD, noise=4.0)
        elif idx == 2:
            c.darken_rect(ax, 40, 8, 15, (14, 28, 58), 0.28)
        # Signature Vault 4 leather wrist bracer + fitted dark glove (y=55..64)
        c.paint_leather_wrap(ax, 55, 8, 9, base=VLT_LEATH, band_pitch=3, diagonal=False)
        c.bevel_rect(ax, 55, 8, 5, 1.16, 0.72)
        if idx == 0:
            # Tiny green Pip-Boy accent dial on wrist bracer!
            c.fill_rect(ax + 2, 56, 4, 3, (44, 52, 46))
            c.fill_rect(ax + 3, 57, 2, 1, (76, 242, 114))

    # BOOTS (UV 0, 32): Tall dark brown laced Vault combat boots
    c.paint_metal_plate(16, 32, 8, 8, base=(38, 30, 24), rust_amount=0.0, scratches=2, bevel=True)
    for idx, bx in enumerate((0, 8, 16, 24)):
        c.paint_leather_wrap(bx, 52, 8, 9, base=VLT_LEATH, band_pitch=3, diagonal=False)
        c.bevel_rect(bx, 52, 8, 9, 1.15, 0.72)
        c.fill_rect(bx, 61, 8, 3, (34, 28, 24))
        c.bevel_rect(bx, 61, 8, 3, 1.18, 0.65)
        if idx == 1:
            # Front boot laces
            for ly in range(53, 60, 2):
                c.fill_rect(bx + 3, ly, 2, 1, (118, 94, 72))
    return c


def build_vault_suit_leggings() -> ArmorCanvas:
    c = ArmorCanvas(seed=3202)
    c.fill_region_shaded(56, 32, 16, 8, VLT_BLUE_DK, noise=3.0)
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        c.fill_region_shaded(bx, 53, bw, 3, VLT_GOLD, noise=3.5)
        c.fill_region_shaded(bx, 56, bw, 8, VLT_BLUE, v_grad=(0.98, 0.80), h_cyl=0.14, noise=3.5)
    c.draw_buckle(46, 53, 4, 3, VLT_METAL)

    c.fill_region_shaded(8, 32, 8, 8, VLT_BLUE_DK, noise=3.0)
    for idx, lx in enumerate((0, 8, 16, 24)):
        c.fill_region_shaded(lx, 40, 8, 22, VLT_BLUE, v_grad=(1.06, 0.80), h_cyl=0.16, noise=3.5)
        # Subtle worn dust at knees/shins
        c.darken_rect(lx, 55, 8, 7, (76, 66, 52), 0.16)
        if idx == 0:
            c.fill_region_shaded(lx + 3, 40, 2, 21, VLT_GOLD, noise=4.0)
        elif idx == 1:
            # Contoured padded blue kneepads (matching Fallout 4 Vault suit)
            c.fill_region_shaded(lx + 1, 48, 6, 6, VLT_BLUE_DK, v_grad=(1.15, 0.85), noise=3.5)
            c.bevel_rect(lx + 1, 48, 6, 6, 1.18, 0.72)
        elif idx == 2:
            c.darken_rect(lx, 40, 8, 22, (16, 30, 62), 0.25)
    return c


# ══════════════════════════════════════════════════════════════════════════════
# 3. FORASTERO / EL NECRÓFAGO (Wasteland Outlaw — The Ghoul)
# ══════════════════════════════════════════════════════════════════════════════

OUT_COAT: RGB    = (94, 64, 44)
OUT_COAT_DK: RGB = (62, 40, 26)
OUT_VEST: RGB    = (66, 52, 42)
OUT_SHIRT: RGB   = (34, 48, 78)
OUT_BAND: RGB    = (118, 58, 34)
OUT_BRASS: RGB   = (208, 166, 64)
OUT_PANTS: RGB   = (46, 48, 52)
OUT_STRIPE: RGB  = (82, 86, 94)


def build_outlaw_humanoid() -> ArmorCanvas:
    c = ArmorCanvas(seed=3301)

    # Fallback helmet zone: cowboy hat brim high on head
    c.paint_leather_wrap(16, 0, 16, 16, base=OUT_COAT, band_pitch=4, diagonal=False)
    for fx in (0, 16, 32, 48):
        c.paint_leather_wrap(fx, 16, 16, 5, base=OUT_COAT, band_pitch=3, diagonal=False)
        c.fill_rect(fx, 20, 16, 2, OUT_COAT_DK)
    c.fill_rect(22, 19, 4, 2, OUT_BRASS)

    # Torso shoulders & bottom
    c.paint_leather_wrap(40, 32, 16, 8, base=OUT_COAT, band_pitch=4, diagonal=False)
    c.fill_rect(45, 33, 6, 6, OUT_SHIRT)
    c.paint_leather_wrap(56, 32, 16, 8, base=OUT_COAT_DK, band_pitch=4, diagonal=False)

    # Sides (32 & 56): Brown duster coat sides with waist belt
    for sx in (32, 56):
        c.fill_region_shaded(sx, 40, 8, 24, OUT_COAT, v_grad=(1.06, 0.80), h_cyl=0.14, noise=4.5, grain_v=2.0)
        c.darken_rect(sx, 40, 8, 4, (28, 18, 12), 0.30)
        c.paint_leather_wrap(sx, 58, 8, 4, base=OUT_COAT_DK, band_pitch=3, diagonal=False)

    # FRONT TORSO (40, 40, 16, 24): Open duster coat, navy shirt, leather vest, brass buttons & diagonal bandolier!
    c.fill_region_shaded(40, 40, 16, 24, OUT_COAT, v_grad=(1.08, 0.80), h_cyl=0.12, noise=4.5, grain_v=2.0)
    # Inner navy collared shirt & dark brown vest in center (x=45..51)
    c.fill_region_shaded(45, 40, 6, 21, OUT_VEST, v_grad=(1.08, 0.82), noise=3.5)
    c.fill_region_shaded(46, 40, 4, 6, OUT_SHIRT, noise=3.0)
    c.set_px(47, 42, OUT_BRASS)
    c.set_px(47, 45, OUT_BRASS)
    c.set_px(47, 51, OUT_BRASS)
    # Coat lapels & double-breasted brass buttons (x=43 and x=52)
    c.draw_seam_v(44, 41, 63, (34, 20, 12), (124, 88, 60))
    c.draw_seam_v(51, 41, 63, (34, 20, 12), (124, 88, 60))
    for by in (44, 48, 52, 56):
        c.set_px(42, by, OUT_BRASS)
        c.set_px(53, by, OUT_BRASS)
    # Diagonal leather bandolier with gleaming brass cartridges (top-left x=41,y=40 -> bottom-right x=55,y=56)
    for step in range(15):
        bx = 41 + step
        by = 40 + step
        c.fill_rect(bx, by, 2, 3, OUT_BAND)
        if step % 2 == 0 and step < 12:
            c.set_px(bx, by + 1, OUT_BRASS)
            c.set_px(bx + 1, by, (238, 202, 108))
    # Double outlaw waist belt with oval gold buckle (y=58..63)
    c.paint_leather_wrap(44, 58, 8, 5, base=OUT_COAT_DK, band_pitch=2, diagonal=False)
    c.draw_buckle(46, 58, 4, 3, OUT_BRASS)

    # BACK TORSO (64, 40, 16, 24): Duster back seam + back continuation of bandolier
    c.fill_region_shaded(64, 40, 16, 24, OUT_COAT, v_grad=(1.08, 0.78), h_cyl=0.14, noise=4.5, grain_v=2.0)
    c.draw_seam_v(71, 42, 64, (36, 22, 14), (118, 84, 58))
    # Back strap continuing diagonal bandolier
    for step in range(14):
        bx = 78 - step
        by = 40 + step
        c.fill_rect(bx, by, 2, 3, OUT_BAND)
    # Back coat cinch tab with 2 brass buttons
    c.fill_rect(67, 56, 10, 3, OUT_COAT_DK)
    c.set_px(68, 57, OUT_BRASS)
    c.set_px(75, 57, OUT_BRASS)

    # ARMS (UV 80, 32): Brown duster sleeves + fitted dark leather gunfighter gloves
    c.fill_region_shaded(88, 32, 8, 8, OUT_COAT, noise=4.0)
    c.paint_leather_wrap(96, 32, 8, 8, base=OUT_COAT_DK, band_pitch=3, diagonal=False)
    for idx, ax in enumerate((80, 88, 96, 104)):
        c.fill_region_shaded(ax, 40, 8, 18, OUT_COAT, v_grad=(1.08, 0.80), h_cyl=0.16, noise=4.5)
        # Elbow wrinkle & cuff fold
        c.darken_rect(ax, 49, 8, 2, (38, 24, 14), 0.35)
        c.fill_rect(ax, 56, 8, 2, OUT_COAT_DK)
        if idx == 0:
            c.set_px(ax + 4, 56, OUT_BRASS)  # Cuff button
        elif idx == 2:
            c.darken_rect(ax, 40, 8, 17, (28, 18, 10), 0.28)
        # Closed brown leather gloves (y=58..64)
        c.paint_leather_wrap(ax, 58, 8, 6, base=(72, 46, 30), band_pitch=3, diagonal=False)

    # BOOTS (UV 0, 32): Weathered leather cowboy boots with brass spurs
    c.paint_metal_plate(16, 32, 8, 8, base=(38, 26, 18), rust_amount=0.0, scratches=2, bevel=True)
    for idx, bx in enumerate((0, 8, 16, 24)):
        c.paint_leather_wrap(bx, 52, 8, 9, base=(86, 56, 34), band_pitch=4, diagonal=False)
        c.bevel_rect(bx, 52, 8, 9, 1.15, 0.72)
        c.fill_rect(bx, 61, 8, 3, (40, 26, 18))
        if idx == 3:
            # Back heel metallic spur!
            c.fill_rect(bx + 2, 59, 4, 2, OUT_BRASS)
        elif idx == 0:
            c.fill_rect(bx + 1, 59, 6, 1, OUT_COAT_DK)
            c.set_px(bx + 5, 59, OUT_BRASS)
    return c


def build_outlaw_leggings() -> ArmorCanvas:
    c = ArmorCanvas(seed=3302)
    c.paint_leather_wrap(56, 32, 16, 8, base=OUT_COAT_DK, band_pitch=3, diagonal=False)
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        c.paint_leather_wrap(bx, 53, bw, 5, base=OUT_COAT_DK, band_pitch=3, diagonal=False)
        c.fill_region_shaded(bx, 58, bw, 6, OUT_PANTS, noise=3.0)
    c.draw_buckle(46, 54, 4, 3, OUT_BRASS)

    # Legs: Pinstriped charcoal trousers in front, long tattered duster coat tails on sides & back + holster!
    c.fill_region_shaded(8, 32, 8, 8, OUT_PANTS, noise=3.0)
    for idx, lx in enumerate((0, 8, 16, 24)):
        if idx in (1, 2):
            # Front & inner: charcoal pinstriped outlaw trousers
            c.fill_region_shaded(lx, 40, 8, 22, OUT_PANTS, v_grad=(1.06, 0.80), h_cyl=0.14, noise=3.0)
            for sx in range(lx + 1, lx + 8, 2):
                for sy in range(40, 62):
                    c.blend_px(sx, sy, OUT_STRIPE, 0.55)
            # Duster coat split flaps framing outer edge of front leg
            if idx == 1:
                c.fill_region_shaded(lx, 40, 2, 19, OUT_COAT, v_grad=(1.04, 0.76), noise=4.0)
                c.fill_rect(lx, 59, 1, 2, OUT_COAT_DK)  # Tattered coat tip
                # Thigh holster strap & brass buckle
                c.fill_rect(lx + 1, 45, 7, 2, OUT_COAT_DK)
                c.set_px(lx + 4, 45, OUT_BRASS)
        else:
            # Outer (0) and Back (3): Long weathered brown duster coat tails with jagged tattered hem
            c.fill_region_shaded(lx, 40, 8, 18, OUT_COAT, v_grad=(1.06, 0.76), h_cyl=0.14, noise=4.5, grain_v=2.0)
            c.fill_region_shaded(lx, 58, 8, 4, OUT_PANTS, noise=3.0)
            # Tattered jagged coat tips overhanging trousers
            for tx in range(lx, lx + 8):
                drop = 3 if (tx % 3 == 0) else (1 if tx % 2 == 0 else 2)
                c.fill_rect(tx, 58, 1, drop, OUT_COAT_DK)
            if idx == 0:
                # Side leather pistol holster pouch!
                c.paint_leather_wrap(lx + 2, 42, 4, 8, base=(62, 34, 22), band_pitch=3, diagonal=False)
                c.set_px(lx + 4, 43, OUT_BRASS)
    return c


# ══════════════════════════════════════════════════════════════════════════════
# 4. TRAJE ÁRTICO (Rust Arctic Research Suit)
# ══════════════════════════════════════════════════════════════════════════════

ARC_BLUE: RGB    = (36, 76, 152)
ARC_BLUE_DK: RGB = (24, 50, 106)
ARC_BLACK: RGB   = (34, 38, 44)
ARC_GREY: RGB    = (74, 80, 88)
ARC_REFL: RGB    = (196, 206, 220)
ARC_ROPE: RGB    = (218, 178, 44)
ARC_FUR: RGB     = (198, 202, 208)
ARC_RADIO: RGB   = (146, 86, 46)


def build_arctic_suit_humanoid() -> ArmorCanvas:
    c = ArmorCanvas(seed=3401)

    # Fallback helmet zone: blue fur-lined arctic hood + dark ski goggles + thermal mask
    c.fill_region_shaded(16, 0, 16, 16, ARC_BLUE, noise=3.5)
    c.fill_region_shaded(32, 0, 16, 16, ARC_BLACK, noise=3.0)
    for fx in (0, 16, 32, 48):
        c.fill_region_shaded(fx, 16, 16, 16, ARC_BLUE, noise=3.5)
    # Front fur trim & thermal mask
    c.fill_region_shaded(17, 17, 14, 14, ARC_FUR, noise=10.0)
    c.fill_rect(19, 19, 10, 11, ARC_BLACK)
    c.paint_glass(20, 20, 8, 4, base=(44, 62, 82), frame=True)

    # Torso shoulders & bottom
    c.fill_region_shaded(40, 32, 16, 8, ARC_BLUE, noise=3.5)
    c.fill_region_shaded(44, 33, 8, 5, ARC_FUR, noise=9.0)
    c.fill_region_shaded(56, 32, 16, 8, ARC_BLACK, noise=3.0)

    # Sides (32 & 56): Quilted arctic parka with horizontal baffles & waist strap
    for sx in (32, 56):
        c.fill_region_shaded(sx, 40, 8, 24, ARC_BLUE, v_grad=(1.08, 0.82), h_cyl=0.14, noise=3.5)
        for qy in (45, 50, 55):
            c.draw_seam_h(sx, sx + 8, qy, (18, 34, 72), (76, 118, 198))
        c.fill_rect(sx, 57, 8, 3, ARC_BLACK)

    # FRONT TORSO (40, 40, 16, 24): Padded cobalt parka, fur collar, harness, yellow climbing rope & walkie-talkie!
    c.fill_region_shaded(40, 40, 16, 24, ARC_BLUE, v_grad=(1.10, 0.82), h_cyl=0.14, noise=3.5)
    # Horizontal quilted down-jacket baffles
    for qy in (45, 50, 55):
        c.draw_seam_h(40, 56, qy, (18, 34, 72), (78, 120, 204))
    # Fluffy grey-white fur hood collar around neck
    c.fill_region_shaded(43, 40, 10, 3, ARC_FUR, noise=11.0)
    # Black backpack harness straps
    c.paint_metal_plate(42, 42, 2, 20, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=False)
    c.paint_metal_plate(52, 42, 2, 20, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=False)
    # Iconic diagonal yellow braided climbing rope coiled across chest (from Rust Arctic Suit!)
    for step in range(12):
        rx = 43 + step
        ry = 43 + int(step * 0.85)
        c.fill_rect(rx, ry, 2, 3, ARC_ROPE if step % 2 == 0 else shade_color(ARC_ROPE, 0.82))
    # Black waist belt + orange-brown handheld radio with glowing green screen!
    c.paint_metal_plate(40, 57, 16, 3, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=True)
    c.fill_rect(46, 56, 4, 5, ARC_RADIO)
    c.bevel_rect(46, 56, 4, 5, 1.18, 0.72)
    c.fill_rect(47, 57, 2, 2, (82, 244, 134))  # Radio screen

    # BACK TORSO (64, 40, 16, 24): Polar expedition backpack + coiled yellow rope
    c.fill_region_shaded(64, 40, 16, 24, ARC_BLUE, v_grad=(1.08, 0.82), h_cyl=0.14, noise=3.5)
    c.paint_metal_plate(66, 42, 12, 15, base=ARC_BLACK, rust_amount=0.0, scratches=2, bevel=True)
    c.fill_region_shaded(67, 44, 10, 9, ARC_BLUE_DK, noise=3.5)
    c.fill_rect(67, 47, 10, 2, ARC_REFL)  # High-vis reflective backpack strip
    c.fill_rect(68, 53, 8, 3, ARC_ROPE)   # Stowed yellow rope roll at bottom of pack
    c.paint_metal_plate(64, 58, 16, 3, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=True)

    # ARMS (UV 80, 32): Cobalt parka sleeves, shoulder patch, reflective cuff & black thermal gloves
    c.fill_region_shaded(88, 32, 8, 8, ARC_BLUE, noise=3.5)
    c.paint_metal_plate(96, 32, 8, 8, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=True)
    for idx, ax in enumerate((80, 88, 96, 104)):
        c.fill_region_shaded(ax, 40, 8, 17, ARC_BLUE, v_grad=(1.10, 0.84), h_cyl=0.16, noise=3.5)
        for qy in (46, 52):
            c.draw_seam_h(ax, ax + 8, qy, (18, 34, 72), (76, 118, 198))
        # High-vis reflective white band on forearm
        c.fill_rect(ax, 53, 8, 2, ARC_REFL)
        # Heavy black thermal gloves (y=57..64)
        c.paint_metal_plate(ax, 57, 8, 7, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=True)
        if idx == 0:
            # Expedition shoulder patch + red/white stripe
            c.fill_rect(ax + 2, 41, 4, 4, ARC_REFL)
            c.fill_rect(ax + 3, 42, 2, 2, ARC_BLUE)
            c.fill_rect(ax + 2, 46, 4, 1, (192, 46, 42))
        elif idx == 2:
            c.darken_rect(ax, 40, 8, 16, (14, 28, 56), 0.28)

    # BOOTS (UV 0, 32): Heavy insulated polar snow boots
    c.paint_metal_plate(16, 32, 8, 8, base=(44, 48, 54), rust_amount=0.0, scratches=2, bevel=True)
    for idx, bx in enumerate((0, 8, 16, 24)):
        c.fill_region_shaded(bx, 52, 8, 3, ARC_GREY, noise=3.5)
        c.paint_metal_plate(bx, 55, 8, 6, base=(52, 48, 46), rust_amount=0.0, scratches=2, bevel=True)
        c.fill_rect(bx, 61, 8, 3, (30, 32, 36))
        c.fill_rect(bx, 62, 8, 1, ARC_REFL)  # Frosty light grip trim
        if idx == 1:
            for ly in (55, 57, 59):
                c.fill_rect(bx + 3, ly, 2, 1, ARC_REFL)
    return c


def build_arctic_suit_leggings() -> ArmorCanvas:
    c = ArmorCanvas(seed=3402)
    c.paint_metal_plate(56, 32, 16, 8, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=True)
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        c.paint_metal_plate(bx, 53, bw, 4, base=ARC_BLACK, rust_amount=0.0, scratches=1, bevel=True)
        c.fill_region_shaded(bx, 57, bw, 7, ARC_BLACK, v_grad=(1.05, 0.84), noise=3.5)
    c.draw_buckle(46, 53, 4, 3, ARC_REFL)

    # Legs: Charcoal insulated snow pants with reinforced grey knee & gaiter panels
    c.fill_region_shaded(8, 32, 8, 8, ARC_BLACK, noise=3.0)
    for idx, lx in enumerate((0, 8, 16, 24)):
        c.fill_region_shaded(lx, 40, 8, 15, ARC_BLACK, v_grad=(1.08, 0.84), h_cyl=0.14, noise=3.5)
        c.fill_region_shaded(lx, 55, 8, 7, ARC_GREY, v_grad=(1.04, 0.82), h_cyl=0.14, noise=3.5)
        if idx == 1:
            c.fill_region_shaded(lx + 1, 48, 6, 6, ARC_GREY, noise=3.5)
            c.bevel_rect(lx + 1, 48, 6, 6, 1.18, 0.72)
        elif idx == 0:
            c.fill_rect(lx + 3, 42, 2, 11, ARC_BLUE)  # Subtle cobalt piping on outer seam
    return c


# ══════════════════════════════════════════════════════════════════════════════
# 5. ROADSIGN RAIDER (Authentic Rust Open Roadsign Armor — shows player skin!)
# ══════════════════════════════════════════════════════════════════════════════

RS_RED: RGB      = (186, 36, 34)
RS_RED_DK: RGB   = (132, 26, 26)
RS_WHITE: RGB    = (224, 220, 212)
RS_GREEN: RGB    = (28, 126, 72)
RS_ORANGE: RGB   = (216, 134, 34)
RS_YELLOW: RGB   = (222, 182, 38)
RS_BLUE: RGB     = (44, 82, 152)
RS_STEEL: RGB    = (112, 118, 126)
RS_LEATH: RGB    = (104, 64, 38)
RS_DARK: RGB     = (28, 28, 32)


def build_roadsign_humanoid() -> ArmorCanvas:
    """Authentic Rust Roadsign Jacket: ONLY bolted signs & leather straps over transparent skin!"""
    c = ArmorCanvas(seed=3501)

    # Fallback helmet zone: open-face red Coffee Can (eyes & back of head transparent!)
    c.paint_metal_plate(16, 0, 16, 16, base=RS_RED, rust_amount=0.18, scratches=4, bevel=True)
    # Front top brow + red chin/mouth guard (leaving eyes y=21..25 transparent!)
    c.paint_metal_plate(17, 16, 14, 4, base=RS_RED, rust_amount=0.18, scratches=3, bevel=True)
    c.fill_rect(17, 20, 14, 1, RS_DARK)  # Forehead strap
    c.paint_metal_plate(18, 26, 12, 6, base=RS_RED, rust_amount=0.22, scratches=3, bevel=True)
    # Side vertical coffee-can strips
    c.paint_metal_plate(12, 16, 4, 15, base=RS_RED_DK, rust_amount=0.18, scratches=2, bevel=True)
    c.paint_metal_plate(32, 16, 4, 15, base=RS_RED_DK, rust_amount=0.18, scratches=2, bevel=True)

    # Torso top shoulders: ONLY leather harness straps (rest transparent!)
    c.paint_leather_wrap(42, 32, 3, 8, base=RS_LEATH, band_pitch=3, diagonal=False)
    c.paint_leather_wrap(51, 32, 3, 8, base=RS_LEATH, band_pitch=3, diagonal=False)

    # Torso sides (32 & 56): ONLY 2 leather fastening straps across transparent skin!
    for sx in (32, 56):
        c.paint_leather_wrap(sx, 45, 8, 3, base=RS_LEATH, band_pitch=3, diagonal=False)
        c.draw_buckle(sx + 2, 45, 4, 3, RS_STEEL)
        c.paint_leather_wrap(sx, 54, 8, 3, base=RS_LEATH, band_pitch=3, diagonal=False)

    # FRONT TORSO (40, 40, 16, 24): Authentic Rust Roadsign Jacket!
    # Transparent background so player's shirt/skin shows between & around the signs!
    # Leather shoulder harness straps
    c.paint_leather_wrap(42, 40, 2, 20, base=RS_LEATH, band_pitch=3, diagonal=False)
    c.paint_leather_wrap(52, 40, 2, 20, base=RS_LEATH, band_pitch=3, diagonal=False)
    # Left pec plate: White/Red 'DANGER / DO NOT ENTER' sign (x=40..48, y=44..52)
    c.paint_metal_plate(40, 44, 8, 8, base=RS_WHITE, rust_amount=0.12, scratches=3, bevel=True)
    c.fill_rect(41, 45, 6, 2, RS_RED)  # Red DANGER oval header
    c.fill_rect(41, 48, 6, 1, RS_DARK)
    c.fill_rect(41, 50, 5, 1, RS_DARK)
    # Right pec plate: Green street sign with white lettering (x=48..56, y=43..53)
    c.paint_metal_plate(48, 43, 8, 10, base=RS_GREEN, rust_amount=0.10, scratches=3, bevel=True)
    for gy in (45, 48, 51):
        c.fill_rect(49, gy, 6, 1, RS_WHITE)
    # Lower abdomen plate: Orange/Yellow roadsign with bold black left arrow '<-' (x=42..54, y=53..59)
    c.paint_metal_plate(42, 53, 12, 6, base=RS_ORANGE, rust_amount=0.16, scratches=3, bevel=True)
    c.bevel_rect(43, 54, 10, 4, 0.45, 0.45)
    c.fill_rect(45, 55, 7, 2, RS_DARK)  # Arrow shaft
    c.fill_rect(44, 55, 2, 2, RS_DARK)
    c.set_px(46, 54, RS_DARK)
    c.set_px(46, 57, RS_DARK)
    # Bottom waist leather strap
    c.paint_leather_wrap(41, 59, 14, 2, base=RS_LEATH, band_pitch=3, diagonal=False)

    # BACK TORSO (64, 40, 16, 24): Authentic Rust huge RED 'STOP' sign on back over transparent skin!
    c.paint_leather_wrap(66, 40, 2, 20, base=RS_LEATH, band_pitch=3, diagonal=False)
    c.paint_leather_wrap(76, 40, 2, 20, base=RS_LEATH, band_pitch=3, diagonal=False)
    # Big battered red STOP sign across shoulder blades (x=65..79, y=43..53)
    c.paint_metal_plate(65, 43, 14, 10, base=RS_RED, rust_amount=0.16, scratches=4, bevel=True)
    for cx, cy in ((65, 43), (78, 43), (65, 52), (78, 52)):
        c.set_px(cx, cy, (0, 0, 0, 0))
    # Crisp white border & stylized 'STOP' bars
    c.fill_rect(67, 44, 10, 1, RS_WHITE)
    c.fill_rect(67, 51, 10, 1, RS_WHITE)
    for sx in (67, 70, 73, 76):
        c.fill_rect(sx, 46, 2, 4, RS_WHITE)
    c.set_px(68, 47, RS_RED)
    c.set_px(74, 47, RS_RED)
    # Lower small red lumbar sign plate (x=68..76, y=54..58)
    c.paint_metal_plate(68, 54, 8, 4, base=RS_RED, rust_amount=0.18, scratches=2, bevel=True)
    c.paint_leather_wrap(65, 58, 14, 2, base=RS_LEATH, band_pitch=3, diagonal=False)

    # ARMS (UV 80, 32): ONLY shoulder roadsign pauldrons! Lower arms stay TRANSPARENT so skin shows!
    # Top shoulder cap (88, 32, 8, 8): white/red cut roadsign plate
    c.paint_metal_plate(88, 32, 8, 8, base=RS_RED, rust_amount=0.16, scratches=3, bevel=True)
    c.fill_rect(89, 34, 6, 4, RS_WHITE)
    c.fill_rect(90, 35, 4, 2, RS_RED)
    # Bottom wrist cap (96, 32, 8, 8) left transparent!
    for idx, ax in enumerate((80, 88, 96, 104)):
        if idx in (0, 1, 3):
            # Curved roadsign shoulder pad ONLY on upper shoulder (y=40..47)
            c.paint_metal_plate(ax, 40, 8, 6, base=RS_RED if idx != 0 else RS_WHITE,
                                rust_amount=0.16, scratches=3, bevel=True)
            if idx == 0:
                # Outer shoulder: white 'ANY TIME' + yellow warning triangle below!
                c.fill_rect(ax + 1, 42, 6, 1, RS_RED)
                c.fill_rect(ax + 1, 44, 5, 1, RS_DARK)
                c.paint_metal_plate(ax + 1, 46, 6, 4, base=RS_YELLOW, rust_amount=0.14, scratches=2, bevel=True)
                c.fill_rect(ax + 3, 47, 2, 2, RS_DARK)
            elif idx == 1:
                c.fill_rect(ax + 1, 42, 6, 2, RS_WHITE)
            # Single leather strap holding shoulder pad
            c.fill_rect(ax, 46 if idx != 0 else 50, 8, 1, RS_LEATH)
        else:
            # Inner arm: just thin leather strap at armpit
            c.fill_rect(ax, 45, 8, 2, RS_LEATH)

    # BOOTS (UV 0, 32): Compact tactical roadsign boots (y=54..64)
    c.paint_metal_plate(16, 32, 8, 8, base=(30, 30, 34), rust_amount=0.0, scratches=2, bevel=True)
    for idx, bx in enumerate((0, 8, 16, 24)):
        c.paint_leather_wrap(bx, 54, 8, 7, base=(52, 42, 36), band_pitch=3, diagonal=False)
        c.fill_rect(bx, 61, 8, 3, (26, 26, 30))
        if idx == 1:
            c.paint_metal_plate(bx + 1, 58, 6, 3, base=RS_STEEL, rust_amount=0.16, scratches=2, bevel=True)
            c.fill_rect(bx + 2, 55, 4, 2, RS_RED)
        elif idx == 0:
            c.draw_buckle(bx + 2, 56, 4, 2, RS_STEEL)
    return c


def build_roadsign_leggings() -> ArmorCanvas:
    """Authentic Rust Roadsign Kilt: Green street-sign belt & hanging hip plates over TRANSPARENT legs!"""
    c = ArmorCanvas(seed=3502)
    # Waist belt ONLY (y=54..61), leaving lower pelvis & legs TRANSPARENT so skin shows!
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        # Green street sign waist band
        c.paint_metal_plate(bx, 54, bw, 4, base=RS_GREEN, rust_amount=0.12, scratches=2, bevel=True)
        c.fill_rect(bx + 1, 55, max(1, bw - 2), 1, RS_WHITE)
        # Double crossed leather kilt belt below
        c.paint_leather_wrap(bx, 58, bw, 3, base=RS_LEATH, band_pitch=3, diagonal=False)
    c.draw_buckle(46, 58, 4, 3, RS_STEEL)

    # Legs: TRANSPARENT skin everywhere EXCEPT hanging outer-hip roadsign plates (idx==0) & leather strap!
    for idx, lx in enumerate((0, 8, 16, 24)):
        if idx == 0:
            # Outer hip hanging plates: Blue/White 'PARKING' + White/Red 'ZONE' (y=40..52)
            c.paint_metal_plate(lx + 1, 40, 6, 6, base=RS_BLUE, rust_amount=0.12, scratches=2, bevel=True)
            c.fill_rect(lx + 2, 41, 4, 4, RS_WHITE)
            c.fill_rect(lx + 3, 42, 2, 2, RS_BLUE)
            c.paint_metal_plate(lx + 1, 46, 6, 6, base=RS_WHITE, rust_amount=0.14, scratches=2, bevel=True)
            c.fill_rect(lx + 2, 47, 4, 1, RS_RED)
            c.fill_rect(lx + 2, 49, 4, 1, RS_DARK)
            c.fill_rect(lx + 2, 51, 4, 1, RS_RED)
        elif idx in (1, 3):
            # Subtle leather thigh strap + edge of hanging hip plate
            c.fill_rect(lx, 41, 8, 2, RS_LEATH)
            if idx == 1:
                c.paint_metal_plate(lx, 41, 2, 9, base=RS_WHITE, rust_amount=0.12, scratches=1, bevel=False)
                c.fill_rect(lx, 42, 1, 3, RS_BLUE)
            else:
                c.paint_metal_plate(lx + 6, 41, 2, 9, base=RS_WHITE, rust_amount=0.12, scratches=1, bevel=False)
                c.fill_rect(lx + 7, 47, 1, 3, RS_RED)
    return c


def build_all() -> None:
    TEX_EQUIP_HUM.mkdir(parents=True, exist_ok=True)
    TEX_EQUIP_LEG.mkdir(parents=True, exist_ok=True)

    outputs = [
        (TEX_EQUIP_HUM / "power_t60.png",   build_power_t60_humanoid()),
        (TEX_EQUIP_LEG / "power_t60.png",   build_power_t60_leggings()),
        (TEX_EQUIP_HUM / "vault_suit.png",  build_vault_suit_humanoid()),
        (TEX_EQUIP_LEG / "vault_suit.png",  build_vault_suit_leggings()),
        (TEX_EQUIP_HUM / "outlaw.png",      build_outlaw_humanoid()),
        (TEX_EQUIP_LEG / "outlaw.png",      build_outlaw_leggings()),
        (TEX_EQUIP_HUM / "arctic_suit.png", build_arctic_suit_humanoid()),
        (TEX_EQUIP_LEG / "arctic_suit.png", build_arctic_suit_leggings()),
        (TEX_EQUIP_HUM / "roadsign.png",    build_roadsign_humanoid()),
        (TEX_EQUIP_LEG / "roadsign.png",    build_roadsign_leggings()),
    ]
    for path, canvas in outputs:
        canvas.save(path)
        print(f"Saved {path} ({canvas.w}x{canvas.h})")


if __name__ == "__main__":
    build_all()
