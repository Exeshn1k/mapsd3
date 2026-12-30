#!/usr/bin/env python3
"""Generate mapsd3 brand assets: Android launcher icon vectors, store icon and 16:9 cover.

Run from the repository root:
    python tools/generate-brand-assets.py
Requires Pillow (PIL) and the Segoe UI fonts shipped with Windows.
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app" / "src" / "main" / "res"
STORE = ROOT / "store"
STORE.mkdir(exist_ok=True)

# Material 3 Expressive palette used by the app (seed #006B5E).
TEAL = "#006B5E"
TEAL_BRIGHT = "#008A78"
TEAL_DARK = "#00201B"
TEAL_DEEP = "#002621"
MINT = "#9FF2E2"
MINT_SOFT = "#C7FFF5"
YELLOW = "#FFD45C"
SURFACE = "#F4FBF8"
ON_SURFACE = "#00201B"
ON_SURFACE_VARIANT = "#3F4946"
WHITE = "#FFFFFF"

FONT_DIR = Path("C:/Windows/Fonts")
FONT_BLACK = FONT_DIR / "seguibl.ttf"
FONT_BOLD = FONT_DIR / "seguisb.ttf"
FONT_SEMIBOLD = FONT_DIR / "seguisb.ttf"
FONT_REGULAR = FONT_DIR / "segoeui.ttf"


def hex_rgb(value: str) -> tuple[int, int, int]:
    value = value.lstrip("#")
    return tuple(int(value[i : i + 2], 16) for i in (0, 2, 4))


def rgba(value: str, alpha: int = 255) -> tuple[int, int, int, int]:
    r, g, b = hex_rgb(value)
    return r, g, b, alpha


def lerp(a: float, b: float, t: float) -> float:
    return a + (b - a) * t


def lerp_color(c0, c1, t):
    return tuple(round(lerp(c0[i], c1[i], t)) for i in range(3))


def gradient_image(size: tuple[int, int], stops: list[tuple[float, str]], direction=(0.64, 0.36)) -> Image.Image:
    """Small multi-stop diagonal gradient scaled up smoothly (keeps generation fast)."""
    w, h = size
    small = 192
    c0, c1 = max(0.0, stops[0][0]), stops[-1][0]
    colors = [(p, hex_rgb(c)) for p, c in stops]
    pixels = []
    dx, dy = direction
    norm = dx + dy
    for y in range(small):
        for x in range(small):
            # direction vector points where t grows; origin is the opposite corner
            t = ((x / (small - 1)) * dx + (y / (small - 1)) * dy) / norm
            t = min(1.0, max(0.0, t))
            for i in range(len(colors) - 1):
                p0, col0 = colors[i]
                p1, col1 = colors[i + 1]
                if p0 <= t <= p1:
                    local = (t - p0) / max(1e-6, p1 - p0)
                    pixels.append(lerp_color(col0, col1, local))
                    break
    g = Image.new("RGB", (small, small))
    g.putdata(pixels)
    return g.resize((w, h), Image.Resampling.BICUBIC).convert("RGBA")


def cookie_points(cx, cy, r_outer, r_inner, lobes=9, phase=math.pi / 2, steps=270):
    pts = []
    for i in range(steps):
        t = math.tau * i / steps
        r = r_inner + (r_outer - r_inner) * (0.5 + 0.5 * math.cos(lobes * (t - phase)))
        pts.append((cx + r * math.cos(t), cy + r * math.sin(t)))
    return pts


# Bold four-point navigation dart in Material's 24x24 icon grid, with rounded corners.
NAV_BASE = [(12.0, 2.0), (4.1, 20.4), (12.0, 17.1), (19.9, 20.4)]
NAV_CUTS = [1.45, 1.7, 1.0, 1.7]


def rounded_polygon_points(pts, cuts, steps=10):
    """Cut each corner of a polygon at `cuts[i]` along both edges and round it with a quadratic."""
    out = []
    n = len(pts)
    for i, cur in enumerate(pts):
        prev = pts[(i - 1) % n]
        nxt = pts[(i + 1) % n]
        cut = cuts[i] if isinstance(cuts, (list, tuple)) else cuts
        v1 = (prev[0] - cur[0], prev[1] - cur[1])
        v2 = (nxt[0] - cur[0], nxt[1] - cur[1])
        l1 = math.hypot(*v1)
        l2 = math.hypot(*v2)
        p1 = (cur[0] + v1[0] / l1 * cut, cur[1] + v1[1] / l1 * cut)
        p2 = (cur[0] + v2[0] / l2 * cut, cur[1] + v2[1] / l2 * cut)
        for j in range(steps + 1):
            t = j / steps
            mt = 1 - t
            out.append(
                (
                    mt * mt * p1[0] + 2 * mt * t * cur[0] + t * t * p2[0],
                    mt * mt * p1[1] + 2 * mt * t * cur[1] + t * t * p2[1],
                )
            )
    return out


def nav_points(cx, cy, scale, rotation_deg=38.0):
    rad = math.radians(rotation_deg)
    cos_a, sin_a = math.cos(rad), math.sin(rad)
    out = []
    for u, v in rounded_polygon_points(NAV_BASE, NAV_CUTS, steps=8):
        x = (u - 12.0) * scale
        y = (v - 11.5) * scale
        xr = x * cos_a - y * sin_a
        yr = x * sin_a + y * cos_a
        out.append((cx + xr, cy + yr))
    return out


def sparkle_points(cx, cy, radius, steps=14):
    """Four-point astroid-like sparkle from four quadratic curves through the centre."""
    tips = [(cx, cy - radius), (cx + radius, cy), (cx, cy + radius), (cx - radius, cy)]
    pts = []
    for i in range(4):
        p0 = tips[i]
        p2 = tips[(i + 1) % 4]
        p1 = (cx, cy)
        for j in range(steps):
            t = j / steps
            x = (1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * p1[0] + t**2 * p2[0]
            y = (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * p1[1] + t**2 * p2[1]
            pts.append((x, y))
    return pts


def cubic(p0, p1, p2, p3, steps=28):
    pts = []
    for i in range(steps + 1):
        t = i / steps
        mt = 1 - t
        x = mt**3 * p0[0] + 3 * mt**2 * t * p1[0] + 3 * mt * t**2 * p2[0] + t**3 * p3[0]
        y = mt**3 * p0[1] + 3 * mt**2 * t * p1[1] + 3 * mt * t**2 * p2[1] + t**3 * p3[1]
        pts.append((x, y))
    return pts


def scaled(pts, s):
    return [(x * s, y * s) for x, y in pts]


def draw_polygon_round(draw: ImageDraw.ImageDraw, pts, fill, radius, s=1.0):
    scaled_pts = scaled(pts, s)
    draw.polygon(scaled_pts, fill=fill)
    if radius > 0:
        for x, y in scaled_pts:
            draw.ellipse([x - radius * s, y - radius * s, x + radius * s, y + radius * s], fill=fill)


def draw_round_line(draw: ImageDraw.ImageDraw, pts, fill, width, s=1.0):
    """Polyline with rounded joins/caps, on the supersampled canvas."""
    sp = scaled(pts, s)
    w = max(1, round(width * s))
    draw.line(sp, fill=fill, width=w, joint="curve")
    r = w / 2
    for x, y in (sp[0], sp[-1]):
        draw.ellipse([x - r, y - r, x + r, y + r], fill=fill)


def draw_brand_mark(
    img: Image.Image,
    cx: float,
    cy: float,
    r: float,
    s: float = 1.0,
    shadow: bool = True,
    sparkle: bool = True,
):
    """Cookie9Sided mint badge with the dark navigation arrow, as in the app's BrandMark."""
    draw = ImageDraw.Draw(img, "RGBA")
    r_outer, r_inner = r, r * 0.925
    if shadow:
        off_x, off_y = r * 0.095, r * 0.105
        sh_pts = cookie_points((cx + off_x) * s, (cy + off_y) * s, (r_outer - 0.3) * s, (r_inner - 0.3) * s)
        draw.polygon(sh_pts, fill=rgba(TEAL_DEEP, 90))
    draw.polygon(cookie_points(cx * s, cy * s, r_outer * s, r_inner * s), fill=rgba(MINT))
    arrow_scale = r * 1.72 / 29.0
    pts = nav_points(cx, cy, arrow_scale, 38.0)
    draw.polygon(scaled(pts, s), fill=rgba(TEAL_DARK))
    if sparkle:
        sx = cx + r * 0.71
        sy = cy - r * 0.69
        sp_r = r * 0.148
        draw.polygon(scaled(sparkle_points(sx, sy, sp_r, steps=10), s), fill=rgba(YELLOW))


# ---------------------------------------------------------------------------
# Android vector drawables
# ---------------------------------------------------------------------------


def path_from_polygon(pts) -> str:
    head = f"M{pts[0][0]:.2f},{pts[0][1]:.2f}"
    rest = " ".join(f"L{x:.2f},{y:.2f}" for x, y in pts[1:])
    return f"{head} {rest} Z"


def path_from_sparkle(cx, cy, radius) -> str:
    return (
        f"M{cx:.2f},{cy - radius:.2f} "
        f"Q{cx:.2f},{cy:.2f} {cx + radius:.2f},{cy:.2f} "
        f"Q{cx:.2f},{cy:.2f} {cx:.2f},{cy + radius:.2f} "
        f"Q{cx:.2f},{cy:.2f} {cx - radius:.2f},{cy:.2f} "
        f"Q{cx:.2f},{cy:.2f} {cx:.2f},{cy - radius:.2f} Z"
    )


def write_icon_vectors():
    # Artwork geometry in the 108x108 adaptive viewport.
    cookie = path_from_polygon(cookie_points(54.0, 54.0, 29.2, 27.0, steps=144))
    cookie_shadow = path_from_polygon(cookie_points(56.4, 56.6, 29.2, 27.0, steps=144))
    arrow_pts = nav_points(54.0, 54.0, 1.72, 38.0)
    arrow_path = path_from_polygon(arrow_pts)
    sparkle = path_from_sparkle(54.0 + 29.2 * 0.71, 54.0 - 29.2 * 0.69, 29.2 * 0.148)

    background = f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Deep teal M3 hero background with an expressive diagonal gradient. -->
    <path android:pathData="M0,0 H108 V108 H0 Z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="8"
                android:startY="6"
                android:endX="102"
                android:endY="104">
                <item android:offset="0.0" android:color="#FF008A78" />
                <item android:offset="0.52" android:color="#FF006B5E" />
                <item android:offset="1.0" android:color="#FF003B33" />
            </gradient>
        </aapt:attr>
    </path>
    <!-- Soft tonal blobs for depth under the launcher mask. -->
    <path
        android:fillColor="#3AB8A6"
        android:fillAlpha="0.34"
        android:pathData="M96,2 m-34,0 a34,34 0 1,0 68,0 a34,34 0 1,0 -68,0" />
    <path
        android:fillColor="#002B25"
        android:fillAlpha="0.40"
        android:pathData="M4,108 m-42,0 a42,42 0 1,0 84,0 a42,42 0 1,0 -84,0" />
    <!-- Route squiggle: a quiet nod to navigation. -->
    <path
        android:pathData="M-2,86 C14,64 30,98 48,84 S80,64 96,84 S114,66 118,60"
        android:strokeColor="#9FF2E2"
        android:strokeAlpha="0.22"
        android:strokeWidth="5.5"
        android:strokeLineCap="round"
        android:strokeLineJoin="round" />
</vector>
'''

    foreground = f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Offset soft shadow: keeps the cookie badge tactile on any launcher. -->
    <path
        android:fillColor="#002621"
        android:fillAlpha="0.34"
        android:pathData="{cookie_shadow}" />
    <!-- M3 Expressive Cookie9Sided badge (matches the in-app BrandMark). -->
    <path
        android:fillColor="#9FF2E2"
        android:pathData="{cookie}" />
    <!-- Material navigation arrow, rotated 38 degrees towards north-east. -->
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:rotation="38">
        <path
            android:fillColor="#00201B"
            android:pathData="{arrow_path}" />
    </group>
    <!-- Warm tertiary sparkle for the expressive colour accent. -->
    <path
        android:fillColor="#FFD45C"
        android:pathData="{sparkle}" />
</vector>
'''

    # Monochrome layer uses alpha only: cookie with the arrow cut out via evenOdd.
    mono_cookie = path_from_polygon(cookie_points(54.0, 54.0, 29.2, 27.0, steps=144))
    mono_arrow = path_from_polygon(arrow_pts)
    monochrome = f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <!-- Themed icon: cookie silhouette with the navigation arrow cut out. -->
    <path
        android:fillColor="#FFFFFFFF"
        android:fillType="evenOdd"
        android:pathData="{mono_cookie} {mono_arrow}" />
    <path
        android:fillColor="#FFFFFFFF"
        android:pathData="{sparkle}" />
</vector>
'''

    legacy = f'''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:aapt="http://schemas.android.com/aapt"
    android:width="48dp"
    android:height="48dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path android:pathData="M0,0 H108 V108 H0 Z">
        <aapt:attr name="android:fillColor">
            <gradient
                android:type="linear"
                android:startX="8"
                android:startY="6"
                android:endX="102"
                android:endY="104">
                <item android:offset="0.0" android:color="#FF008A78" />
                <item android:offset="0.52" android:color="#FF006B5E" />
                <item android:offset="1.0" android:color="#FF003B33" />
            </gradient>
        </aapt:attr>
    </path>
    <path
        android:fillColor="#3AB8A6"
        android:fillAlpha="0.34"
        android:pathData="M96,2 m-34,0 a34,34 0 1,0 68,0 a34,34 0 1,0 -68,0" />
    <path
        android:fillColor="#002B25"
        android:fillAlpha="0.40"
        android:pathData="M4,108 m-42,0 a42,42 0 1,0 84,0 a42,42 0 1,0 -84,0" />
    <path
        android:pathData="M-2,86 C14,64 30,98 48,84 S80,64 96,84 S114,66 118,60"
        android:strokeColor="#9FF2E2"
        android:strokeAlpha="0.22"
        android:strokeWidth="5.5"
        android:strokeLineCap="round"
        android:strokeLineJoin="round" />
    <path
        android:fillColor="#002621"
        android:fillAlpha="0.34"
        android:pathData="{cookie_shadow}" />
    <path
        android:fillColor="#9FF2E2"
        android:pathData="{cookie}" />
    <group
        android:pivotX="54"
        android:pivotY="54"
        android:rotation="38">
        <path
            android:fillColor="#00201B"
            android:pathData="{arrow_path}" />
    </group>
    <path
        android:fillColor="#FFD45C"
        android:pathData="{sparkle}" />
</vector>
'''

    adaptive = '''<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
'''

    (RES / "drawable" / "ic_launcher_background.xml").write_text(background, encoding="utf-8", newline="\n")
    (RES / "drawable" / "ic_launcher_foreground.xml").write_text(foreground, encoding="utf-8", newline="\n")
    (RES / "drawable" / "ic_launcher_monochrome.xml").write_text(monochrome, encoding="utf-8", newline="\n")
    (RES / "drawable" / "ic_launcher_legacy.xml").write_text(legacy, encoding="utf-8", newline="\n")
    (RES / "mipmap-anydpi-v26" / "ic_launcher.xml").write_text(adaptive, encoding="utf-8", newline="\n")
    (RES / "mipmap-anydpi-v26" / "ic_launcher_round.xml").write_text(adaptive, encoding="utf-8", newline="\n")


# ---------------------------------------------------------------------------
# Store icon (512x512) and 16:9 cover (1920x1080)
# ---------------------------------------------------------------------------


def draw_icon_background(canvas: Image.Image, s: float):
    w, h = canvas.size
    draw = ImageDraw.Draw(canvas, "RGBA")
    grad = gradient_image((w, h), [(0.0, TEAL_BRIGHT), (0.52, TEAL), (1.0, "#003B33")], direction=(0.64, 0.36))
    canvas.alpha_composite(grad)
    # tonal blobs (scaled in 108-space like the vector background)
    def blob(cx, cy, r, color, alpha):
        draw.ellipse(
            [(cx - r) * s, (cy - r) * s, (cx + r) * s, (cy + r) * s],
            fill=rgba(color, alpha),
        )

    blob(96, 2, 34, "#3AB8A6", 90)
    blob(4, 108, 42, "#002B25", 100)
    route = cubic((-2, 86), (14, 64), (30, 98), (48, 84), 28) + cubic((48, 84), (64, 72), (80, 64), (96, 84), 28)[1:]
    route += cubic((96, 84), (102, 90), (110, 72), (118, 60), 16)[1:]
    draw_round_line(draw, route, rgba(MINT, 56), 5.5, s=s)


def render_store_icon():
    size = 1024
    s = size / 108.0
    canvas = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    draw_icon_background(canvas, s)
    draw_brand_mark(canvas, 54.0, 54.0, 29.2, s=s, shadow=True, sparkle=True)
    out = canvas.resize((512, 512), Image.Resampling.LANCZOS).convert("RGBA")
    out.save(STORE / "mapsd3-icon-512.png", optimize=True)
    return out


def font(path: Path, size: float, s: float = 1.0) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(path), round(size * s))


def fit_font(path: Path, text: str, max_width: float, start: float, s: float = 1.0):
    size = start
    while size > 12:
        f = font(path, size, s)
        if f.getlength(text) * s <= max_width * s:
            return f, size
        size -= 1
    return font(path, size, s), size


def draw_shadow_rr(canvas: Image.Image, box, radius, s, blur=20, offset=(0, 14), color=(0, 24, 20, 110)):
    layer = Image.new("RGBA", canvas.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, y0, x1, y1 = [v * s for v in box]
    ox, oy = offset[0] * s, offset[1] * s
    d.rounded_rectangle([x0 + ox, y0 + oy, x1 + ox, y1 + oy], radius=radius * s, fill=color)
    layer = layer.filter(ImageFilter.GaussianBlur(blur * s))
    canvas.alpha_composite(layer)


def draw_pin(draw, cx, cy, size, fill, hole_fill, s=1.0, outline=None):
    """Rounded map pin: circle head with a pointed bottom."""
    r = size * 0.42
    head_cy = cy - size * 0.14
    tip_y = cy + size * 0.52
    # build teardrop polygon from circle arc + tangent-ish lines
    pts = []
    for deg in range(-210, 31, 6):
        a = math.radians(deg)
        pts.append((cx + r * math.cos(a), head_cy + r * math.sin(a)))
    pts.append((cx, tip_y))
    pts_scaled = [(x * s, y * s) for x, y in pts]
    if outline:
        draw.polygon(pts_scaled, fill=outline)
    draw.polygon(pts_scaled, fill=fill)
    r2 = size * 0.17
    draw.ellipse(
        [(cx - r2) * s, (head_cy - r2) * s, (cx + r2) * s, (head_cy + r2) * s],
        fill=hole_fill,
    )


def make_phone_layer(S: float):
    W, H = 450, 830
    layer = Image.new("RGBA", (round(W * S), round(H * S)), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer, "RGBA")

    # Body + bezel
    d.rounded_rectangle([0, 0, W * S, H * S], radius=64 * S, fill=rgba("#072E27"))
    d.rounded_rectangle([2 * S, 2 * S, (W - 2) * S, (H - 2) * S], radius=62 * S, outline=rgba("#1E5B50"), width=round(2 * S))

    # Screen layer (clipped with rounded mask)
    screen = Image.new("RGBA", layer.size, (0, 0, 0, 0))
    sd = ImageDraw.Draw(screen, "RGBA")
    sd.rectangle([0, 0, W * S, H * S], fill=rgba("#CCE8DF"))

    # Parks / land blobs
    for box, col in [
        ((238, 398, 452, 580), "#B5E2D1"),
        ((-30, 664, 178, 862), "#B5E2D1"),
        ((18, 78, 178, 218), "#C0E8D9"),
        ((300, 560, 480, 700), "#BFE7D7"),
    ]:
        sd.ellipse([v * S for v in box], fill=rgba(col))

    # River
    river = (
        cubic((-20, 330), (92, 290), (156, 392), (258, 348), 32)
        + cubic((258, 348), (336, 314), (382, 392), (470, 356), 28)[1:]
    )
    draw_round_line(sd, river, rgba("#A6D8F3"), 26, s=S)
    draw_round_line(sd, river, rgba("#C4E8FA"), 9, s=S)

    # Secondary street network
    streets = [
        cubic((-20, 246), (96, 220), (188, 272), (310, 232), 30)
        + cubic((310, 232), (370, 212), (420, 220), (470, 204), 16)[1:],
        cubic((36, 850), (74, 650), (92, 410), (164, -20), 36),
        cubic((176, 850), (210, 650), (246, 340), (292, -20), 36),
        cubic((352, 850), (322, 660), (356, 350), (430, 70), 36),
        cubic((-20, 532), (120, 506), (270, 548), (470, 486), 30),
        cubic((-20, 126), (110, 154), (280, 118), (470, 138), 30),
        cubic((60, 674), (152, 640), (254, 620), (420, 640), 26),
        cubic((138, 308), (190, 366), (194, 456), (246, 516), 26),
        cubic((330, 286), (310, 360), (360, 410), (450, 440), 26),
    ]
    for pts in streets:
        draw_round_line(sd, pts, rgba("#F8FCFA"), 8, s=S)
    major = cubic((-20, 426), (120, 388), (300, 448), (470, 390), 30)
    draw_round_line(sd, major, rgba("#FFE9B0"), 11, s=S)
    draw_round_line(sd, major, rgba("#FFF4D6"), 4.5, s=S)

    # Some building blocks for map texture
    for x0, y0, x1, y1, col in [
        (190, 300, 214, 322, "#D8EFE7"),
        (224, 300, 246, 322, "#D8EFE7"),
        (190, 330, 214, 352, "#D8EFE7"),
        (310, 470, 338, 494, "#D8EFE7"),
        (348, 470, 376, 494, "#D8EFE7"),
        (310, 502, 338, 526, "#D8EFE7"),
        (58, 302, 86, 326, "#D8EFE7"),
        (88, 302, 110, 326, "#D8EFE7"),
        (58, 334, 86, 356, "#D8EFE7"),
    ]:
        sd.rounded_rectangle([v * S for v in (x0, y0, x1, y1)], radius=4 * S, fill=rgba(col))

    # Route: casing + teal line
    route = (
        cubic((96, 588), (118, 522), (152, 488), (200, 470), 30)
        + cubic((200, 470), (262, 448), (260, 388), (292, 332), 30)[1:]
        + cubic((292, 332), (318, 278), (360, 262), (350, 204), 30)[1:]
    )
    draw_round_line(sd, route, rgba("#FFFFFF"), 25, s=S)
    draw_round_line(sd, route, rgba(TEAL), 14.5, s=S)
    # subtle route highlight dots
    for frac in (0.28, 0.55, 0.8):
        idx = min(len(route) - 2, int(frac * (len(route) - 1)))
        x, y = route[idx]
        r = 4.2
        sd.ellipse([(x - r) * S, (y - r) * S, (x + r) * S, (y + r) * S], fill=rgba("#FFFFFF"))

    # City labels (white pills)
    def city_label(x, y, w, h, text, fsize=16, weight=FONT_SEMIBOLD):
        sd.rounded_rectangle([x * S, y * S, (x + w) * S, (y + h) * S], radius=(h / 2) * S, fill=rgba("#F7FCFA", 240))
        sd.text(((x + w / 2) * S, (y + h / 2 - 0.5) * S), text, font=font(weight, fsize, S), fill=rgba("#163A33"), anchor="mm")

    city_label(112, 602, 98, 30, "Москва", 16)
    city_label(152, 406, 64, 27, "Тверь", 14)
    city_label(196, 142, 178, 30, "Санкт-Петербург", 15)

    # Start marker A
    sx, sy = 96, 588
    sd.ellipse([(sx - 20) * S, (sy - 20) * S, (sx + 20) * S, (sy + 20) * S], fill=rgba("#FFFFFF"))
    sd.ellipse([(sx - 15) * S, (sy - 15) * S, (sx + 15) * S, (sy + 15) * S], fill=rgba(TEAL))
    sd.text((sx * S, (sy - 0.5) * S), "А", font=font(FONT_BOLD, 17, S), fill=rgba("#FFFFFF"), anchor="mm")

    # End map pin B
    ex, ey = 350, 206
    sd.ellipse([(ex - 27) * S, (ey - 18) * S, (ex + 27) * S, (ey + 36) * S], fill=rgba("#002621", 40))
    draw_pin(sd, ex, ey, 54, rgba(YELLOW), rgba(TEAL_DARK), s=S)
    sd.text((ex * S, (ey - 8) * S), "Б", font=font(FONT_BOLD, 16, S), fill=rgba(TEAL_DARK), anchor="mm")

    # Status bar
    sd.text((30 * S, 26 * S), "9:41", font=font(FONT_BOLD, 16, S), fill=rgba("#123A33"), anchor="lm")
    # signal bars
    for i in range(4):
        bar_h = (5 + i * 3) * S
        bx = (372 + i * 6) * S
        by = 32 * S
        sd.rounded_rectangle([bx, by - bar_h, bx + 4 * S, by], radius=2 * S, fill=rgba("#123A33"))
    # battery
    sd.rounded_rectangle([404 * S, 19 * S, 424 * S, 33 * S], radius=4 * S, outline=rgba("#123A33"), width=round(2 * S))
    sd.rounded_rectangle([407 * S, 22 * S, 419 * S, 30 * S], radius=2 * S, fill=rgba("#123A33"))
    sd.rounded_rectangle([425 * S, 23 * S, 427 * S, 29 * S], radius=1.5 * S, fill=rgba("#123A33"))

    # Search bar
    # shadow for search bar
    draw_shadow_rr(screen, (20, 48, 430, 122), 37, S, blur=14, offset=(0, 8), color=(0, 30, 25, 80))
    sd.rounded_rectangle([20 * S, 48 * S, 430 * S, 122 * S], radius=37 * S, fill=rgba("#FFFFFF", 252))
    # magnifier
    sd.ellipse([41 * S, 72 * S, 57 * S, 88 * S], outline=rgba(TEAL), width=round(3 * S))
    sd.line([(55 * S, 86 * S), (64 * S, 95 * S)], fill=rgba(TEAL), width=round(3.2 * S))
    sd.text((76 * S, 85 * S), "Город, адрес или место", font=font(FONT_REGULAR, 22, S), fill=rgba("#56635F"), anchor="lm")
    # filter button in search bar
    sd.ellipse([378 * S, 61 * S, 426 * S, 109 * S], fill=rgba(MINT))
    for y, x0, x1 in [(76, 392, 412), (85, 396, 416), (94, 390, 410)]:
        sd.line([(x0 * S, y * S), (x1 * S, y * S)], fill=rgba(TEAL_DARK), width=round(3 * S))
        kx = 400 if y != 85 else 407
        sd.ellipse([(kx - 3.5) * S, (y - 3.5) * S, (kx + 3.5) * S, (y + 3.5) * S], fill=rgba(TEAL_DARK))

    # Map controls
    controls = [(392, 438, "+"), (392, 500, "−"), (392, 562, "loc")]
    for cx, cy, kind in controls:
        draw_shadow_rr(screen, (cx - 24, cy - 24, cx + 24, cy + 24), 24, S, blur=10, offset=(0, 5), color=(0, 30, 25, 70))
        sd.ellipse([(cx - 24) * S, (cy - 24) * S, (cx + 24) * S, (cy + 24) * S], fill=rgba("#FFFFFF", 248))
        if kind == "+":
            sd.line([(cx - 9) * S, cy * S, (cx + 9) * S, cy * S], fill=rgba("#163A33"), width=round(3.2 * S))
            sd.line([cx * S, (cy - 9) * S, cx * S, (cy + 9) * S], fill=rgba("#163A33"), width=round(3.2 * S))
        elif kind == "−":
            sd.line([(cx - 9) * S, cy * S, (cx + 9) * S, cy * S], fill=rgba("#163A33"), width=round(3.2 * S))
        else:
            sd.ellipse([(cx - 8) * S, (cy - 8) * S, (cx + 8) * S, (cy + 8) * S], outline=rgba("#163A33"), width=round(2.8 * S))
            sd.ellipse([(cx - 3) * S, (cy - 3) * S, (cx + 3) * S, (cy + 3) * S], fill=rgba("#163A33"))
            for dx, dy in [(0, -1), (0, 1), (-1, 0), (1, 0)]:
                sd.line([(cx + dx * 9) * S, (cy + dy * 9) * S, (cx + dx * 13) * S, (cy + dy * 13) * S], fill=rgba("#163A33"), width=round(2.8 * S))

    # Bottom route card
    draw_shadow_rr(screen, (16, 626, 434, 804), 34, S, blur=18, offset=(0, 10), color=(0, 30, 25, 95))
    sd.rounded_rectangle([16 * S, 626 * S, 434 * S, 804 * S], radius=34 * S, fill=rgba("#FFFFFF", 252))
    # recommendation chip
    sd.rounded_rectangle([34 * S, 644 * S, 182 * S, 676 * S], radius=16 * S, fill=rgba(MINT))
    sd.text((108 * S, 660 * S), "Рекомендуем", font=font(FONT_BOLD, 16, S), fill=rgba(TEAL_DARK), anchor="mm")
    # big time
    sd.text((34 * S, 728 * S), "9 ч 26 мин", font=font(FONT_BLACK, 35, S), fill=rgba(TEAL_DARK), anchor="lm")
    # distance
    sd.text((416 * S, 731 * S), "736 км", font=font(FONT_BOLD, 21, S), fill=rgba(TEAL), anchor="rm")
    # subtitle
    sd.text((34 * S, 766 * S), "Москва → Санкт-Петербург", font=font(FONT_REGULAR, 18, S), fill=rgba(ON_SURFACE_VARIANT), anchor="lm")
    # FAB with nav arrow
    fx, fy = 394, 764
    sd.ellipse([(fx - 26) * S, (fy - 26) * S, (fx + 26) * S, (fy + 26) * S], fill=rgba(TEAL))
    arrow = nav_points(fx, fy, 1.25, 38.0)
    sd.polygon(scaled(arrow, S), fill=rgba("#FFFFFF"))

    # Clip the screen content to the rounded display and paste onto body.
    mask = Image.new("L", layer.size, 0)
    ImageDraw.Draw(mask).rounded_rectangle([14 * S, 14 * S, (W - 14) * S, (H - 14) * S], radius=50 * S, fill=255)
    layer.paste(screen, (0, 0), mask)

    # thin glass highlight around the screen
    d.rounded_rectangle([14 * S, 14 * S, (W - 14) * S, (H - 14) * S], radius=50 * S, outline=rgba("#123F37", 200), width=round(1.5 * S))
    return layer


def make_floating_search_card(S: float):
    W, H = 320, 112
    layer = Image.new("RGBA", (round(W * S), round(H * S)), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer, "RGBA")
    draw_shadow_rr(layer, (5, 5, W - 5, H - 5), 30, S, blur=18, offset=(0, 12), color=(0, 20, 17, 120))
    d.rounded_rectangle([5 * S, 5 * S, (W - 5) * S, (H - 5) * S], radius=30 * S, fill=rgba("#FFFFFF", 252))
    # icon tile
    d.ellipse([24 * S, 24 * S, 88 * S, 88 * S], fill=rgba(MINT))
    # small pin
    draw_pin(d, 56, 56, 38, rgba(TEAL), rgba(MINT), s=S)
    d.text((106 * S, 42 * S), "Казань, Кремль", font=font(FONT_BOLD, 25, S), fill=rgba(TEAL_DARK), anchor="lm")
    d.text((106 * S, 72 * S), "Поиск по всей России", font=font(FONT_REGULAR, 17, S), fill=rgba(ON_SURFACE_VARIANT), anchor="lm")
    return layer


def draw_cover():
    W, H = 1920, 1080
    S = 2
    canvas = gradient_image((W * S, H * S), [(0.0, "#008B79"), (0.46, "#006B5E"), (0.8, "#00443B"), (1.0, "#002B25")], direction=(0.62, 0.38))
    d = ImageDraw.Draw(canvas, "RGBA")

    def ell(cx, cy, r, color, alpha=255, rx=None, ry=None):
        rx = r if rx is None else rx
        ry = r if ry is None else ry
        d.ellipse([(cx - rx) * S, (cy - ry) * S, (cx + rx) * S, (cy + ry) * S], fill=rgba(color, alpha))

    # Expressive background geometry.
    ell(1648, 250, 238, YELLOW)
    ell(1838, 1010, 300, MINT, 28)
    ell(28, 1070, 340, "#00201B", 80)

    # Quiet dotted route line across the lower background.
    dotted = cubic((40, 986), (360, 900), (680, 1006), (1110, 936), 46)
    for i, (x, y) in enumerate(dotted):
        if i % 2 == 0:
            rr = 5 if i % 4 == 0 else 3
            d.ellipse([(x - rr) * S, (y - rr) * S, (x + rr) * S, (y + rr) * S], fill=rgba(MINT, 95))

    # Decorative sparkles / dots.
    d.polygon(scaled(sparkle_points(1046, 130, 24, steps=12), S), fill=rgba(YELLOW, 240))
    d.polygon(scaled(sparkle_points(1002, 966, 15, steps=10), S), fill=rgba(MINT, 220))
    ell(1116, 216, 7, MINT, 200)
    ell(92, 560, 6, YELLOW, 220)
    ell(990, 472, 5, MINT, 200)

    # Phone mockup on the right.
    phone = make_phone_layer(S)
    # rotation: -5 degrees (clockwise) tilts the top gently toward the right
    rotated_phone = phone.rotate(-5.0, resample=Image.Resampling.BICUBIC, expand=True)
    # phone shadow: build from rotated alpha
    shadow = Image.new("RGBA", rotated_phone.size, (0, 0, 0, 0))
    alpha = rotated_phone.getchannel("A").point(lambda a: int(a * 0.42))
    shadow.paste((0, 18, 15), (0, 0), alpha)
    shadow = shadow.filter(ImageFilter.GaussianBlur(30 * S))
    pcx, pcy = 1492, 548
    px = round(pcx * S - rotated_phone.width / 2)
    py = round(pcy * S - rotated_phone.height / 2)
    canvas.alpha_composite(shadow, (px + 8 * S, py + 28 * S))
    canvas.alpha_composite(rotated_phone, (px, py))

    # Floating search card overlapping the phone's left edge.
    card = make_floating_search_card(S).rotate(6.0, resample=Image.Resampling.BICUBIC, expand=True)
    card_shadow = Image.new("RGBA", card.size, (0, 0, 0, 0))
    card_alpha = card.getchannel("A").point(lambda a: int(a * 0.35))
    card_shadow.paste((0, 16, 13), (0, 0), card_alpha)
    card_shadow = card_shadow.filter(ImageFilter.GaussianBlur(18 * S))
    ccx, ccy = 1095, 816
    cx0 = round(ccx * S - card.width / 2)
    cy0 = round(ccy * S - card.height / 2)
    canvas.alpha_composite(card_shadow, (cx0 + 2 * S, cy0 + 14 * S))
    canvas.alpha_composite(card, (cx0, cy0))

    # Small "online" badge near the top-right.
    badge = Image.new("RGBA", (292 * S, 74 * S), (0, 0, 0, 0))
    bd = ImageDraw.Draw(badge, "RGBA")
    draw_shadow_rr(badge, (4, 4, 288, 70), 33, S, blur=12, offset=(0, 8), color=(0, 20, 17, 110))
    bd.rounded_rectangle([4 * S, 4 * S, 288 * S, 70 * S], radius=33 * S, fill=rgba("#003B33", 238))
    bd.ellipse([24 * S, 25 * S, 52 * S, 53 * S], fill=rgba(MINT))
    # tiny signal/online arrow inside
    bd.ellipse([34 * S, 35 * S, 42 * S, 43 * S], fill=rgba(TEAL))
    bd.text((66 * S, 37 * S), "Онлайн-карты", font=font(FONT_SEMIBOLD, 23, S), fill=rgba("#F4FBF8"), anchor="lm")
    badge = badge.rotate(-4.0, resample=Image.Resampling.BICUBIC, expand=True)
    bx, by = 1734, 108
    canvas.alpha_composite(badge, (round(bx * S - badge.width / 2), round(by * S - badge.height / 2)))

    # Left brand row.
    draw_brand_mark(canvas, 154, 132, 43, s=S, shadow=True, sparkle=True)
    d.text((216 * S, 132 * S), "mapsd3", font=font(FONT_BOLD, 44, S), fill=rgba("#F4FBF8"), anchor="lm")
    maps_w = d.textlength("mapsd3", font=font(FONT_BOLD, 44, S)) / S
    dot_x = 216 + maps_w + 26
    d.ellipse([(dot_x - 5) * S, 127 * S, (dot_x + 5) * S, 137 * S], fill=rgba(MINT))
    d.text(((dot_x + 22) * S, 133 * S), "онлайн-карты Яндекса", font=font(FONT_REGULAR, 27, S), fill=rgba(MINT), anchor="lm")

    # Headline.
    left = 112
    f1 = font(FONT_BOLD, 82, S)
    d.text((left * S, 246 * S), "Карты и маршруты", font=f1, fill=rgba("#F4FBF8"))
    # Fit second line to the left column.
    line2_a, line2_b = "по всей ", "России"
    size2 = 124
    f2 = font(FONT_BLACK, size2, S)
    while f2.getlength(line2_a + line2_b) > 900 * S and size2 > 80:
        size2 -= 2
        f2 = font(FONT_BLACK, size2, S)
    y2 = 350
    d.text((left * S, y2 * S), line2_a, font=f2, fill=rgba("#F4FBF8"))
    wa = f2.getlength(line2_a)
    d.text((left * S + wa, y2 * S), line2_b, font=f2, fill=rgba(YELLOW))

    # Subtitle.
    d.text((left * S, 538 * S), "Онлайн-карты Яндекса, поиск мест и маршруты", font=font(FONT_SEMIBOLD, 31, S), fill=rgba("#EEFBF7"))
    d.text((left * S, 586 * S), "Авто, транспорт, пешком — и офлайн-режим без сети", font=font(FONT_REGULAR, 27, S), fill=rgba("#B9EDE3"))

    # Feature chips.
    chip_y = 672
    chip_h = 60
    x = left

    def draw_chip(text, fill=None, outline=None, text_color=TEAL_DARK, icon=None, pad=28, gap_icon=12):
        nonlocal x
        f = font(FONT_BOLD, 23, S)
        tw = f.getlength(text) / S
        icon_w = 26 if icon else 0
        total = pad * 2 + icon_w + (gap_icon if icon else 0) + tw
        box = [x * S, chip_y * S, (x + total) * S, (chip_y + chip_h) * S]
        if fill:
            d.rounded_rectangle(box, radius=30 * S, fill=rgba(fill))
        if outline:
            d.rounded_rectangle(box, radius=30 * S, outline=rgba(outline), width=round(2.5 * S))
        tx = x + pad
        if icon == "search":
            icx, icy = x + pad + 11, chip_y + chip_h / 2
            d.ellipse([(icx - 8) * S, (icy - 8) * S, (icx + 8) * S, (icy + 8) * S], outline=rgba(text_color), width=round(3 * S))
            d.line([(icx + 6) * S, (icy + 6) * S, (icx + 12) * S, (icy + 12) * S], fill=rgba(text_color), width=round(3.4 * S))
            tx += icon_w + gap_icon
        elif icon == "route":
            icx, icy = x + pad + 11, chip_y + chip_h / 2
            d.ellipse([(icx - 8) * S, (icy + 3) * S, (icx + 1) * S, (icy + 12) * S], outline=rgba(text_color), width=round(3 * S))
            d.ellipse([(icx + 3) * S, (icy - 12) * S, (icx + 12) * S, (icy - 3) * S], outline=rgba(text_color), width=round(3 * S))
            d.line([(icx - 2) * S, (icy + 8) * S, (icx + 10) * S, (icy - 5) * S], fill=rgba(text_color), width=round(3 * S))
            tx += icon_w + gap_icon
        elif icon == "offline":
            icx, icy = x + pad + 12, chip_y + chip_h / 2
            # cloud-ish offline mark: circle + slash
            d.ellipse([(icx - 10) * S, (icy - 10) * S, (icx + 10) * S, (icy + 10) * S], outline=rgba(text_color), width=round(2.8 * S))
            d.line([(icx - 7) * S, (icy + 7) * S, (icx + 7) * S, (icy - 7) * S], fill=rgba(text_color), width=round(2.8 * S))
            tx += icon_w + gap_icon
        d.text(((tx + (tw / 2)) * S, (chip_y + chip_h / 2 - 1) * S), text, font=f, fill=rgba(text_color), anchor="mm")
        x += total + 16

    draw_chip("Поиск по России", fill=MINT, icon="search")
    draw_chip("Пробки и маршруты", fill=YELLOW, icon="route")
    draw_chip("Офлайн-режим", outline=MINT, text_color="#F4FBF8", icon="offline")

    # Footer.
    d.text((left * S, 996 * S), "Android  ·  Material 3 Expressive  ·  Yandex MapKit", font=font(FONT_SEMIBOLD, 22, S), fill=rgba(MINT, 210), anchor="lm")

    out = canvas.resize((W, H), Image.Resampling.LANCZOS).convert("RGB")
    out.save(STORE / "mapsd3-cover-1920x1080.png", optimize=True)
    return out


def main():
    write_icon_vectors()
    icon = render_store_icon()
    cover = draw_cover()
    print("store icon:", (STORE / "mapsd3-icon-512.png").stat().st_size, "bytes", icon.size)
    print("cover:", (STORE / "mapsd3-cover-1920x1080.png").stat().st_size, "bytes", cover.size)
    # quick review thumbnails (not shipped)
    icon.resize((128, 128), Image.Resampling.LANCZOS).save(STORE / "_icon-preview-128.png")
    cover.resize((1280, 720), Image.Resampling.LANCZOS).save(STORE / "_cover-preview-1280.png")


if __name__ == "__main__":
    main()
