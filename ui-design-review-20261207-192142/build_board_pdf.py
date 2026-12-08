"""Build a lossless (Flate) multi-page PDF from the 1x board export.

Why: Pillow's PDF writer re-encodes RGB pages as JPEG, which is what made the
previous export blurry. Here every page is embedded as a Flate-compressed RGB
image, so text stays pixel-exact.
"""
import os
import zlib
from PIL import Image, ImageDraw, ImageFont

BASE = r"E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\exports"
SRC = os.path.join(BASE, "board-1x.png")
OUT_PDF = os.path.join(BASE, "WotaGeiCam-design-board-1x.pdf")
OUT_PNG = os.path.join(BASE, "WotaGeiCam-design-board-1x.png")

DPI = 300.0
SLICE_H = 3000


def pdf_from_images(pages, path, dpi=DPI):
    scale = 72.0 / dpi
    objs = []  # list of bytes, index i => object i+1

    n_pages = len(pages)
    page_ids = [3 + 3 * i for i in range(n_pages)]
    kids = " ".join(f"{pid} 0 R" for pid in page_ids)

    objs.append(b"<< /Type /Catalog /Pages 2 0 R >>")
    objs.append(f"<< /Type /Pages /Kids [{kids}] /Count {n_pages} >>".encode())

    for i, img in enumerate(pages):
        w, h = img.size
        pw, ph = w * scale, h * scale
        img_id = 5 + 3 * i
        cont_id = 4 + 3 * i

        objs.append(
            f"<< /Type /Page /Parent 2 0 R /MediaBox [0 0 {pw:.2f} {ph:.2f}] "
            f"/Resources << /XObject << /Im0 {img_id} 0 R >> >> /Contents {cont_id} 0 R >>".encode()
        )
        content = f"q {pw:.2f} 0 0 {ph:.2f} 0 0 cm /Im0 Do Q".encode()
        objs.append(b"<< /Length " + str(len(content)).encode() + b" >>\nstream\n" + content + b"\nendstream")

        raw = zlib.compress(img.convert("RGB").tobytes(), 6)
        objs.append(
            f"<< /Type /XObject /Subtype /Image /Width {w} /Height {h} "
            f"/ColorSpace /DeviceRGB /BitsPerComponent 8 /Filter /FlateDecode "
            f"/Length {len(raw)} >>\nstream\n".encode() + raw + b"\nendstream"
        )

    out = bytearray(b"%PDF-1.4\n%\xe2\xe3\xcf\xd3\n")
    offsets = [0]
    for i, body in enumerate(objs):
        offsets.append(len(out))
        out += f"{i + 1} 0 obj\n".encode() + body + b"\nendobj\n"

    xref = len(out)
    out += f"xref\n0 {len(objs) + 1}\n".encode()
    out += b"0000000000 65535 f \n"
    for off in offsets[1:]:
        out += f"{off:010d} 00000 n \n".encode()
    out += (
        f"trailer\n<< /Size {len(objs) + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()
    )

    with open(path, "wb") as fh:
        fh.write(out)


def main():
    board = Image.open(SRC).convert("RGB")
    W, H = board.size
    board.save(OUT_PNG, optimize=True)

    slices = []
    y = 0
    while y < H:
        part = board.crop((0, y, W, min(y + SLICE_H, H)))
        page = Image.new("RGB", (W, SLICE_H), (0, 0, 0))
        page.paste(part, (0, 0))
        slices.append(page)
        y += SLICE_H

    # cover at native scale
    cover = Image.new("RGB", (W, SLICE_H), (0, 0, 0))
    d = ImageDraw.Draw(cover)
    try:
        f1 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 160)
        f2 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 64)
        f3 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 52)
    except Exception:
        f1 = f2 = f3 = ImageFont.load_default()
    d.text((180, 320), "WotaGeiCam · 全画布设计稿", fill=(255, 255, 255), font=f1)
    d.text((180, 540), "HarmonyOS Next 规范 · 70+ 帧：录制页 / 设置页 / 相册 / 播放器 / 弹窗 / 浮层与状态页", fill=(190, 190, 190), font=f2)
    d.text((180, 640), "1× 原尺寸 · PDF 内为无损 Flate 编码（非 JPEG），文字可按 300 dpi 打印", fill=(150, 150, 150), font=f3)
    d.text((180, 720), f"画布 {W} × {H}px · 共 {len(slices) + 1} 页", fill=(150, 150, 150), font=f3)

    pdf_from_images([cover] + slices, OUT_PDF)
    print("png", os.path.getsize(OUT_PNG), "pdf", os.path.getsize(OUT_PDF), "pages", len(slices) + 1, "board", W, H)


if __name__ == "__main__":
    main()
