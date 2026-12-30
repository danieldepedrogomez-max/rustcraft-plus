"""
build_boss_capataz.py — Piloto 3D (T1): Capataz de la Chatarra (`boss_capataz`)

Altura total: ~2.2 bloques (35.5 u BB).
Frente: -Z.
Características:
  - Casco de soldador industrial con visor naranja emisivo (`glow_visor`)
  - Hombrera izquierda de neumático negro con púas metálicas
  - Hombrera derecha de chapa naranja oxidada
  - Peto de chatarra remachado + tubo de escape trasero
  - Maza hidráulica gigante en la mano derecha con bandas de peligro y núcleo caliente
Animaciones: idle, walk, attack, skill_1 (salto sísmico), skill_2 (lanzamiento), phase, death
"""

from __future__ import annotations

import os
from bbmodel_lib import BossModelBuilder

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


def build() -> BossModelBuilder:
    b = BossModelBuilder("boss_capataz")

    # Paleta industrial RustCraft+
    b.mat("iron_dark", (64, 68, 74), "metal", seed=11)
    b.mat("iron_mid", (102, 108, 116), "metal", seed=12)
    b.mat("rust_plate", (142, 74, 34), "rust", accent_rgb=(196, 102, 32), seed=13)
    b.mat("rust_deep", (98, 52, 28), "rust", accent_rgb=(150, 74, 32), seed=14)
    b.mat("hazard", (224, 168, 28), "hazard", accent_rgb=(32, 32, 36), seed=15)
    b.mat("tire", (34, 36, 40), "tire", seed=16)
    b.mat("cloth_dark", (62, 54, 48), "cloth", accent_rgb=(96, 72, 48), seed=17)
    b.mat("leather", (96, 62, 36), "cloth", accent_rgb=(66, 40, 22), seed=18)
    b.mat("grill", (54, 58, 62), "grill", seed=19)
    b.mat("visor_glow", (255, 138, 24), "glow", accent_rgb=(255, 232, 120), seed=20)
    b.mat("piston", (175, 182, 190), "metal", seed=21)

    # Jerarquía de huesos
    b.bone("root", (0, 0, 0))
    b.bone("hip", (0, 14, 0), parent="root")
    b.bone("leg_l", (3.8, 13, 0), parent="hip")
    b.bone("leg_r", (-3.8, 13, 0), parent="hip")

    b.bone("torso", (0, 15, 0), parent="hip")
    b.bone("hi_head", (0, 27.5, 0), parent="torso")
    b.bone("glow_visor", (0, 31, -4.5), parent="hi_head")

    b.bone("arm_l", (8.5, 25.5, 0), parent="torso")
    b.bone("arm_r", (-8.5, 25.5, 0), parent="torso")
    b.bone("weapon_mace", (-9.5, 15.0, -3.5), parent="arm_r")
    b.bone("glow_mace_core", (-9.5, 15.0, -15.0), parent="weapon_mace")

    # --- PIERNAS (altura 0..13.5) ---
    for side, bname in ((1, "leg_l"), (-1, "leg_r")):
        cx = side * 3.8
        # Bota blindada
        b.cube(bname, f"boot_{bname}", (cx - 2.6, 0, -3.2), (cx + 2.6, 4.2, 2.8), "iron_dark")
        b.cube(bname, f"toe_{bname}", (cx - 2.2, 0, -4.2), (cx + 2.2, 2.8, -3.0), "rust_deep")
        # Espinilla / greba
        b.cube(bname, f"shin_{bname}", (cx - 2.3, 4.0, -2.4), (cx + 2.3, 9.0, 2.4), "cloth_dark")
        b.cube(bname, f"greave_{bname}", (cx - 2.6, 4.4, -2.8), (cx + 2.6, 8.6, -1.6), "rust_plate")
        # Rodillera
        b.cube(bname, f"knee_{bname}", (cx - 2.2, 7.6, -3.3), (cx + 2.2, 10.6, -2.0), "iron_mid")
        # Muslo
        b.cube(bname, f"thigh_{bname}", (cx - 2.5, 8.8, -2.6), (cx + 2.5, 13.8, 2.6), "cloth_dark")
        b.cube(bname, f"thigh_plate_{bname}", (cx + (1.8 if side > 0 else -2.9), 9.6, -2.0), (cx + (2.9 if side > 0 else -1.8), 13.2, 2.0), "iron_dark")

    # --- PELVIS / CINTURÓN ---
    b.cube("hip", "pelvis", (-6.2, 13.0, -3.2), (6.2, 16.0, 3.2), "leather")
    b.cube("hip", "belt_buckle", (-2.2, 13.4, -3.8), (2.2, 15.8, -3.0), "hazard")
    b.cube("hip", "pouch_l", (5.5, 12.6, -1.6), (7.3, 15.6, 1.8), "leather")
    b.cube("hip", "pouch_r", (-7.3, 12.6, -1.6), (-5.5, 15.6, 1.8), "iron_dark")

    # --- TORSO (15.5..27.5) ---
    b.cube("torso", "chest_core", (-6.5, 15.8, -3.6), (6.5, 27.2, 3.6), "iron_dark")
    # Peto blindado frontal con placas en V
    b.cube("torso", "chest_plate_main", (-5.8, 17.6, -4.6), (5.8, 26.2, -3.4), "rust_plate")
    b.cube("torso", "chest_hazard", (-4.8, 22.8, -5.0), (4.8, 25.0, -4.3), "hazard")
    b.cube("torso", "chest_grill", (-3.2, 18.2, -5.0), (3.2, 21.8, -4.4), "grill")
    # Cuello blindado / gorguera
    b.cube("torso", "collar", (-4.4, 26.6, -3.8), (4.4, 28.4, 3.8), "iron_mid")
    # Espalda: generador pequeño + tubo de escape asimétrico
    b.cube("torso", "backpack", (-4.6, 17.2, 3.4), (4.6, 25.6, 6.8), "iron_dark")
    b.cube("torso", "backpack_grill", (-3.4, 18.4, 6.5), (3.4, 23.8, 7.2), "grill")
    b.cube("torso", "exhaust_pipe", (2.2, 24.5, 4.6), (4.2, 33.8, 6.6), "iron_mid")
    b.cube("torso", "exhaust_tip", (1.9, 32.8, 4.3), (4.5, 34.4, 6.9), "rust_deep")

    # --- CABEZA: CASCO DE SOLDADOR (27.5..35.5) ---
    b.cube("hi_head", "head_base", (-4.0, 27.6, -4.0), (4.0, 35.0, 4.0), "iron_dark")
    # Máscara de soldador frontal ligeramente inclinada
    b.cube("hi_head", "welder_mask", (-4.4, 27.2, -5.0), (4.4, 35.4, -3.6), "rust_plate")
    b.cube("hi_head", "helmet_crest", (-1.4, 34.6, -4.2), (1.4, 36.2, 4.2), "hazard")
    b.cube("hi_head", "ear_hinge_l", (3.8, 30.2, -1.6), (4.9, 32.6, 1.4), "iron_mid")
    b.cube("hi_head", "ear_hinge_r", (-4.9, 30.2, -1.6), (-3.8, 32.6, 1.4), "iron_mid")
    b.cube("hi_head", "respirator", (-2.2, 27.6, -5.8), (2.2, 29.8, -4.6), "grill")
    # Visor naranja emisivo
    b.cube("glow_visor", "visor_strip", (-3.4, 30.8, -5.3), (3.4, 32.8, -4.7), "visor_glow")

    # --- BRAZO IZQUIERDO + HOMBRERA DE NEUMÁTICO ---
    b.cube("arm_l", "upper_arm_l", (6.4, 20.0, -2.5), (11.0, 26.8, 2.5), "cloth_dark")
    b.cube("arm_l", "forearm_l", (6.2, 13.0, -2.8), (11.2, 20.4, 2.8), "iron_dark")
    b.cube("arm_l", "gauntlet_l", (6.0, 11.4, -3.0), (11.4, 15.2, 3.0), "rust_plate")
    # Hombrera neumático gigante + 3 púas metálicas
    b.cube("arm_l", "tire_main", (6.0, 24.4, -4.2), (12.8, 29.4, 4.2), "tire", rotation=(0, 0, -14), origin=(9.2, 26.8, 0))
    b.cube("arm_l", "tire_spike_1", (11.4, 28.2, -0.8), (14.4, 29.8, 0.8), "piston", rotation=(0, 0, 20), origin=(11.8, 29.0, 0))
    b.cube("arm_l", "tire_spike_2", (11.2, 26.2, -2.8), (13.8, 27.6, -1.4), "piston", rotation=(0, 15, 10), origin=(11.4, 26.8, -2.1))
    b.cube("arm_l", "tire_spike_3", (11.2, 26.2, 1.4), (13.8, 27.6, 2.8), "piston", rotation=(0, -15, 10), origin=(11.4, 26.8, 2.1))

    # --- BRAZO DERECHO + HOMBRERA DE CHAPA ---
    b.cube("arm_r", "upper_arm_r", (-11.0, 20.0, -2.5), (-6.4, 26.8, 2.5), "cloth_dark")
    b.cube("arm_r", "forearm_r", (-11.2, 13.0, -2.8), (-6.2, 20.4, 2.8), "iron_dark")
    b.cube("arm_r", "gauntlet_r", (-11.4, 11.4, -3.0), (-6.0, 15.2, 3.0), "iron_mid")
    b.cube("arm_r", "pauldron_r", (-12.4, 24.0, -3.6), (-6.0, 28.8, 3.6), "rust_plate", rotation=(0, 0, 12), origin=(-9.0, 26.5, 0))
    b.cube("arm_r", "pauldron_r_trim", (-12.7, 25.0, -3.8), (-11.6, 27.4, 3.8), "hazard", rotation=(0, 0, 12), origin=(-9.0, 26.5, 0))

    # --- MAZA HIDRÁULICA DE CHATARRA (apuntando hacia adelante -Z) ---
    # Mango de tubería larga
    b.cube("weapon_mace", "mace_shaft", (-10.3, 13.6, -15.5), (-8.7, 15.4, 4.5), "iron_mid")
    b.cube("weapon_mace", "mace_pommel", (-10.8, 13.1, 4.2), (-8.2, 15.9, 6.2), "rust_deep")
    # Pistón hidráulico sobre el mango
    b.cube("weapon_mace", "mace_piston", (-10.1, 15.4, -12.5), (-8.9, 16.8, -5.0), "piston")
    # Cabezal pesado de la maza
    b.cube("weapon_mace", "mace_head_core", (-13.0, 11.2, -19.5), (-6.0, 17.8, -13.0), "iron_dark")
    b.cube("weapon_mace", "mace_head_band", (-13.3, 12.2, -17.8), (-5.7, 16.8, -14.8), "hazard")
    b.cube("weapon_mace", "mace_plate_top", (-12.4, 17.6, -19.0), (-6.6, 19.0, -13.5), "rust_plate")
    b.cube("weapon_mace", "mace_plate_bot", (-12.4, 10.0, -19.0), (-6.6, 11.4, -13.5), "rust_plate")
    b.cube("weapon_mace", "mace_face_front", (-12.2, 12.0, -20.6), (-6.8, 17.0, -19.3), "rust_deep")
    # Núcleo caliente en los laterales de la maza
    b.cube("glow_mace_core", "mace_glow_l", (-6.2, 13.3, -17.4), (-5.5, 15.7, -15.2), "visor_glow")
    b.cube("glow_mace_core", "mace_glow_r", (-13.5, 13.3, -17.4), (-12.8, 15.7, -15.2), "visor_glow")

    # ==========================================================================
    # ANIMACIONES (6 + phase = 7 estados)
    # ==========================================================================

    # 1. IDLE (respiración pesada industrial, 2.4s loop)
    b.anim(
        "idle",
        length=2.4,
        loop="loop",
        tracks={
            "torso": {
                "rotation": [(0.0, (2, 0, 0)), (1.2, (5, 0, 0)), (2.4, (2, 0, 0))],
                "position": [(0.0, (0, 0, 0)), (1.2, (0, -0.45, 0)), (2.4, (0, 0, 0))],
            },
            "hi_head": {
                "rotation": [(0.0, (0, -4, 0)), (1.2, (3, 4, 0)), (2.4, (0, -4, 0))],
            },
            "arm_l": {
                "rotation": [(0.0, (4, 0, -6)), (1.2, (8, 0, -9)), (2.4, (4, 0, -6))],
            },
            "arm_r": {
                "rotation": [(0.0, (-8, 0, 6)), (1.2, (-4, 0, 9)), (2.4, (-8, 0, 6))],
            },
        },
    )

    # 2. WALK (marcha pesada con balanceo de maza, 1.0s loop)
    b.anim(
        "walk",
        length=1.0,
        loop="loop",
        tracks={
            "hip": {
                "position": [
                    (0.0, (0, 0, 0)),
                    (0.25, (0, 0.7, 0)),
                    (0.5, (0, 0, 0)),
                    (0.75, (0, 0.7, 0)),
                    (1.0, (0, 0, 0)),
                ],
                "rotation": [
                    (0.0, (0, 0, 2)),
                    (0.5, (0, 0, -2)),
                    (1.0, (0, 0, 2)),
                ],
            },
            "leg_l": {
                "rotation": [(0.0, (26, 0, 0)), (0.5, (-26, 0, 0)), (1.0, (26, 0, 0))],
            },
            "leg_r": {
                "rotation": [(0.0, (-26, 0, 0)), (0.5, (26, 0, 0)), (1.0, (-26, 0, 0))],
            },
            "arm_l": {
                "rotation": [(0.0, (-22, 0, -8)), (0.5, (22, 0, -8)), (1.0, (-22, 0, -8))],
            },
            "arm_r": {
                "rotation": [(0.0, (16, 0, 8)), (0.5, (-20, 0, 8)), (1.0, (16, 0, 8))],
            },
            "torso": {
                "rotation": [(0.0, (6, 5, 0)), (0.5, (6, -5, 0)), (1.0, (6, 5, 0))],
            },
        },
    )

    # 3. ATTACK (barrido de maza pesado, 0.75s once)
    b.anim(
        "attack",
        length=0.75,
        loop="once",
        tracks={
            "torso": {
                "rotation": [(0.0, (0, 0, 0)), (0.25, (-12, -22, 0)), (0.45, (18, 24, 0)), (0.75, (0, 0, 0))],
            },
            "arm_r": {
                "rotation": [(0.0, (-8, 0, 6)), (0.25, (-115, -18, 22)), (0.45, (42, 16, -10)), (0.75, (-8, 0, 6))],
            },
            "arm_l": {
                "rotation": [(0.0, (4, 0, -6)), (0.25, (28, 0, -18)), (0.45, (-24, 0, -12)), (0.75, (4, 0, -6))],
            },
        },
    )

    # 4. SKILL_1: Golpe Sísmico (carga 0.9s + impacto brutal al suelo, 1.5s once)
    b.anim(
        "skill_1",
        length=1.5,
        loop="once",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.45, (0, -2.5, 0)), (0.85, (0, 4.5, 0)), (1.05, (0, -3.5, 0)), (1.5, (0, 0, 0))],
            },
            "torso": {
                "rotation": [(0.0, (0, 0, 0)), (0.45, (-18, 0, 0)), (0.85, (-26, 0, 0)), (1.05, (44, 0, 0)), (1.5, (0, 0, 0))],
            },
            "arm_r": {
                "rotation": [(0.0, (-8, 0, 6)), (0.45, (-150, 0, 12)), (0.85, (-165, 0, 6)), (1.05, (52, 0, -12)), (1.5, (-8, 0, 6))],
            },
            "arm_l": {
                "rotation": [(0.0, (4, 0, -6)), (0.45, (-135, 0, -14)), (0.85, (-150, 0, -8)), (1.05, (45, 0, 10)), (1.5, (4, 0, -6))],
            },
        },
    )

    # 5. SKILL_2: Lanzamiento de Chatarra (brazo izquierdo lanza proyectil, 0.9s once)
    b.anim(
        "skill_2",
        length=0.9,
        loop="once",
        tracks={
            "torso": {
                "rotation": [(0.0, (0, 0, 0)), (0.35, (-8, 28, 0)), (0.58, (14, -26, 0)), (0.9, (0, 0, 0))],
            },
            "arm_l": {
                "rotation": [(0.0, (4, 0, -6)), (0.35, (-135, 25, -24)), (0.58, (35, -18, -6)), (0.9, (4, 0, -6))],
            },
            "arm_r": {
                "rotation": [(0.0, (-8, 0, 6)), (0.35, (25, 0, 16)), (0.58, (-15, 0, 12)), (0.9, (-8, 0, 6))],
            },
        },
    )

    # 6. PHASE: Rugido de sobrecarga (<45% HP, 1.3s once)
    b.anim(
        "phase",
        length=1.3,
        loop="once",
        tracks={
            "torso": {
                "rotation": [(0.0, (0, 0, 0)), (0.3, (16, 0, 0)), (0.75, (-22, 0, 0)), (1.3, (0, 0, 0))],
            },
            "hi_head": {
                "rotation": [(0.0, (0, 0, 0)), (0.3, (15, 0, 0)), (0.75, (-32, 0, 0)), (1.3, (0, 0, 0))],
            },
            "arm_l": {
                "rotation": [(0.0, (4, 0, -6)), (0.3, (22, 0, 12)), (0.75, (-95, 0, -42)), (1.3, (4, 0, -6))],
            },
            "arm_r": {
                "rotation": [(0.0, (-8, 0, 6)), (0.3, (22, 0, -12)), (0.75, (-115, 0, 38)), (1.3, (-8, 0, 6))],
            },
        },
    )

    # 7. DEATH: Colapso hacia adelante (1.2s hold)
    b.anim(
        "death",
        length=1.2,
        loop="hold",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.5, (0, -4, 0)), (1.2, (0, -12, -6))],
                "rotation": [(0.0, (0, 0, 0)), (0.5, (28, 0, 6)), (1.2, (86, 0, 12))],
            },
            "arm_l": {
                "rotation": [(0.0, (4, 0, -6)), (1.2, (-65, 0, -35))],
            },
            "arm_r": {
                "rotation": [(0.0, (-8, 0, 6)), (1.2, (-55, 0, 40))],
            },
        },
    )

    return b


if __name__ == "__main__":
    model = build()
    out = model.save(OUT_DIR, render_preview=True)
    print(f"Generado: {out} ({len(model.elements)} cubos, {len(model.bones)} huesos, {len(model.animations)} animaciones)")
