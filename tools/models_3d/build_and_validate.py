"""
Master rebuild & strict validator for all 46 RustCraft+ HD 3D models, 14 HD armor layers and the full resourcepack.
Usage:
    python build_and_validate.py            # validate only
    python build_and_validate.py --rebuild  # rebuild all 46 models, armor layers & textures, then validate
"""
from __future__ import annotations

import importlib
import json
import struct
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from model_lib import MODELS_DIR, RP_ROOT, VALID_ANGLES

ASSETS_ROOT = RP_ROOT.parent  # .../resourcepack/assets
MC_ITEMS_DIR = ASSETS_ROOT / "minecraft" / "items"

MODULES = [
    "m01_scrap_blade",
    "m02_rust_cleaver",
    "m03_bolt_crossbow",
    "m04_flamethrower",
    "m05_riot_shield",
    "m06_hazmat_mask",
    "m07_scrap_helmet",
    "m08_c4_planted",
    "m09_landmine_3d",
    "m10_padlock_3d",
    "m11_clan_chests",
    "m12_loot_crate_common",
    "m13_loot_crate_medical",
    "m14_loot_crate_military",
    "m15_loot_crate_elite",
    "m16_crate_chatarra",
    "m17_crate_radiactiva",
    "m18_crate_leyenda",
    "m19_hazmat_chestplate",
    "m20_hazmat_leggings",
    "m21_hazmat_boots",
    "m22_scrap_chestplate",
    "m23_scrap_leggings",
    "m24_scrap_boots",
    "set_power_t60",
    "set_vault_suit",
    "set_outlaw",
    "set_arctic_suit",
    "set_roadsign",
    "build_armor_layers",
]

EXPECTED_3D_MODELS = [
    "scrap_blade",
    "rust_cleaver",
    "bolt_crossbow",
    "flamethrower",
    "riot_shield",
    "hazmat_mask",
    "scrap_helmet",
    "hazmat_chestplate",
    "hazmat_leggings",
    "hazmat_boots",
    "scrap_chestplate",
    "scrap_leggings",
    "scrap_boots",
    "power_t60_helmet",
    "power_t60_chestplate",
    "power_t60_leggings",
    "power_t60_boots",
    "vault_visor",
    "vault_chestplate",
    "vault_leggings",
    "vault_boots",
    "outlaw_hat",
    "outlaw_chestplate",
    "outlaw_leggings",
    "outlaw_boots",
    "arctic_hood",
    "arctic_chestplate",
    "arctic_leggings",
    "arctic_boots",
    "roadsign_helmet",
    "roadsign_chestplate",
    "roadsign_leggings",
    "roadsign_boots",
    "c4_planted",
    "landmine_3d",
    "padlock_3d",
    "clan_chest_protected",
    "clan_chest_expired",
    "clan_chest_dragon",
    "loot_crate_common",
    "loot_crate_medical",
    "loot_crate_military",
    "loot_crate_elite",
    "crate_chatarra",
    "crate_radiactiva",
    "crate_leyenda",
]

EXPECTED_ARMOR_SETS = ["hazmat", "scrap", "power_t60", "vault_suit", "outlaw", "arctic_suit", "roadsign"]


def png_size(path: Path) -> tuple[int, int]:
    data = path.read_bytes()
    if data[:8] != b"\x89PNG\r\n\x1a\n":
        raise ValueError(f"Not a valid PNG: {path}")
    w, h = struct.unpack(">II", data[16:24])
    return w, h


def resolve_ref(ref: str, kind: str) -> Path:
    if ":" in ref:
        ns, rel = ref.split(":", 1)
    else:
        ns, rel = "minecraft", ref
    ext = ".png" if kind == "textures" else ".json"
    return ASSETS_ROOT / ns / kind / (rel + ext)


def collect_model_refs(obj) -> list[str]:
    refs = []
    if isinstance(obj, dict):
        m = obj.get("model")
        if isinstance(m, str) and m.startswith("rustcraft:"):
            refs.append(m)
        for v in obj.values():
            refs.extend(collect_model_refs(v))
    elif isinstance(obj, list):
        for item in obj:
            refs.extend(collect_model_refs(item))
    return refs


def validate_all() -> int:
    errors: list[str] = []

    # 1. Validate all minecraft/items/*.json references
    item_refs = 0
    for jf in sorted(MC_ITEMS_DIR.glob("*.json")):
        try:
            data = json.loads(jf.read_text(encoding="utf-8-sig"))
        except Exception as e:
            errors.append(f"Invalid JSON {jf}: {e}")
            continue
        for ref in collect_model_refs(data):
            item_refs += 1
            mp = resolve_ref(ref, "models")
            if not mp.exists():
                errors.append(f"{jf.name} references missing model {ref} -> {mp}")

    # 2. Validate all 20 upgraded 3D models
    print(f"{'Model':24s} | {'Els':>3s} | {'Size':>7s} | {'Texture':34s} | {'PNG':>7s}")
    print("-" * 88)
    for name in EXPECTED_3D_MODELS:
        mp = MODELS_DIR / f"{name}.json"
        if not mp.exists():
            errors.append(f"Missing 3D model: {mp}")
            continue
        data = json.loads(mp.read_text(encoding="utf-8"))
        els = data.get("elements", [])
        if len(els) < 25:
            errors.append(f"{name}: expected >=25 elements, got {len(els)}")
        texs = data.get("textures", {})
        if "0" not in texs or "particle" not in texs:
            errors.append(f"{name}: missing '0' or 'particle' texture")
        t0 = texs.get("0", "")
        tp = resolve_ref(t0, "textures")
        if not tp.exists():
            errors.append(f"{name}: missing texture file {tp}")
            dim = "MISSING"
        else:
            w, h = png_size(tp)
            dim = f"{w}x{h}"
            if (w, h) != (64, 64):
                errors.append(f"{name}: expected 64x64 texture, got {w}x{h}")

        # Bounds, UV & angle checks
        for i, el in enumerate(els):
            for c in el["from"] + el["to"]:
                if c < -16.0 or c > 32.0:
                    errors.append(f"{name} el#{i} ({el.get('name')}): coord {c} outside [-16, 32]")
            rot = el.get("rotation")
            if rot and float(rot["angle"]) not in VALID_ANGLES:
                errors.append(f"{name} el#{i}: invalid angle {rot['angle']}")
            for fname, fdata in el.get("faces", {}).items():
                for u in fdata.get("uv", []):
                    if u < 0.0 or u > 16.0:
                        errors.append(f"{name} el#{i} face {fname}: UV {u} outside [0, 16]")

        if not data.get("display"):
            errors.append(f"{name}: missing display transforms")

        kb = f"{mp.stat().st_size / 1024:.1f} KB"
        print(f"{name:24s} | {len(els):3d} | {kb:>7s} | {t0:34s} | {dim:>7s}")

    # 3. Validate equipment definitions & 128x64 HD humanoid armor layer textures
    print("-" * 88)
    for aset in EXPECTED_ARMOR_SETS:
        eq_json = RP_ROOT / "equipment" / f"{aset}.json"
        if not eq_json.exists():
            errors.append(f"Missing equipment JSON: {eq_json}")
        else:
            try:
                json.loads(eq_json.read_text(encoding="utf-8-sig"))
            except Exception as e:
                errors.append(f"Invalid equipment JSON {eq_json}: {e}")
        for layer in ("humanoid", "humanoid_leggings"):
            tp = RP_ROOT / "textures" / "entity" / "equipment" / layer / f"{aset}.png"
            if not tp.exists():
                errors.append(f"Missing armor texture: {tp}")
            else:
                w, h = png_size(tp)
                if (w, h) != (128, 64):
                    errors.append(f"Armor layer {layer}/{aset}.png expected 128x64, got {w}x{h}")
                else:
                    print(f"armor/{layer:17s} |  HD | {tp.stat().st_size / 1024:4.1f} KB | rustcraft:{aset:24s} | {w}x{h}")

    print("-" * 88)
    print(f"Checked {item_refs} item->model references across minecraft/items/*.json")
    if errors:
        print(f"FAILED with {len(errors)} error(s):")
        for e in errors:
            print("  -", e)
        return 1
    print(f"ALL {len(EXPECTED_3D_MODELS)} 3D MODELS, {len(EXPECTED_ARMOR_SETS) * 2} HD ARMOR LAYERS & RP REFERENCES VALIDATED OK!")
    return 0


def main() -> int:
    if "--rebuild" in sys.argv:
        for mod_name in MODULES:
            mod = importlib.import_module(mod_name)
            if hasattr(mod, "build_all"):
                mod.build_all()
            else:
                mod.build_model()
    return validate_all()


if __name__ == "__main__":
    raise SystemExit(main())
