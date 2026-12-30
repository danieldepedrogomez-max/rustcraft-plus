"""
build_boss_rey_oxido.py — Boss T4 (Base Militar): Rey Óxido (`boss_rey_oxido`)

Altura total: ~3.8 bloques (61 u BB).
Características:
  - Comandante colosal con servo-armadura industrial ennegrecida y rojo-óxido
  - Casco táctico imperial con doble antena de radio y visor/corona incandescente (`glow_visor`)
  - Reactor de magma en la espalda con rejillas incandescentes y 2 chimeneas altas (`glow_reactor`)
  - Hombreras masivas blindadas con chapas remachadas y espinas
  - Gran hacha térmica de doble filo con bordes al rojo vivo (`weapon_axe` + `glow_blade`)
Animaciones: idle, walk, attack, skill_1 (salto aplastante), skill_2 (lanzallamas/mortero), phase (sobrecarga), death
"""

from __future__ import annotations

import os
from bbmodel_lib import BossModelBuilder

OUT_DIR = os.path.dirname(os.path.abspath(__file__))


def build() -> BossModelBuilder:
    b = BossModelBuilder("boss_rey_oxido")

    b.mat("obsidian_steel", (32, 32, 38), "metal", seed=111)
    b.mat("steel_dark", (58, 56, 62), "metal", seed=112)
    b.mat("rust_crimson", (134, 42, 26), "rust", accent_rgb=(194, 72, 28), seed=113)
    b.mat("rust_bronze", (148, 82, 36), "rust", accent_rgb=(198, 122, 42), seed=114)
    b.mat("hazard", (228, 142, 24), "hazard", accent_rgb=(26, 24, 28), seed=115)
    b.mat("grill", (36, 32, 34), "grill", seed=116)
    b.mat("magma_glow", (255, 92, 22), "glow", accent_rgb=(255, 228, 110), seed=117)
    b.mat("magma_hot", (255, 168, 36), "glow", accent_rgb=(255, 250, 190), seed=118)
    b.mat("chrome", (166, 170, 178), "metal", seed=119)

    # Jerarquía (escala 3.8 bloques = 61 u)
    b.bone("root", (0, 0, 0))
    b.bone("hip", (0, 23, 0), parent="root")
    b.bone("leg_l", (7.4, 22.5, 0), parent="hip")
    b.bone("leg_r", (-7.4, 22.5, 0), parent="hip")

    b.bone("torso", (0, 24.0, 0), parent="hip")
    b.bone("glow_reactor", (0, 38.0, 10.0), parent="torso")
    b.bone("hi_head", (0, 48.0, -1.5), parent="torso")
    b.bone("glow_visor", (0, 52.5, -6.5), parent="hi_head")

    b.bone("arm_l", (17.0, 44.5, 0), parent="torso")
    b.bone("arm_r", (-17.0, 44.5, 0), parent="torso")
    b.bone("weapon_axe", (-18.0, 22.0, -4.0), parent="arm_r")
    b.bone("glow_blade", (-18.0, 22.0, -26.0), parent="weapon_axe")

    # --- PIERNAS COLOSALES (0..23) ---
    for side, bname in ((1, "leg_l"), (-1, "leg_r")):
        cx = side * 7.4
        b.cube(bname, f"boot_{bname}", (cx - 4.8, 0, -6.2), (cx + 4.8, 6.0, 5.0), "obsidian_steel")
        b.cube(bname, f"toe_{bname}", (cx - 4.0, 0, -7.6), (cx + 4.0, 3.8, -5.8), "rust_crimson")
        b.cube(bname, f"shin_{bname}", (cx - 4.2, 5.6, -4.4), (cx + 4.2, 15.2, 4.4), "steel_dark")
        b.cube(bname, f"greave_{bname}", (cx - 4.8, 6.4, -5.2), (cx + 4.8, 14.4, -2.6), "rust_crimson")
        b.cube(bname, f"knee_{bname}", (cx - 4.0, 13.6, -6.0), (cx + 4.0, 17.8, -3.4), "rust_bronze")
        b.cube(bname, f"thigh_{bname}", (cx - 4.8, 15.0, -4.8), (cx + 4.8, 23.2, 4.8), "obsidian_steel")
        b.cube(bname, f"thigh_plate_{bname}", (cx + (3.8 if side > 0 else -5.4), 16.0, -3.6), (cx + (5.4 if side > 0 else -3.8), 22.2, 3.6), "rust_crimson")

    # --- PELVIS + FALDA BLINDADA ---
    b.cube("hip", "pelvis", (-12.6, 22.2, -6.0), (12.6, 27.2, 6.0), "obsidian_steel")
    b.cube("hip", "belt_plate", (-5.4, 21.0, -6.8), (5.4, 26.6, -5.2), "rust_bronze")
    b.cube("hip", "belt_skull_glow", (-2.2, 22.8, -7.1), (2.2, 25.0, -6.5), "magma_glow")

    # --- TORSO SERVO-ARMADURA IMPERIAL (26..48) ---
    b.cube("torso", "chest_core", (-13.6, 26.8, -7.2), (13.6, 47.6, 7.2), "obsidian_steel")
    b.cube("torso", "chest_armor_main", (-12.4, 34.4, -9.0), (12.4, 46.8, -6.4), "rust_crimson")
    b.cube("torso", "chest_armor_abs", (-10.0, 28.0, -8.4), (10.0, 34.8, -6.4), "steel_dark")
    b.cube("torso", "chest_grill", (-6.2, 29.0, -8.8), (6.2, 33.4, -8.0), "grill")
    b.cube("torso", "chest_v_core", (-3.8, 37.2, -9.4), (3.8, 43.2, -8.4), "obsidian_steel")
    b.cube("glow_reactor", "chest_ember", (-2.6, 38.2, -9.6), (2.6, 42.2, -8.8), "magma_glow")
    b.cube("torso", "collar_gorget", (-10.6, 46.4, -8.2), (10.6, 50.8, 7.4), "obsidian_steel")
    b.cube("torso", "collar_trim", (-9.8, 49.4, -8.6), (9.8, 51.2, -7.4), "rust_bronze")

    # Reactor de magma en la espalda + 2 chimeneas altas
    b.cube("torso", "reactor_housing", (-10.4, 28.6, 6.8), (10.4, 47.4, 14.0), "obsidian_steel")
    b.cube("torso", "reactor_frame", (-8.4, 30.8, 13.4), (8.4, 45.2, 15.0), "rust_crimson")
    b.cube("glow_reactor", "reactor_magma", (-6.8, 32.2, 13.8), (6.8, 43.8, 15.3), "magma_glow")
    b.cube("torso", "reactor_bar_1", (-7.6, 35.4, 14.8), (7.6, 36.8, 15.8), "obsidian_steel")
    b.cube("torso", "reactor_bar_2", (-7.6, 39.6, 14.8), (7.6, 41.0, 15.8), "obsidian_steel")
    # 2 Chimeneas de escape industriales sobre los hombros
    b.cube("torso", "stack_l", (5.4, 46.8, 8.6), (8.8, 59.8, 12.0), "steel_dark")
    b.cube("torso", "stack_r", (-8.8, 46.8, 8.6), (-5.4, 59.8, 12.0), "steel_dark")
    b.cube("torso", "stack_cap_l", (4.8, 58.2, 8.0), (9.4, 60.4, 12.6), "rust_bronze")
    b.cube("torso", "stack_cap_r", (-9.4, 58.2, 8.0), (-4.8, 60.4, 12.6), "rust_bronze")
    b.cube("glow_reactor", "stack_glow_l", (5.8, 59.6, 9.0), (8.4, 60.8, 11.6), "magma_hot")
    b.cube("glow_reactor", "stack_glow_r", (-8.4, 59.6, 9.0), (-5.8, 60.8, 11.6), "magma_hot")

    # --- CABEZA: CASCO IMPERIAL CON ANTENAS + VISOR/CORONA MAGMA ---
    b.cube("hi_head", "helm_base", (-5.4, 48.2, -5.8), (5.4, 58.2, 4.8), "obsidian_steel")
    b.cube("hi_head", "helm_faceplate", (-5.8, 48.6, -6.8), (5.8, 57.6, -4.6), "rust_crimson")
    b.cube("hi_head", "helm_crown_c", (-1.6, 57.4, -6.6), (1.6, 61.6, 4.4), "rust_bronze")
    b.cube("hi_head", "helm_crown_l", (3.6, 57.4, -6.2), (5.6, 60.8, -3.4), "rust_bronze")
    b.cube("hi_head", "helm_crown_r", (-5.6, 57.4, -6.2), (-3.6, 60.8, -3.4), "rust_bronze")
    b.cube("hi_head", "mouth_grill", (-3.4, 48.8, -7.4), (3.4, 51.8, -6.0), "grill")
    # Doble antena táctica de comandante
    b.cube("hi_head", "ant_base_l", (5.2, 52.0, -1.0), (6.6, 55.6, 1.4), "steel_dark")
    b.cube("hi_head", "ant_rod_l", (5.6, 55.4, -0.2), (6.4, 65.0, 0.6), "chrome")
    b.cube("hi_head", "ant_base_r", (-6.6, 52.0, -1.0), (-5.2, 55.6, 1.4), "steel_dark")
    b.cube("hi_head", "ant_rod_r", (-6.4, 55.4, -0.2), (-5.6, 63.0, 0.6), "chrome")
    # Visor magma incandescente
    b.cube("glow_visor", "visor_magma", (-4.8, 52.4, -7.1), (4.8, 55.0, -6.1), "magma_hot")

    # --- BRAZO IZQUIERDO (HOMBRERA CON ESPINAS + LANZALLAMAS DE MUÑECA) ---
    b.cube("arm_l", "pauldron_l", (12.8, 40.0, -6.6), (22.6, 49.8, 6.6), "rust_crimson", rotation=(0, 0, -12), origin=(17.5, 45.0, 0))
    b.cube("arm_l", "pauldron_l_trim", (21.6, 41.2, -6.8), (23.2, 48.4, 6.8), "rust_bronze", rotation=(0, 0, -12), origin=(17.5, 45.0, 0))
    b.cube("arm_l", "spike_l1", (19.0, 49.4, -1.0), (21.4, 54.0, 1.0), "chrome", rotation=(0, 0, -24), origin=(20.2, 49.8, 0))
    b.cube("arm_l", "upper_l", (13.6, 30.8, -4.4), (20.4, 40.8, 4.4), "obsidian_steel")
    b.cube("arm_l", "forearm_l", (13.0, 20.6, -5.0), (21.2, 31.4, 5.0), "steel_dark")
    b.cube("arm_l", "flamer_nozzle", (15.2, 22.0, -11.4), (19.0, 25.8, -4.6), "rust_bronze")
    b.cube("arm_l", "fist_l", (12.8, 16.0, -5.2), (21.4, 21.4, 5.2), "obsidian_steel")

    # --- BRAZO DERECHO + GRAN HACHA TÉRMICA DE DOBLE FILO ---
    b.cube("arm_r", "pauldron_r", (-22.6, 40.0, -6.6), (-12.8, 49.8, 6.6), "rust_crimson", rotation=(0, 0, 12), origin=(-17.5, 45.0, 0))
    b.cube("arm_r", "pauldron_r_trim", (-23.2, 41.2, -6.8), (-21.6, 48.4, 6.8), "rust_bronze", rotation=(0, 0, 12), origin=(-17.5, 45.0, 0))
    b.cube("arm_r", "spike_r1", (-21.4, 49.4, -1.0), (-19.0, 54.0, 1.0), "chrome", rotation=(0, 0, 24), origin=(-20.2, 49.8, 0))
    b.cube("arm_r", "upper_r", (-20.4, 30.8, -4.4), (-13.6, 40.8, 4.4), "obsidian_steel")
    b.cube("arm_r", "forearm_r", (-21.2, 20.6, -5.0), (-13.0, 31.4, 5.0), "steel_dark")
    b.cube("arm_r", "fist_r", (-21.4, 16.0, -5.2), (-12.8, 21.4, 5.2), "obsidian_steel")

    # Gran Hacha Térmica (apuntando hacia adelante -Z)
    b.cube("weapon_axe", "axe_shaft", (-18.4, 17.6, -34.0), (-15.8, 20.2, 10.0), "steel_dark")
    b.cube("weapon_axe", "axe_pommel", (-19.2, 16.8, 9.6), (-15.0, 21.0, 13.0), "rust_bronze")
    b.cube("weapon_axe", "axe_collar", (-19.6, 16.2, -29.0), (-14.6, 21.6, -21.0), "obsidian_steel")
    # Hoja superior e inferior de acero oscuro
    b.cube("weapon_axe", "blade_top", (-18.0, 21.0, -33.0), (-16.2, 31.0, -21.0), "obsidian_steel")
    b.cube("weapon_axe", "blade_bot", (-18.0, 6.8, -33.0), (-16.2, 16.8, -21.0), "obsidian_steel")
    b.cube("weapon_axe", "blade_tip", (-17.8, 17.0, -38.5), (-16.4, 20.8, -32.8), "chrome")
    # Filos térmicos al rojo vivo (emisivos)
    b.cube("glow_blade", "edge_top", (-17.7, 29.8, -34.0), (-16.5, 32.8, -20.2), "magma_hot")
    b.cube("glow_blade", "edge_bot", (-17.7, 5.0, -34.0), (-16.5, 8.0, -20.2), "magma_hot")
    b.cube("glow_blade", "core_axe", (-19.9, 17.4, -27.2), (-14.3, 20.4, -22.8), "magma_glow")

    # ==========================================================================
    # ANIMACIONES
    # ==========================================================================
    b.anim(
        "idle",
        length=2.8,
        loop="loop",
        tracks={
            "torso": {
                "rotation": [(0.0, (2, 0, 0)), (1.4, (5, 0, 0)), (2.8, (2, 0, 0))],
                "position": [(0.0, (0, 0, 0)), (1.4, (0, -0.7, 0)), (2.8, (0, 0, 0))],
            },
            "hi_head": {"rotation": [(0.0, (0, -5, 0)), (1.4, (2, 5, 0)), (2.8, (0, -5, 0))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (1.4, (8, 0, -10)), (2.8, (4, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-8, 0, 6)), (1.4, (-4, 0, 10)), (2.8, (-8, 0, 6))]},
        },
    )

    b.anim(
        "walk",
        length=1.15,
        loop="loop",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.28, (0, 1.1, 0)), (0.58, (0, 0, 0)), (0.86, (0, 1.1, 0)), (1.15, (0, 0, 0))],
                "rotation": [(0.0, (0, 0, 2.5)), (0.58, (0, 0, -2.5)), (1.15, (0, 0, 2.5))],
            },
            "leg_l": {"rotation": [(0.0, (22, 0, 0)), (0.58, (-22, 0, 0)), (1.15, (22, 0, 0))]},
            "leg_r": {"rotation": [(0.0, (-22, 0, 0)), (0.58, (22, 0, 0)), (1.15, (-22, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (-20, 0, -8)), (0.58, (20, 0, -8)), (1.15, (-20, 0, -8))]},
            "arm_r": {"rotation": [(0.0, (14, 0, 8)), (0.58, (-20, 0, 8)), (1.15, (14, 0, 8))]},
        },
    )

    b.anim(
        "attack",
        length=0.8,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.28, (-14, -26, 0)), (0.52, (20, 28, 0)), (0.8, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-8, 0, 6)), (0.28, (-128, -22, 20)), (0.52, (46, 20, -14)), (0.8, (-8, 0, 6))]},
        },
    )

    # SKILL_1: Salto Aplastante (salto + hachazo brutal al suelo, 1.6s)
    b.anim(
        "skill_1",
        length=1.6,
        loop="once",
        tracks={
            "hip": {"position": [(0.0, (0, 0, 0)), (0.45, (0, -4, 0)), (0.9, (0, 7, 0)), (1.12, (0, -5, 0)), (1.6, (0, 0, 0))]},
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.45, (-16, 0, 0)), (0.9, (-28, 0, 0)), (1.12, (46, 0, 0)), (1.6, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-8, 0, 6)), (0.45, (-145, 0, 14)), (0.9, (-170, 0, 6)), (1.12, (56, 0, -12)), (1.6, (-8, 0, 6))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (0.9, (-120, 0, -28)), (1.12, (40, 0, -12)), (1.6, (4, 0, -6))]},
        },
    )

    # SKILL_2: Lanzallamas / Barrido de fuego (brazo izquierdo barre en cono, 1.5s)
    b.anim(
        "skill_2",
        length=1.5,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.3, (8, -28, 0)), (1.1, (8, 32, 0)), (1.5, (0, 0, 0))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (0.3, (-84, -22, -8)), (1.1, (-84, 28, -8)), (1.5, (4, 0, -6))]},
            "arm_r": {"rotation": [(0.0, (-8, 0, 6)), (0.3, (22, 0, 18)), (1.1, (22, 0, 18)), (1.5, (-8, 0, 6))]},
        },
    )

    # PHASE: Sobrecarga / Impacto Orbital (alza el hacha al cielo llamando al cielo, 1.6s)
    b.anim(
        "phase",
        length=1.6,
        loop="once",
        tracks={
            "torso": {"rotation": [(0.0, (0, 0, 0)), (0.4, (16, 0, 0)), (0.9, (-24, 0, 0)), (1.6, (0, 0, 0))]},
            "hi_head": {"rotation": [(0.0, (0, 0, 0)), (0.9, (-35, 0, 0)), (1.6, (0, 0, 0))]},
            "arm_r": {"rotation": [(0.0, (-8, 0, 6)), (0.9, (-168, 0, 18)), (1.6, (-8, 0, 6))]},
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (0.9, (-115, 0, -45)), (1.6, (4, 0, -6))]},
        },
    )

    b.anim(
        "death",
        length=1.5,
        loop="hold",
        tracks={
            "hip": {
                "position": [(0.0, (0, 0, 0)), (0.65, (0, -8, 0)), (1.5, (0, -21, -9))],
                "rotation": [(0.0, (0, 0, 0)), (0.65, (28, 0, 6)), (1.5, (86, 0, 10))],
            },
            "arm_l": {"rotation": [(0.0, (4, 0, -6)), (1.5, (-65, 0, -42))]},
            "arm_r": {"rotation": [(0.0, (-8, 0, 6)), (1.5, (-55, 0, 48))]},
        },
    )

    return b


if __name__ == "__main__":
    m = build()
    out = m.save(OUT_DIR, render_preview=True)
    print(f"Generado: {out} ({len(m.elements)} cubos, {len(m.bones)} huesos, {len(m.animations)} animaciones)")
