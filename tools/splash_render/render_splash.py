"""
URJA'27 — splash renderer.

Renders the intro as a paper-cut diorama flythrough in the app's almanac
language (cream stock, ink line art, foil accents) rather than live footage:
a camera pushes forward through four era "rooms" while the ball leads.

    AADI     0.00 - 1.80   kraft stock, clay ink, mud walls, diyas, bow gate
    VIRASAT  1.80 - 3.40   ivory stock, crimson + brass, jharokha gates
    UDAAN    3.40 - 5.00   cool stock, indigo, floodlights, terraces
    VIJAY    5.00 - 5.45   obsidian, gold + mint, pylons, light lattice
    landing  5.45 - 7.20   impact, dust, slab, foil arc

Timings are the contract CinematicIntroScreen depends on:
1.38 crack, 5.45 floor impact, 5.78 crest.

Usage:
    python tools/splash_render/render_splash.py --out build/splash \
        --ffmpeg <ffmpeg> --audio androidApp/src/main/res/raw/urja_intro.mp4
    python tools/splash_render/render_splash.py --stills 0.9,2.4,4.2,5.2 --out build/splash
"""

from __future__ import annotations

import argparse
import math
import os
import subprocess
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

# ---------------------------------------------------------------- parameters

W, H = 720, 1280
SS = 2
FPS = 60
DURATION = 7.2
NFRAMES = int(round(FPS * DURATION))

CRACK_T = 1.38
IMPACT_T = 5.45
CREST_T = 5.78

VANISH_Y = 0.44          # vanishing point, fraction of height
FONT_DIR = os.environ.get("WINDIR", r"C:\Windows") + r"\Fonts"


def S(v: float) -> float:
    return v * SS


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    for candidate in (name, "Nirmala.ttc", "georgia.ttf", "times.ttf"):
        path = os.path.join(FONT_DIR, candidate)
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, size)
            except OSError:
                continue
    return ImageFont.load_default()


# ---------------------------------------------------------------- palettes

class Palette:
    def __init__(self, paper, ink, accent, foil, deep, floor, glyph):
        self.paper = paper      # stock
        self.ink = ink          # silhouette / line art
        self.accent = accent    # second tone
        self.foil = foil        # hot accent, seals, flame
        self.deep = deep        # vanishing-point wash
        self.floor = floor      # ground plane
        self.glyph = glyph

    def lerp(self, other: "Palette", t: float) -> "Palette":
        def mix(a, b):
            return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))
        return Palette(
            mix(self.paper, other.paper), mix(self.ink, other.ink),
            mix(self.accent, other.accent), mix(self.foil, other.foil),
            mix(self.deep, other.deep), mix(self.floor, other.floor),
            self.glyph if t < 0.5 else other.glyph,
        )


AADI = Palette(
    paper=(228, 210, 178), ink=(48, 30, 18), accent=(150, 74, 34),
    foil=(206, 158, 40), deep=(140, 92, 48), floor=(206, 180, 142), glyph="\u0906",
)
VIRASAT = Palette(
    paper=(240, 227, 200), ink=(54, 24, 30), accent=(123, 30, 43),
    foil=(178, 138, 62), deep=(123, 66, 82), floor=(224, 204, 172), glyph="\u0935",
)
UDAAN = Palette(
    paper=(233, 238, 243), ink=(16, 38, 70), accent=(24, 70, 122),
    foil=(224, 140, 40), deep=(60, 96, 148), floor=(212, 222, 232), glyph="\u0909",
)
VIJAY = Palette(
    paper=(16, 15, 13), ink=(236, 226, 204), accent=(224, 176, 82),
    foil=(0, 245, 160), deep=(44, 38, 26), floor=(10, 10, 9), glyph="\u0935\u093f",
)


def era_at(t: float) -> int:
    """AADI -> VIRASAT -> UDAAN -> VIJAY, by the flight clock."""
    if t < 1.80:
        return 0
    if t < 3.40:
        return 1
    if t < 5.00:
        return 2
    return 3


def palette_at(t: float) -> tuple[Palette, float]:
    stops = [(0.0, AADI), (CRACK_T, AADI), (1.80, VIRASAT), (3.40, UDAAN),
             (5.00, VIJAY), (DURATION, VIJAY)]
    for i in range(len(stops) - 1):
        t0, p0 = stops[i]
        t1, p1 = stops[i + 1]
        if t0 <= t <= t1:
            blend = 0.40
            if t1 - t0 > blend and t > t1 - blend:
                k = (t - (t1 - blend)) / blend
                return p0.lerp(p1, k), i + k
            return p0, float(i)
    return VIJAY, 3.0


# ---------------------------------------------------------------- textures

def make_grain() -> np.ndarray:
    rng = np.random.default_rng(7)
    small = rng.random((H // 3, W // 3)).astype(np.float32)
    img = Image.fromarray((small * 255).astype(np.uint8)).resize(
        (W * SS, H * SS), Image.BICUBIC)
    g = np.asarray(img).astype(np.float32) / 255.0
    return (0.93 + 0.14 * g)[..., None]


def make_vignette() -> np.ndarray:
    yy, xx = np.mgrid[0:H * SS, 0:W * SS].astype(np.float32)
    cx, cy = W * SS / 2, H * SS * 0.48
    r = np.sqrt(((xx - cx) / (W * SS)) ** 2 + ((yy - cy) / (H * SS)) ** 2)
    v = np.clip(1.05 - 1.15 * np.clip(r - 0.20, 0, None) ** 1.4, 0.55, 1.0)
    return v[..., None]


GRAIN = make_grain()
VIGNETTE = make_vignette()
_YY = np.linspace(0, 1, H * SS, dtype=np.float32)[:, None, None]
STOCK = GRAIN * VIGNETTE * (1.0 - 0.08 * _YY)   # paper texture, built once


_GLOW_CACHE: dict[tuple, Image.Image] = {}


def radial_glow(size: int, color, power: float = 1.9) -> Image.Image:
    """Cached radial falloff — the same handful of glows every frame."""
    s = max(4, int(size) // 8 * 8)
    key = (s, tuple(color), round(power, 2))
    hit = _GLOW_CACHE.get(key)
    if hit is None:
        yy, xx = np.mgrid[0:s, 0:s].astype(np.float32)
        c = (s - 1) / 2
        r = np.sqrt((xx - c) ** 2 + (yy - c) ** 2) / c
        a = np.clip(1.0 - r, 0, 1) ** power
        rgba = np.zeros((s, s, 4), np.uint8)
        rgba[..., 0], rgba[..., 1], rgba[..., 2] = color
        rgba[..., 3] = (a * 255).astype(np.uint8)
        hit = Image.fromarray(rgba, "RGBA")
        _GLOW_CACHE[key] = hit
    return hit.copy()


# ---------------------------------------------------------------- camera

def ease(t: float) -> float:
    t = min(1.0, max(0.0, t))
    return t * t * (3 - 2 * t)


def camera(t: float) -> tuple[float, float]:
    damp = 1.0 if t < IMPACT_T else max(0.0, 1 - (t - IMPACT_T) / 0.45)
    sx = (math.sin(t * 12.7) * 0.6 + math.sin(t * 27.3) * 0.4) * 13 * damp
    sy = (math.cos(t * 10.1) * 0.6 + math.sin(t * 19.7) * 0.4) * 10 * damp
    return sx, sy


def ball_path(t: float) -> tuple[float, float, float]:
    if t >= IMPACT_T:
        k = ease((t - IMPACT_T) / 0.30)
        return W * 0.50, H * (0.62 + 0.20 * k), 54 * (1 - 0.5 * k)
    lead = ease(t / CRACK_T)
    x = W * 0.50 + 150 * math.sin(t * 1.9) * (0.35 + 0.65 * lead)
    y = VANISH_Y * H + 60 + 60 * math.sin(t * 1.25)
    if t < CRACK_T:
        y = H * 0.74 - (H * 0.74 - y) * lead
        x = W * 0.50 + (x - W * 0.50) * lead
    return x, y, 60 + 9 * math.sin(t * 1.1)


# ---------------------------------------------------------------- scene bits

def gate_scale(z: float) -> float:
    return 1.0 / (1.0 + 3.4 * z)


def gate_box(z: float) -> tuple[float, float, float, float]:
    s = gate_scale(z)
    hw = W * 0.47 * s
    hh = H * 0.33 * s
    cy = VANISH_Y * H
    return W / 2 - hw, cy - hh, W / 2 + hw, cy + hh * 1.12


def draw_arch(d, x0, y0, x1, y1, col, width):
    """Gateway: two piers, a base and a cusped head."""
    hw = (x1 - x0) / 2
    cy = y0 + hw * 0.92
    d.arc([S(x0), S(y0 - hw * 0.15), S(x1), S(y0 + hw * 1.9)], 180, 360, fill=col, width=width)
    d.line([(S(x0), S(cy)), (S(x0), S(y1))], fill=col, width=width)
    d.line([(S(x1), S(cy)), (S(x1), S(y1))], fill=col, width=width)
    d.line([(S(x0), S(y1)), (S(x1), S(y1))], fill=col, width=width)
    for k in (0.3, 0.62):                       # cusped head detail
        span = hw * (1 - k * 0.55)
        d.arc([S(W / 2 - span), S(y0 + hw * (0.30 + k * 0.28)),
               S(W / 2 + span), S(y0 + hw * (1.5 + k * 0.5))], 180, 360,
              fill=col, width=max(1, int(width * 0.45)))


def motif_bow(d, cx, cy, s, col):
    d.arc([cx - s, cy - s, cx + s * 0.5, cy + s], 290, 70, fill=col, width=int(S(5)))
    d.line([cx + s * 0.38, cy - s * 0.9, cx + s * 0.38, cy + s * 0.9], fill=col, width=int(S(4)))
    d.line([cx - s * 0.34, cy, cx + s * 1.05, cy], fill=col, width=int(S(4)))
    d.polygon([(cx + s * 1.05, cy), (cx + s * 0.86, cy - s * 0.13),
               (cx + s * 0.86, cy + s * 0.13)], fill=col)


def motif_jharokha(d, cx, cy, s, col):
    d.arc([cx - s, cy - s * 0.8, cx + s, cy + s * 0.8], 180, 360, fill=col, width=int(S(5)))
    for k in range(3):
        x = cx - s * 0.5 + k * s * 0.5
        d.arc([x - s * 0.28, cy - s * 0.1, x + s * 0.28, cy + s * 0.5], 180, 360,
              fill=col, width=int(S(4)))
    d.line([cx - s, cy - s * 0.8, cx + s, cy - s * 0.8], fill=col, width=int(S(4)))


def motif_flood(d, cx, cy, s, col):
    d.line([cx, cy + s, cx, cy - s * 0.5], fill=col, width=int(S(5)))
    for gx in (-1, 1):
        for gy in (-1, 1):
            x, y = cx + gx * s * 0.42, cy + gy * s * 0.30 - s * 0.2
            d.rectangle([x - S(7), y - S(6), x + S(7), y + S(6)], fill=col)
    d.line([cx - s * 0.55, cy - s * 0.62, cx + s * 0.55, cy - s * 0.62],
           fill=col, width=int(S(4)))


def motif_lattice(d, cx, cy, s, col):
    for k in (-1, 1):
        d.line([cx + k * s * 0.5 - s * 0.3, cy + s * 0.5,
                cx + k * s * 0.5 + s * 0.3, cy - s * 0.5], fill=col, width=int(S(5)))
    d.ellipse([cx - s * 0.30, cy - s * 0.30, cx + s * 0.30, cy + s * 0.30],
              outline=col, width=int(S(4)))
    d.ellipse([cx - s * 0.09, cy - s * 0.09, cx + s * 0.09, cy + s * 0.09], fill=col)


MOTIFS = [motif_bow, motif_jharokha, motif_flood, motif_lattice]


def draw_gates(layer: Image.Image, t: float, pal: Palette) -> None:
    """The receding corridor of era gateways, each flaring as it is passed."""
    d = ImageDraw.Draw(layer)
    n = 8
    for i in range(n):
        z = ((i / n) + t * 0.85) % 1.0
        if t >= IMPACT_T:
            z = 0.12 + i / n * 0.85
        x0, y0, x1, y1 = gate_box(z)
        fade = (1 - z) ** 1.25
        if fade < 0.05:
            continue
        a = int(215 * fade)
        near = max(0.0, 1 - z / 0.10)
        col = (pal.foil if near > 0 else pal.ink) + (min(255, a + int(45 * near)),)
        wdt = max(1, int(S(14) * gate_scale(z) + 1))
        draw_arch(d, x0, y0, x1, y1, col, wdt)
        inset = (x1 - x0) * 0.06
        draw_arch(d, x0 + inset, y0 + inset * 0.5, x1 - inset, y1 - inset * 0.4,
                  pal.ink + (int(a * 0.55),), max(1, int(S(3))))
        if near > 0:
            glow = radial_glow(int(S(120) * gate_scale(z)), pal.foil, 2.4)
            glow.putalpha(glow.getchannel("A").point(lambda v: int(v * 0.5 * near)))
            gx = S(x1) - glow.width * 0.35
            layer.alpha_composite(glow, (int(gx), int(S(y0) - glow.height * 0.3)))
        if i % 2 == 0 and 0.06 < z < 0.55:
            MOTIFS[i % 4](d, S(W / 2), S(y0 + (x1 - x0) * 0.52),
                          S(H * 0.070) * gate_scale(z) * 2.1,
                          pal.ink + (int(a * 0.9),))


def draw_floor(layer: Image.Image, t: float, pal: Palette, era: int) -> None:
    """Ground plane: converging edges, horizon dashes, era-specific markings."""
    d = ImageDraw.Draw(layer)
    vy = VANISH_Y * H
    d.rectangle([0, S(vy), S(W), S(H)], fill=pal.floor + (58,))
    d.line([(0, S(vy)), (S(W), S(vy))], fill=pal.ink + (110,), width=int(S(3)))
    for side in (0, 1):
        d.line([(S(W / 2), S(vy)), (S(0 if side == 0 else W), S(H))],
               fill=pal.ink + (60,), width=int(S(2)))
    for k in range(1, 9):                       # receding rungs
        z = (k / 9) ** 2.1
        y = vy + (H - vy) * z
        a = int(70 * (1 - z) + 14)
        d.line([(S(W * 0.5 - W * 0.5 * (z ** 1.1)), S(y)),
                (S(W * 0.5 + W * 0.5 * (z ** 1.1)), S(y))],
               fill=pal.ink + (a,), width=max(1, int(S(2))))
    if era == 2:                                # mown stripes
        for k in range(5):
            z0 = (k / 5) ** 2.0
            z1 = ((k + 1) / 5) ** 2.0
            if k % 2:
                d.polygon([(S(W * 0.5 - W * 0.5), S(vy + (H - vy) * z0)),
                           (S(W * 0.5 + W * 0.5), S(vy + (H - vy) * z0)),
                           (S(W * 0.5 + W * 0.5), S(vy + (H - vy) * z1)),
                           (S(W * 0.5 - W * 0.5), S(vy + (H - vy) * z1))],
                          fill=pal.accent + (16,))
    if era == 3:                                # emissive grid
        for k in range(-4, 5):
            d.line([(S(W / 2 + k * W * 0.055), S(vy)), (S(W / 2 + k * W * 0.30), S(H))],
                   fill=pal.foil + (52,), width=max(1, int(S(2))))


def draw_skyline(layer: Image.Image, t: float, pal: Palette, era: int) -> None:
    """Distant silhouetted compounds just above the horizon."""
    d = ImageDraw.Draw(layer)
    vy = VANISH_Y * H
    drift = (t * 26) % 60
    for i in range(9):
        hstep = W / 8.0
        x = i * hstep - drift * 0.4 - 20
        hgt = 26 + 34 * abs(math.sin(i * 2.7 + 1.1))
        wdt = hstep * 0.78
        col = pal.ink + (58,)
        if era == 0:
            d.polygon([(S(x), S(vy)), (S(x + wdt / 2), S(vy - hgt)),
                       (S(x + wdt), S(vy))], fill=col)
        elif era == 1:
            d.rectangle([S(x), S(vy - hgt * 0.8), S(x + wdt), S(vy)], fill=col)
            d.arc([S(x - wdt * 0.1), S(vy - hgt * 1.25), S(x + wdt * 1.1), S(vy - hgt * 0.4)],
                  180, 360, fill=col, width=int(S(5)))
        elif era == 2:
            d.rectangle([S(x), S(vy - hgt * 0.55), S(x + wdt), S(vy)], fill=col)
            d.line([S(x + wdt * 0.2), S(vy - hgt * 1.1), S(x + wdt * 0.2), S(vy - hgt * 0.55)],
                   fill=col, width=int(S(4)))
        else:
            d.line([S(x + wdt * 0.5), S(vy - hgt), S(x + wdt * 0.5), S(vy)],
                   fill=col, width=int(S(3)))


def draw_flats(layer: Image.Image, t: float, pal: Palette, era: int) -> None:
    """Foreground architecture cut from paper, left and right."""
    d = ImageDraw.Draw(layer)
    ink = pal.ink + (232,)
    soft = pal.ink + (150,)
    fy = H

    if era == 0:                                    # pit ring on the floor
        d.ellipse([S(W * 0.24), S(H * 0.70), S(W * 0.76), S(H * 0.80)],
                  outline=pal.ink + (120,), width=int(S(4)))
        d.ellipse([S(W * 0.28), S(H * 0.715), S(W * 0.72), S(H * 0.785)],
                  outline=pal.ink + (70,), width=int(S(2)))

    if era == 0:                                    # mud walls, diyas, bamboo
        for side in (0, 1):
            x = 0 if side == 0 else W
            sgn = 1 if side == 0 else -1
            pts = [(x, 0)]
            top = 90
            for k in range(9):                      # irregular mud-brick edge
                yy = top + k * (H - top) / 8
                wob = 46 + 12 * math.sin(k * 1.7 + side)
                if k % 2:
                    wob -= 10
                pts.append((x + sgn * wob, yy))
            pts.append((x, H))
            d.polygon([(S(px), S(py)) for px, py in pts], fill=ink)
            for k in range(3):                      # hanging diyas
                dx = x + sgn * (72 + k * 6)
                dy = 250 + k * 190 + 8 * math.sin(t * 3 + k)
                d.line([S(dx), S(dy - 26), S(dx), S(dy)], fill=soft, width=int(S(2)))
                d.ellipse([S(dx - 20), S(dy), S(dx + 20), S(dy + 22)], fill=pal.accent + (255,))
                fl = 20 + 7 * math.sin(t * 11 + k * 2.1)
                d.polygon([(S(dx), S(dy - fl)), (S(dx - 8), S(dy - 2)), (S(dx + 8), S(dy - 2))],
                          fill=pal.foil + (255,))
        for side in (0, 1):                         # bamboo scaffold
            x = W * 0.16 if side == 0 else W * 0.84
            d.line([(S(x), S(H * 0.22)),
                    (S(x + (26 if side == 0 else -26)), S(H * 1.02))],
                   fill=soft, width=int(S(10)))
            for k in range(4):
                ty = H * (0.34 + k * 0.17)
                d.line([S(x - 26), S(ty), S(x + 30), S(ty + 10)],
                       fill=soft, width=int(S(7)))

    elif era == 1:                                  # carved columns of niches
        for side in (0, 1):
            x = 0 if side == 0 else W
            sgn = 1 if side == 0 else -1
            pw = 92
            d.rectangle([S(min(x, x + sgn * pw)), 0, S(max(x, x + sgn * pw)), S(H)], fill=ink)
            d.line([S(x + sgn * pw), 0, S(x + sgn * pw), S(H)],
                   fill=pal.foil + (140,), width=int(S(3)))
            for k in range(6):                      # cusped niche, cut into the pier
                ny = H * (0.10 + k * 0.155)
                nh = H * 0.115
                d.arc([S(min(x + sgn * 16, x + sgn * (pw - 16))), S(ny),
                       S(max(x + sgn * 16, x + sgn * (pw - 16))), S(ny + nh * 1.5)],
                      180, 360, fill=pal.paper + (255,), width=int(S(5)))
                d.line([S(x + sgn * 16), S(ny + nh * 0.75), S(x + sgn * 16), S(ny + nh)],
                       fill=pal.paper + (255,), width=int(S(5)))
                d.line([S(x + sgn * (pw - 16)), S(ny + nh * 0.75),
                        S(x + sgn * (pw - 16)), S(ny + nh)],
                       fill=pal.paper + (255,), width=int(S(5)))
                d.line([S(x + sgn * 16), S(ny + nh), S(x + sgn * (pw - 16)), S(ny + nh)],
                       fill=pal.paper + (255,), width=int(S(5)))
            for k in range(14):                     # garland on the inner edge
                gy = H * 0.06 + k * S(H * 0.062) / SS
                d.ellipse([S(x + sgn * (pw + 16) - 7), S(gy),
                           S(x + sgn * (pw + 16) + 7), S(gy + 15)],
                          fill=pal.accent + (185,))

    elif era == 2:                                  # floodlight masts, terraces
        for side in (0, 1):
            x = W * 0.10 if side == 0 else W * 0.90
            d.line([S(x), S(H * 0.06), S(x), S(H)], fill=ink, width=int(S(11)))
            for k in range(4):
                d.line([S(x - 26), S(H * 0.14 + k * 26), S(x + 26), S(H * 0.14 + k * 26)],
                       fill=ink, width=int(S(6)))
            for gy in (0, 1):
                for gx in (-1, 1):
                    lx = x + gx * 15
                    ly = H * 0.07 + gy * 22
                    d.rectangle([S(lx - 12), S(ly - 9), S(lx + 12), S(ly + 9)],
                                fill=pal.foil + (245,))
            beam = radial_glow(int(S(240)), pal.foil, 1.5)
            beam.putalpha(beam.getchannel("A").point(lambda v: int(v * 0.28)))
            layer.alpha_composite(beam, (int(S(x) - beam.width / 2), int(S(H * 0.05))))
        for side in (0, 1):                         # terrace decks in perspective
            x_edge = 0 if side == 0 else W
            sgn = 1 if side == 0 else -1
            for k in range(5):
                yy = H * (0.55 + k * 0.085)
                depth = 200 - k * 30
                d.polygon([(S(x_edge), S(yy)),
                           (S(x_edge + sgn * depth), S(yy + H * 0.012)),
                           (S(x_edge + sgn * depth), S(yy + H * 0.046)),
                           (S(x_edge), S(yy + H * 0.086))],
                          fill=ink)
                d.line([(S(x_edge + sgn * depth), S(yy + H * 0.012)),
                        (S(x_edge + sgn * depth), S(yy + H * 0.046))],
                       fill=pal.foil + (150,), width=int(S(4)))
        for k in range(5):                          # pennants
            px = W * (0.16 + k * 0.17)
            sw = 7 * math.sin(t * 4 + k)
            d.polygon([(S(px), S(H * 0.045)), (S(px + 26), S(H * 0.045)),
                       (S(px + 13 + sw), S(H * 0.075))], fill=pal.accent + (180,))

    else:                                           # pylons, holographic rings
        for side in (0, 1):
            x = W * 0.085 if side == 0 else W * 0.915
            d.line([S(x), 0, S(x), S(H)], fill=pal.foil + (150,), width=int(S(4)))
            for k in range(7):
                ny = H * (0.08 + k * 0.13)
                d.ellipse([S(x - 7), S(ny - 7), S(x + 7), S(ny + 7)], fill=pal.foil + (220,))
                d.line([S(x), S(ny), S(x + (34 if side == 0 else -34)), S(ny)],
                       fill=pal.foil + (90,), width=int(S(2)))
        for k in range(3):                          # floating rings
            rr = 120 + k * 70
            cy = H * (0.30 + k * 0.13)
            d.ellipse([S(W / 2 - rr), S(cy - rr * 0.30), S(W / 2 + rr), S(cy + rr * 0.30)],
                      outline=pal.accent + (110 - k * 25,), width=int(S(2)))
        d.arc([S(W * 0.10), S(H * 0.02), S(W * 0.90), S(H * 0.62)],
              200, 340, fill=pal.accent + (70,), width=int(S(3)))


def draw_speed(layer: Image.Image, t: float, pal: Palette) -> None:
    """Radial streaks pulled out of the vanishing point."""
    if t >= IMPACT_T:
        return
    d = ImageDraw.Draw(layer)
    vx, vy = W / 2, VANISH_Y * H
    for i in range(34):
        f = ((i * 0.6180339887) % 1.0)
        ang = f * math.tau
        r0 = (0.20 + 0.5 * ((i * 0.37) % 1.0)) * W
        ph = ((t * (1.5 + f) + f) % 1.0)
        r1 = r0 * (1.5 + 0.7 * ph)
        a = int(46 * (1 - ph) * (0.4 + 0.6 * f))
        if a <= 1:
            continue
        d.line([(S(vx + math.cos(ang) * r0), S(vy + math.sin(ang) * r0)),
                (S(vx + math.cos(ang) * r1), S(vy + math.sin(ang) * r1))],
               fill=pal.ink + (a,), width=max(1, int(S(2))))


def draw_ball(layer: Image.Image, t: float, pal: Palette) -> None:
    d = ImageDraw.Draw(layer)
    bx, by, br = ball_path(t)
    x, y, r = S(bx), S(by), S(br)

    glow = radial_glow(int(r * 8), pal.foil, 2.0)
    glow.putalpha(glow.getchannel("A").point(lambda v: int(v * 0.9)))
    layer.alpha_composite(glow, (int(x - r * 4), int(y - r * 4)))

    if t < IMPACT_T:                              # stitched trail, ~0.5s behind
        for k in range(22, 0, -1):
            tb = max(0.0, t - 0.024 * k)
            px, py, pr = ball_path(tb)
            px, py, pr = S(px), S(py), S(pr)
            a = int(215 * (1 - k / 23) ** 1.25)
            if a <= 2:
                continue
            if k % 3 == 0:
                continue                            # stitch gaps, not a smear
            rr = max(S(2.2), pr * 0.20 * (1 - k / 25))
            d.line([(px - rr, py), (px + rr, py)],
                   fill=pal.foil + (a,), width=max(2, int(rr * 1.15)))

    d.ellipse([x - r - S(4), y - r - S(4), x + r + S(4), y + r + S(4)],
              outline=pal.foil + (130,), width=int(S(3)))
    d.ellipse([x - r, y - r, x + r, y + r], fill=(30, 20, 12, 255))
    d.arc([x - r * 0.92, y - r * 0.92, x + r * 0.92, y + r * 0.92],
          198, 286, fill=pal.foil + (240,), width=max(3, int(r * 0.13)))
    seam = 0.66
    d.arc([x - r * seam, y - r, x + r * seam, y + r], 262, 358,
          fill=(234, 222, 198, 210), width=max(2, int(r * 0.07)))
    d.arc([x - r * seam, y - r, x + r * seam, y + r], 2, 98,
          fill=(234, 222, 198, 210), width=max(2, int(r * 0.07)))
    for k in range(5):
        a0 = 268 + k * 18
        d.arc([x - r * seam, y - r, x + r * seam, y + r], a0, a0 + 9,
              fill=(252, 244, 220, 225), width=max(2, int(r * 0.05)))
    d.ellipse([x - r * 0.34, y - r * 0.58, x - r * 0.10, y - r * 0.34],
              fill=(255, 248, 228, 135))


def draw_seal(layer: Image.Image, t: float, pal: Palette, era: int) -> None:
    """Era stamp — an artefact in the margin, not a UI label."""
    d = ImageDraw.Draw(layer)
    r = S(46)
    cx, cy = S(W * 0.80), S(H * 0.66)
    box = [cx - r, cy - r, cx + r, cy + r]
    d.ellipse(box, outline=pal.accent + (200,), width=int(S(3)))
    d.ellipse([cx - r * 0.87, cy - r * 0.87, cx + r * 0.87, cy + r * 0.87],
              outline=pal.accent + (120,), width=int(S(2)))
    f = font("Nirmala.ttc", int(r * 0.92))
    try:
        bb = d.textbbox((0, 0), pal.glyph, font=f)
        d.text((cx - (bb[2] - bb[0]) / 2 - bb[0], cy - (bb[3] - bb[1]) / 2 - bb[1] - S(2)),
               pal.glyph, font=f, fill=pal.foil + (190,))
    except Exception:
        pass
    for k in range(20):
        a0 = (k / 20) * 360
        d.arc(box, a0, a0 + 3.0, fill=pal.foil + (55,), width=int(S(2)))


def draw_landing(layer: Image.Image, t: float, pal: Palette) -> None:
    """Impact slab: crater ring, dust, foil arc — sits behind the crest."""
    d = ImageDraw.Draw(layer)
    k = ease((t - IMPACT_T) / 0.35)
    cx, cy = S(W * 0.5), S(H * 0.82)
    for i in range(3):
        rr = S(60 + i * 46) * (0.5 + k)
        d.ellipse([cx - rr, cy - rr * 0.30, cx + rr, cy + rr * 0.30],
                  outline=pal.foil + (max(0, int(120 - i * 34)),), width=int(S(3)))
    glow = radial_glow(int(S(420)), pal.foil, 2.2)
    glow.putalpha(glow.getchannel("A").point(lambda v: int(v * 0.35 * k)))
    layer.alpha_composite(glow, (int(cx - glow.width / 2), int(cy - glow.height / 2)))
    d.arc([S(W * 0.14), S(H * 0.66), S(W * 0.86), S(H * 1.16)],
          200, 340, fill=pal.accent + (90,), width=int(S(2)))
    for i in range(22):                            # dust motes
        f = ((i * 0.618) % 1.0)
        px = cx + (f - 0.5) * S(W * 0.9)
        py = cy - (1 - f) * S(H * 0.22) - k * S(40) * f
        rr = S(1.6 + f * 2.2)
        d.ellipse([px - rr, py - rr, px + rr, py + rr],
                  fill=pal.foil + (int(70 * (1 - k * 0.4)),))


# ---------------------------------------------------------------- frame

def render_frame(t: float) -> Image.Image:
    pal, era_f = palette_at(t)
    era = era_at(t)

    arr = np.asarray(pal.paper, np.float32) * STOCK
    base = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), "RGB").convert("RGBA")

    wash = radial_glow(int(W * SS * 1.6), pal.deep, 1.5)
    wash.putalpha(wash.getchannel("A").point(lambda v: int(v * 0.46)))
    base.alpha_composite(wash, (int(W * SS / 2 - wash.width / 2),
                                int(VANISH_Y * H * SS - wash.height / 2)))

    layer = Image.new("RGBA", base.size, (0, 0, 0, 0))
    draw_skyline(layer, t, pal, era)
    draw_floor(layer, t, pal, era)
    draw_gates(layer, t, pal)
    draw_speed(layer, t, pal)
    draw_flats(layer, t, pal, era)
    if t >= IMPACT_T:
        draw_landing(layer, t, pal)
    if t < IMPACT_T:
        draw_ball(layer, t, pal)
    draw_seal(layer, t, pal, era)

    settling = t >= IMPACT_T
    if settling:                                  # the room clears for the crest
        k = ease((t - IMPACT_T) / (CREST_T - IMPACT_T))
        layer.putalpha(layer.getchannel("A").point(lambda v: int(v * (1 - 0.96 * k))))

    sx, sy = camera(t)
    base.alpha_composite(layer, (int(S(sx)), int(S(sy))))

    if IMPACT_T <= t < CREST_T:                   # ball keeps its own light
        fg = Image.new("RGBA", base.size, (0, 0, 0, 0))
        draw_ball(fg, t, pal)
        base.alpha_composite(fg)

    img = base.convert("RGB")

    if abs(t - CRACK_T) < 0.09:
        k = 1 - abs(t - CRACK_T) / 0.09
        img = Image.blend(img, Image.new("RGB", img.size, pal.foil), 0.26 * k)
    if IMPACT_T <= t < IMPACT_T + 0.14:
        k = 1 - (t - IMPACT_T) / 0.14
        img = Image.blend(img, Image.new("RGB", img.size, (255, 250, 236)), 0.55 * k)

    if IMPACT_T < t < CREST_T:                     # settle into the dark slab
        k = ease((t - IMPACT_T) / (CREST_T - IMPACT_T))
        img = Image.blend(img, Image.new("RGB", img.size, (9, 9, 8)), 0.55 * k)

    out = img.resize((W, H), Image.LANCZOS)
    roll = math.sin(t * 7.3) * 0.8 if t < IMPACT_T else 0.0
    if roll:
        out = out.rotate(roll, resample=Image.BICUBIC, fillcolor=pal.paper)
    return out


# ---------------------------------------------------------------- output

def encode(out_dir: str, ffmpeg: str | None, audio: str | None) -> str:
    os.makedirs(out_dir, exist_ok=True)
    silent = os.path.join(out_dir, "splash_silent.mp4")
    if not ffmpeg:
        print("no ffmpeg given: use --ffmpeg <path> to encode")
        return out_dir

    cmd = [
        ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-s", f"{W}x{H}",
        "-r", str(FPS), "-i", "-",
        "-c:v", "libx264", "-preset", "slow", "-crf", "19",
        "-pix_fmt", "yuv420p", "-movflags", "+faststart", silent,
    ]
    proc = subprocess.Popen(cmd, stdin=subprocess.PIPE)
    assert proc.stdin is not None
    for i in range(NFRAMES):
        proc.stdin.write(render_frame(i / FPS).tobytes())
        if i % 60 == 0:
            print("  frame", i, flush=True)
    proc.stdin.close()
    if proc.wait() != 0:
        raise SystemExit("ffmpeg failed encoding video")

    if not audio:
        return silent
    final = os.path.join(out_dir, "urja_intro.mp4")
    mux = [
        ffmpeg, "-y", "-hide_banner", "-loglevel", "error",
        "-i", silent, "-i", audio,
        "-map", "0:v:0", "-map", "1:a:0",
        "-c:v", "copy", "-c:a", "aac", "-b:a", "192k",
        "-shortest", "-movflags", "+faststart", final,
    ]
    if subprocess.run(mux).returncode != 0:
        raise SystemExit("ffmpeg failed muxing audio")
    return final


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="build/splash")
    ap.add_argument("--ffmpeg", default=os.environ.get("FFMPEG"))
    ap.add_argument("--audio", default=None)
    ap.add_argument("--stills", default=None)
    args = ap.parse_args()

    if args.stills:
        os.makedirs(args.out, exist_ok=True)
        for s in args.stills.split(","):
            t = float(s)
            render_frame(t).save(os.path.join(args.out, f"still_{t:.2f}.png"))
            print("still", t, flush=True)
        return

    print("rendering", NFRAMES, "frames ->", args.out, flush=True)
    print("output:", encode(args.out, args.ffmpeg, args.audio), flush=True)


if __name__ == "__main__":
    sys.exit(main())
