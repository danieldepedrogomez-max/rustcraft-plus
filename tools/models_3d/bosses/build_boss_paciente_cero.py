"""
build_boss_paciente_cero.py — Boss T2.5 (Hospital): Paciente Cero (`boss_paciente_cero`)

Altura total: ~2.4 bloques (38.5 u BB).
Características:
  - Figura médica mutada, ligeramente encorvada e inquietante
  - Bata blanca sucia/rasgada con manchas de sangre/patógeno
  - Máscara de oxígeno rota con ojos bioluminiscentes verde-cian (`glow_eyes`)
  - Soporte metálico de suero (gotero) en el hombro con bolsa brillante (`glow_iv`)
  - Brazo derecho mutado en gran garra-jeringa cargada de patógeno brillante (`glow_syringe`)
Animaciones: idle, walk, attack, skill_1 (zarpazo quirúrgico), skill_2 (nube de patógenos), phase (transfusión), death
"""

from __future__ import annotations

import os
from bbmodel_lib import BossModelBuilder

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


def build() -> BossModelBuilder:
    b = BossModelBuilder("boss_paciente_cero")

    b.mat("coat_dirty", (206, 204, 194), "cloth", accent_rgb=(128, 36, 36), seed=51)
    b.mat("coat_blood", (152, 52, 48), "cloth", accent_rgb=(88, 22, 24), seed=52)
    b.mat("scrubs", (66, 114, 108), "cloth", accent_rgb=(44, 78, 74), seed=53)
    b.mat("skin_mut", (126, 148, 128), "flesh", accent_rgb=(54, 168, 114), seed=54)
    b.mat("flesh_dark", (86, 52, 62), "flesh", accent_rgb=(142, 34, 44), seed=55)
    b.mat("chrome", (166, 178, 186), "metal", seed=56)
    b.mat("steel_dark", (58, 64, 70), "metal", seed=57)
    b.mat("glass_iv", (140, 228, 212), "glass", seed=58)
    b.mat("bio_glow", (48, 242, 164), "glow", accent_rgb=(180, 255, 228), seed=59)
    b.mat("bandage", (184, 178, 158), "cloth", accent_rgb=(110, 92, 72), seed=60)

    # Jerarquía
    b.bone("root", (0, 0, 0))
    b.bone("hip", (0, 15, 0), parent="root")
    b.bone("leg_l", (3.2, 14.5, 0), parent="hip")
    b.bone("leg_r", (-3.2, 14.5, 0), parent="hip")

    b.bone("torso", (0, 15.5, 0), parent="hip", rotation=(8, 0, 0))
    b.bone("iv_stand", (6.0, 28.0, 2.0), parent="torso")
    b.bone("glow_iv", (7.5, 36.5, 1.5), parent="iv_stand")

    b.bone("hi_head", (0, 29.0, -1.5), parent="torso")
    b.bone("glow_eyes", (0, 32.8, -5.0), parent="hi_head")

    b.bone("arm_l", (7.2, 27.5, -0.5), parent="torso")
    b.bone("arm_r", (-7.8, 27.5, -0.5), parent="torso")
    b.bone("glow_syringe", (-9.8, 15.5, -7.0), parent="arm_r")

    # --- PIERNAS DELGADAS PERO ALTAS (0..15) ---
    for side, bname in ((1, "leg_l"), (-1, "leg_r")):
        cx = side * 3.2
        b.cube(bname, f"shoe_{bname}", (cx - 2.0, 0, -3.2), (cx + 2.0, 2.6, 2.2), "steel_dark")
        b.cube(bname, f"calf_{bname}", (cx - 1.8, 2.4, -1.8), (cx + 1.8, 8.8, 1.8), "scrubs")
        b.cube(bname, f"wrap_{bname}", (cx - 2.0, 4.2, -2.0), (cx + 2.0, 6.8, 2.0), "bandage")
        b.cube(bname, f"thigh_{bname}", (cx - 2.1, 8.6, -2.1), (cx + 2.1, 14.8, 2.1), "scrubs")
        # Faldones rasgados de la bata
        b.cube(bname, f"coat_tail_{bname}", (cx - 2.4, 6.2, -2.5), (cx + 2.4, 14.5, 2.5), "coat_dirty")

    # --- PELVIS ---
    b.cube("hip", "pelvis", (-5.2, 14.2, -2.6), (5.2, 16.8, 2.6), "scrubs")
    b.cube("hip", "coat_belt", (-5.6, 14.6, -3.0), (5.6, 16.4, 3.0), "coat_blood")

    # --- TORSO ENCORVADO CON BATA RASGADA + COSTILLAS MUTADAS ---
    b.cube("torso", "rib_core", (-5.0, 16.5, -3.0), (5.0, 28.6, 3.0), "flesh_dark")
    # Bata abierta por delante dejando ver mutación
    b.cube("torso", "coat_left", (1.4, 16.2, -3.6), (6.0, 28.8, 3.6), "coat_dirty")
    b.cube("torso", "coat_right", (-6.0, 16.2, -3.6), (-1.6, 28.8, 3.6), "coat_dirty")
    b.cube("torso", "coat_back", (-6.0, 15.8, 1.8), (6.0, 29.0, 3.8), "coat_dirty")
    b.cube("torso", "blood_stain", (-5.8, 17.5, -3.8), (-1.5, 23.0, -3.3), "coat_blood")
    b.cube("torso", "collar_l", (2.0, 27.6, -4.0), (5.2, 30.2, 2.4), "coat_dirty")
    b.cube("torso", "collar_r", (-5.2, 27.6, -4.0), (-2.0, 30.2, 2.4), "coat_dirty")
    # Núcleo orgánico / ampollas en el pecho abierto
    b.cube("torso", "bio_rib1", (-1.8, 20.4, -3.5), (1.8, 22.0, -2.4), "skin_mut")
    b.cube("torso", "bio_rib2", (-2.0, 23.2, -3.5), (2.0, 24.8, -2.4), "skin_mut")
    b.cube("torso", "bio_cyst", (-1.4, 21.4, -3.8), (1.4, 24.0, -2.8), "bio_glow")
    # Espalda: joroba mutada + cánulas
    b.cube("torso", "hunch", (-4.4, 24.0, 2.8), (4.4, 30.2, 6.2), "skin_mut")
    b.cube("torso", "tube_back", (-2.6, 26.0, 5.6), (2.6, 29.2, 7.2), "bio_glow")

    # Soporte metálico de suero (gotero) saliendo del hombro izquierdo
    b.cube("iv_stand", "iv_pole", (5.4, 27.5, 1.6), (6.4, 41.0, 2.6), "chrome")
    b.cube("iv_stand", "iv_hook", (5.4, 40.2, 1.6), (9.2, 41.2, 2.6), "chrome")
    b.cube("glow_iv", "iv_bag", (6.8, 34.4, 0.8), (9.6, 39.8, 3.2), "bio_glow")
    b.cube("iv_stand", "iv_bag_frame", (6.6, 39.4, 0.6), (9.8, 40.4, 3.4), "glass_iv")

    # --- CABEZA: MÁSCARA DE OXÍGENO ROTA + OJOS BRILLANTES ---
    b.cube("hi_head", "head_skull", (-3.6, 29.2, -5.2), (3.6, 36.8, 2.0), "skin_mut")
    b.cube("hi_head", "head_bandage", (-3.9, 34.0, -5.5), (3.9, 37.2, 2.3), "bandage")
    # Máscara de oxígeno rota en la boca
    b.cube("hi_head", "o2_mask", (-2.4, 29.4, -6.4), (2.4, 32.4, -4.8), "glass_iv")
    b.cube("hi_head", "o2_valve", (-1.0, 29.8, -7.2), (1.0, 31.4, -6.2), "chrome")
    b.cube("hi_head", "o2_strap_l", (3.4, 30.8, -5.0), (4.0, 32.0, 1.8), "steel_dark")
    b.cube("hi_head", "o2_strap_r", (-4.0, 30.8, -5.0), (-3.4, 32.0, 1.8), "steel_dark")
    # Ojos bioluminiscentes
    b.cube("glow_eyes", "eye_l", (1.0, 32.8, -5.5), (2.6, 34.0, -4.9), "bio_glow")
    b.cube("glow_eyes", "eye_r", (-2.6, 32.8, -5.5), (-1.0, 34.0, -4.9), "bio_glow")

    # --- BRAZO IZQUIERDO (largo, con vendas y garras finas) ---
    b.cube("arm_l", "upper_l", (5.8, 20.5, -2.2), (9.0, 28.4, 1.4), "coat_dirty")
    b.cube("arm_l", "forearm_l", (6.0, 12.2, -2.0), (8.8, 20.8, 1.2), "skin_mut")
    b.cube("arm_l", "wrap_arm_l", (5.8, 15.0, -2.2), (9.0, 18.2, 1.4), "bandage")
    b.cube("arm_l", "claw_l1", (6.2, 8.8, -2.0), (7.0, 12.4, -1.0), "flesh_dark")
    b.cube("arm_l", "claw_l2", (7.4, 8.4, -1.8), (8.2, 12.4, -0.8), "flesh_dark")
    b.cube("arm_l", "claw_l3", (6.8, 9.2, 0.2), (7.8, 12.4, 1.2), "flesh_dark")

    # --- BRAZO DERECHO MUTANTE: GARRA-JERINGA BIOLÓGICA GIGANTE ---
    b.cube("arm_r", "mut_shoulder", (-11.6, 23.6, -3.4), (-5.8, 29.6, 2.8), "skin_mut")
    b.cube("arm_r", "mut_bicep", (-11.4, 18.2, -3.2), (-6.4, 24.4, 2.4), "flesh_dark")
    b.cube("arm_r", "mut_forearm", (-12.2, 13.0, -7.8), (-6.6, 19.2, 1.8), "skin_mut")
    # Cilindro de jeringa integrado en el antebrazo
    b.cube("arm_r", "syr_cap_back", (-11.6, 14.0, 1.4), (-7.2, 18.4, 3.2), "chrome")
    b.cube("arm_r", "syr_plunger", (-10.2, 15.4, 3.0), (-8.6, 17.0, 6.2), "chrome")
    b.cube("arm_r", "syr_cap_front", (-11.6, 14.0, -11.4), (-7.2, 18.4, -9.8), "chrome")
    b.cube("glow_syringe", "syr_fluid", (-11.2, 14.6, -10.0), (-7.6, 17.8, -3.2), "bio_glow")
    b.cube("arm_r", "syr_cage_t", (-10.0, 18.0, -10.2), (-8.8, 18.8, -2.4), "steel_dark")
    b.cube("arm_r", "syr_cage_b", (-10.0, 13.6, -10.2), (-8.8, 14.4, -2.4), "steel_dark")
    # Aguja quirúrgica gigante + garras orgánicas laterales
    b.cube("arm_r", "syr_needle", (-10.0, 15.6, -21.2), (-8.8, 16.8, -11.2), "chrome")
    b.cube("arm_r", "mut_claw_1", (-12.4, 13.2, -14.8), (-11.0, 14.8, -9.6), "flesh_dark")
    b.cube("arm_r", "mut_claw_2", (-7.8, 13.2, -14.8), (-6.4, 14.8, -9.6), "flesh_dark")

    # ==========================================================================
    # ANIMACIONES
    # ==========================================================================
    b.anim(
        "idle",
        length=2.6,
        loop="loop",
        tracks={
            "torso": {"rotation": [(0.0, (8, 0, -2)), (1.3, (13, 0, 2)), (2.6, (8, 0, -2))]},
            "hi_head": {"rotation": [(0.0, (-4, -8, 6)), (1.3, (4, 8, -6)), (2.6, (-4, -8, 6))]},
            "arm_l": {"rotation": [(0.0, (12, 0, -6)), (1.3, (18, 0, -10)), (2.6, (12, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-12, 0, 6)), (1.3, (-6, 0, 10)), (2.6, (-12, 0, 6))]},
            "iv_stand": {"rotation": [(0.0, (0, 0, -3)), (1.3, (0, 0, 4)), (2.6, (0, 0, -3))]},
        },
    )

    b.anim(
        "walk",
        length=0.9,
        loop="loop",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.22, (0, 0.9, 0)), (0.45, (0, 0, 0)), (0.68, (0, 0.9, 0)), (0.9, (0, 0, 0))],
                "rotation": [(0.0, (0, 0, 3)), (0.45, (0, 0, -3)), (0.9, (0, 0, 3))],
            },
            "leg_l": {"rotation": [(0.0, (28, 0, 0)), (0.45, (-28, 0, 0)), (0.9, (28, 0, 0))]},
            "leg_r": {"rotation": [(0.0, (-28, 0, 0)), (0.45, (28, 0, 0)), (0.9, (-28, 0, 0))]},
            "torso": {"rotation": [(0.0, (14, 6, 0)), (0.45, (14, -6, 0)), (0.9, (14, 6, 0))]},
            "arm_l": {"rotation": [(0.0, (-24, 0, -10)), (0.45, (24, 0, -10)), (0.9, (-24, 0, -10))]},
            "arm_r": {"rotation": [(0.0, (-24, 0, 8)), (0.45, (-36, 0, 8)), (0.9, (-24, 0, 8))]},
        },
    )

    b.anim(
        "attack",
        length=0.65,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (8, 0, 0)), (0.2, (-6, -24, 0)), (0.4, (22, 26, 0)), (0.65, (8, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-12, 0, 6)), (0.2, (-95, -25, 22)), (0.4, (32, 18, -14)), (0.65, (-12, 0, 6))]},
        },
    )

    # SKILL_1: Zarpazo Quirúrgico (estocada rápida con aguja, 1.1s)
    b.anim(
        "skill_1",
        length=1.1,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (8, 0, 0)), (0.45, (-10, -34, 0)), (0.7, (28, 30, 0)), (1.1, (8, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-12, 0, 6)), (0.45, (-55, -28, 16)), (0.7, (-92, 12, -8)), (1.1, (-12, 0, 6))]},
            "arm_l": {"rotation": [(0.0, (12, 0, -6)), (0.45, (32, 0, -24)), (0.7, (-45, 0, -12)), (1.1, (12, 0, -6))]},
        },
    )

    # SKILL_2: Nube de Patógenos (rompe frasco al suelo, 1.2s)
    b.anim(
        "skill_2",
        length=1.2,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (8, 0, 0)), (0.4, (-16, 18, 0)), (0.7, (38, -16, 0)), (1.2, (8, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (12, 0, -6)), (0.4, (-145, 0, -18)), (0.7, (45, 0, 10)), (1.2, (12, 0, -6))]},
        },
    )

    # PHASE: Transfusión (abre brazos y canaliza energía verde, 1.5s)
    b.anim(
        "phase",
        length=1.5,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (8, 0, 0)), (0.5, (-22, 0, 0)), (1.1, (-22, 0, 0)), (1.5, (8, 0, 0))]},
            "hi_head": {"rotation": [(0.0, (0, 0, 0)), (0.5, (-34, 0, 0)), (1.1, (-34, 0, 0)), (1.5, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (12, 0, -6)), (0.5, (-70, 0, -58)), (1.1, (-70, 0, -58)), (1.5, (12, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-12, 0, 6)), (0.5, (-70, 0, 58)), (1.1, (-70, 0, 58)), (1.5, (-12, 0, 6))]},
        },
    )

    b.anim(
        "death",
        length=1.2,
        loop="hold",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.5, (0, -4, 0)), (1.2, (0, -12, -5))],
                "rotation": [(0.0, (0, 0, 0)), (0.5, (32, 0, -8)), (1.2, (88, 0, -16))],
            },
            "arm_l": {"rotation": [(0.0, (12, 0, -6)), (1.2, (-55, 0, -35))]},
            "arm_r": {"rotation": [(0.0, (-12, 0, 6)), (1.2, (-55, 0, 35))]},
        },
    )

    return b


if __name__ == "__main__":
    m = build()
    out = m.save(OUT_DIR, render_preview=True)
    print(f"Generado: {out} ({len(m.elements)} cubos, {len(m.bones)} huesos, {len(m.animations)} animaciones)")
