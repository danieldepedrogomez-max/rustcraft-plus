"""
build_boss_perforador.py — Boss T2 (Mina Abandonada): El Perforador (`boss_perforador`)

Altura total: ~2.5 bloques (40 u BB).
Características:
  - Exoesqueleto minero amarillo industrial / acero oxidado
  - Casco minero blindado con foco halógeno amarillo emisivo (`glow_lamp`)
  - Dos cilindros de gas a presión en la espalda + marco tubular
  - Brazo derecho terminado en taladro industrial giratorio (`drill_bit`)
  - Brazo izquierdo con pinza hidráulica de minería
Animaciones: idle, walk, attack, skill_1 (embestida taladro), skill_2 (derrumbe), phase, death
"""

from __future__ import annotations

import os
from bbmodel_lib import BossModelBuilder

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


def build() -> BossModelBuilder:
    b = BossModelBuilder("boss_perforador")

    b.mat("exo_yellow", (212, 152, 26), "rust", accent_rgb=(150, 92, 24), seed=31)
    b.mat("steel_dark", (54, 58, 66), "metal", seed=32)
    b.mat("steel_mid", (98, 106, 116), "metal", seed=33)
    b.mat("steel_bright", (166, 174, 184), "metal", seed=34)
    b.mat("rust_heavy", (118, 62, 32), "rust", accent_rgb=(168, 86, 36), seed=35)
    b.mat("hazard", (232, 178, 24), "hazard", accent_rgb=(28, 30, 34), seed=36)
    b.mat("gas_tank", (64, 108, 84), "metal", seed=37)
    b.mat("grill", (46, 50, 56), "grill", seed=38)
    b.mat("lamp_glow", (255, 232, 110), "glow", accent_rgb=(255, 255, 220), seed=39)
    b.mat("visor_amber", (240, 140, 32), "glow", accent_rgb=(255, 210, 90), seed=40)
    b.mat("hose", (38, 40, 44), "tire", seed=41)

    # Jerarquía
    b.bone("root", (0, 0, 0))
    b.bone("hip", (0, 15, 0), parent="root")
    b.bone("leg_l", (4.5, 14, 0), parent="hip")
    b.bone("leg_r", (-4.5, 14, 0), parent="hip")

    b.bone("torso", (0, 16, 0), parent="hip")
    b.bone("hi_head", (0, 30.5, -0.5), parent="torso")
    b.bone("glow_lamp", (0, 37.5, -4.8), parent="hi_head")

    b.bone("arm_l", (10.0, 28.0, 0), parent="torso")
    b.bone("arm_r", (-10.0, 28.0, 0), parent="torso")
    b.bone("drill_bit", (-10.5, 16.5, -8.5), parent="arm_r")

    # --- PIERNAS EXOESQUELETO (0..15) ---
    for side, bname in ((1, "leg_l"), (-1, "leg_r")):
        cx = side * 4.5
        b.cube(bname, f"foot_{bname}", (cx - 3.0, 0, -4.0), (cx + 3.0, 4.0, 3.2), "steel_dark")
        b.cube(bname, f"claw_l_{bname}", (cx - 2.6, 0, -5.4), (cx - 0.8, 2.4, -3.8), "steel_bright")
        b.cube(bname, f"claw_r_{bname}", (cx + 0.8, 0, -5.4), (cx + 2.6, 2.4, -3.8), "steel_bright")
        b.cube(bname, f"shin_{bname}", (cx - 2.5, 3.8, -2.5), (cx + 2.5, 9.8, 2.5), "steel_dark")
        b.cube(bname, f"shin_guard_{bname}", (cx - 2.8, 4.6, -3.1), (cx + 2.8, 9.4, -1.8), "exo_yellow")
        b.cube(bname, f"piston_{bname}", (cx + side * 2.1, 4.5, 0.5), (cx + side * 3.1, 12.5, 1.8), "steel_bright")
        b.cube(bname, f"knee_{bname}", (cx - 2.4, 8.6, -3.6), (cx + 2.4, 11.4, -2.2), "hazard")
        b.cube(bname, f"thigh_{bname}", (cx - 2.8, 9.8, -2.8), (cx + 2.8, 15.0, 2.8), "rust_heavy")

    # --- PELVIS ---
    b.cube("hip", "pelvis_core", (-7.2, 14.2, -3.6), (7.2, 17.6, 3.6), "steel_dark")
    b.cube("hip", "pelvis_hazard", (-5.4, 14.6, -4.2), (5.4, 17.2, -3.4), "hazard")

    # --- TORSO EXOESQUELETO (17..30.5) ---
    b.cube("torso", "chassis", (-7.4, 17.2, -4.2), (7.4, 29.8, 4.2), "steel_dark")
    b.cube("torso", "chest_armor", (-6.6, 19.0, -5.2), (6.6, 28.8, -3.8), "exo_yellow")
    b.cube("torso", "chest_grill", (-4.2, 20.0, -5.6), (4.2, 24.4, -4.9), "grill")
    b.cube("torso", "chest_bar", (-7.0, 25.4, -5.6), (7.0, 27.2, -4.6), "hazard")
    # Jaula antivuelco sobre los hombros
    b.cube("torso", "cage_l", (6.8, 28.5, -4.0), (8.2, 36.5, -2.6), "steel_mid")
    b.cube("torso", "cage_r", (-8.2, 28.5, -4.0), (-6.8, 36.5, -2.6), "steel_mid")
    b.cube("torso", "cage_top", (-8.2, 35.6, -4.0), (8.2, 37.0, -2.4), "exo_yellow")
    b.cube("torso", "cage_back_l", (6.6, 28.5, 2.8), (8.0, 36.5, 4.2), "steel_mid")
    b.cube("torso", "cage_back_r", (-8.0, 28.5, 2.8), (-6.6, 36.5, 4.2), "steel_mid")
    b.cube("torso", "cage_bridge_l", (6.6, 35.6, -3.0), (8.0, 36.8, 3.6), "steel_mid")
    b.cube("torso", "cage_bridge_r", (-8.0, 35.6, -3.0), (-6.6, 36.8, 3.6), "steel_mid")

    # Dos cilindros de gas en la espalda
    b.cube("torso", "tank_l", (1.2, 18.0, 4.2), (6.0, 30.8, 8.6), "gas_tank")
    b.cube("torso", "tank_r", (-6.0, 18.0, 4.2), (-1.2, 30.8, 8.6), "gas_tank")
    b.cube("torso", "tank_band_l", (1.0, 23.0, 4.0), (6.2, 25.0, 8.8), "hazard")
    b.cube("torso", "tank_band_r", (-6.2, 23.0, 4.0), (-1.0, 25.0, 8.8), "hazard")
    b.cube("torso", "tank_valve_l", (2.6, 30.8, 5.4), (4.6, 32.8, 7.4), "steel_bright")
    b.cube("torso", "tank_valve_r", (-4.6, 30.8, 5.4), (-2.6, 32.8, 7.4), "steel_bright")

    # --- CABEZA: CASCO MINERO + FOCO HALÓGENO ---
    b.cube("hi_head", "head_core", (-4.2, 29.8, -4.2), (4.2, 37.6, 4.2), "steel_dark")
    b.cube("hi_head", "helmet_dome", (-4.8, 34.4, -4.8), (4.8, 38.6, 4.8), "exo_yellow")
    b.cube("hi_head", "helmet_brim", (-5.0, 34.2, -6.0), (5.0, 35.4, -4.2), "exo_yellow")
    b.cube("hi_head", "mask_grill", (-3.2, 30.2, -5.2), (3.2, 32.6, -4.0), "grill")
    b.cube("hi_head", "lamp_housing", (-2.0, 36.2, -6.0), (2.0, 39.2, -4.2), "steel_mid")
    # Emisivos: foco halógeno + visor ámbar
    b.cube("glow_lamp", "lamp_lens", (-1.5, 36.7, -6.3), (1.5, 38.7, -5.7), "lamp_glow")
    b.cube("glow_lamp", "eye_visor", (-3.4, 32.8, -4.6), (3.4, 34.2, -4.0), "visor_amber")

    # --- BRAZO IZQUIERDO: PINZA HIDRÁULICA ---
    b.cube("arm_l", "shoulder_l", (7.4, 25.8, -3.6), (13.4, 31.2, 3.6), "exo_yellow")
    b.cube("arm_l", "upper_l", (8.0, 20.6, -2.6), (12.6, 26.2, 2.6), "steel_dark")
    b.cube("arm_l", "forearm_l", (7.6, 13.6, -3.0), (13.0, 21.0, 3.0), "rust_heavy")
    b.cube("arm_l", "clamp_base", (7.8, 11.4, -3.4), (12.8, 14.0, 3.4), "steel_mid")
    b.cube("arm_l", "clamp_jaw_f", (8.2, 7.6, -3.4), (12.4, 11.6, -1.6), "steel_bright")
    b.cube("arm_l", "clamp_jaw_b", (8.2, 7.6, 1.4), (12.4, 11.6, 3.2), "steel_bright")

    # --- BRAZO DERECHO + TALADRO INDUSTRIAL GIGANTE ---
    b.cube("arm_r", "shoulder_r", (-13.4, 25.8, -3.6), (-7.4, 31.2, 3.6), "exo_yellow")
    b.cube("arm_r", "upper_r", (-12.6, 20.4, -2.8), (-8.0, 26.2, 2.8), "steel_dark")
    # Motor del taladro
    b.cube("arm_r", "drill_housing", (-13.8, 13.4, -8.5), (-7.2, 20.4, 3.2), "exo_yellow")
    b.cube("arm_r", "drill_band", (-14.1, 14.2, -7.8), (-6.9, 19.6, -5.2), "hazard")
    b.cube("arm_r", "drill_vents", (-14.2, 14.6, -3.0), (-13.4, 19.2, 1.8), "grill")
    b.cube("arm_r", "drill_hose", (-11.2, 20.0, 1.0), (-9.6, 25.0, 3.6), "hose")

    # Broca cónica escalonada giratoria (apunta hacia -Z)
    b.cube("drill_bit", "drill_base", (-13.2, 13.8, -12.5), (-7.8, 19.2, -8.2), "steel_mid")
    b.cube("drill_bit", "drill_mid", (-12.4, 14.6, -16.8), (-8.6, 18.4, -12.2), "steel_bright", rotation=(0, 0, 22.5), origin=(-10.5, 16.5, -14.5))
    b.cube("drill_bit", "drill_tip1", (-11.6, 15.4, -20.8), (-9.4, 17.6, -16.5), "steel_mid", rotation=(0, 0, 45), origin=(-10.5, 16.5, -18.5))
    b.cube("drill_bit", "drill_tip2", (-11.0, 16.0, -23.8), (-10.0, 17.0, -20.5), "steel_bright")

    # ==========================================================================
    # ANIMACIONES
    # ==========================================================================
    b.anim(
        "idle",
        length=2.4,
        loop="loop",
        tracks={
            "torso": {
                "rotation": [(0.0, (3, 0, 0)), (1.2, (6, 0, 0)), (2.4, (3, 0, 0))],
                "position": [(0.0, (0, 0, 0)), (1.2, (0, -0.5, 0)), (2.4, (0, 0, 0))],
            },
            "drill_bit": {
                "rotation": [(0.0, (0, 0, 0)), (1.2, (0, 0, 180)), (2.4, (0, 0, 360))],
            },
            "arm_l": {
                "rotation": [(0.0, (6, 0, -5)), (1.2, (10, 0, -8)), (2.4, (6, 0, -5))],
            },
            "arm_r": {
                "rotation": [(0.0, (-4, 0, 4)), (1.2, (-1, 0, 6)), (2.4, (-4, 0, 4))],
            },
        },
        interpolation="linear",
    )

    b.anim(
        "walk",
        length=1.0,
        loop="loop",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.25, (0, 0.8, 0)), (0.5, (0, 0, 0)), (0.75, (0, 0.8, 0)), (1.0, (0, 0, 0))],
                "rotation": [(0.0, (0, 0, 2.5)), (0.5, (0, 0, -2.5)), (1.0, (0, 0, 2.5))],
            },
            "leg_l": {"rotation": [(0.0, (24, 0, 0)), (0.5, (-24, 0, 0)), (1.0, (24, 0, 0))]},
            "leg_r": {"rotation": [(0.0, (-24, 0, 0)), (0.5, (24, 0, 0)), (1.0, (-24, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-20, 0, -6)), (0.5, (20, 0, -6)), (1.0, (-20, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (10, 0, 6)), (0.5, (-12, 0, 6)), (1.0, (10, 0, 6))]},
            "drill_bit": {"rotation": [(0.0, (0, 0, 0)), (0.5, (0, 0, 180)), (1.0, (0, 0, 360))]},
        },
        interpolation="linear",
    )

    b.anim(
        "attack",
        length=0.7,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.2, (-8, -18, 0)), (0.42, (14, 22, 0)), (0.7, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-4, 0, 4)), (0.2, (-22, -16, 10)), (0.42, (-78, 12, 0)), (0.7, (-4, 0, 4))]},
            "drill_bit": {"rotation": [(0.0, (0, 0, 0)), (0.42, (0, 0, 540)), (0.7, (0, 0, 720))]},
        },
        interpolation="linear",
    )

    # SKILL_1: Embestida de Taladro (0.8s carga + carga frontal girando rápido, 1.5s)
    b.anim(
        "skill_1",
        length=1.5,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.4, (24, -18, 0)), (0.8, (30, -24, 0)), (1.2, (28, 12, 0)), (1.5, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-4, 0, 4)), (0.4, (-78, 0, 0)), (1.2, (-86, 0, 0)), (1.5, (-4, 0, 4))]},
            "arm_l": {"rotation": [(0.0, (6, 0, -5)), (0.4, (40, 0, -22)), (1.2, (45, 0, -28)), (1.5, (6, 0, -5))]},
            "drill_bit": {"rotation": [(0.0, (0, 0, 0)), (0.8, (0, 0, 720)), (1.5, (0, 0, 1440))]},
        },
        interpolation="linear",
    )

    # SKILL_2: Derrumbe (golpea el suelo con el taladro hacia abajo, 1.3s)
    b.anim(
        "skill_2",
        length=1.3,
        loop="once",
        tracks={
            "hip": {"position": [(0.0, (0, 0, 0)), (0.5, (0, -3.5, 0)), (0.95, (0, -4.0, 0)), (1.3, (0, 0, 0))]},
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.35, (-16, 0, 0)), (0.55, (42, 0, 0)), (0.95, (40, 0, 0)), (1.3, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-4, 0, 4)), (0.35, (-140, 0, 8)), (0.55, (38, 0, 0)), (0.95, (38, 0, 0)), (1.3, (-4, 0, 4))]},
            "drill_bit": {"rotation": [(0.0, (0, 0, 0)), (0.95, (0, 0, 1080)), (1.3, (0, 0, 1260))]},
        },
        interpolation="linear",
    )

    b.anim(
        "phase",
        length=1.3,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.35, (18, 0, 0)), (0.75, (-20, 0, 0)), (1.3, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-4, 0, 4)), (0.75, (-155, 0, 14)), (1.3, (-4, 0, 4))]},
            "arm_l": {"rotation": [(0.0, (6, 0, -5)), (0.75, (-110, 0, -32)), (1.3, (6, 0, -5))]},
            "drill_bit": {"rotation": [(0.0, (0, 0, 0)), (1.3, (0, 0, 1080))]},
        },
        interpolation="linear",
    )

    b.anim(
        "death",
        length=1.2,
        loop="hold",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.55, (0, -5, 0)), (1.2, (0, -13, 6))],
                "rotation": [(0.0, (0, 0, 0)), (0.55, (-30, 0, -8)), (1.2, (-86, 0, -14))],
            },
            "arm_r": {"rotation": [(0.0, (-4, 0, 4)), (1.2, (-45, 0, 32))]},
            "arm_l": {"rotation": [(0.0, (6, 0, -5)), (1.2, (-40, 0, -32))]},
        },
    )

    return b


if __name__ == "__main__":
    m = build()
    out = m.save(OUT_DIR, render_preview=True)
    print(f"Generado: {out} ({len(m.elements)} cubos, {len(m.bones)} huesos, {len(m.animations)} animaciones)")
