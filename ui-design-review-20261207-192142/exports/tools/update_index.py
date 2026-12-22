# -*- coding: utf-8 -*-
"""update_index.py — 依据磁盘实际文件刷新 exports/backup/index.json（本轮 v2.3）。

- 重算每条 png 的实际尺寸（PNG 头）
- 追加 103–108 新画布条目
- 为 95–108 与 9 张已批注旧画布补 canvasName / version / updated 字段
- 按 exports/backup-svg 下实际存在的 <name>.svg 回填 svg 字段（无则 null）
- 重算 count / with_svg，并写 top-level version/updatedAt
"""
import json
import os
import struct

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
EXP = os.path.join(ROOT, "exports")
IDX = os.path.join(EXP, "backup", "index.json")
SVGD = os.path.join(EXP, "backup-svg")

NEW = [
    dict(order=103, name="103-开关-液态手势开关与档位形态差异", canvasName="开关 · 液态手势开关（LIQUID）与档位形态差异"),
    dict(order=104, name="104-动效-三档静态对照板", canvasName="动效 · 三档静态对照板"),
    dict(order=105, name="105-控件状态矩阵-可及性与适配标注", canvasName="控件状态矩阵 + 可及性 / 适配标注"),
    dict(order=106, name="106-动效-打断-循环-验收基准-降级", canvasName="动效 · 打断 / 循环 / 验收基准 / 降级"),
    dict(order=107, name="107-画布总览-分区导航", canvasName="画布总览 · 分区导航"),
    dict(order=108, name="108-规范索引-评审记录-交付检查", canvasName="规范索引 · 评审记录 · 交付检查"),
]
CANVAS_NAME = {
    4: "规范 · HarmonyOS Tokens", 11: "三端适配 · Cross-platform", 13: "规范 · 提示与站位提示",
    14: "提示态 · 录制页 6 种", 81: "异常态 · 规范与播放器", 88: "内置播放器 · 折叠 Dock 设计规范",
    89: "内置播放器 · 折叠 Dock 动效帧", 92: "设置页 · 拖拽控件设计规范", 93: "视觉规范 · 统一口径",
    95: "设置页 · 动画风格三选项 · 交互触发帧", 96: "设置页 · 全画布控件交互动效规范",
    97: "设置页 · 动画画布（带动画的 canvas 展示）", 98: "设置页 · 三模式动效对照清单",
    99: "整应用 · 动画风格三模式规范", 100: "动效 · 三档 Token 唯一真源",
    101: "动效 · 平台语义映射总表", 102: "动效 · 整应用控件三档表 + 档位形态差异",
    103: "开关 · 液态手势开关（LIQUID）与档位形态差异", 104: "动效 · 三档静态对照板",
    105: "控件状态矩阵 + 可及性 / 适配标注", 106: "动效 · 打断 / 循环 / 验收基准 / 降级",
    107: "画布总览 · 分区导航", 108: "规范索引 · 评审记录 · 交付检查",
}
VERSION = "v2.3"


def png_size(path):
    with open(path, "rb") as f:
        head = f.read(24)
    return [struct.unpack(">I", head[16:20])[0], struct.unpack(">I", head[20:24])[0]]


def main():
    j = json.load(open(IDX, encoding="utf-8"))
    items = j["items"]
    have = {it["order"] for it in items}
    for n in NEW:
        if n["order"] not in have:
            items.append(dict(order=n["order"], name=n["name"], png="canvases/%s.png" % n["name"], svg=None, size=[0, 0], canvasName=n["canvasName"], version=VERSION, updated="2026-12-21"))
    items.sort(key=lambda x: x["order"])
    svg_ok = 0
    missing_png = []
    for it in items:
        p = os.path.join(EXP, it["png"])
        if os.path.exists(p):
            it["size"] = png_size(p)
        else:
            missing_png.append(it["name"])
        svg_name = it["name"] + ".svg"
        if os.path.exists(os.path.join(SVGD, svg_name)):
            it["svg"] = "backup-svg/" + svg_name
            svg_ok += 1
        else:
            it["svg"] = None
        if it["order"] in CANVAS_NAME:
            it["canvasName"] = CANVAS_NAME[it["order"]]
            it["version"] = VERSION
            it["updated"] = "2026-12-21"
    j["items"] = items
    j["count"] = len(items)
    j["with_svg"] = svg_ok
    j["version"] = VERSION
    j["updatedAt"] = "2026-12-21"
    with open(IDX, "w", encoding="utf-8") as f:
        json.dump(j, f, ensure_ascii=False, indent=1)
    print("count", len(items), "with_svg", svg_ok, "raster_only", [it["order"] for it in items if not it["svg"]])
    print("missing_png", missing_png)


if __name__ == "__main__":
    main()
