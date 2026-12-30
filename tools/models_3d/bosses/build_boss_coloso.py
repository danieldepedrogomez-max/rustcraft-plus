"""
build_boss_coloso.py — Boss T3 (Búnker Subterráneo): Coloso Radiactivo (`boss_coloso`)

Altura total: ~3.2 bloques (51 u BB).
Características:
  - Gigante de contención hazmat desgarrado con placas de plomo
  - Núcleo de reactor verde radiactivo enjaulado en el pecho (`glow_core`)
  - Dos grandes tanques presurizados con tubos verdes en la espalda (`glow_tanks`)
  - Máscara de gas industrial con doble filtro y visor verde neón (`glow_visor`)
  - Enorme maza de barras de uranio radiactivo en el brazo derecho (`weapon_uranium`)
Animaciones: idle, walk, attack, skill_1 (pulso radiación), skill_2 (fuga barriles), phase, death
"""

from __future__ import annotations

import os
from bbmodel_lib import BossModelBuilder

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


def build() -> BossModelBuilder:
    b = BossModelBuilder("boss_coloso")

    b.mat("hazmat_yel", (176, 166, 48), "cloth", accent_rgb=(92, 98, 38), seed=71)
    b.mat("hazmat_olive", (78, 94, 58), "cloth", accent_rgb=(48, 62, 36), seed=72)
    b.mat("lead_dark", (52, 58, 56), "metal", seed=73)
    b.mat("lead_mid", (84, 92, 88), "metal", seed=74)
    b.mat("hazard", (222, 184, 30), "hazard", accent_rgb=(28, 32, 28), seed=75)
    b.mat("rad_glow", (66, 255, 78), "glow", accent_rgb=(205, 255, 160), seed=76)
    b.mat("rad_deep", (28, 172, 52), "glow", accent_rgb=(110, 245, 110), seed=77)
    b.mat("grill", (42, 48, 44), "grill", seed=78)
    b.mat("hose", (34, 38, 36), "tire", seed=79)

    # Jerarquía (escala masiva 3.2 bloques = 51 u)
    b.bone("root", (0, 0, 0))
    b.bone("hip", (0, 19, 0), parent="root")
    b.bone("leg_l", (6.0, 18.5, 0), parent="hip")
    b.bone("leg_r", (-6.0, 18.5, 0), parent="hip")

    b.bone("torso", (0, 20.0, 0), parent="hip")
    b.bone("glow_core", (0, 31.0, -6.2), parent="torso")
    b.bone("glow_tanks", (0, 33.0, 9.0), parent="torso")

    b.bone("hi_head", (0, 40.5, -1.0), parent="torso")
    b.bone("glow_visor", (0, 45.0, -6.0), parent="hi_head")

    b.bone("arm_l", (14.0, 38.0, 0), parent="torso")
    b.bone("arm_r", (-14.0, 38.0, 0), parent="torso")
    b.bone("weapon_uranium", (-15.0, 20.0, -4.0), parent="arm_r")
    b.bone("glow_uranium", (-15.0, 20.0, -20.0), parent="weapon_uranium")

    # --- PIERNAS COLOSALES (0..19) ---
    for side, bname in ((1, "leg_l"), (-1, "leg_r")):
        cx = side * 6.0
        b.cube(bname, f"boot_{bname}", (cx - 4.0, 0, -5.0), (cx + 4.0, 5.5, 4.2), "lead_dark")
        b.cube(bname, f"shin_{bname}", (cx - 3.6, 5.2, -3.6), (cx + 3.6, 12.6, 3.6), "hazmat_yel")
        b.cube(bname, f"shin_plate_{bname}", (cx - 3.9, 6.0, -4.2), (cx + 3.9, 11.8, -2.4), "lead_mid")
        b.cube(bname, f"knee_{bname}", (cx - 3.4, 11.2, -4.8), (cx + 3.4, 14.8, -2.8), "hazard")
        b.cube(bname, f"thigh_{bname}", (cx - 4.0, 12.4, -4.0), (cx + 4.0, 19.2, 4.0), "hazmat_olive")

    # --- PELVIS ---
    b.cube("hip", "pelvis", (-10.2, 18.2, -5.0), (10.2, 22.4, 5.0), "lead_dark")
    b.cube("hip", "belt_hazard", (-7.6, 18.8, -5.6), (7.6, 21.8, -4.6), "hazard")

    # --- TORSO MASIVO CON NÚCLEO DE REACTOR ---
    b.cube("torso", "chest_base", (-10.8, 22.0, -5.8), (10.8, 40.2, 5.8), "hazmat_yel")
    b.cube("torso", "chest_armor_l", (4.4, 24.0, -6.8), (11.2, 39.4, 5.2), "lead_dark")
    b.cube("torso", "chest_armor_r", (-11.2, 24.0, -6.8), (-4.4, 39.4, 5.2), "lead_dark")
    b.cube("torso", "chest_collar", (-8.8, 37.8, -6.4), (8.8, 41.6, 6.2), "lead_mid")
    # Jaula del núcleo en el pecho
    b.cube("torso", "core_rim_t", (-4.8, 34.4, -7.2), (4.8, 36.2, -5.4), "lead_mid")
    b.cube("torso", "core_rim_b", (-4.8, 26.2, -7.2), (4.8, 28.0, -5.4), "lead_mid")
    b.cube("torso", "core_bar_1", (-2.0, 27.6, -7.4), (-0.8, 34.8, -6.4), "lead_dark")
    b.cube("torso", "core_bar_2", (0.8, 27.6, -7.4), (2.0, 34.8, -6.4), "lead_dark")
    b.cube("glow_core", "reactor_core", (-4.0, 27.8, -6.9), (4.0, 34.6, -5.2), "rad_glow")

    # Dos tanques presurizados enormes en la espalda
    b.cube("torso", "pack_frame", (-9.4, 23.0, 5.4), (9.4, 39.0, 8.2), "lead_dark")
    b.cube("torso", "tank_l", (1.6, 23.6, 7.6), (8.4, 42.4, 14.0), "lead_mid")
    b.cube("torso", "tank_r", (-8.4, 23.6, 7.6), (-1.6, 42.4, 14.0), "lead_mid")
    b.cube("torso", "tank_cap_l", (2.4, 42.2, 8.4), (7.6, 44.6, 13.2), "hazard")
    b.cube("torso", "tank_cap_r", (-7.6, 42.2, 8.4), (-2.4, 44.6, 13.2), "hazard")
    b.cube("glow_tanks", "tank_gauge_l", (3.2, 27.4, 13.6), (6.8, 38.6, 14.4), "rad_glow")
    b.cube("glow_tanks", "tank_gauge_r", (-6.8, 27.4, 13.6), (-3.2, 38.6, 14.4), "rad_glow")
    b.cube("torso", "hose_l", (4.0, 40.0, 2.0), (6.2, 44.2, 9.5), "hose")
    b.cube("torso", "hose_r", (-6.2, 40.0, 2.0), (-4.0, 44.2, 9.5), "hose")

    # --- CABEZA: MÁSCARA DE GAS GIGANTE ---
    b.cube("hi_head", "hood", (-5.4, 40.6, -5.6), (5.4, 50.6, 5.0), "hazmat_yel")
    b.cube("hi_head", "mask_plate", (-5.0, 41.2, -6.6), (5.0, 49.4, -4.8), "lead_dark")
    b.cube("hi_head", "filter_l", (3.6, 41.4, -7.8), (6.4, 44.4, -4.6), "grill")
    b.cube("hi_head", "filter_r", (-6.4, 41.4, -7.8), (-3.6, 44.4, -4.6), "grill")
    b.cube("hi_head", "snout", (-2.2, 41.4, -7.8), (2.2, 44.0, -6.2), "lead_mid")
    b.cube("glow_visor", "visor_green", (-4.2, 44.8, -6.9), (4.2, 48.0, -6.1), "rad_glow")

    # --- BRAZO IZQUIERDO MASIVO ---
    b.cube("arm_l", "pauldron_l", (10.4, 34.4, -5.6), (18.8, 42.6, 5.6), "lead_dark")
    b.cube("arm_l", "pauldron_l_band", (18.2, 36.2, -5.8), (19.4, 40.6, 5.8), "hazard")
    b.cube("arm_l", "upper_l", (11.0, 26.8, -4.0), (17.6, 35.0, 4.0), "hazmat_olive")
    b.cube("arm_l", "forearm_l", (10.6, 17.6, -4.4), (18.2, 27.4, 4.4), "lead_mid")
    b.cube("arm_l", "fist_l", (10.4, 14.2, -4.6), (18.4, 18.4, 4.6), "lead_dark")

    # --- BRAZO DERECHO + MAZA DE BARRAS DE URANIO ---
    b.cube("arm_r", "pauldron_r", (-18.8, 34.4, -5.6), (-10.4, 42.6, 5.6), "lead_dark")
    b.cube("arm_r", "pauldron_r_band", (-19.4, 36.2, -5.8), (-18.2, 40.6, 5.8), "hazard")
    b.cube("arm_r", "upper_r", (-17.6, 26.8, -4.0), (-11.0, 35.0, 4.0), "hazmat_olive")
    b.cube("arm_r", "forearm_r", (-18.2, 17.6, -4.4), (-10.6, 27.4, 4.4), "lead_mid")
    b.cube("arm_r", "fist_r", (-18.4, 14.2, -4.6), (-10.4, 18.4, 4.6), "lead_dark")

    # Maza de barras de uranio (apunta hacia -Z)
    b.cube("weapon_uranium", "u_shaft", (-15.8, 16.4, -20.5), (-13.2, 19.0, 6.0), "lead_dark")
    b.cube("weapon_uranium", "u_collar_b", (-18.6, 13.6, -15.5), (-10.4, 21.8, -13.0), "lead_mid")
    b.cube("weapon_uranium", "u_collar_f", (-18.6, 13.6, -26.5), (-10.4, 21.8, -24.0), "lead_mid")
    b.cube("weapon_uranium", "u_cap_front", (-17.6, 14.6, -28.0), (-11.4, 20.8, -26.2), "hazard")
    # 4 barras de uranio emisivas rodeando el núcleo
    b.cube("glow_uranium", "u_rod_1", (-18.2, 18.2, -24.2), (-15.4, 21.0, -15.2), "rad_glow")
    b.cube("glow_uranium", "u_rod_2", (-13.6, 18.2, -24.2), (-10.8, 21.0, -15.2), "rad_glow")
    b.cube("glow_uranium", "u_rod_3", (-18.2, 14.4, -24.2), (-15.4, 17.2, -15.2), "rad_glow")
    b.cube("glow_uranium", "u_rod_4", (-13.6, 14.4, -24.2), (-10.8, 17.2, -15.2), "rad_glow")

    # ==========================================================================
    # ANIMACIONES
    # ==========================================================================
    b.anim(
        "idle",
        length=2.8,
        loop="loop",
        tracks={
            "torso": {
                "rotation": [(0.0, (2, 0, 0)), (1.4, (6, 0, 0)), (2.8, (2, 0, 0))],
                "position": [(0.0, (0, 0, 0)), (1.4, (0, -0.7, 0)), (2.8, (0, 0, 0))],
            },
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (1.4, (8, 0, -10)), (2.8, (4, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-6, 0, 6)), (1.4, (-2, 0, 10)), (2.8, (-6, 0, 6))]},
        },
    )

    b.anim(
        "walk",
        length=1.2,
        loop="loop",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.3, (0, 1.0, 0)), (0.6, (0, 0, 0)), (0.9, (0, 1.0, 0)), (1.2, (0, 0, 0))],
                "rotation": [(0.0, (0, 0, 3)), (0.6, (0, 0, -3)), (1.2, (0, 0, 3))],
            },
            "leg_l": {"rotation": [(0.0, (22, 0, 0)), (0.6, (-22, 0, 0)), (1.2, (22, 0, 0))]},
            "leg_r": {"rotation": [(0.0, (-22, 0, 0)), (0.6, (22, 0, 0)), (1.2, (-22, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-18, 0, -8)), (0.6, (18, 0, -8)), (1.2, (-18, 0, -8))]},
            "arm_r": {"rotation": [(0.0, (14, 0, 8)), (0.6, (-18, 0, 8)), (1.2, (14, 0, 8))]},
        },
    )

    b.anim(
        "attack",
        length=0.85,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.3, (-12, -20, 0)), (0.55, (20, 22, 0)), (0.85, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-6, 0, 6)), (0.3, (-125, -15, 16)), (0.55, (42, 16, -8)), (0.85, (-6, 0, 6))]},
        },
    )

    # SKILL_1: Pulso de Radiación (se agacha 1.2s cargando y libera explosión radial, 1.7s)
    b.anim(
        "skill_1",
        length=1.7,
        loop="once",
        tracks={
            "hip": {"position": [(0.0, (0, 0, 0)), (0.6, (0, -4.5, 0)), (1.1, (0, -5.0, 0)), (1.3, (0, 1.5, 0)), (1.7, (0, 0, 0))]},
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.6, (24, 0, 0)), (1.1, (28, 0, 0)), (1.3, (-22, 0, 0)), (1.7, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (0.6, (28, 0, 20)), (1.1, (32, 0, 24)), (1.3, (-85, 0, -60)), (1.7, (4, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-6, 0, 6)), (0.6, (28, 0, -20)), (1.1, (32, 0, -24)), (1.3, (-85, 0, 60)), (1.7, (-6, 0, 6))]},
        },
    )

    # SKILL_2: Fuga de Barriles (lanza con brazo izquierdo, 1.0s)
    b.anim(
        "skill_2",
        length=1.0,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.35, (-12, 26, 0)), (0.65, (16, -24, 0)), (1.0, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (0.35, (-145, 16, -20)), (0.65, (42, -16, -6)), (1.0, (4, 0, -6))]},
        },
    )

    b.anim(
        "phase",
        length=1.5,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.4, (16, 0, 0)), (0.9, (-24, 0, 0)), (1.5, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (0.9, (-120, 0, -45)), (1.5, (4, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-6, 0, 6)), (0.9, (-135, 0, 40)), (1.5, (-6, 0, 6))]},
        },
    )

    b.anim(
        "death",
        length=1.4,
        loop="hold",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.6, (0, -7, 0)), (1.4, (0, -17, -8))],
                "rotation": [(0.0, (0, 0, 0)), (0.6, (30, 0, 6)), (1.4, (86, 0, 10))],
            },
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (1.4, (-60, 0, -40))]},
            "arm_r": {"rotation": [(0.0, (-6, 0, 6)), (1.4, (-50, 0, 45))]},
        },
    )

    return b


if __name__ == "__main__":
    m = build()
    out = m.save(OUT_DIR, render_preview=True)
    print(f"Generado: {out} ({len(m.elements)} cubos, {len(m.bones)} huesos, {len(m.animations)} animaciones)")
