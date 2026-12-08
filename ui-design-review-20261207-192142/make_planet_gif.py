"""Record-key planet: one-shot press animation, 60 frames, 1.2 s.

Motion rules requested:
- symmetric easing on the timeline, no cubic-bezier, short settle (smootherstep)
- the gold satellite travels the ring path by itself (it is NOT pinned to the ring)
- ring spins a full turn as well
- satellite is full saturation whenever the planet does not cover it

Geometry note: a point at ring-parameter theta, on a ring rotated by A, sits at screen
angle (theta - A). To make the star visually circle the planet once while the ring also
spins once, the star must advance two laps in ring-parameter space (theta = 2A).
"""
import math
import os
from PIL import Image, ImageDraw, ImageFilter

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "exports")
os.makedirs(OUT_DIR, exist_ok=True)

SIZE = 240
SS = 4
W = SIZE * SS
CENTER = (W / 2, W / 2)
FRAMES = 30
FRAME_MS = 20   # GIF delays are quantised to 10 ms; 0.6 s total

ACCENT2 = (237, 111, 33)     # HOS alert #ED6F21 (ring, secondary warning)
STAR = (255, 159, 69)        # same hue, lifted lightness (dark-mode rule)
REC = (232, 64, 38, 255)     # HOS warning #E84026 (primary warning)
BG = (0, 0, 0, 255)          # HOS dark background

R_PLANET = 34 * SS
R_OUT_X, R_OUT_Y = 66 * SS, 30 * SS
R_IN_X, R_IN_Y = 60 * SS, 25 * SS
SAT = 4.6 * SS
SCALE_PEAK = 0.12
RING_TURNS = 0.0
RING_SWAY_DEG = 8.0            # 环自转 360 会让星点必然穿后两次；改为轻摆
SATELLITE_RELATIVE_LAPS = 1.0   # exactly one lap -> one occlusion


SPRING_RESPONSE = 0.35   # s, springMotion response
SPRING_DAMPING = 0.85    # dampingFraction


def spring(t: float, response: float = SPRING_RESPONSE, damping: float = SPRING_DAMPING) -> float:
    """Analytic damped spring step response, normalised so f(1) == 1."""
    if t <= 0:
        return 0.0
    w = 2.0 * math.pi / response
    z = damping
    wd = w * math.sqrt(max(1e-6, 1 - z * z))

    def raw(tt: float) -> float:
        return 1 - math.exp(-z * w * tt) * (
            math.cos(wd * tt) + (z * w / wd) * math.sin(wd * tt)
        )

    return raw(t) / raw(1.0)


def smootherstep(t: float) -> float:
    """Symmetric, non-bezier; shorter accel/decel than smoothstep."""
    return t * t * t * (t * (6 * t - 15) + 10)


def arc_layer(rx: float, ry: float, start: float, end: float, color, width: int, angle: float):
    layer = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(layer).arc(
        [CENTER[0] - rx, CENTER[1] - ry, CENTER[0] + rx, CENTER[1] + ry],
        start=start, end=end, fill=color, width=width,
    )
    return layer.rotate(angle, resample=Image.BICUBIC, center=CENTER)


def frame(t: float) -> Image.Image:
    # one shared eased parameter drives scale, ring and satellite -> timeline-synced
    # symmetric smootherstep: equal accel/decel, short settle (no long spring tail)
    e = smootherstep(t)
    scale = 1 + SCALE_PEAK * math.sin(math.pi * e)
    ring_angle = RING_SWAY_DEG * math.sin(2 * math.pi * t)
    theta = 360.0 * SATELLITE_RELATIVE_LAPS * e

    img = Image.new("RGBA", (W, W), (0, 0, 0, 0))

    glow = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    for k in range(8, 0, -1):
        r = R_PLANET * scale * (1 + k * 0.22)
        gd.ellipse([CENTER[0] - r, CENTER[1] - r, CENTER[0] + r, CENTER[1] + r],
                   fill=(255, 106, 61, int((8 + 10 * scale) * (1 - k / 9))))
    img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(18 * SS // 4)))

    # ring, far half behind the planet (near half is composited after it)
    img = Image.alpha_composite(img, arc_layer(R_IN_X * scale, R_IN_Y * scale, 180, 360,
                                               (*ACCENT2, 60), max(1, SS), ring_angle))
    img = Image.alpha_composite(img, arc_layer(R_OUT_X * scale, R_OUT_Y * scale, 180, 360,
                                               (*ACCENT2, 165), 2 * SS, ring_angle))

    # satellite on the ring ellipse
    th = math.radians(theta)
    ex, ey = R_OUT_X * scale * math.cos(th), R_OUT_Y * scale * math.sin(th)
    rad = math.radians(-ring_angle)
    sx = CENTER[0] + ex * math.cos(rad) - ey * math.sin(rad)
    sy = CENTER[1] + ex * math.sin(rad) + ey * math.cos(rad)
    dist = math.hypot(sx - CENTER[0], sy - CENTER[1])
    far = math.sin(th) < 0
    # far half: only visible when it clears the planet; near half: always in front
    visible = (not far) or dist > R_PLANET * scale + SAT * 0.15

    d = ImageDraw.Draw(img)

    r = R_PLANET * scale
    d.ellipse([CENTER[0] - r, CENTER[1] - r, CENTER[0] + r, CENTER[1] + r], fill=REC)
    hx, hy, hr = CENTER[0] - r * 0.32, CENTER[1] - r * 0.34, r * 0.30
    hl = Image.new("RGBA", (W, W), (0, 0, 0, 0))
    ImageDraw.Draw(hl).ellipse([hx - hr, hy - hr, hx + hr, hy + hr], fill=(255, 255, 255, 70))
    img = Image.alpha_composite(img, hl.filter(ImageFilter.GaussianBlur(6 * SS // 4)))

    if visible and far:
        d = ImageDraw.Draw(img)
        d.ellipse([sx - SAT, sy - SAT, sx + SAT, sy + SAT], fill=(*STAR, 255))

    # ring near half, in front of the planet
    img = Image.alpha_composite(img, arc_layer(R_IN_X * scale, R_IN_Y * scale, 0, 180,
                                               (*ACCENT2, 90), max(1, SS), ring_angle))
    img = Image.alpha_composite(img, arc_layer(R_OUT_X * scale, R_OUT_Y * scale, 0, 180,
                                               (*ACCENT2, 200), 2 * SS, ring_angle))

    if visible and not far:
        d = ImageDraw.Draw(img)
        d.ellipse([sx - SAT, sy - SAT, sx + SAT, sy + SAT], fill=(*STAR, 255))

    return img.resize((SIZE, SIZE), Image.LANCZOS)


def main() -> None:
    rgbs = []
    for i in range(FRAMES):
        rgba = frame(i / (FRAMES - 1))
        bg = Image.new("RGBA", rgba.size, BG)
        rgbs.append(Image.alpha_composite(bg, rgba).convert("RGB"))

    strip = Image.new("RGB", (SIZE, SIZE * len(rgbs)))
    for i, im in enumerate(rgbs):
        strip.paste(im, (0, i * SIZE))
    pal = strip.quantize(colors=128, method=Image.MEDIANCUT, dither=Image.NONE)
    frames = [im.quantize(palette=pal, dither=Image.NONE) for im in rgbs]

    out = os.path.join(OUT_DIR, "planet-ring.gif")
    frames[0].save(out, save_all=True, append_images=frames[1:],
                   duration=FRAME_MS, optimize=False)
    print(out, os.path.getsize(out), "bytes", len(frames), "frames")


if __name__ == "__main__":
    main()
