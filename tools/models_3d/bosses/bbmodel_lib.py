"""
bbmodel_lib.py — Generador profesional de modelos 3D Blockbench 5.0 (.bbmodel)
compatibles 100% con BetterModel 3.10.0 + renderizador de previews PNG (sin PIL).

Convenciones BetterModel 3.10.0 (verificadas en BoneTags.class):
  - Frente del modelo: -Z (arriba +Y, derecha del espectador +X / izquierda del mob +X)
  - 16 unidades Blockbench = 1.0 bloque Minecraft
  - Bone tags:
      hi_<nombre>   -> HEAD_WITH_CHILDREN (cabeza + casco/visor giran mirando al target)
      glow_<nombre> -> GLOW (fullbright emisivo para visores, núcleos, ojos, plasma)
      b_<nombre>    -> HITBOX (solo si se necesita hitbox custom; BetterModel usa el mob base si no)
  - Formato Blockbench 5.0:
      groups[] contiene las propiedades de cada hueso (uuid, name, origin, rotation)
      outliner[] contiene el árbol jerárquico referenciando groups por uuid y elements por uuid string.
"""

from __future__ import annotations

import base64
import json
import math
import os
import struct
import uuid
import zlib
from typing import Dict, List, Optional, Sequence, Tuple

import numpy as np


# ==============================================================================
# PNG encoder puro (RGBA uint8 -> bytes PNG) sin dependencias externas
# ==============================================================================

def _png_chunk(tag: bytes, data: bytes) -> bytes:
    crc = zlib.crc32(tag + data) & 0xFFFFFFFF
    return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)


def encode_png_rgba(img: np.ndarray) -> bytes:
    """Codifica un array uint8 (H, W, 4) RGBA a bytes PNG."""
    h, w, c = img.shape
    assert c == 4 and img.dtype == np.uint8
    raw = b"".join(b"\x00" + img[y].tobytes() for y in range(h))
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    return (
        b"\x89PNG\r\n\x1a\n"
        + _png_chunk(b"IHDR", ihdr)
        + _png_chunk(b"IDAT", zlib.compress(raw, level=9))
        + _png_chunk(b"IEND", b"")
    )


def save_png(path: str, img: np.ndarray) -> None:
    os.makedirs(os.path.dirname(os.path.abspath(path)), exist_ok=True)
    with open(path, "wb") as f:
        f.write(encode_png_rgba(img))


# ==============================================================================
# Generador de texturas procedurales pixel-art industrial (Atlas 128x128)
# ==============================================================================

def _hash2(x: int, y: int, seed: int = 0) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFF) / 65535.0


def _clamp_u8(v: float) -> int:
    return 0 if v < 0 else (255 if v > 255 else int(v))


class TextureAtlas:
    """
    Atlas 128x128 dividido en tiles 16x16 (8x8 = 64 materiales pixel-art).
    Cada tile tiene ruido orgánico, biselado de bordes (selective outlining),
    remaches, óxido, rayas de peligro o glow según el tipo de material.
    """

    def __init__(self, size: int = 128, tile: int = 16):
        self.size = size
        self.tile = tile
        self.cols = size // tile
        self.img = np.zeros((size, size, 4), dtype=np.uint8)
        self.tiles: Dict[str, Tuple[int, int]] = {}
        self._next = 0

    def add_material(
        self,
        name: str,
        base_rgb: Tuple[int, int, int],
        style: str = "metal",
        accent_rgb: Optional[Tuple[int, int, int]] = None,
        seed: int = 1,
    ) -> str:
        idx = self._next
        self._next += 1
        tx = (idx % self.cols) * self.tile
        ty = (idx // self.cols) * self.tile
        self.tiles[name] = (tx, ty)

        br, bg, bb = base_rgb
        ar, ag, ab = accent_rgb if accent_rgb else (
            _clamp_u8(br * 1.25 + 15),
            _clamp_u8(bg * 1.25 + 15),
            _clamp_u8(bb * 1.25 + 15),
        )
        T = self.tile

        for py in range(T):
            for px in range(T):
                n = _hash2(px, py, seed)
                n2 = _hash2(px // 2, py // 2, seed + 77)
                r, g, b, a = float(br), float(bg), float(bb), 255.0

                if style == "metal":
                    delta = (n - 0.5) * 26 + (n2 - 0.5) * 16
                    r += delta
                    g += delta * 0.95
                    b += delta * 0.9
                    # Biselado industrial (arriba/izq claro, abajo/der oscuro)
                    if py == 0 or px == 0:
                        r += 22; g += 22; b += 24
                    elif py == T - 1 or px == T - 1:
                        r -= 28; g -= 28; b -= 26
                    # Remaches en las 4 esquinas interiores
                    if (px in (2, T - 3)) and (py in (2, T - 3)):
                        r = r * 0.65 + 45; g = g * 0.65 + 45; b = b * 0.65 + 48
                    elif (px in (2, T - 3)) and (py in (3, T - 2)):
                        r -= 24; g -= 24; b -= 24

                elif style == "rust":
                    delta = (n - 0.5) * 32
                    r += delta; g += delta * 0.85; b += delta * 0.7
                    if n2 > 0.62:
                        # Parches de óxido/acento
                        mix = (n2 - 0.62) / 0.38
                        r = r * (1 - mix) + ar * mix
                        g = g * (1 - mix) + ag * mix
                        b = b * (1 - mix) + ab * mix
                    if py == 0 or px == 0:
                        r += 16; g += 14; b += 12
                    elif py == T - 1 or px == T - 1:
                        r -= 26; g -= 24; b -= 22
                    if (px in (2, T - 3)) and (py in (2, T - 3)):
                        r -= 30; g -= 30; b -= 28

                elif style == "hazard":
                    stripe = ((px + py) // 4) % 2 == 0
                    if stripe:
                        r, g, b = float(br), float(bg), float(bb)
                    else:
                        r, g, b = float(ar), float(ag), float(ab)
                    delta = (n - 0.5) * 20
                    r += delta; g += delta; b += delta
                    if py in (0, T - 1) or px in (0, T - 1):
                        r *= 0.78; g *= 0.78; b *= 0.78

                elif style == "tire":
                    # Goma negra con surcos diagonales
                    tread = ((px + (py // 2) * 2) % 4) in (0, 1)
                    shift = 12 if tread else -10
                    delta = (n - 0.5) * 14 + shift
                    r += delta; g += delta; b += delta

                elif style == "glow":
                    # Emisivo brillante con centro caliente y borde saturado
                    dx = (px - (T - 1) / 2.0) / (T / 2.0)
                    dy = (py - (T - 1) / 2.0) / (T / 2.0)
                    dist = math.sqrt(dx * dx + dy * dy)
                    core = max(0.0, 1.0 - dist * 0.75)
                    r = br * (0.65 + 0.35 * core) + ar * (0.35 * core) + (n - 0.5) * 10
                    g = bg * (0.65 + 0.35 * core) + ag * (0.35 * core) + (n - 0.5) * 10
                    b = bb * (0.65 + 0.35 * core) + ab * (0.35 * core) + (n - 0.5) * 10
                    if py in (0, T - 1) or px in (0, T - 1):
                        r *= 0.75; g *= 0.75; b *= 0.75

                elif style == "cloth":
                    # Tela / bata / hazmat con pliegues y manchas
                    fold = math.sin(py * 0.9 + px * 0.3) * 10
                    delta = (n - 0.5) * 20 + fold
                    r += delta; g += delta; b += delta
                    if accent_rgb and n2 > 0.72:
                        mix = (n2 - 0.72) / 0.28 * 0.75
                        r = r * (1 - mix) + ar * mix
                        g = g * (1 - mix) + ag * mix
                        b = b * (1 - mix) + ab * mix
                    if py == T - 1 or px == T - 1:
                        r -= 16; g -= 16; b -= 16

                elif style == "grill":
                    # Rejilla metálica de ventilación / radiador
                    if py % 3 == 1 and 2 <= px <= T - 3:
                        r *= 0.32; g *= 0.32; b *= 0.35
                    else:
                        delta = (n - 0.5) * 18
                        r += delta; g += delta; b += delta
                    if py == 0 or px == 0:
                        r += 18; g += 18; b += 18
                    elif py == T - 1 or px == T - 1:
                        r -= 24; g -= 24; b -= 24

                elif style == "flesh":
                    # Tejido mutado / orgánico con venas
                    delta = (n - 0.5) * 24 + (n2 - 0.5) * 20
                    r += delta; g += delta * 0.95; b += delta * 0.9
                    if accent_rgb and abs(math.sin(px * 0.7 + py * 0.4 + seed)) > 0.92:
                        r = r * 0.45 + ar * 0.55
                        g = g * 0.45 + ag * 0.55
                        b = b * 0.45 + ab * 0.55

                elif style == "glass":
                    # Visor / tubo de suero / cristal tintado con reflejo diagonal
                    delta = (n - 0.5) * 10
                    r += delta; g += delta; b += delta
                    if (px + py) in (5, 6, 11):
                        r = r * 0.5 + 125; g = g * 0.5 + 125; b = b * 0.5 + 125
                    if py in (0, T - 1) or px in (0, T - 1):
                        r *= 0.55; g *= 0.55; b *= 0.55

                else:
                    delta = (n - 0.5) * 18
                    r += delta; g += delta; b += delta

                self.img[ty + py, tx + px] = (
                    _clamp_u8(r),
                    _clamp_u8(g),
                    _clamp_u8(b),
                    _clamp_u8(a),
                )
        return name

    def uv_of(self, name: str, inset: float = 0.25) -> List[float]:
        tx, ty = self.tiles[name]
        return [tx + inset, ty + inset, tx + self.tile - inset, ty + self.tile - inset]

    def color_of(self, name: str) -> Tuple[int, int, int]:
        tx, ty = self.tiles[name]
        patch = self.img[ty + 2 : ty + self.tile - 2, tx + 2 : tx + self.tile - 2, :3]
        mean = patch.mean(axis=(0, 1))
        return (int(mean[0]), int(mean[1]), int(mean[2]))

    def to_data_uri(self) -> str:
        png = encode_png_rgba(self.img)
        return "data:image/png;base64," + base64.b64encode(png).decode("ascii")


# ==============================================================================
# Constructor de modelos Blockbench 5.0 (.bbmodel)
# ==============================================================================

def _det_uuid(seed_str: str) -> str:
    return str(uuid.uuid5(uuid.NAMESPACE_DNS, f"pipirodmc.boss.{seed_str}"))


class BoneNode:
    def __init__(
        self,
        model_id: str,
        name: str,
        origin: Sequence[float],
        rotation: Sequence[float] = (0.0, 0.0, 0.0),
        color: int = 0,
    ):
        self.name = name
        self.uuid = _det_uuid(f"{model_id}.bone.{name}")
        self.origin = [float(origin[0]), float(origin[1]), float(origin[2])]
        self.rotation = [float(rotation[0]), float(rotation[1]), float(rotation[2])]
        self.color = color
        self.elements: List[str] = []
        self.children: List[BoneNode] = []


class BossModelBuilder:
    def __init__(self, model_id: str, atlas_size: int = 128, tile: int = 16):
        self.model_id = model_id
        self.atlas = TextureAtlas(size=atlas_size, tile=tile)
        self.bones: Dict[str, BoneNode] = {}
        self.root_bones: List[BoneNode] = []
        self.elements: List[dict] = []
        self.element_meta: List[dict] = []  # Para preview 3D (material, parent bone)
        self.animations: List[dict] = []
        self._elem_counter = 0

    def mat(
        self,
        name: str,
        base_rgb: Tuple[int, int, int],
        style: str = "metal",
        accent_rgb: Optional[Tuple[int, int, int]] = None,
        seed: int = 1,
    ) -> str:
        return self.atlas.add_material(name, base_rgb, style, accent_rgb, seed)

    def bone(
        self,
        name: str,
        origin: Sequence[float],
        parent: Optional[str] = None,
        rotation: Sequence[float] = (0.0, 0.0, 0.0),
        color: int = 0,
    ) -> str:
        assert name not in self.bones, f"Bone duplicado: {name}"
        node = BoneNode(self.model_id, name, origin, rotation, color)
        self.bones[name] = node
        if parent is None:
            self.root_bones.append(node)
        else:
            assert parent in self.bones, f"Parent bone no encontrado: {parent}"
            self.bones[parent].children.append(node)
        return name

    def cube(
        self,
        bone_name: str,
        name: str,
        from_pt: Sequence[float],
        to_pt: Sequence[float],
        mat: str,
        rotation: Optional[Sequence[float]] = None,
        origin: Optional[Sequence[float]] = None,
        face_mats: Optional[Dict[str, str]] = None,
        inflate: float = 0.0,
    ) -> str:
        assert bone_name in self.bones, f"Bone no existe: {bone_name}"
        self._elem_counter += 1
        uid = _det_uuid(f"{self.model_id}.elem.{self._elem_counter}.{name}")
        f = [float(from_pt[0]), float(from_pt[1]), float(from_pt[2])]
        t = [float(to_pt[0]), float(to_pt[1]), float(to_pt[2])]
        # Garantizar from <= to
        for i in range(3):
            if f[i] > t[i]:
                f[i], t[i] = t[i], f[i]
        orig = (
            [float(origin[0]), float(origin[1]), float(origin[2])]
            if origin is not None
            else [(f[0] + t[0]) * 0.5, (f[1] + t[1]) * 0.5, (f[2] + t[2]) * 0.5]
        )
        faces = {}
        for face in ("north", "east", "south", "west", "up", "down"):
            m = face_mats.get(face, mat) if face_mats else mat
            faces[face] = {"uv": self.atlas.uv_of(m), "texture": 0}

        el = {
            "name": name,
            "box_uv": False,
            "render_order": "default",
            "locked": False,
            "allow_mirror_modeling": True,
            "from": f,
            "to": t,
            "autouv": 0,
            "color": 0,
            "origin": orig,
            "faces": faces,
            "type": "cube",
            "uuid": uid,
        }
        if inflate != 0.0:
            el["inflate"] = float(inflate)
        if rotation is not None and any(abs(v) > 1e-5 for v in rotation):
            el["rotation"] = [float(rotation[0]), float(rotation[1]), float(rotation[2])]

        self.elements.append(el)
        self.bones[bone_name].elements.append(uid)
        self.element_meta.append(
            {
                "from": f,
                "to": t,
                "origin": orig,
                "rotation": el.get("rotation", [0.0, 0.0, 0.0]),
                "mat": mat,
                "face_mats": face_mats or {},
                "bone": bone_name,
                "is_glow": bone_name.startswith("glow_"),
            }
        )
        return uid

    def anim(
        self,
        name: str,
        length: float,
        loop: str,
        tracks: Dict[str, Dict[str, List[Tuple[float, Sequence[float]]]]],
        interpolation: str = "catmullrom",
    ) -> None:
        """
        tracks = {
          "bone_name": {
            "rotation": [(0.0, (rx, ry, rz)), (0.5, ...)],
            "position": [(0.0, (px, py, pz)), ...],
          }
        }
        """
        animators = {}
        for bname, channels in tracks.items():
            assert bname in self.bones, f"Animación '{name}' referencia bone inexistente: {bname}"
            bnode = self.bones[bname]
            kfs = []
            for ch_name, pts in channels.items():
                for idx, (t_sec, vec) in enumerate(pts):
                    kfs.append(
                        {
                            "channel": ch_name,
                            "data_points": [
                                {
                                    "x": f"{vec[0]:.2f}".rstrip("0").rstrip("."),
                                    "y": f"{vec[1]:.2f}".rstrip("0").rstrip("."),
                                    "z": f"{vec[2]:.2f}".rstrip("0").rstrip("."),
                                }
                            ],
                            "uuid": _det_uuid(f"{self.model_id}.kf.{name}.{bname}.{ch_name}.{idx}"),
                            "time": round(float(t_sec), 3),
                            "color": -1,
                            "interpolation": interpolation,
                        }
                    )
            animators[bnode.uuid] = {
                "name": bname,
                "type": "bone",
                "keyframes": kfs,
            }

        self.animations.append(
            {
                "uuid": _det_uuid(f"{self.model_id}.anim.{name}"),
                "name": name,
                "loop": loop,  # "loop" | "once" | "hold"
                "override": False,
                "length": round(float(length), 3),
                "snapping": 24,
                "selected": False,
                "saved": True,
                "path": "",
                "anim_time_update": "",
                "blend_weight": "",
                "start_delay": "",
                "loop_delay": "",
                "animators": animators,
            }
        )

    def _serialize_groups(self) -> List[dict]:
        out = []

        def walk(node: BoneNode):
            out.append(
                {
                    "uuid": node.uuid,
                    "export": True,
                    "locked": False,
                    "origin": node.origin,
                    "rotation": node.rotation,
                    "color": node.color,
                    "name": node.name,
                    "children": [],
                    "reset": False,
                    "shade": True,
                    "mirror_uv": False,
                    "selected": False,
                    "visibility": True,
                    "autouv": 0,
                    "isOpen": True,
                }
            )
            for ch in node.children:
                walk(ch)

        for r in self.root_bones:
            walk(r)
        return out

    def _serialize_outliner(self) -> List[dict]:
        def walk(node: BoneNode) -> dict:
            ch: List[object] = list(node.elements)
            for sub in node.children:
                ch.append(walk(sub))
            return {
                "uuid": node.uuid,
                "isOpen": True,
                "children": ch,
            }

        return [walk(r) for r in self.root_bones]

    def build_dict(self) -> dict:
        tex_uuid = _det_uuid(f"{self.model_id}.texture.0")
        return {
            "meta": {
                "format_version": "5.0",
                "model_format": "free",
                "box_uv": False,
            },
            "name": self.model_id,
            "model_identifier": self.model_id,
            "visible_box": [2, 3, 0],
            "variable_placeholders": "",
            "variable_placeholder_buttons": [],
            "timeline_setups": [],
            "unhandled_root_fields": {},
            "resolution": {
                "width": self.atlas.size,
                "height": self.atlas.size,
            },
            "elements": self.elements,
            "groups": self._serialize_groups(),
            "outliner": self._serialize_outliner(),
            "textures": [
                {
                    "name": f"{self.model_id}_atlas.png",
                    "path": "",
                    "folder": "",
                    "namespace": "",
                    "id": "0",
                    "group": "",
                    "width": self.atlas.size,
                    "height": self.atlas.size,
                    "uv_width": self.atlas.size,
                    "uv_height": self.atlas.size,
                    "particle": False,
                    "use_as_default": True,
                    "layers_enabled": False,
                    "sync_to_project": "",
                    "render_mode": "default",
                    "render_sides": "auto",
                    "pbr_channel": "color",
                    "frame_time": 1,
                    "frame_order_type": "loop",
                    "frame_order": "",
                    "frame_interpolate": False,
                    "visible": True,
                    "internal": True,
                    "saved": True,
                    "uuid": tex_uuid,
                    "source": self.atlas.to_data_uri(),
                }
            ],
            "animations": self.animations,
        }

    def save(self, out_dir: str, render_preview: bool = True) -> str:
        os.makedirs(out_dir, exist_ok=True)
        bb_path = os.path.join(out_dir, f"{self.model_id}.bbmodel")
        data = self.build_dict()
        with open(bb_path, "w", encoding="utf-8") as f:
            json.dump(data, f, indent=2)
        if render_preview:
            prev_dir = os.path.join(out_dir, "previews")
            os.makedirs(prev_dir, exist_ok=True)
            img = render_boss_sheet(self)
            save_png(os.path.join(prev_dir, f"{self.model_id}_preview.png"), img)
        return bb_path


# ==============================================================================
# Renderizador 3D ortográfico (3 vistas: Frontal, 3/4 Isométrica, Lateral)
# ==============================================================================

def _rot_matrix(rx_deg: float, ry_deg: float, rz_deg: float) -> np.ndarray:
    rx, ry, rz = map(math.radians, (rx_deg, ry_deg, rz_deg))
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]], dtype=np.float64)
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rz = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]], dtype=np.float64)
    return Rz @ Ry @ Rx


def _cube_quads(el: dict, builder: BossModelBuilder):
    x0, y0, z0 = el["from"]
    x1, y1, z1 = el["to"]
    ox, oy, oz = el["origin"]
    R = _rot_matrix(*el["rotation"])

    verts = np.array(
        [
            [x0, y0, z0],  # 0
            [x1, y0, z0],  # 1
            [x1, y1, z0],  # 2
            [x0, y1, z0],  # 3
            [x0, y0, z1],  # 4
            [x1, y0, z1],  # 5
            [x1, y1, z1],  # 6
            [x0, y1, z1],  # 7
        ],
        dtype=np.float64,
    )
    orig = np.array([ox, oy, oz], dtype=np.float64)
    verts = (verts - orig) @ R.T + orig

    face_defs = [
        ("north", [0, 1, 2, 3], np.array([0, 0, -1.0])),
        ("south", [5, 4, 7, 6], np.array([0, 0, 1.0])),
        ("west", [4, 0, 3, 7], np.array([-1.0, 0, 0])),
        ("east", [1, 5, 6, 2], np.array([1.0, 0, 0])),
        ("up", [3, 2, 6, 7], np.array([0, 1.0, 0])),
        ("down", [4, 5, 1, 0], np.array([0, -1.0, 0])),
    ]
    out = []
    for fname, idxs, nrm in face_defs:
        m = el["face_mats"].get(fname, el["mat"])
        rgb = np.array(builder.atlas.color_of(m), dtype=np.float64)
        out.append((verts[idxs], nrm @ R.T, rgb, el["is_glow"]))
    return out


def _render_view(
    builder: BossModelBuilder,
    yaw_deg: float,
    pitch_deg: float,
    width: int = 320,
    height: int = 380,
) -> np.ndarray:
    bg = np.array([22, 25, 32, 255], dtype=np.uint8)
    canvas = np.broadcast_to(bg, (height, width, 4)).copy()
    zbuf = np.full((height, width), -1e9, dtype=np.float64)

    # Recolectar quads y bounds
    quads = []
    all_pts = []
    for el in builder.element_meta:
        qs = _cube_quads(el, builder)
        quads.extend(qs)
        for v, _, _, _ in qs:
            all_pts.append(v)

    if not all_pts:
        return canvas
    pts = np.vstack(all_pts)
    center = (pts.min(axis=0) + pts.max(axis=0)) * 0.5
    span = np.max(pts.max(axis=0) - pts.min(axis=0))
    scale = min(width, height) * 0.72 / max(span, 16.0)

    # Cámara: rotar escena por -yaw en Y y pitch en X (frente -Z mirando hacia +Z cámara)
    # Invertimos X/Z para que yaw=0 muestre el frente (-Z) mirando hacia el espectador
    cy, sy = math.cos(math.radians(yaw_deg)), math.sin(math.radians(yaw_deg))
    cp, sp = math.cos(math.radians(pitch_deg)), math.sin(math.radians(pitch_deg))
    Ry = np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]], dtype=np.float64)
    Rx = np.array([[1, 0, 0], [0, cp, -sp], [0, sp, cp]], dtype=np.float64)
    # Mirar desde -Z hacia +Z => flip Z para que -Z tenga mayor profundidad (más cercano)
    M = Rx @ Ry @ np.diag([-1.0, 1.0, -1.0])

    light = np.array([0.42, 0.78, 0.46], dtype=np.float64)
    light /= np.linalg.norm(light)

    # Dibujar cada quad como 2 triángulos con z-buffer rasterizado en numpy
    for qverts, nrm, rgb, is_glow in quads:
        pv = (qverts - center) @ M.T
        pn = nrm @ M.T
        # Backface culling suave
        if pn[2] < -0.05:
            continue
        if is_glow:
            shade = 1.15
        else:
            ndotl = max(0.0, float(np.dot(pn, light)))
            shade = 0.42 + 0.65 * ndotl
        col = np.clip(rgb * shade, 0, 255).astype(np.uint8)

        sx = pv[:, 0] * scale + width * 0.5
        sy_arr = height * 0.52 - pv[:, 1] * scale
        sz = pv[:, 2]

        for tri in ((0, 1, 2), (0, 2, 3)):
            x0, y0, z0 = sx[tri[0]], sy_arr[tri[0]], sz[tri[0]]
            x1, y1, z1 = sx[tri[1]], sy_arr[tri[1]], sz[tri[1]]
            x2, y2, z2 = sx[tri[2]], sy_arr[tri[2]], sz[tri[2]]

            min_x = max(0, int(math.floor(min(x0, x1, x2))))
            max_x = min(width - 1, int(math.ceil(max(x0, x1, x2))))
            min_y = max(0, int(math.floor(min(y0, y1, y2))))
            max_y = min(height - 1, int(math.ceil(max(y0, y1, y2))))
            if min_x > max_x or min_y > max_y:
                continue

            denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2)
            if abs(denom) < 1e-6:
                continue

            xs = np.arange(min_x, max_x + 1, dtype=np.float64)[None, :]
            ys = np.arange(min_y, max_y + 1, dtype=np.float64)[:, None]
            w0 = ((y1 - y2) * (xs - x2) + (x2 - x1) * (ys - y2)) / denom
            w1 = ((y2 - y0) * (xs - x2) + (x0 - x2) * (ys - y2)) / denom
            w2 = 1.0 - w0 - w1
            mask = (w0 >= -1e-4) & (w1 >= -1e-4) & (w2 >= -1e-4)
            if not np.any(mask):
                continue
            z_vals = w0 * z0 + w1 * z1 + w2 * z2
            sub_z = zbuf[min_y : max_y + 1, min_x : max_x + 1]
            vis = mask & (z_vals > sub_z)
            if np.any(vis):
                sub_z[vis] = z_vals[vis]
                sub_c = canvas[min_y : max_y + 1, min_x : max_x + 1]
                sub_c[vis, 0] = col[0]
                sub_c[vis, 1] = col[1]
                sub_c[vis, 2] = col[2]
                sub_c[vis, 3] = 255

    # Línea de suelo de referencia
    y_ground = int(height * 0.52 - (-center[1]) * scale)
    if 0 <= y_ground < height:
        canvas[y_ground, :, :3] = np.maximum(canvas[y_ground, :, :3], np.array([58, 65, 82], dtype=np.uint8))
    return canvas


def render_boss_sheet(builder: BossModelBuilder) -> np.ndarray:
    """Compone una hoja con 3 vistas: Frontal (0°), 3/4 Isométrica (35°), Lateral (90°)."""
    v_front = _render_view(builder, yaw_deg=0, pitch_deg=6)
    v_iso = _render_view(builder, yaw_deg=35, pitch_deg=18)
    v_side = _render_view(builder, yaw_deg=85, pitch_deg=8)
    sep = np.full((v_front.shape[0], 4, 4), (45, 52, 66, 255), dtype=np.uint8)
    return np.hstack([v_front, sep, v_iso, sep, v_side])
