"""
build_boss_juggernaut.py — Boss T3.5 (Ciudad en Ruinas): Juggernaut de Asalto (`boss_juggernaut`)

Altura total: ~3.5 bloques (56 u BB).
Características:
  - Exoesqueleto antidisturbios urbano en gris táctico / azul acero
  - Escudo balístico gigante con visor reforzado en brazo izquierdo (`riot_shield`)
  - Cañón rotativo de 3 tubos en el hombro derecho (`shoulder_cannon`)
  - Cabeza blindada con visor táctico rojo emisivo (`glow_visor`)
  - Sirena policial roja/azul en la espalda (`glow_siren`)
Animaciones: idle, walk, attack, skill_1 (ráfaga supresión), skill_2 (granada / carga escudo), phase, death
"""

from __future__ import annotations

import os
from bbmodel_lib import BossModelBuilder

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


def build() -> BossModelBuilder:
    b = BossModelBuilder("boss_juggernaut")

    b.mat("tact_dark", (42, 48, 58), "metal", seed=91)
    b.mat("tact_blue", (54, 72, 98), "metal", seed=92)
    b.mat("steel_mid", (96, 106, 120), "metal", seed=93)
    b.mat("steel_light", (158, 168, 180), "metal", seed=94)
    b.mat("hazard", (226, 178, 34), "hazard", accent_rgb=(30, 34, 42), seed=95)
    b.mat("grill", (34, 38, 46), "grill", seed=96)
    b.mat("visor_red", (255, 42, 48), "glow", accent_rgb=(255, 165, 165), seed=97)
    b.mat("siren_blue", (48, 152, 255), "glow", accent_rgb=(175, 225, 255), seed=98)
    b.mat("glass_shield", (130, 198, 232), "glass", seed=99)
    b.mat("muzzle_hot", (255, 148, 40), "glow", accent_rgb=(255, 230, 140), seed=100)

    # Jerarquía (escala 3.5 bloques = 56 u)
    b.bone("root", (0, 0, 0))
    b.bone("hip", (0, 21, 0), parent="root")
    b.bone("leg_l", (6.8, 20.5, 0), parent="hip")
    b.bone("leg_r", (-6.8, 20.5, 0), parent="hip")

    b.bone("torso", (0, 22.0, 0), parent="hip")
    b.bone("glow_siren", (6.5, 48.0, 5.5), parent="torso")
    b.bone("shoulder_cannon", (-13.5, 46.5, -2.0), parent="torso")
    b.bone("cannon_barrels", (-13.5, 46.5, -14.0), parent="shoulder_cannon")

    b.bone("hi_head", (0, 44.5, -1.5), parent="torso")
    b.bone("glow_visor", (0, 48.5, -6.5), parent="hi_head")

    b.bone("arm_l", (15.5, 41.0, 0), parent="torso")
    b.bone("riot_shield", (18.5, 26.0, -7.0), parent="arm_l")
    b.bone("arm_r", (-15.5, 41.0, 0), parent="torso")

    # --- PIERNAS BLINDADAS (0..21) ---
    for side, bname in ((1, "leg_l"), (-1, "leg_r")):
        cx = side * 6.8
        b.cube(bname, f"foot_{bname}", (cx - 4.4, 0, -5.6), (cx + 4.4, 5.4, 4.6), "tact_dark")
        b.cube(bname, f"shin_{bname}", (cx - 3.8, 5.0, -4.0), (cx + 3.8, 13.8, 4.0), "tact_blue")
        b.cube(bname, f"shin_armor_{bname}", (cx - 4.2, 6.0, -4.8), (cx + 4.2, 13.2, -2.4), "tact_dark")
        b.cube(bname, f"knee_{bname}", (cx - 3.6, 12.2, -5.4), (cx + 3.6, 16.0, -3.2), "steel_mid")
        b.cube(bname, f"thigh_{bname}", (cx - 4.4, 13.6, -4.4), (cx + 4.4, 21.4, 4.4), "tact_dark")
        b.cube(bname, f"piston_{bname}", (cx + side * 3.8, 6.0, 1.0), (cx + side * 5.0, 17.0, 2.4), "steel_light")

    # --- PELVIS ---
    b.cube("hip", "pelvis", (-11.6, 20.4, -5.6), (11.6, 25.0, 5.6), "tact_dark")
    b.cube("hip", "codpiece", (-4.4, 18.6, -6.4), (4.4, 24.4, -4.6), "tact_blue")

    # --- TORSO BLINDADO ANTIDISTURBIOS (24..44.5) ---
    b.cube("torso", "chest_core", (-12.4, 24.4, -6.6), (12.4, 44.0, 6.6), "tact_dark")
    b.cube("torso", "chest_plate_upper", (-11.2, 33.0, -8.2), (11.2, 43.2, -6.0), "tact_blue")
    b.cube("torso", "chest_plate_lower", (-9.8, 25.8, -7.8), (9.8, 33.4, -6.0), "steel_mid")
    b.cube("torso", "chest_vent", (-6.0, 27.0, -8.2), (6.0, 31.8, -7.4), "grill")
    b.cube("torso", "chest_stripe", (-10.6, 39.2, -8.6), (10.6, 41.4, -7.8), "hazard")
    # Cuello blindado / búnker de cabeza
    b.cube("torso", "neck_guard_l", (5.8, 43.4, -6.6), (12.0, 49.4, 6.0), "tact_dark")
    b.cube("torso", "neck_guard_r", (-12.0, 43.4, -6.6), (-5.8, 49.4, 6.0), "tact_dark")
    b.cube("torso", "neck_guard_b", (-12.0, 43.4, 3.6), (12.0, 51.0, 7.0), "tact_blue")
    # Mochila de munición + sirena
    b.cube("torso", "ammo_pack", (-9.6, 26.0, 6.2), (9.6, 44.0, 12.2), "tact_dark")
    b.cube("torso", "ammo_vent", (-7.6, 28.0, 11.8), (7.6, 38.0, 12.8), "grill")
    b.cube("torso", "siren_mast", (5.4, 44.0, 6.6), (7.6, 51.0, 8.8), "steel_mid")
    b.cube("glow_siren", "siren_red", (4.6, 51.0, 6.0), (6.6, 54.0, 9.2), "visor_red")
    b.cube("glow_siren", "siren_blue", (6.6, 51.0, 6.0), (8.6, 54.0, 9.2), "siren_blue")

    # --- CAÑÓN ROTATIVO EN HOMBRO DERECHO ---
    b.cube("shoulder_cannon", "cannon_mount", (-17.2, 43.4, -5.0), (-9.8, 50.6, 6.6), "tact_blue")
    b.cube("shoulder_cannon", "cannon_box", (-18.4, 44.4, -1.0), (-16.8, 49.4, 5.4), "hazard")
    # 3 cañones giratorios hacia -Z
    b.cube("cannon_barrels", "barrel_1", (-14.4, 48.0, -21.0), (-12.6, 49.8, -4.8), "steel_light")
    b.cube("cannon_barrels", "barrel_2", (-16.0, 45.2, -21.0), (-14.2, 47.0, -4.8), "steel_light")
    b.cube("cannon_barrels", "barrel_3", (-12.8, 45.2, -21.0), (-11.0, 47.0, -4.8), "steel_light")
    b.cube("cannon_barrels", "barrel_clamp", (-16.4, 44.8, -17.6), (-10.6, 50.2, -15.8), "tact_dark")
    b.cube("cannon_barrels", "barrel_tip", (-15.0, 46.2, -21.6), (-12.0, 48.8, -20.6), "muzzle_hot")

    # --- CABEZA BLINDADA CON VISOR ROJO ---
    b.cube("hi_head", "helmet_core", (-5.2, 44.2, -5.6), (5.2, 53.6, 4.4), "tact_dark")
    b.cube("hi_head", "helmet_top", (-5.6, 51.4, -6.2), (5.6, 55.2, 4.8), "tact_blue")
    b.cube("hi_head", "jaw_guard", (-4.8, 44.0, -6.8), (4.8, 47.2, -4.4), "steel_mid")
    b.cube("glow_visor", "visor_red_slit", (-4.4, 47.6, -6.6), (4.4, 50.2, -5.4), "visor_red")

    # --- BRAZO IZQUIERDO + ESCUDO BALÍSTICO GIGANTE ---
    b.cube("arm_l", "pauldron_l", (12.0, 36.6, -5.6), (20.4, 44.8, 5.6), "tact_blue")
    b.cube("arm_l", "upper_l", (12.6, 28.6, -4.0), (19.0, 37.2, 4.0), "tact_dark")
    b.cube("arm_l", "forearm_l", (12.2, 19.6, -4.4), (19.4, 29.2, 4.4), "steel_mid")
    # Escudo antidisturbios frontal enorme acoplado al brazo izquierdo
    b.cube("riot_shield", "shield_body_bot", (10.4, 8.0, -11.4), (24.6, 30.0, -8.4), "tact_dark")
    b.cube("riot_shield", "shield_body_top", (10.4, 36.0, -11.4), (24.6, 43.0, -8.4), "tact_blue")
    b.cube("riot_shield", "shield_side_l", (21.6, 30.0, -11.4), (24.6, 36.0, -8.4), "tact_dark")
    b.cube("riot_shield", "shield_side_r", (10.4, 30.0, -11.4), (13.4, 36.0, -8.4), "tact_dark")
    b.cube("riot_shield", "shield_window", (13.2, 30.0, -10.8), (21.8, 36.0, -9.0), "glass_shield")
    b.cube("riot_shield", "shield_hazard", (10.8, 12.0, -11.9), (24.2, 16.0, -11.1), "hazard")
    b.cube("riot_shield", "shield_ram", (12.0, 21.0, -12.6), (23.0, 25.0, -11.0), "steel_light")

    # --- BRAZO DERECHO: PUÑO HIDRÁULICO ---
    b.cube("arm_r", "pauldron_r", (-20.4, 36.6, -5.6), (-12.0, 44.8, 5.6), "tact_blue")
    b.cube("arm_r", "upper_r", (-19.0, 28.6, -4.0), (-12.6, 37.2, 4.0), "tact_dark")
    b.cube("arm_r", "forearm_r", (-19.8, 18.8, -4.8), (-12.0, 29.2, 4.8), "steel_mid")
    b.cube("arm_r", "power_fist", (-20.6, 13.6, -5.6), (-11.4, 19.6, 5.4), "tact_dark")
    b.cube("arm_r", "knuckles", (-20.2, 14.0, -6.6), (-11.8, 17.6, -5.2), "hazard")

    # ==========================================================================
    # ANIMACIONES
    # ==========================================================================
    b.anim(
        "idle",
        length=2.6,
        loop="loop",
        tracks={
            "torso": {"rotation": [(0.0, (2, 0, 0)), (1.3, (5, 0, 0)), (2.6, (2, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-12, 16, -4)), (1.3, (-8, 14, -6)), (2.6, (-12, 16, -4))]},
            "arm_r": {"rotation": [(0.0, (6, 0, 6)), (1.3, (10, 0, 9)), (2.6, (6, 0, 6))]},
            "cannon_barrels": {"rotation": [(0.0, (0, 0, 0)), (2.6, (0, 0, 120))]},
        },
        interpolation="linear",
    )

    b.anim(
        "walk",
        length=1.1,
        loop="loop",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.28, (0, 1.0, 0)), (0.55, (0, 0, 0)), (0.82, (0, 1.0, 0)), (1.1, (0, 0, 0))],
                "rotation": [(0.0, (0, 0, 2)), (0.55, (0, 0, -2)), (1.1, (0, 0, 2))],
            },
            "leg_l": {"rotation": [(0.0, (20, 0, 0)), (0.55, (-20, 0, 0)), (1.1, (20, 0, 0))]},
            "leg_r": {"rotation": [(0.0, (-20, 0, 0)), (0.55, (20, 0, 0)), (1.1, (-20, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-16, 22, -4)), (0.55, (-12, 22, -4)), (1.1, (-16, 22, -4))]},
            "arm_r": {"rotation": [(0.0, (18, 0, 6)), (0.55, (-18, 0, 6)), (1.1, (18, 0, 6))]},
        },
    )

    b.anim(
        "attack",
        length=0.75,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.25, (-8, -22, 0)), (0.48, (18, 24, 0)), (0.75, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (6, 0, 6)), (0.25, (-95, -18, 16)), (0.48, (35, 16, -12)), (0.75, (6, 0, 6))]},
        },
    )

    # SKILL_1: Ráfaga de Supresión (cañón gira a toda velocidad y dispara, 1.8s)
    b.anim(
        "skill_1",
        length=1.8,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.4, (6, 14, 0)), (1.5, (6, 14, 0)), (1.8, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-12, 16, -4)), (0.4, (-20, 38, 0)), (1.5, (-20, 38, 0)), (1.8, (-12, 16, -4))]},
            "shoulder_cannon": {"rotation": [(0.0, (0, 0, 0)), (0.4, (4, 0, 0)), (1.5, (-4, 0, 0)), (1.8, (0, 0, 0))]},
            "cannon_barrels": {"rotation": [(0.0, (0, 0, 0)), (0.9, (0, 0, 720)), (1.8, (0, 0, 1800))]},
        },
        interpolation="linear",
    )

    # SKILL_2: Granada / Carga de Escudo (escudo al frente + brazo derecho lanza, 1.3s)
    b.anim(
        "skill_2",
        length=1.3,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.4, (14, 24, 0)), (0.85, (18, -18, 0)), (1.3, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-12, 16, -4)), (0.4, (-18, 46, 0)), (0.95, (-18, 46, 0)), (1.3, (-12, 16, -4))]},
            "arm_r": {"rotation": [(0.0, (6, 0, 6)), (0.4, (-135, -18, 16)), (0.85, (32, 14, -8)), (1.3, (6, 0, 6))]},
        },
    )

    b.anim(
        "phase",
        length=1.4,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.35, (14, 0, 0)), (0.85, (-18, 0, 0)), (1.4, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-12, 16, -4)), (0.85, (-70, 20, -35)), (1.4, (-12, 16, -4))]},
            "arm_r": {"rotation": [(0.0, (6, 0, 6)), (0.85, (-115, 0, 32)), (1.4, (6, 0, 6))]},
        },
    )

    b.anim(
        "death",
        length=1.4,
        loop="hold",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.6, (0, -7, 0)), (1.4, (0, -19, 8))],
                "rotation": [(0.0, (0, 0, 0)), (0.6, (-28, 0, 8)), (1.4, (-85, 0, 14))],
            },
            "arm_l": {"rotation": [(0.0, (-12, 16, -4)), (1.4, (-50, 0, -40))]},
            "arm_r": {"rotation": [(0.0, (6, 0, 6)), (1.4, (-45, 0, 40))]},
        },
    )

    return b


if __name__ == "__main__":
    m = build()
    out = m.save(OUT_DIR, render_preview=True)
    print(f"Generado: {out} ({len(m.elements)} cubos, {len(m.bones)} huesos, {len(m.animations)} animaciones)")
