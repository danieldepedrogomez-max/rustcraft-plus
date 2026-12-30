"""
Model #18: crate_leyenda — Mythic Obsidian & Gold Relic Lobby Crate (Crate Leyenda)
Dedicated 64x64 pixel-art texture + ~44 3D elements (upgraded from a flat minecraft:block/cube!):
- Deep sculpted obsidian-netherite vault body on flared gilded claw feet with royal purple trim panels
- Vaulted 3-tier arched treasure lid with glowing amethyst-magenta seam aura beneath the lid
- Heavy ornate carved gold corner pillars, arched gold lid straps & flared corner crest horns
- Front & back heraldic gold lock escutcheons with 3D diamond-cut glowing amethyst gems (+45 deg!)
- Crowned central mythic crystal spire nestled inside 4 gilded claws atop the vaulted lid
"""
from __future__ import annotations

import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, TEX_ITEM_DIR, ModelBuilder, TextureCanvas


def build_texture() -> TextureCanvas:
    c = TextureCanvas(64, 64, seed=1818, bg=(18, 12, 26, 255))

    # (0, 0, 28, 28): Deep enchanted obsidian-netherite dark indigo plates with faint purple veins
    c.register("obsidian", 0, 0, 28, 28)
    c.paint_metal_plate(0, 0, 28, 28, base=(36, 30, 48), rust_amount=0.0, scratches=5, bevel=True, brushed_dir="v", rivets=True)
    # Subtle enchanted amethyst hairline veins
    for vx, vy in [(5,6),(6,7),(7,7),(8,8),(18,16),(19,17),(20,17),(21,18),(12,22),(13,21)]:
        c.blend_px(vx, vy, (152, 68, 224), 0.65)

    # (28, 0, 20, 28): Rich burnished royal gold filigree & armor molding
    c.register("royal_gold", 28, 0, 20, 28)
    c.paint_metal_plate(28, 0, 20, 28, base=(228, 178, 54), rust_amount=0.0, scratches=4, bevel=True, brushed_dir="h", rivets=True)
    # Ornate engraved dark-gold filigree channel
    for gx in range(31, 45, 3):
        c.set_px(gx, 13, (128, 86, 18))
        c.set_px(gx + 1, 14, (255, 226, 118))

    # (48, 0, 16, 28): Deep royal purple velvet / rune inlay recessed panels
    c.register("royal_purple", 48, 0, 16, 28)
    c.paint_metal_plate(48, 0, 16, 28, base=(78, 34, 118), rust_amount=0.0, scratches=2, bevel=True, brushed_dir="v", rivets=False)
    # Gold rune diamond etched in center
    c.fill_rect(54, 11, 4, 6, (218, 168, 52))
    c.fill_rect(55, 12, 2, 4, (176, 82, 248))

    # (0, 28, 26, 18): Radiant glowing amethyst-magenta mythic crystal gem (faceted specular!)
    c.register("gem_glow", 0, 28, 26, 18)
    for py in range(18):
        for px in range(26):
            t = (px / 25.0 + py / 17.0) * 0.5
            r = int(248 - t * 92)
            g = int(142 - t * 102)
            b = int(255 - t * 35)
            c.set_px(px, 28 + py, (r, max(20, g), b))
    # Crisp crystal facet highlights
    c.fill_rect(4, 31, 8, 5, (255, 212, 255))
    c.fill_rect(6, 32, 4, 3, (255, 245, 255))
    c.bevel_rect(0, 28, 26, 18, 1.25, 0.72)

    # (26, 28, 20, 18): Radiant cyan-violet arcane seam aura glow
    c.register("aura_glow", 26, 28, 20, 18)
    c.fill_rect(26, 28, 20, 18, (186, 62, 252))
    c.fill_rect(29, 31, 14, 12, (238, 168, 255))

    # (46, 28, 18, 18): Dark forged bronze-gold shadow trim / lock recessed base
    c.register("dark_gold", 46, 28, 18, 18)
    c.paint_metal_plate(46, 28, 18, 18, base=(158, 112, 34), rust_amount=0.0, scratches=3, bevel=True, rivets=True)

    # (0, 46, 64, 18): Vaulted dark obsidian lid slats with gold inlay lines
    c.register("lid_obs", 0, 46, 64, 18)
    c.paint_metal_plate(0, 46, 64, 18, base=(42, 34, 56), rust_amount=0.0, scratches=5, bevel=True, brushed_dir="h", rivets=False)
    for lx in (14, 32, 50):
        c.fill_rect(lx, 47, 2, 16, (214, 164, 48))

    return c


def build_model() -> None:
    tex = build_texture()
    tex_path = TEX_ITEM_DIR / "crate_leyenda_3d.png"
    tex.save(tex_path)

    display = {
        "gui":    {"rotation": [30, 225, 0], "translation": [0, -0.6, 0], "scale": [0.58, 0.58, 0.58]},
        "fixed":  {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [1.0, 1.0, 1.0]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2.0, 0], "scale": [0.45, 0.45, 0.45]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.40, 0.40, 0.40]},
    }

    mb = ModelBuilder(
        textures={"0": "rustcraft:item/crate_leyenda_3d", "particle": "rustcraft:item/crate_leyenda_3d"},
        display=display,
        credit="RustCraft+ HD 3D Model — crate_leyenda",
    )

    uv_obs = tex.region_uv("obsidian", 0.2)
    uv_gld = tex.region_uv("royal_gold", 0.2)
    uv_prp = tex.region_uv("royal_purple", 0.2)
    uv_gem = tex.region_uv("gem_glow", 0.2)
    uv_aur = tex.region_uv("aura_glow", 0.2)
    uv_dgd = tex.region_uv("dark_gold", 0.2)
    uv_lid = tex.region_uv("lid_obs", 0.2)

    # ── 1. SCULPTED OBSIDIAN BODY & FLARED GILDED CLAW FEET (10 elems) ───
    mb.box("chest_core",     [0.85, 0.90, 0.85],  [15.15, 11.40, 15.15], uv_obs)
    # Recessed royal purple rune panels on all 4 sides
    mb.box("panel_n",        [2.60, 2.40, 0.60],  [13.40, 10.10, 1.00], uv_prp)
    mb.box("panel_s",        [2.60, 2.40, 15.00], [13.40, 10.10, 15.40], uv_prp)
    mb.box("panel_w",        [0.60, 2.40, 2.60],  [1.00, 10.10, 13.40], uv_prp)
    mb.box("panel_e",        [15.00, 2.40, 2.60], [15.40, 10.10, 13.40], uv_prp)
    # Flared gold base skirt + 4 corner claw feet
    mb.box("base_trim",      [0.35, 0.55, 0.35],  [15.65, 2.15, 15.65], uv_dgd)
    for nm, x0, z0 in [
        ("foot_nw", -0.15, -0.15), ("foot_ne", 13.35, -0.15),
        ("foot_sw", -0.15, 13.35), ("foot_se", 13.35, 13.35),
    ]:
        mb.box(nm, [x0, 0.00, z0], [x0 + 2.80, 2.55, z0 + 2.80], uv_gld)

    # ── 2. ORNATE GILDED CORNER PILLARS & GLOWING LID SEAM (6 elements) ──
    for nm, x0, z0 in [
        ("col_nw", 0.20, 0.20), ("col_ne", 13.80, 0.20),
        ("col_sw", 0.20, 13.80), ("col_se", 13.80, 13.80),
    ]:
        mb.box(nm, [x0, 2.55, z0], [x0 + 2.00, 11.45, z0 + 2.00], uv_gld)
    # Glowing arcane magenta seam shining from beneath the vaulted lid!
    mb.box("aura_seam",      [0.95, 11.35, 0.95], [15.05, 12.15, 15.05], uv_aur, shade=False)
    # Upper gilded lip cornice
    mb.box("lid_cornice",    [0.00, 12.10, 0.00], [16.00, 13.55, 16.00], uv_gld)

    # ── 3. 3-TIER VAULTED ARCHED LID & GOLD STRAPS (8 elements) ──────────
    mb.box("lid_tier1",      [0.55, 13.55, 0.70], [15.45, 14.95, 15.30], uv_lid)
    mb.box("lid_tier2",      [1.15, 14.95, 1.85], [14.85, 16.15, 14.15], uv_lid)
    mb.box("lid_tier3",      [2.10, 16.15, 3.30], [13.90, 16.90, 12.70], uv_obs)
    # 2 arched heavy gold banding straps wrapping over the vaulted dome
    mb.box("band_l_1",       [2.20, 13.45, 0.35], [3.85, 15.20, 15.65], uv_gld)
    mb.box("band_l_2",       [2.20, 15.10, 1.50], [3.85, 16.45, 14.50], uv_gld)
    mb.box("band_r_1",       [12.15, 13.45, 0.35],[13.80, 15.20, 15.65], uv_gld)
    mb.box("band_r_2",       [12.15, 15.10, 1.50],[13.80, 16.45, 14.50], uv_gld)
    # Center ridge gold spine
    mb.box("lid_spine",      [4.00, 16.75, 6.75], [12.00, 17.30, 9.25], uv_dgd)

    # ── 4. FLARED CORNER GOLD CREST HORNS (4 angled elements) ────────────
    mb.box("horn_nw", [-0.30, 13.10, -0.30], [1.65, 15.65, 1.65], uv_gld, rot=([0.8, 13.5, 0.8], "z", 22.5))
    mb.box("horn_ne", [14.35, 13.10, -0.30], [16.30, 15.65, 1.65], uv_gld, rot=([15.2, 13.5, 0.8], "z", -22.5))
    mb.box("horn_sw", [-0.30, 13.10, 14.35], [1.65, 15.65, 16.30], uv_gld, rot=([0.8, 13.5, 15.2], "z", 22.5))
    mb.box("horn_se", [14.35, 13.10, 14.35], [16.30, 15.65, 16.30], uv_gld, rot=([15.2, 13.5, 15.2], "z", -22.5))

    # ── 5. HERALDIC FRONT/BACK LOCKS & 3D DIAMOND GEMS (8 elements) ──────
    # Front (-Z) gold lock escutcheon + 45-deg diamond glowing amethyst gem!
    mb.box("lock_plate_n",   [5.50, 7.60, -0.15], [10.50, 13.60, 0.80], uv_gld)
    mb.box("lock_gem_n",     [6.65, 9.25, -0.55], [9.35, 11.95, 0.25], uv_gem,
           rot=([8.0, 10.60, -0.15], "z", 45.0), shade=False)
    # Back (+Z) matching lock emblem + gem
    mb.box("lock_plate_s",   [5.50, 7.60, 15.20], [10.50, 13.60, 16.15], uv_gld)
    mb.box("lock_gem_s",     [6.65, 9.25, 15.75], [9.35, 11.95, 16.55], uv_gem,
           rot=([8.0, 10.60, 16.15], "z", 45.0), shade=False)
    # Side diamond amethyst medallions (West & East)
    mb.box("side_bezel_w",   [0.25, 4.90, 6.20],  [0.85, 8.50, 9.80], uv_gld)
    mb.box("side_gem_w",     [-0.05, 5.65, 6.95], [0.50, 7.75, 9.05], uv_gem,
           rot=([0.22, 6.70, 8.00], "x", 45.0), shade=False)
    mb.box("side_bezel_e",   [15.15, 4.90, 6.20], [15.75, 8.50, 9.80], uv_gld)
    mb.box("side_gem_e",     [15.50, 5.65, 6.95], [16.05, 7.75, 9.05], uv_gem,
           rot=([15.78, 6.70, 8.00], "x", 45.0), shade=False)

    # ── 6. CROWNED MYTHIC CRYSTAL SPIRE ON TOP (7 elements) ──────────────
    mb.box("crown_base",     [5.60, 16.90, 5.60], [10.40, 17.65, 10.40], uv_gld)
    # 4 gilded setting claws holding the mythic crystal
    mb.box("claw_n",         [7.40, 17.50, 5.35], [8.60, 19.15, 6.35], uv_gld, rot=([8.0, 17.5, 5.85], "x", 22.5))
    mb.box("claw_s",         [7.40, 17.50, 9.65], [8.60, 19.15, 10.65], uv_gld, rot=([8.0, 17.5, 10.15], "x", -22.5))
    mb.box("claw_w",         [5.35, 17.50, 7.40], [6.35, 19.15, 8.60], uv_gld, rot=([5.85, 17.5, 8.0], "z", -22.5))
    mb.box("claw_e",         [9.65, 17.50, 7.40], [10.65, 19.15, 8.60], uv_gld, rot=([10.15, 17.5, 8.0], "z", 22.5))
    # Faceted glowing central crystal spire (2 rotated layers, unshaded)
    mb.box("spire_core",     [6.70, 17.60, 6.70], [9.30, 20.15, 9.30], uv_gem,
           rot=([8.0, 18.85, 8.0], "y", 45.0), shade=False)
    mb.box("spire_tip",      [7.25, 19.85, 7.25], [8.75, 21.15, 8.75], uv_gem,
           rot=([8.0, 20.50, 8.0], "y", 45.0), shade=False)

    out_json = MODELS_DIR / "crate_leyenda.json"
    mb.save(out_json)
    print(f"Saved {out_json} ({len(mb.elements)} elements) + {tex_path}")


if __name__ == "__main__":
    build_model()
