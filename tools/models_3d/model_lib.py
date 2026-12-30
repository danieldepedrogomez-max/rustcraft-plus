"""
Core library for RustCraft+ high-detail 3D Minecraft models & procedural 64x64 pixel-art textures.
Zero external dependencies beyond numpy (included in Blender's Python).
"""
from __future__ import annotations

import json
import math
import os
import struct
import zlib
from pathlib import Path
from typing import Dict, Iterable, List, Optional, Sequence, Tuple, Union

import numpy as np

REPO_ROOT = Path(__file__).resolve().parents[3]
RP_ROOT = REPO_ROOT / "rustcraft-plus" / "resourcepack" / "assets" / "rustcraft"
MODELS_DIR = RP_ROOT / "models" / "item"
TEX_ITEM_DIR = RP_ROOT / "textures" / "item"
TEX_BLOCK_DIR = RP_ROOT / "textures" / "block"
PREVIEWS_DIR = Path(__file__).resolve().parent / "previews"

VALID_ANGLES = (-45.0, -22.5, 0.0, 22.5, 45.0)
ALL_FACES = ("north", "south", "east", "west", "up", "down")

RGBA = Tuple[int, int, int, int]
RGB = Tuple[int, int, int]


def _clamp8(v: float) -> int:
    return max(0, min(255, int(round(v))))


def shade_color(c: RGB, factor: float) -> RGB:
    return (_clamp8(c[0] * factor), _clamp8(c[1] * factor), _clamp8(c[2] * factor))


def lerp_color(a: RGB, b: RGB, t: float) -> RGB:
    t = max(0.0, min(1.0, t))
    return (
        _clamp8(a[0] + (b[0] - a[0]) * t),
        _clamp8(a[1] + (b[1] - a[1]) * t),
        _clamp8(a[2] + (b[2] - a[2]) * t),
    )


def save_png(path: Union[str, Path], arr: np.ndarray) -> None:
    """Save HxWx4 uint8 RGBA numpy array as lossless PNG without PIL."""
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    h, w, c = arr.shape
    assert c == 4 and arr.dtype == np.uint8

    def _chunk(chunk_type: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(chunk_type + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + chunk_type + data + struct.pack(">I", crc)

    raw_rows = b"".join(b"\x00" + arr[y].tobytes() for y in range(h))
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)  # 8-bit RGBA
    idat = zlib.compress(raw_rows, level=9)
    png = b"\x89PNG\r\n\x1a\n" + _chunk(b"IHDR", ihdr) + _chunk(b"IDAT", idat) + _chunk(b"IEND", b"")
    path.write_bytes(png)


def load_png(path: Union[str, Path]) -> np.ndarray:
    """Minimal PNG loader using Blender/bpy or pure python isn't needed for generation."""
    raise NotImplementedError


class TextureCanvas:
    """Procedural 64x64 (or NxN) pixel-art texture generator with deterministic noise and shading."""

    def __init__(self, width: int = 64, height: int = 64, seed: int = 42, bg: RGBA = (32, 32, 36, 255)):
        self.w = width
        self.h = height
        self.rng = np.random.default_rng(seed)
        self.img = np.zeros((height, width, 4), dtype=np.uint8)
        self.img[:, :] = bg
        self.regions: Dict[str, Tuple[int, int, int, int]] = {}

    def uv(self, x: float, y: float, w: float, h: float) -> List[float]:
        """Convert pixel rect (x, y, w, h) to Minecraft [u1, v1, u2, v2] in 0..16 space."""
        return [
            round(x * 16.0 / self.w, 4),
            round(y * 16.0 / self.h, 4),
            round((x + w) * 16.0 / self.w, 4),
            round((y + h) * 16.0 / self.h, 4),
        ]

    def register(self, name: str, x: int, y: int, w: int, h: int) -> Tuple[int, int, int, int]:
        self.regions[name] = (x, y, w, h)
        return (x, y, w, h)

    def region_uv(self, name: str, inset: float = 0.0) -> List[float]:
        x, y, w, h = self.regions[name]
        return self.uv(x + inset, y + inset, w - 2 * inset, h - 2 * inset)

    def set_px(self, x: int, y: int, color: Union[RGB, RGBA]) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            if len(color) == 3:
                self.img[y, x] = (color[0], color[1], color[2], 255)
            else:
                self.img[y, x] = color

    def blend_px(self, x: int, y: int, color: RGB, alpha: float) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            alpha = max(0.0, min(1.0, alpha))
            dst = self.img[y, x, :3].astype(np.float32)
            src = np.array(color, dtype=np.float32)
            out = dst * (1.0 - alpha) + src * alpha
            self.img[y, x, :3] = np.clip(np.round(out), 0, 255).astype(np.uint8)
            self.img[y, x, 3] = 255

    def fill_rect(self, x: int, y: int, w: int, h: int, color: Union[RGB, RGBA]) -> None:
        rgba = (color[0], color[1], color[2], 255) if len(color) == 3 else color
        x0, y0 = max(0, x), max(0, y)
        x1, y1 = min(self.w, x + w), min(self.h, y + h)
        if x1 > x0 and y1 > y0:
            self.img[y0:y1, x0:x1] = rgba

    def add_noise(self, x: int, y: int, w: int, h: int, strength: float = 10.0) -> None:
        x0, y0 = max(0, x), max(0, y)
        x1, y1 = min(self.w, x + w), min(self.h, y + h)
        if x1 <= x0 or y1 <= y0:
            return
        noise = self.rng.normal(0.0, strength, size=(y1 - y0, x1 - x0, 1))
        patch = self.img[y0:y1, x0:x1, :3].astype(np.float32) + noise
        self.img[y0:y1, x0:x1, :3] = np.clip(np.round(patch), 0, 255).astype(np.uint8)

    def bevel_rect(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        top_light: float = 1.24,
        bottom_dark: float = 0.72,
        thickness: int = 1,
    ) -> None:
        """Apply crisp pixel-art bevel + subtle corner AO inside a rectangle."""
        for t in range(thickness):
            # Top & Left highlight
            for px in range(x + t, x + w - t):
                c = tuple(int(v) for v in self.img[y + t, px, :3])
                self.set_px(px, y + t, shade_color(c, top_light))
                c2 = tuple(int(v) for v in self.img[y + h - 1 - t, px, :3])
                self.set_px(px, y + h - 1 - t, shade_color(c2, bottom_dark))
            for py in range(y + t + 1, y + h - 1 - t):
                c = tuple(int(v) for v in self.img[py, x + t, :3])
                self.set_px(x + t, py, shade_color(c, (top_light + 1.0) * 0.5))
                c2 = tuple(int(v) for v in self.img[py, x + w - 1 - t, :3])
                self.set_px(x + w - 1 - t, py, shade_color(c2, bottom_dark))

    def draw_rivet(self, cx: int, cy: int, base: RGB = (145, 150, 158)) -> None:
        """Draw a 2x2 or 1x1 shaded rivet with highlight & drop shadow."""
        self.set_px(cx, cy, shade_color(base, 1.35))
        self.set_px(cx + 1, cy, shade_color(base, 0.92))
        self.set_px(cx, cy + 1, shade_color(base, 0.85))
        self.set_px(cx + 1, cy + 1, shade_color(base, 0.45))

    def draw_bolt_small(self, cx: int, cy: int, base: RGB = (155, 160, 168)) -> None:
        self.set_px(cx, cy, shade_color(base, 1.3))
        self.blend_px(cx + 1, cy + 1, (15, 15, 18), 0.65)
        self.blend_px(cx, cy + 1, (20, 20, 24), 0.45)

    def paint_metal_plate(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        base: RGB = (105, 112, 120),
        rust_amount: float = 0.18,
        scratches: int = 4,
        bevel: bool = True,
        brushed_dir: str = "h",
        rivets: bool = False,
    ) -> None:
        """Rich weathered steel/scrap metal plate with directional gradient, scratches and rust."""
        top_c = shade_color(base, 1.15)
        bot_c = shade_color(base, 0.84)
        for py in range(h):
            t = py / max(1, h - 1)
            row_c = lerp_color(top_c, bot_c, t)
            streak = float(self.rng.normal(0, 4.5)) if brushed_dir == "h" else 0.0
            for px in range(w):
                col_streak = float(self.rng.normal(0, 4.5)) if brushed_dir == "v" else 0.0
                n = float(self.rng.normal(0, 5.0)) + streak + col_streak
                c = (_clamp8(row_c[0] + n), _clamp8(row_c[1] + n), _clamp8(row_c[2] + n))
                self.set_px(x + px, y + py, c)

        # Rust blotches (clustered near edges and random spots)
        if rust_amount > 0:
            n_spots = max(1, int((w * h) * rust_amount / 10.0))
            rust_dark = (108, 46, 22)
            rust_mid = (152, 68, 28)
            rust_bright = (182, 92, 34)
            for _ in range(n_spots):
                sx = int(self.rng.integers(0, max(1, w)))
                sy = int(self.rng.integers(0, max(1, h)))
                rad = float(self.rng.uniform(1.0, max(1.8, min(w, h) * 0.25)))
                for dy in range(-int(rad) - 1, int(rad) + 2):
                    for dx in range(-int(rad) - 1, int(rad) + 2):
                        if 0 <= sx + dx < w and 0 <= sy + dy < h:
                            d = math.hypot(dx, dy)
                            if d <= rad + self.rng.uniform(-0.4, 0.4):
                                rc = rust_dark if d > rad * 0.65 else (rust_bright if self.rng.random() < 0.35 else rust_mid)
                                alpha = max(0.25, min(0.92, (1.0 - d / (rad + 0.8)) * 0.95))
                                self.blend_px(x + sx + dx, y + sy + dy, rc, alpha)

        # Metallic scratches (bright streak + dark shadow below)
        for _ in range(scratches):
            sx = int(self.rng.integers(1, max(2, w - 1)))
            sy = int(self.rng.integers(1, max(2, h - 1)))
            length = int(self.rng.integers(2, max(3, min(w, h) // 2 + 2)))
            dx_s = int(self.rng.choice([-1, 1]))
            dy_s = int(self.rng.choice([-1, 0, 1]))
            for step in range(length):
                px_s = sx + dx_s * step
                py_s = sy + dy_s * step
                if 1 <= px_s < w - 1 and 1 <= py_s < h - 1:
                    self.blend_px(x + px_s, y + py_s, shade_color(base, 1.55), 0.72)
                    if py_s + 1 < h - 1:
                        self.blend_px(x + px_s, y + py_s + 1, shade_color(base, 0.55), 0.5)

        if bevel and w >= 3 and h >= 3:
            self.bevel_rect(x, y, w, h, top_light=1.22, bottom_dark=0.70)

        if rivets and w >= 6 and h >= 6:
            self.draw_rivet(x + 1, y + 1, shade_color(base, 1.25))
            self.draw_rivet(x + w - 3, y + 1, shade_color(base, 1.25))
            self.draw_rivet(x + 1, y + h - 3, shade_color(base, 1.25))
            self.draw_rivet(x + w - 3, y + h - 3, shade_color(base, 1.25))

    def paint_blade_steel(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        spine_side: str = "left",
        base_spine: RGB = (76, 82, 92),
        base_edge: RGB = (196, 206, 218),
        rust_amount: float = 0.22,
    ) -> None:
        """Forged blade steel with crisp fuller/bevel gradient from dark spine to razor edge."""
        for py in range(h):
            for px in range(w):
                u = px / max(1, w - 1)
                if spine_side == "right":
                    u = 1.0 - u
                # Nonlinear bevel: darker spine -> mid body -> sharp bright edge on last 28%
                if u < 0.25:
                    c = lerp_color(shade_color(base_spine, 0.88), base_spine, u / 0.25)
                elif u < 0.72:
                    c = lerp_color(base_spine, lerp_color(base_spine, base_edge, 0.58), (u - 0.25) / 0.47)
                else:
                    c = lerp_color(lerp_color(base_spine, base_edge, 0.65), base_edge, (u - 0.72) / 0.28)
                # Subtle forging grain + vertical sheen
                sheen = 1.0 + 0.08 * math.sin((py / max(1, h)) * math.pi * 2.5 + u * 2.0)
                noise = float(self.rng.normal(0, 4.0))
                col = (_clamp8(c[0] * sheen + noise), _clamp8(c[1] * sheen + noise), _clamp8(c[2] * sheen + noise))
                self.set_px(x + px, y + py, col)

        # Rust patches mainly near spine/mid, keeping razor edge mostly gleaming
        if rust_amount > 0:
            n_spots = max(2, int((w * h) * rust_amount / 14.0))
            for _ in range(n_spots):
                u_bias = float(self.rng.uniform(0.05, 0.68))
                sx = int(u_bias * (w - 1)) if spine_side == "left" else int((1.0 - u_bias) * (w - 1))
                sy = int(self.rng.integers(0, max(1, h)))
                rad = float(self.rng.uniform(1.0, max(1.8, w * 0.22)))
                for dy in range(-int(rad) - 1, int(rad) + 2):
                    for dx in range(-int(rad) - 1, int(rad) + 2):
                        px_r, py_r = sx + dx, sy + dy
                        if 0 <= px_r < w and 0 <= py_r < h:
                            d = math.hypot(dx, dy)
                            if d <= rad + self.rng.uniform(-0.3, 0.3):
                                rc = (145, 62, 24) if self.rng.random() < 0.6 else (105, 42, 18)
                                self.blend_px(x + px_r, y + py_r, rc, max(0.25, 0.85 - d / (rad + 1.0)))

        # Diagonal combat scratches across the blade
        for _ in range(max(3, h // 6)):
            sy = int(self.rng.integers(1, max(2, h - 2)))
            sx = int(self.rng.integers(1, max(2, w - 2)))
            length = int(self.rng.integers(2, max(3, w // 2)))
            for s in range(length):
                px_s = sx + s
                py_s = sy + (s // 2)
                if 0 <= px_s < w and 0 <= py_s < h:
                    self.blend_px(x + px_s, y + py_s, (235, 242, 250), 0.72)
                    if py_s + 1 < h:
                        self.blend_px(x + px_s, y + py_s + 1, (38, 42, 48), 0.55)

        # Edge chips/nicks along cutting edge
        edge_x = (w - 1) if spine_side == "left" else 0
        for _ in range(max(1, h // 10)):
            ny = int(self.rng.integers(2, max(3, h - 2)))
            self.set_px(x + edge_x, y + ny, (42, 46, 54))
            inner = edge_x - 1 if spine_side == "left" else edge_x + 1
            if 0 <= inner < w:
                self.blend_px(x + inner, y + ny, (240, 246, 255), 0.65)

    def paint_leather_wrap(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        base: RGB = (104, 60, 34),
        band_pitch: int = 3,
        diagonal: bool = True,
    ) -> None:
        """Wrapped leather grip with diagonal strap grooves, highlights and worn crevices."""
        for py in range(h):
            for px in range(w):
                phase = (py + (px // 2 if diagonal else 0)) % band_pitch
                if phase == 0:
                    factor = 0.60  # Deep seam between straps
                elif phase == 1:
                    factor = 1.18  # Raised top highlight of strap
                else:
                    factor = 0.96
                # Cylindrical shading across X
                cx = abs((px / max(1, w - 1)) - 0.5) * 2.0
                cyl = 1.08 - 0.28 * (cx * cx)
                n = float(self.rng.normal(0, 4.5))
                c = shade_color(base, factor * cyl)
                self.set_px(x + px, y + py, (_clamp8(c[0] + n), _clamp8(c[1] + n), _clamp8(c[2] + n)))

    def paint_wood(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        base: RGB = (122, 82, 48),
        grain_dir: str = "h",
        plank_lines: int = 0,
    ) -> None:
        """Detailed weathered wood grain with optional plank seams."""
        for py in range(h):
            for px in range(w):
                g_coord = py if grain_dir == "h" else px
                l_coord = px if grain_dir == "h" else py
                wave = math.sin(g_coord * 0.9 + math.sin(l_coord * 0.35) * 1.4) * 0.10
                n = float(self.rng.normal(0, 4.5))
                c = shade_color(base, 1.0 + wave)
                self.set_px(x + px, y + py, (_clamp8(c[0] + n), _clamp8(c[1] + n), _clamp8(c[2] + n)))
        if plank_lines > 0:
            step = max(3, (h if grain_dir == "h" else w) // plank_lines)
            if grain_dir == "h":
                for sy in range(step, h, step):
                    for px in range(w):
                        self.blend_px(x + px, y + sy, (28, 18, 10), 0.72)
                        if sy + 1 < h:
                            self.blend_px(x + px, y + sy + 1, shade_color(base, 1.22), 0.35)
            else:
                for sx in range(step, w, step):
                    for py in range(h):
                        self.blend_px(x + sx, y + py, (28, 18, 10), 0.72)
                        if sx + 1 < w:
                            self.blend_px(x + sx + 1, y + py, shade_color(base, 1.22), 0.35)

    def paint_hazard(self, x: int, y: int, w: int, h: int, stripe_w: int = 3) -> None:
        yellow = (228, 178, 28)
        black = (28, 28, 32)
        for py in range(h):
            for px in range(w):
                is_y = ((px + py) // stripe_w) % 2 == 0
                c = yellow if is_y else black
                n = float(self.rng.normal(0, 6.0))
                self.set_px(x + px, y + py, (_clamp8(c[0] + n), _clamp8(c[1] + n), _clamp8(c[2] + n)))
        self.bevel_rect(x, y, w, h, 1.15, 0.75)

    def paint_glass(
        self,
        x: int,
        y: int,
        w: int,
        h: int,
        base: RGB = (48, 148, 176),
        frame: bool = True,
    ) -> None:
        for py in range(h):
            for px in range(w):
                t = (px + py) / max(1, w + h - 2)
                c = lerp_color(shade_color(base, 1.25), shade_color(base, 0.62), t)
                self.set_px(x + px, y + py, c)
        # Crisp specular diagonal reflection bands
        for py in range(h):
            for px in range(w):
                diag = px + py
                if diag in (max(2, (w + h) // 4), max(2, (w + h) // 4) + 1):
                    self.blend_px(x + px, y + py, (230, 250, 255), 0.78)
                elif diag == max(4, (w + h) // 2):
                    self.blend_px(x + px, y + py, (200, 240, 250), 0.38)
        if frame and w >= 4 and h >= 4:
            self.bevel_rect(x, y, w, h, 0.65, 1.15)

    def save(self, path: Union[str, Path]) -> None:
        save_png(path, self.img)


class ModelBuilder:
    """Minecraft 1.21+ 3D item/block model JSON builder with strict validation."""

    def __init__(
        self,
        textures: Dict[str, str],
        display: Dict[str, dict],
        credit: str = "RustCraft+ HD 3D Model",
        gui_light: Optional[str] = "side",
    ):
        self.credit = credit
        self.textures = dict(textures)
        self.display = display
        self.gui_light = gui_light
        self.elements: List[dict] = []

    def box(
        self,
        name: str,
        frm: Sequence[float],
        to: Sequence[float],
        uv: Union[List[float], Dict[str, Union[List[float], Tuple[List[float], int]]]],
        tex: Union[str, Dict[str, str]] = "#0",
        rot: Optional[Tuple[Sequence[float], str, float]] = None,
        shade: bool = True,
        faces_skip: Iterable[str] = (),
    ) -> "ModelBuilder":
        """
        Add a cuboid element.
        - `uv`: either a single [u1, v1, u2, v2] applied to all faces, or a dict mapping
          face name (or 'default') -> [u1, v1, u2, v2] or ([u1, v1, u2, v2], rotation_deg).
        - `rot`: optional (origin_xyz, axis, angle) where angle in {-45, -22.5, 0, 22.5, 45}.
        """
        f = [round(float(v), 4) for v in frm]
        t = [round(float(v), 4) for v in to]
        for i in range(3):
            if f[i] > t[i]:
                f[i], t[i] = t[i], f[i]
            if f[i] < -16.0 or t[i] > 32.0:
                raise ValueError(f"Element '{name}' out of Minecraft [-16, 32] bounds: from={f}, to={t}")

        skip = set(faces_skip)
        faces_obj: Dict[str, dict] = {}
        for face in ALL_FACES:
            if face in skip:
                continue
            if isinstance(uv, dict):
                spec = uv.get(face, uv.get("default"))
                if spec is None:
                    continue
            else:
                spec = uv

            if isinstance(spec, tuple):
                uv_coords, uv_rot = spec
            else:
                uv_coords, uv_rot = spec, 0

            for v in uv_coords:
                if v < 0.0 or v > 16.0:
                    raise ValueError(f"Element '{name}' face '{face}' UV out of [0,16]: {uv_coords}")

            tex_ref = tex[face] if isinstance(tex, dict) else tex
            face_entry: dict = {
                "uv": [round(float(v), 4) for v in uv_coords],
                "texture": tex_ref,
            }
            if uv_rot in (90, 180, 270):
                face_entry["rotation"] = uv_rot
            faces_obj[face] = face_entry

        elem: dict = {
            "name": name,
            "from": f,
            "to": t,
            "faces": faces_obj,
        }
        if rot is not None:
            origin, axis, angle = rot
            if axis not in ("x", "y", "z"):
                raise ValueError(f"Invalid rotation axis '{axis}' on '{name}'")
            if float(angle) not in VALID_ANGLES:
                raise ValueError(f"Angle {angle} on '{name}' not in standard Minecraft angles {VALID_ANGLES}")
            elem["rotation"] = {
                "origin": [round(float(v), 4) for v in origin],
                "axis": axis,
                "angle": float(angle),
            }
        if not shade:
            elem["shade"] = False

        self.elements.append(elem)
        return self

    def scale_all(self, sx: float, sy: float, sz: float, origin: Sequence[float] = (8.0, 0.0, 8.0)) -> "ModelBuilder":
        """Uniformly/anisotropically scale all elements around `origin` (e.g. to wrap a 0..16 vanilla block)."""
        ox, oy, oz = origin
        scales = (sx, sy, sz)
        origs = (ox, oy, oz)
        for el in self.elements:
            for key in ("from", "to"):
                el[key] = [round(origs[i] + (el[key][i] - origs[i]) * scales[i], 4) for i in range(3)]
            if "rotation" in el:
                ro = el["rotation"]["origin"]
                el["rotation"]["origin"] = [round(origs[i] + (ro[i] - origs[i]) * scales[i], 4) for i in range(3)]
        return self

    def build_dict(self) -> dict:
        data: dict = {
            "credit": self.credit,
            "textures": self.textures,
            "elements": self.elements,
            "display": self.display,
        }
        if self.gui_light:
            data["gui_light"] = self.gui_light
        return data

    def save(self, path: Union[str, Path]) -> dict:
        path = Path(path)
        path.parent.mkdir(parents=True, exist_ok=True)
        data = self.build_dict()
        # Compact, clean JSON (small file size, Blockbench compatible)
        txt = json.dumps(data, indent=2, ensure_ascii=False)
        path.write_text(txt + "\n", encoding="utf-8")
        return data
