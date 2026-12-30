"""
Procedural 128x64 (2x HD) humanoid armor layer generator for RustCraft+ Hazmat & Scrap sets.
Matches the exact materials, palettes, weathering and silhouette language of:
- m06_hazmat_mask.py (NBC industrial yellow rubberized suit, black gaskets/straps, steel buckles, rad badge, red valve, green LED)
- m07_scrap_helmet.py (hammered dark steel, oxidized welded rust plates, gunmetal, brass rivets, hazard stripes, stitched leather)

Generates 4 PNGs:
- textures/entity/equipment/humanoid/hazmat.png
- textures/entity/equipment/humanoid_leggings/hazmat.png
- textures/entity/equipment/humanoid/scrap.png
- textures/entity/equipment/humanoid_leggings/scrap.png
"""
from __future__ import annotations

import math
import sys
from pathlib import Path
from typing import Tuple

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import RP_ROOT, TextureCanvas, _clamp8, lerp_color, shade_color

TEX_EQUIP_HUM = RP_ROOT / "textures" / "entity" / "equipment" / "humanoid"
TEX_EQUIP_LEG = RP_ROOT / "textures" / "entity" / "equipment" / "humanoid_leggings"

RGB = Tuple[int, int, int]
TRANSPARENT = (0, 0, 0, 0)


class ArmorCanvas(TextureCanvas):
    """128x64 RGBA armor texture canvas (2x vanilla UV layout) with transparent background."""

    def __init__(self, seed: int):
        super().__init__(width=128, height=64, seed=seed, bg=TRANSPARENT)

    def fill_region_shaded(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        base: RGB,
        v_grad: Tuple[float, float] = (1.10, 0.84),
        h_cyl: float = 0.14,
        noise: float = 4.0,
        grain_v: float = 0.0,
        grain_h: float = 0.0,
    ) -> None:
        """Fill a UV face with vertical lighting, subtle cylindrical falloff and micro-texture."""
        for py in range(h):
            tv = py / max(1, h - 1)
            vf = v_grad[0] + (v_grad[1] - v_grad[0]) * tv
            h_streak = float(self.rng.normal(0.0, grain_h)) if grain_h > 0 else 0.0
            for px in range(w):
                th = abs((px / max(1, w - 1)) - 0.5) * 2.0
                hf = 1.0 + h_cyl * (0.45 - th * th)
                v_streak = float(self.rng.normal(0.0, grain_v)) if grain_v > 0 else 0.0
                n = float(self.rng.normal(0.0, noise)) + h_streak + v_streak
                c = shade_color(base, vf * hf)
                self.set_px(x + px, y + py, (_clamp8(c[0] + n), _clamp8(c[1] + n), _clamp8(c[2] + n)))

    def darken_rect(self, x: int, y: int, w: int, h: int, color: RGB, alpha: float) -> None:
        for py in range(y, y + h):
            for px in range(x, x + w):
                if 0 <= px < self.w and 0 <= py < self.h and self.img[py, px, 3] > 0:
                    self.blend_px(px, py, color, alpha)

    def draw_seam_v(self, x: int, y0: int, y1: int, dark: RGB = (92, 68, 18), light: RGB = (248, 214, 86)) -> None:
        for y in range(y0, y1):
            self.blend_px(x, y, dark, 0.65)
            self.blend_px(x + 1, y, light, 0.35)

    def draw_seam_h(self, x0: int, x1: int, y: int, dark: RGB = (92, 68, 18), light: RGB = (248, 214, 86)) -> None:
        for x in range(x0, x1):
            self.blend_px(x, y, dark, 0.65)
            self.blend_px(x, y + 1, light, 0.35)

    def draw_trefoil(self, cx: int, cy: int, color: RGB = (22, 22, 26)) -> None:
        """Crisp 7x7 radiation trefoil emblem."""
        self.set_px(cx, cy, color)
        # Top-left blade
        self.fill_rect(cx - 3, cy - 3, 2, 2, color)
        self.set_px(cx - 1, cy - 2, color)
        # Top-right blade
        self.fill_rect(cx + 2, cy - 3, 2, 2, color)
        self.set_px(cx + 1, cy - 2, color)
        # Bottom blade
        self.fill_rect(cx - 1, cy + 2, 3, 2, color)
        self.set_px(cx, cy + 1, color)

    def draw_buckle(self, x: int, y: int, w: int = 4, h: int = 3, steel: RGB = (132, 140, 152)) -> None:
        self.fill_rect(x, y, w, h, steel)
        self.bevel_rect(x, y, w, h, 1.25, 0.65)
        if w >= 4 and h >= 3:
            self.fill_rect(x + 1, y + 1, w - 2, h - 2, (36, 40, 46))
            self.set_px(x + w // 2, y + 1, shade_color(steel, 1.25))

    def draw_stitch_line_h(self, x0: int, x1: int, y: int, thread: RGB = (156, 118, 72)) -> None:
        for x in range(x0, x1, 2):
            self.blend_px(x, y, thread, 0.8)
            self.blend_px(x + 1, y, (38, 22, 12), 0.55)

    def draw_weld_line_v(self, x: int, y0: int, y1: int) -> None:
        for y in range(y0, y1):
            self.set_px(x, y, (42, 34, 30))
            self.set_px(x + 1, y, (176, 144, 108) if y % 2 == 0 else (112, 82, 58))

    def draw_weld_line_h(self, x0: int, x1: int, y: int) -> None:
        for x in range(x0, x1):
            self.set_px(x, y, (42, 34, 30))
            self.set_px(x, y + 1, (176, 144, 108) if x % 2 == 0 else (112, 82, 58))

    def draw_brass_rivet(self, x: int, y: int) -> None:
        self.set_px(x, y, (232, 188, 92))
        self.set_px(x + 1, y, (174, 128, 54))
        self.set_px(x, y + 1, (156, 112, 46))
        self.set_px(x + 1, y + 1, (68, 48, 22))


# ══════════════════════════════════════════════════════════════════════════════
# SET 1: HAZMAT SUIT (NBC Industrial — matches m06_hazmat_mask.py)
# ══════════════════════════════════════════════════════════════════════════════

HAZ_YELLOW: RGB = (222, 174, 34)
HAZ_YELLOW_DK: RGB = (186, 140, 24)
HAZ_RUBBER: RGB = (40, 44, 50)
HAZ_RUBBER_LT: RGB = (62, 68, 76)
HAZ_STEEL: RGB = (128, 136, 146)
HAZ_RED: RGB = (186, 54, 38)
HAZ_LED: RGB = (56, 236, 98)
HAZ_CANISTER: RGB = (56, 66, 54)
HAZ_VISOR: RGB = (38, 138, 164)


def build_hazmat_humanoid() -> ArmorCanvas:
    """Layer 1 (128x64): Hazmat Chestplate, Sleeves+Gloves, Boots, plus coherent Helmet fallback."""
    c = ArmorCanvas(seed=1601)

    # ── 0. FALLBACK HELMET ZONE (0..64, 0..32) ───────────────────────────
    # Clean matching yellow hood + dark visor + red valve for legacy/Bedrock fallback
    c.fill_region_shaded(16, 0, 16, 16, HAZ_YELLOW, noise=3.5)   # Top
    c.fill_region_shaded(32, 0, 16, 16, HAZ_RUBBER, noise=3.0)   # Bottom
    for fx in (0, 16, 32, 48):
        c.fill_region_shaded(fx, 16, 16, 16, HAZ_YELLOW, noise=3.5)
        c.fill_rect(fx, 29, 16, 3, HAZ_RUBBER)  # Neck collar
        c.fill_rect(fx, 22, 16, 2, HAZ_RUBBER)  # Side strap
    # Front visor (16..32, 16..32)
    c.fill_rect(18, 19, 12, 7, HAZ_RUBBER)
    c.paint_glass(19, 20, 10, 5, base=HAZ_VISOR, frame=True)
    c.fill_rect(21, 26, 6, 5, HAZ_RUBBER)
    c.fill_rect(23, 27, 2, 2, HAZ_RED)
    # Side rad badges
    c.draw_trefoil(7, 23)
    c.draw_trefoil(39, 23)

    # ── 1. CHESTPLATE TORSO (UV origin 32, 32; size 8x12x4 @ 2x -> 16x24x8)
    # Top shoulders: (40, 32, 16, 8)
    c.fill_region_shaded(40, 32, 16, 8, HAZ_YELLOW, v_grad=(1.06, 0.96), h_cyl=0.06, noise=3.5)
    c.fill_rect(43, 32, 3, 8, HAZ_RUBBER)   # Left harness strap over shoulder
    c.fill_rect(50, 32, 3, 8, HAZ_RUBBER)   # Right harness strap over shoulder
    c.fill_rect(46, 33, 4, 6, HAZ_RUBBER)   # Sealed neck ring collar
    c.bevel_rect(46, 33, 4, 6, 0.85, 1.15)
    # Bottom torso edge: (56, 32, 16, 8)
    c.fill_region_shaded(56, 32, 16, 8, HAZ_RUBBER, v_grad=(0.95, 0.80), noise=2.5)

    # Right side (32, 40, 8, 24) & Left side (56, 40, 8, 24)
    for sx in (32, 56):
        c.fill_region_shaded(sx, 40, 8, 24, HAZ_YELLOW, v_grad=(1.05, 0.82), h_cyl=0.16, noise=3.5, grain_v=2.0)
        c.darken_rect(sx, 40, 8, 4, (54, 44, 18), 0.30)  # Underarm AO
        c.draw_seam_v(sx + 3, 41, 61)
        # Side rubber rib belt + steel adjuster
        c.fill_rect(sx, 58, 8, 4, HAZ_RUBBER)
        c.bevel_rect(sx, 58, 8, 4, 1.15, 0.72)
        c.draw_buckle(sx + 2, 58, 4, 3, HAZ_STEEL)
        # Bottom hem trim
        c.fill_rect(sx, 62, 8, 2, (30, 34, 40))

    # FRONT TORSO: (40, 40, 16, 24)
    c.fill_region_shaded(40, 40, 16, 24, HAZ_YELLOW, v_grad=(1.12, 0.84), h_cyl=0.14, noise=3.5, grain_v=2.0)
    # Sealed ribbed neck collar at top
    c.fill_rect(44, 40, 8, 3, HAZ_RUBBER)
    c.draw_seam_h(44, 52, 41, (22, 24, 28), (78, 84, 92))
    c.bevel_rect(44, 40, 8, 3, 1.18, 0.68)
    # Center heat-welded zipper flap running down front
    c.fill_rect(47, 43, 2, 18, (152, 114, 22))
    for zy in range(44, 60, 2):
        c.set_px(47, zy, (62, 50, 22))
        c.set_px(48, zy, (242, 206, 78))
    # Dual vertical rubber harness straps
    for hx in (43, 50):
        c.paint_metal_plate(hx, 40, 3, 22, base=HAZ_RUBBER, rust_amount=0.0, scratches=1, bevel=True, brushed_dir="v")
        c.draw_buckle(hx, 44, 3, 3, HAZ_STEEL)
        c.draw_buckle(hx, 55, 3, 3, HAZ_STEEL)
    # Cross chest strap + NBC dosimeter/telemetry chest box
    c.fill_rect(43, 48, 10, 5, HAZ_RUBBER)
    c.bevel_rect(43, 48, 10, 5, 1.16, 0.68)
    # Recessed dark screen with crisp green dosimeter LED & red status pip
    c.fill_rect(45, 49, 6, 3, (20, 24, 28))
    c.fill_rect(46, 50, 3, 1, HAZ_LED)
    c.set_px(47, 50, (186, 255, 198))  # LED bright core
    c.set_px(50, 50, HAZ_RED)
    # Steel corner bolts on chest unit
    for bx, by in ((44, 48), (51, 48), (44, 52), (51, 52)):
        c.set_px(bx, by, (158, 166, 178))
    # Subtle grime / creases near waist & bottom sealed belt
    c.darken_rect(40, 56, 16, 4, (74, 58, 22), 0.22)
    c.paint_metal_plate(40, 59, 16, 5, base=HAZ_RUBBER, rust_amount=0.0, scratches=2, bevel=True, brushed_dir="h")
    c.draw_buckle(46, 60, 4, 3, HAZ_STEEL)

    # BACK TORSO: (64, 40, 16, 24) — Compact NBC air tank & rad badge
    c.fill_region_shaded(64, 40, 16, 24, HAZ_YELLOW, v_grad=(1.08, 0.82), h_cyl=0.14, noise=3.5, grain_v=2.0)
    # Harness shoulder straps wrapping onto back
    c.paint_metal_plate(67, 40, 2, 22, base=HAZ_RUBBER, rust_amount=0.0, scratches=1, bevel=False)
    c.paint_metal_plate(75, 40, 2, 22, base=HAZ_RUBBER, rust_amount=0.0, scratches=1, bevel=False)
    # Back compact dual-cylinder air pack / scrubber housing
    c.paint_metal_plate(67, 43, 10, 13, base=HAZ_CANISTER, rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v")
    # Vertical center groove separating twin cells
    for y in range(44, 55):
        c.set_px(71, y, (26, 30, 28))
        c.set_px(72, y, (26, 30, 28))
    # Yellow chemical rating band across back pack
    c.fill_rect(68, 49, 8, 2, HAZ_YELLOW)
    c.add_noise(68, 49, 8, 2, strength=6.0)
    # Steel top collar + red pressure valve cap at top of pack
    c.fill_rect(69, 41, 6, 2, HAZ_STEEL)
    c.bevel_rect(69, 41, 6, 2, 1.22, 0.72)
    c.fill_rect(71, 41, 2, 2, HAZ_RED)
    # Lower rubber harness belt on back
    c.paint_metal_plate(64, 59, 16, 5, base=HAZ_RUBBER, rust_amount=0.0, scratches=2, bevel=True, brushed_dir="h")
    c.draw_buckle(70, 60, 4, 3, HAZ_STEEL)

    # ── 2. ARMS / SLEEVES + SEALED RUBBER GLOVES (UV origin 80, 32; 8x24x8)
    # Top shoulder cap: (88, 32, 8, 8)
    c.fill_region_shaded(88, 32, 8, 8, HAZ_YELLOW, v_grad=(1.12, 0.96), h_cyl=0.10, noise=3.5)
    c.bevel_rect(88, 32, 8, 8, 1.15, 0.80)
    c.fill_rect(88, 35, 8, 2, HAZ_RUBBER)  # Shoulder reinforcement band
    # Bottom glove palm/end: (96, 32, 8, 8)
    c.fill_region_shaded(96, 32, 8, 8, HAZ_RUBBER, v_grad=(0.95, 0.78), noise=2.5)

    # 4 arm faces: Outer (80), Front (88), Inner (96), Back (104), y=40..64
    for idx, ax in enumerate((80, 88, 96, 104)):
        # Yellow sleeve from shoulder down to wrist (y=40..57)
        c.fill_region_shaded(ax, 40, 8, 17, HAZ_YELLOW, v_grad=(1.10, 0.86), h_cyl=0.16, noise=3.5, grain_v=1.5)
        # Elbow dark reinforcement seam/pad (y=49..52)
        c.darken_rect(ax, 49, 8, 3, (124, 92, 18), 0.35)
        c.draw_seam_h(ax, ax + 8, 50)
        # Sealed steel wrist clamping ring (y=56..58)
        c.paint_metal_plate(ax, 56, 8, 2, base=HAZ_STEEL, rust_amount=0.0, scratches=1, bevel=False)
        # Heavy black chemical rubber gauntlet glove (y=58..64)
        c.paint_metal_plate(ax, 58, 8, 6, base=HAZ_RUBBER, rust_amount=0.0, scratches=1, bevel=True, brushed_dir="h")
        # Ribbed cuff detail on glove
        c.draw_seam_h(ax + 1, ax + 7, 60, (20, 22, 26), (76, 82, 92))
        if idx == 0:
            # Outer upper arm: iconic yellow-on-black radiation trefoil shoulder patch!
            c.fill_rect(ax + 1, 41, 6, 8, HAZ_RUBBER)
            c.fill_rect(ax + 1, 42, 6, 6, (232, 184, 38))
            c.draw_trefoil(ax + 4, 44)
        elif idx == 2:
            # Inner arm shadow (underarm AO)
            c.darken_rect(ax, 40, 8, 16, (56, 44, 16), 0.28)

    # ── 3. BOOTS (UV origin 0, 32; legs 8x24x8, boots occupy y=52..64 + sole)
    # Sole (Bottom): (16, 32, 8, 8)
    c.paint_metal_plate(16, 32, 8, 8, base=(28, 30, 34), rust_amount=0.0, scratches=2, bevel=True)
    for sy in (34, 36, 38):
        c.fill_rect(17, sy, 6, 1, (16, 18, 22))  # Boot tread lugs

    # 4 boot sides: Outer (0), Front (8), Inner (16), Back (24), y=52..64 (12px = 6 vanilla px)
    for idx, bx in enumerate((0, 8, 16, 24)):
        # Top yellow sealed gaiter collar overlapping leggings (y=52..54)
        c.fill_region_shaded(bx, 52, 8, 3, HAZ_YELLOW, v_grad=(1.08, 0.88), h_cyl=0.14, noise=3.0)
        c.fill_rect(bx, 54, 8, 1, (32, 34, 40))
        # Main black rubber NBC boot shaft (y=55..61)
        c.paint_metal_plate(bx, 55, 8, 6, base=HAZ_RUBBER, rust_amount=0.0, scratches=1, bevel=True, brushed_dir="h")
        # Thick reinforced lugged sole rim (y=61..64)
        c.fill_rect(bx, 61, 8, 3, (24, 26, 30))
        c.bevel_rect(bx, 61, 8, 3, 1.25, 0.60)
        for tx in range(bx + 1, bx + 7, 2):
            c.set_px(tx, 63, (14, 15, 18))
        if idx == 1:
            # Front steel toe-cap highlight & shin seal strap
            c.fill_rect(bx + 1, 59, 6, 2, HAZ_RUBBER_LT)
            c.bevel_rect(bx + 1, 59, 6, 2, 1.22, 0.70)
            c.fill_rect(bx + 2, 56, 4, 2, HAZ_STEEL)
        elif idx == 0:
            # Outer side buckle + yellow warning tag
            c.draw_buckle(bx + 2, 56, 4, 2, HAZ_STEEL)
            c.fill_rect(bx + 5, 59, 2, 1, HAZ_YELLOW)

    return c


def build_hazmat_leggings() -> ArmorCanvas:
    """Layer 2 (128x64): Hazmat Trousers, Rubber Utility Belt & Articulated Kneepads."""
    c = ArmorCanvas(seed=1602)

    # ── 1. PELVIS / UTILITY BELT (UV body 32..80, y=52..64 + bottom) ─────
    c.fill_region_shaded(56, 32, 16, 8, HAZ_RUBBER, v_grad=(0.95, 0.78), noise=2.5)
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        # Upper waist belt (y=53..57)
        c.paint_metal_plate(bx, 53, bw, 5, base=HAZ_RUBBER, rust_amount=0.0, scratches=1, bevel=True, brushed_dir="h")
        # Lower yellow suit pelvis (y=58..64)
        c.fill_region_shaded(bx, 58, bw, 6, HAZ_YELLOW, v_grad=(0.98, 0.80), h_cyl=0.14, noise=3.5)
        c.darken_rect(bx, 58, bw, 2, (62, 48, 16), 0.25)
    # Front central steel belt buckle + pouch clips
    c.draw_buckle(46, 54, 4, 3, HAZ_STEEL)
    c.fill_rect(41, 54, 3, 4, (52, 58, 66))
    c.fill_rect(52, 54, 3, 4, (52, 58, 66))
    # Back utility pouch on belt
    c.fill_rect(68, 54, 8, 4, (50, 56, 62))
    c.bevel_rect(68, 54, 8, 4, 1.15, 0.68)
    c.fill_rect(71, 55, 2, 1, HAZ_YELLOW)

    # ── 2. LEGS (UV origin 0, 32; 4 sides x=0,8,16,24, y=40..62) ─────────
    c.fill_region_shaded(8, 32, 8, 8, HAZ_YELLOW_DK, noise=3.0)
    for idx, lx in enumerate((0, 8, 16, 24)):
        # Main yellow rubberized trouser leg (y=40..62)
        c.fill_region_shaded(lx, 40, 8, 22, HAZ_YELLOW, v_grad=(1.06, 0.80), h_cyl=0.16, noise=3.5, grain_v=2.0)
        # Subtle grime/mud near lower calves
        for py in range(55, 62):
            c.darken_rect(lx, py, 8, 1, (68, 54, 22), (py - 54) * 0.05)
        # Top thigh black harness leg-strap (y=44..46)
        c.fill_rect(lx, 44, 8, 2, HAZ_RUBBER)
        c.bevel_rect(lx, 44, 8, 2, 1.14, 0.72)
        # Knee strap wrapping around leg (y=50..52)
        c.fill_rect(lx, 50, 8, 2, HAZ_RUBBER)

        if idx == 0:
            # Outer thigh: vertical taped seam + black cargo pocket flap + steel buckle
            c.draw_seam_v(lx + 3, 40, 61)
            c.paint_metal_plate(lx + 1, 43, 6, 6, base=HAZ_YELLOW_DK, rust_amount=0.0, scratches=1, bevel=True)
            c.fill_rect(lx + 1, 43, 6, 2, HAZ_RUBBER)
            c.set_px(lx + 4, 44, HAZ_STEEL)
        elif idx == 1:
            # Front leg: bold molded black rubber kneepad with steel rivets (y=48..54)
            c.paint_metal_plate(lx + 1, 48, 6, 6, base=HAZ_RUBBER, rust_amount=0.0, scratches=2, bevel=True, brushed_dir="h")
            c.fill_rect(lx + 2, 50, 4, 2, HAZ_RUBBER_LT)
            for rx, ry in ((lx + 1, 48), (lx + 6, 48), (lx + 1, 53), (lx + 6, 53)):
                c.set_px(rx, ry, HAZ_STEEL)
        elif idx == 2:
            # Inner leg AO
            c.darken_rect(lx, 40, 8, 22, (54, 42, 16), 0.25)

    return c


# ══════════════════════════════════════════════════════════════════════════════
# SET 2: SCRAP ARMOR (Welded Heavy Salvage — matches m07_scrap_helmet.py)
# ══════════════════════════════════════════════════════════════════════════════

SCRAP_STEEL: RGB = (78, 84, 92)
SCRAP_RUST: RGB = (126, 80, 56)
SCRAP_GUNMETAL: RGB = (52, 56, 64)
SCRAP_LEATHER: RGB = (96, 56, 34)
SCRAP_BRASS: RGB = (184, 138, 60)
SCRAP_BRIGHT: RGB = (142, 150, 162)
SCRAP_GLASS: RGB = (198, 122, 34)


def build_scrap_humanoid() -> ArmorCanvas:
    """Layer 1 (128x64): Scrap Chestplate, Pauldrons+Bracers, Armored Boots + Helmet fallback."""
    c = ArmorCanvas(seed=2701)

    # ── 0. FALLBACK HELMET ZONE (0..64, 0..32) ───────────────────────────
    c.paint_metal_plate(16, 0, 16, 16, base=SCRAP_STEEL, rust_amount=0.25, scratches=4, bevel=True)
    c.fill_rect(22, 0, 4, 16, SCRAP_GUNMETAL)  # Dorsal crest
    c.fill_region_shaded(32, 0, 16, 16, SCRAP_LEATHER, noise=3.5)
    for fx in (0, 16, 32, 48):
        c.paint_metal_plate(fx, 16, 16, 16, base=SCRAP_STEEL, rust_amount=0.25, scratches=3, bevel=True)
        c.fill_rect(fx, 29, 16, 3, SCRAP_LEATHER)
    # Front welder visor (16..32, 16..32)
    c.paint_hazard(18, 18, 12, 3, stripe_w=2)
    c.fill_rect(18, 21, 12, 5, SCRAP_GUNMETAL)
    c.paint_glass(19, 22, 10, 3, base=SCRAP_GLASS, frame=True)
    c.fill_rect(23, 21, 2, 5, SCRAP_BRIGHT)  # Nasal bar
    c.paint_metal_plate(20, 26, 8, 5, base=SCRAP_RUST, rust_amount=0.45, scratches=2, bevel=True)

    # ── 1. CHESTPLATE TORSO (32..80, 32..64) ─────────────────────────────
    # Top shoulders: (40, 32, 16, 8)
    c.paint_metal_plate(40, 32, 16, 8, base=SCRAP_STEEL, rust_amount=0.22, scratches=3, bevel=True)
    c.paint_leather_wrap(42, 32, 3, 8, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
    c.paint_leather_wrap(51, 32, 3, 8, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
    c.fill_rect(45, 33, 6, 6, SCRAP_GUNMETAL)
    # Bottom edge: (56, 32, 16, 8)
    c.paint_metal_plate(56, 32, 16, 8, base=SCRAP_GUNMETAL, rust_amount=0.12, scratches=2, bevel=True)

    # Right & Left torso sides: (32, 40, 8, 24) & (56, 40, 8, 24)
    for sx in (32, 56):
        c.paint_leather_wrap(sx, 40, 8, 24, base=SCRAP_LEATHER, band_pitch=4, diagonal=False)
        c.darken_rect(sx, 40, 8, 5, (20, 14, 10), 0.35)  # Underarm shadow
        # Two horizontal riveted iron side-straps holding front & back plates
        for sy in (46, 55):
            c.paint_metal_plate(sx, sy, 8, 4, base=SCRAP_GUNMETAL, rust_amount=0.18, scratches=1, bevel=True)
            c.draw_brass_rivet(sx + 1, sy + 1)
            c.draw_brass_rivet(sx + 5, sy + 1)
        c.paint_metal_plate(sx, 60, 8, 4, base=SCRAP_STEEL, rust_amount=0.25, scratches=1, bevel=True)

    # FRONT TORSO: (40, 40, 16, 24) — Layered welded scrap breastplate
    c.paint_metal_plate(40, 40, 16, 24, base=SCRAP_STEEL, rust_amount=0.22, scratches=6, bevel=True, brushed_dir="h")
    # Leather padded gorget collar at neck
    c.paint_leather_wrap(44, 40, 8, 3, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
    c.draw_stitch_line_h(44, 52, 42)
    # Shoulder leather straps with brass buckles
    for hx in (42, 51):
        c.paint_leather_wrap(hx, 40, 3, 6, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
        c.draw_buckle(hx, 43, 3, 3, SCRAP_BRASS)
    # Main upper heavy welded breastplate (gunmetal frame + oxidized central plate)
    c.paint_metal_plate(41, 45, 14, 11, base=SCRAP_GUNMETAL, rust_amount=0.16, scratches=4, bevel=True)
    c.paint_metal_plate(42, 46, 12, 9, base=SCRAP_RUST, rust_amount=0.52, scratches=4, bevel=True, brushed_dir="v")
    # Welded seam splitting chest plate asymmetrically
    c.draw_weld_line_v(48, 46, 55)
    # Weathered yellow/black hazard caution strip across top-left pectoral (echoing helmet brow!)
    c.paint_hazard(42, 46, 7, 3, stripe_w=2)
    c.add_noise(42, 46, 7, 3, strength=12.0)
    # Corner brass rivets on breastplate
    for rx, ry in ((42, 52), (52, 46), (52, 52)):
        c.draw_brass_rivet(rx, ry)
    # Bright steel center reinforcement rib
    c.paint_metal_plate(46, 49, 4, 4, base=SCRAP_BRIGHT, rust_amount=0.08, scratches=2, bevel=True)
    # Lower segmented abdominal plates (2 overlapping hammered bands)
    c.paint_metal_plate(41, 56, 14, 4, base=SCRAP_STEEL, rust_amount=0.28, scratches=3, bevel=True)
    c.draw_brass_rivet(42, 57)
    c.draw_brass_rivet(52, 57)
    # Heavy stitched leather waist belt with big brass buckle
    c.paint_leather_wrap(40, 60, 16, 4, base=SCRAP_LEATHER, band_pitch=4, diagonal=False)
    c.draw_stitch_line_h(40, 56, 61)
    c.draw_buckle(46, 60, 4, 4, SCRAP_BRASS)

    # BACK TORSO: (64, 40, 16, 24) — Welded spine plates & rear harness
    c.paint_metal_plate(64, 40, 16, 24, base=SCRAP_STEEL, rust_amount=0.24, scratches=5, bevel=True)
    # Overlapping left/right welded scrap back plates
    c.paint_metal_plate(65, 42, 7, 15, base=SCRAP_RUST, rust_amount=0.50, scratches=3, bevel=True, brushed_dir="v")
    c.paint_metal_plate(72, 42, 7, 15, base=SCRAP_GUNMETAL, rust_amount=0.18, scratches=3, bevel=True, brushed_dir="v")
    c.draw_weld_line_v(71, 42, 57)
    # Horizontal steel cross-brace bolted across shoulder blades
    c.paint_metal_plate(65, 46, 14, 4, base=SCRAP_BRIGHT, rust_amount=0.12, scratches=3, bevel=True)
    for rx in (66, 71, 76):
        c.draw_brass_rivet(rx, 47)
    # Lower back rust patch + leather waist belt
    c.paint_leather_wrap(64, 60, 16, 4, base=SCRAP_LEATHER, band_pitch=4, diagonal=False)
    c.draw_buckle(70, 60, 4, 4, SCRAP_BRASS)

    # ── 2. ARMS / PAULDRONS & FOREAM BRACERS (UV origin 80, 32) ──────────
    # Top pauldron cap: (88, 32, 8, 8)
    c.paint_metal_plate(88, 32, 8, 8, base=SCRAP_RUST, rust_amount=0.48, scratches=3, bevel=True)
    c.draw_brass_rivet(89, 33)
    c.draw_brass_rivet(93, 37)
    # Bottom wrist/gauntlet cap: (96, 32, 8, 8) — closed dark leather glove so no hollow gap shows from below
    c.paint_leather_wrap(96, 32, 8, 8, base=(58, 36, 22), band_pitch=3, diagonal=False)

    # 4 arm faces: Outer (80), Front (88), Inner (96), Back (104), y=40..64 (closed armored gauntlets!)
    for idx, ax in enumerate((80, 88, 96, 104)):
        # Heavy shoulder pauldron (y=40..49)
        if idx in (0, 1, 3):
            c.paint_metal_plate(ax, 40, 8, 9, base=SCRAP_RUST if idx == 0 else SCRAP_STEEL,
                                rust_amount=0.45 if idx == 0 else 0.25, scratches=3, bevel=True)
            c.fill_rect(ax, 48, 8, 1, SCRAP_GUNMETAL)
            c.draw_brass_rivet(ax + 1, 41)
            c.draw_brass_rivet(ax + 5, 41)
            if idx == 0:
                # Outer pauldron hazard strip + welded bright steel edge
                c.paint_hazard(ax + 1, 45, 6, 3, stripe_w=2)
                c.add_noise(ax + 1, 45, 6, 3, strength=10.0)
        else:
            # Inner upper arm: padded leather strap
            c.paint_leather_wrap(ax, 40, 8, 9, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
            c.darken_rect(ax, 40, 8, 9, (18, 12, 8), 0.30)

        # Leather elbow sleeve (y=49..53)
        c.paint_leather_wrap(ax, 49, 8, 4, base=SCRAP_LEATHER, band_pitch=3, diagonal=True)

        # Bolted steel forearm bracer (y=53..59)
        c.paint_metal_plate(ax, 53, 8, 6, base=SCRAP_GUNMETAL if idx == 2 else SCRAP_STEEL,
                            rust_amount=0.22, scratches=2, bevel=True)
        c.fill_rect(ax, 58, 8, 1, SCRAP_BRIGHT if idx != 2 else SCRAP_GUNMETAL)
        if idx in (0, 1):
            c.draw_brass_rivet(ax + 1, 54)
            c.draw_brass_rivet(ax + 5, 54)

        # Closed stitched leather & knuckle-plate gauntlet glove (y=59..64)
        c.paint_leather_wrap(ax, 59, 8, 5, base=(68, 42, 26), band_pitch=3, diagonal=False)
        if idx in (0, 1):
            c.paint_metal_plate(ax + 1, 61, 6, 2, base=SCRAP_GUNMETAL, rust_amount=0.12, scratches=1, bevel=False)

    # ── 3. ARMORED SCRAP BOOTS (UV origin 0, 32; y=52..64 + sole) ────────
    # Sole (Bottom): (16, 32, 8, 8)
    c.paint_metal_plate(16, 32, 8, 8, base=(34, 36, 40), rust_amount=0.15, scratches=3, bevel=True)
    for sy in (34, 37):
        c.fill_rect(17, sy, 6, 1, (18, 18, 22))

    # 4 boot sides: Outer (0), Front (8), Inner (16), Back (24), y=52..64
    for idx, bx in enumerate((0, 8, 16, 24)):
        # Top stitched leather cuff lining (y=52..54)
        c.paint_leather_wrap(bx, 52, 8, 3, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
        # Welded steel & rust shin/ankle armor (y=55..61)
        c.paint_metal_plate(bx, 55, 8, 6, base=SCRAP_RUST if idx == 0 else SCRAP_STEEL,
                            rust_amount=0.42 if idx == 0 else 0.24, scratches=2, bevel=True)
        # Heavy gunmetal sole & tread (y=61..64)
        c.paint_metal_plate(bx, 61, 8, 3, base=SCRAP_GUNMETAL, rust_amount=0.12, scratches=1, bevel=True)
        if idx == 1:
            # Front armored toe-cap in bright honed steel + ankle strap
            c.paint_metal_plate(bx + 1, 58, 6, 3, base=SCRAP_BRIGHT, rust_amount=0.08, scratches=2, bevel=True)
            c.fill_rect(bx, 55, 8, 2, SCRAP_LEATHER)
            c.draw_buckle(bx + 2, 55, 4, 2, SCRAP_BRASS)
        elif idx == 0:
            # Outer brass rivets on boot plate
            c.draw_brass_rivet(bx + 1, 56)
            c.draw_brass_rivet(bx + 5, 56)

    return c


def build_scrap_leggings() -> ArmorCanvas:
    """Layer 2 (128x64): Scrap Greaves, Leather Tassets & Bolted Gunmetal Kneepads."""
    c = ArmorCanvas(seed=2702)

    # ── 1. PELVIS / LEATHER BELT & IRON TASSETS (y=53..64) ───────────────
    c.paint_leather_wrap(56, 32, 16, 8, base=SCRAP_LEATHER, band_pitch=4, diagonal=False)
    for bx, bw in ((32, 8), (40, 16), (56, 8), (64, 16)):
        c.paint_leather_wrap(bx, 53, bw, 5, base=SCRAP_LEATHER, band_pitch=4, diagonal=False)
        c.draw_stitch_line_h(bx, bx + bw, 55)
        c.paint_metal_plate(bx, 58, bw, 6, base=SCRAP_GUNMETAL, rust_amount=0.22, scratches=2, bevel=True)
    # Front big brass belt buckle & riveted groin/hip plates
    c.draw_buckle(46, 54, 4, 3, SCRAP_BRASS)
    c.paint_metal_plate(41, 58, 6, 5, base=SCRAP_RUST, rust_amount=0.45, scratches=2, bevel=True)
    c.paint_metal_plate(49, 58, 6, 5, base=SCRAP_STEEL, rust_amount=0.25, scratches=2, bevel=True)
    c.draw_brass_rivet(42, 59)
    c.draw_brass_rivet(52, 59)
    # Back iron belt plate
    c.paint_metal_plate(67, 58, 10, 5, base=SCRAP_STEEL, rust_amount=0.30, scratches=2, bevel=True)

    # ── 2. LEGS / GREAVES (4 sides x=0,8,16,24, y=40..62) ────────────────
    c.paint_metal_plate(8, 32, 8, 8, base=SCRAP_GUNMETAL, rust_amount=0.18, scratches=1, bevel=True)
    for idx, lx in enumerate((0, 8, 16, 24)):
        # Base dark hammered steel cuisse/greave (y=40..62)
        c.paint_metal_plate(lx, 40, 8, 22, base=SCRAP_STEEL, rust_amount=0.24, scratches=4, bevel=True, brushed_dir="v")
        # Leather thigh strap wrapping leg (y=43..45)
        c.paint_leather_wrap(lx, 43, 8, 3, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
        # Welded oxidized rust thigh patch on outer & front
        if idx == 0:
            c.paint_metal_plate(lx + 1, 46, 6, 9, base=SCRAP_RUST, rust_amount=0.55, scratches=3, bevel=True)
            c.draw_weld_line_h(lx + 1, lx + 7, 50)
            c.draw_brass_rivet(lx + 2, 47)
            c.draw_brass_rivet(lx + 4, 52)
        elif idx == 1:
            # Front heavy bolted gunmetal kneepad with bright steel ridge (y=48..54)
            c.paint_metal_plate(lx + 1, 48, 6, 6, base=SCRAP_GUNMETAL, rust_amount=0.16, scratches=2, bevel=True)
            c.paint_metal_plate(lx + 2, 50, 4, 2, base=SCRAP_BRIGHT, rust_amount=0.06, scratches=1, bevel=True)
            c.draw_brass_rivet(lx + 1, 48)
            c.draw_brass_rivet(lx + 5, 48)
            c.draw_brass_rivet(lx + 1, 52)
            c.draw_brass_rivet(lx + 5, 52)
            # Shin plate below knee (y=55..61)
            c.paint_metal_plate(lx + 1, 55, 6, 6, base=SCRAP_RUST, rust_amount=0.44, scratches=2, bevel=True)
        elif idx == 2:
            # Inner leg leather & shadow
            c.paint_leather_wrap(lx, 46, 8, 9, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
            c.darken_rect(lx, 40, 8, 22, (16, 14, 12), 0.30)
        elif idx == 3:
            # Back leather knee flex straps
            c.paint_leather_wrap(lx, 49, 8, 4, base=SCRAP_LEATHER, band_pitch=3, diagonal=False)
            c.draw_buckle(lx + 2, 50, 4, 2, SCRAP_BRASS)

    return c


def build_all() -> None:
    TEX_EQUIP_HUM.mkdir(parents=True, exist_ok=True)
    TEX_EQUIP_LEG.mkdir(parents=True, exist_ok=True)

    outputs = [
        (TEX_EQUIP_HUM / "hazmat.png", build_hazmat_humanoid()),
        (TEX_EQUIP_LEG / "hazmat.png", build_hazmat_leggings()),
        (TEX_EQUIP_HUM / "scrap.png", build_scrap_humanoid()),
        (TEX_EQUIP_LEG / "scrap.png", build_scrap_leggings()),
    ]
    for path, canvas in outputs:
        canvas.save(path)
        print(f"Saved {path} ({canvas.w}x{canvas.h})")

    import build_armor_layers_ext
    build_armor_layers_ext.build_all()


if __name__ == "__main__":
    build_all()
