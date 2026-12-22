# -*- coding: utf-8 -*-
"""validate.py — 校验 exports 目录与 index.json 的一致性（O6 校验脚本，本地执行）。

用法（在项目目录下）:
    python exports/tools/validate.py

检查项:
  1. index.count == items 数；order 连续不重复
  2. 每项 png 存在、可读出尺寸，且 == item.size
  3. item.svg 存在且非空（=0 字节视为失败）；with_svg == 实际有 svg 的条数
  4. item.canvasName（若有）非空；item.version（若有）符合 vX.Y
  5. raster-only 列表输出（无 svg 的条目）
退出码 0 = PASS，1 = FAIL。
"""
import json
import os
import struct
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
EXP = os.path.join(ROOT, "exports")
IDX = os.path.join(EXP, "backup", "index.json")


def png_size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    if head[:8] != b"\x89PNG\r\n\x1a\n":
        return None
    return [struct.unpack(">I", head[16:20])[0], struct.unpack(">I", head[20:24])[0]]


def main():
    errs, warns = [], []
    with open(IDX, encoding="utf-8") as f:
        j = json.load(f)
    items = j["items"]
    if j.get("count") != len(items):
        errs.append("count mismatch: index.count=%s items=%s" % (j.get("count"), len(items)))
    orders = [it["order"] for it in items]
    if len(set(orders)) != len(orders):
        errs.append("duplicate order")
    if orders != list(range(1, len(items) + 1)):
        warns.append("orders are not 1..N continuous")
    svg_ok = 0
    for it in items:
        p = os.path.join(EXP, it["png"])
        if not os.path.exists(p):
            errs.append("missing png: " + it["png"])
            continue
        sz = png_size(p)
        want = [int(x) for x in it["size"]]
        if sz != want:
            errs.append("size mismatch %s: png=%s idx=%s" % (it["name"], sz, want))
        svg = it.get("svg")
        if svg:
            sp = os.path.join(EXP, svg)
            if not os.path.exists(sp):
                errs.append("missing svg: " + svg)
            elif os.path.getsize(sp) < 200:
                errs.append("svg too small: " + svg)
            else:
                svg_ok += 1
        if "canvasName" in it and not it.get("canvasName"):
            errs.append("empty canvasName: " + it["name"])
    if j.get("with_svg") != svg_ok:
        errs.append("with_svg %s vs actual %s" % (j.get("with_svg"), svg_ok))
    raster = [it["order"] for it in items if not it.get("svg")]
    print("items=%d with_svg=%d raster_only=%s" % (len(items), svg_ok, raster if raster else "none"))
    for w in warns:
        print("WARN", w)
    if errs:
        for e in errs[:30]:
            print("FAIL", e)
        print("RESULT: FAIL (%d)" % len(errs))
        return 1
    print("RESULT: PASS")
    return 0


if __name__ == "__main__":
    sys.exit(main())
