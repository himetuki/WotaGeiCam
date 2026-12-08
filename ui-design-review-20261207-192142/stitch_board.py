"""Stitch the four 1x band exports into the final board, then write a lossless PDF."""
import os
import zlib
from PIL import Image, ImageDraw, ImageFont

Image.MAX_IMAGE_PIXELS = None

BASE = r"E:\22600\Agent\ZCode\WotaGeiCam\ui-design-review-20261207-192142\exports"
BANDS = [("band1.png", 0), ("band2.png", 6040), ("band3.png", 13840), ("band4.png", 22840)]
W = 5720
H = 24540
DPI = 300.0
SLICE_H = 3050


def pdf_from_images(pages, path, dpi=DPI):
    scale = 72.0 / dpi
    objs, page_ids = [], [3 + 3 * i for i in range(len(pages))]
    kids = " ".join(f"{pid} 0 R" for pid in page_ids)
    objs.append(b"<< /Type /Catalog /Pages 2 0 R >>")
    objs.append(f"<< /Type /Pages /Kids [{kids}] /Count {len(pages)} >>".encode())

    for i, img in enumerate(pages):
        w, h = img.size
        pw, ph = w * scale, h * scale
        img_id, cont_id = 5 + 3 * i, 4 + 3 * i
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
    out += f"xref\n0 {len(objs) + 1}\n".encode() + b"0000000000 65535 f \n"
    for off in offsets[1:]:
        out += f"{off:010d} 00000 n \n".encode()
    out += f"trailer\n<< /Size {len(objs) + 1} /Root 1 0 R >>\nstartxref\n{xref}\n%%EOF\n".encode()
    with open(path, "wb") as fh:
        fh.write(out)


def main():
    board = Image.new("RGB", (W, H), (0, 0, 0))
    for name, y in BANDS:
        band = Image.open(os.path.join(BASE, name)).convert("RGB")
        board.paste(band, (0, y))

    png = os.path.join(BASE, "WotaGeiCam-board-1x.png")
    board.save(png, optimize=True)

    preview = board.copy()
    preview.thumbnail((1400, 1400 * 10), Image.LANCZOS)
    preview.save(os.path.join(BASE, "WotaGeiCam-board-preview.png"), optimize=True)

    slices = []
    y = 0
    while y < H:
        part = board.crop((0, y, W, min(y + SLICE_H, H)))
        page = Image.new("RGB", (W, SLICE_H), (0, 0, 0))
        page.paste(part, (0, 0))
        slices.append(page)
        y += SLICE_H

    cover = Image.new("RGB", (W, SLICE_H), (0, 0, 0))
    d = ImageDraw.Draw(cover)
    try:
        f1 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 150)
        f2 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 60)
        f3 = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 48)
    except Exception:
        f1 = f2 = f3 = ImageFont.load_default()
    d.text((170, 300), "WotaGeiCam · 全画布设计稿（1×无损）", fill=(255, 255, 255), font=f1)
    d.text((170, 500), "HarmonyOS Next 规范 · 75 帧：录制页 / 设置页与二级页 / 相册 / 播放器 / 弹窗 / 浮层与状态", fill=(190, 190, 190), font=f2)
    d.text((170, 590), "PDF 内每页为无损 Flate 位图（非 JPEG），可按 300 dpi 直接打印", fill=(150, 150, 150), font=f3)
    d.text((170, 660), f"画布 {W} × {H}px · 共 {len(slices) + 1} 页", fill=(150, 150, 150), font=f3)

    pdf = os.path.join(BASE, "WotaGeiCam-board-1x.pdf")
    pdf_from_images([cover] + slices, pdf)

    print("png", os.path.getsize(png), "preview", os.path.getsize(os.path.join(BASE, "WotaGeiCam-board-preview.png")),
          "pdf", os.path.getsize(pdf), "pages", len(slices) + 1, "board", W, H)


if __name__ == "__main__":
    main()
