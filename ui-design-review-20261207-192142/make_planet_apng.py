"""Render the press animation as APNG (true 60 fps) plus GIF fallback."""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import make_planet_gif as core  # noqa: E402
from PIL import Image  # noqa: E402

OUT_DIR = os.path.join(os.path.dirname(os.path.abspath(__file__)), "exports")
FPS = 60
TOTAL_MS = 600
FRAMES = round(FPS * TOTAL_MS / 1000)          # 36 frames
BASE_MS = TOTAL_MS / FRAMES                     # 16.666...


def main() -> None:
    rgbs = []
    for i in range(FRAMES):
        rgba = core.frame(i / (FRAMES - 1))
        bg = Image.new("RGBA", rgba.size, core.BG)
        rgbs.append(Image.alpha_composite(bg, rgba).convert("RGB"))

    # per-frame integer milliseconds, alternating so the average is exactly 16.67 ms
    durations = []
    acc = 0.0
    for _ in range(FRAMES):
        acc += BASE_MS
        step = int(round(acc))
        acc -= step
        durations.append(step)

    out_png = os.path.join(OUT_DIR, "planet-ring-60fps.png")
    rgbs[0].save(
        out_png,
        format="PNG",
        save_all=True,
        append_images=rgbs[1:],
        duration=durations,
        loop=0,
    )

    # GIF fallback: 10 ms quantisation means 20 ms per frame is the closest stable rate
    pal_src = Image.new("RGB", (core.SIZE, core.SIZE * len(rgbs)))
    for i, im in enumerate(rgbs):
        pal_src.paste(im, (0, i * core.SIZE))
    pal = pal_src.quantize(colors=128, method=Image.MEDIANCUT, dither=Image.NONE)
    gif_frames = [im.quantize(palette=pal, dither=Image.NONE) for im in rgbs]
    out_gif = os.path.join(OUT_DIR, "planet-ring.gif")
    gif_frames[0].save(out_gif, save_all=True, append_images=gif_frames[1:],
                       duration=20, optimize=False)

    print(out_png, os.path.getsize(out_png), "bytes", FRAMES, "frames")
    print(out_gif, os.path.getsize(out_gif), "bytes", FRAMES, "frames")


if __name__ == "__main__":
    main()
