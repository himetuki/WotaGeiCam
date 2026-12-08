#!/usr/bin/env python3
"""Color-independent structural comparison for the nine WotaGeiCam UI studies.

Outputs:
- compare-<language>-abc.png : horizontal A|B|C screenshot strip
- comparison.json            : machine-readable metrics
- COMPARISON.md              : human-readable structural comparison

The script deliberately compares edge structure and design-spec fields, not RGB
palette distance. A palette-only change should produce low edge divergence and
zero layout/control/interface variant differences.
"""
from __future__ import annotations

import json
import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parent.parent
AUDIT = ROOT / "audit"
LANGUAGES = {
    "cinema": "电影机监视器",
    "hardware": "实体相机硬件",
    "industrial": "工业仪表",
}
PAIRS = [("A", "B"), ("A", "C"), ("B", "C")]

# Configurable defaults for structural comparison.
MIN_EDGE_MEAN = 0.005
MIN_EDGE_XOR = 0.010
MIN_SPEC_FIELDS = 3
EDGE_SIZE = (400, 225)

LAYOUT_FIELDS = [
    "density",
    "safeAreaDp",
    "gapDp",
    "railSide",
    "readoutSide",
    "bottomDockLayout",
    "topBarLayout",
    "readoutArrangement",
    "toolCount",
    "toolColumns",
    "meterLayout",
    "parameterPanelPlacement",
    "parameterPanelSizeDp",
    "parameterPanelStyle",
    "viewfinderStageRectPct",
]
CONTROL_FIELDS = [
    "visualHeightDp",
    "radiusDp",
    "surface",
    "selectedExpression",
    "pressedExpression",
    "labelPlacement",
    "iconStyle",
]
INTERFACE_FIELDS = [
    "texture",
    "scrimStrength",
    "glow",
    "fontFamily",
    "fontScale",
    "borderStrength",
    "sceneMood",
]


def edge_map(path: Path) -> Image.Image:
    image = Image.open(path).convert("L")
    image = ImageOps.autocontrast(image)
    image = image.filter(ImageFilter.GaussianBlur(0.8))
    edges = image.filter(ImageFilter.FIND_EDGES)
    edges = edges.point(lambda value: 255 if value >= 28 else 0)
    return edges.resize(EDGE_SIZE, Image.Resampling.BILINEAR)


def edge_metrics(a: Image.Image, b: Image.Image) -> dict:
    diff = ImageChops.difference(a, b)
    histogram = diff.histogram()
    total = EDGE_SIZE[0] * EDGE_SIZE[1]
    mean = sum(index * count for index, count in enumerate(histogram)) / (255 * total)

    a_bytes = a.tobytes()
    b_bytes = b.tobytes()
    xor = sum(1 for left, right in zip(a_bytes, b_bytes) if (left > 0) != (right > 0)) / total

    cols, rows = 8, 4
    cell_w = EDGE_SIZE[0] // cols
    cell_h = EDGE_SIZE[1] // rows

    def vector(image: Image.Image) -> list[float]:
        values = []
        for row in range(rows):
            for col in range(cols):
                crop = image.crop((col * cell_w, row * cell_h, (col + 1) * cell_w, (row + 1) * cell_h))
                values.append(sum(crop.tobytes()) / (255 * cell_w * cell_h))
        return values

    va, vb = vector(a), vector(b)
    region_l1 = sum(abs(left - right) for left, right in zip(va, vb)) / len(va)
    return {
        "edgeMean": round(mean, 6),
        "edgeXor": round(xor, 6),
        "regionOccupancyL1": round(region_l1, 6),
    }


def spec_metrics(a: dict, b: dict) -> dict:
    def changed(group_a: dict, group_b: dict, fields: list[str]) -> list[str]:
        return [field for field in fields if group_a.get(field) != group_b.get(field)]

    layout = changed(a["layout"], b["layout"], LAYOUT_FIELDS)
    control = changed(a["components"]["actionButton"], b["components"]["actionButton"], CONTROL_FIELDS)
    interface = changed(a["interfaceStyle"], b["interfaceStyle"], INTERFACE_FIELDS)
    language = [
        key
        for key in sorted(set(a["languageVariant"]) | set(b["languageVariant"]))
        if a["languageVariant"].get(key) != b["languageVariant"].get(key)
    ]
    return {
        "layoutFields": layout,
        "controlFields": control,
        "interfaceFields": interface,
        "languageFields": language,
        "structuralFieldCount": len(layout) + len(control) + len(interface) + len(language),
    }


def make_group_image(language: str, output: Path) -> None:
    width, height = 1600, 900
    label_h = 54
    strip = Image.new("RGB", (width * 3, height + label_h), (8, 10, 13))
    draw = ImageDraw.Draw(strip)
    try:
        font = ImageFont.truetype("C:/Windows/Fonts/msyh.ttc", 22)
    except Exception:
        font = ImageFont.load_default()
    for index, seed in enumerate(["A", "B", "C"]):
        image = Image.open(AUDIT / f"{language}-seed-{seed.lower()}.png").convert("RGB")
        if image.size != (width, height):
            image = image.resize((width, height), Image.Resampling.LANCZOS)
        x = index * width
        strip.paste(image, (x, label_h))
        draw.text((x + 18, 14), f"{LANGUAGES[language]} · Seed {seed}", fill=(240, 240, 240), font=font)
        if index:
            draw.line((x, 0, x, strip.height), fill=(90, 96, 105), width=2)
    strip.save(output)


def main() -> None:
    manifest = json.loads((ROOT / "manifest.json").read_text(encoding="utf-8"))
    designs = {design["id"]: design for design in manifest["designs"]}

    report = {
        "schema": "wotageicam-ui-structural-comparison/v1",
        "thresholds": {
            "minEdgeMean": MIN_EDGE_MEAN,
            "minEdgeXor": MIN_EDGE_XOR,
            "minSpecFields": MIN_SPEC_FIELDS,
        },
        "languages": {},
    }

    for language, label in LANGUAGES.items():
        make_group_image(language, AUDIT / f"compare-{language}-abc.png")
        edges = {seed: edge_map(AUDIT / f"{language}-seed-{seed.lower()}.png") for seed in ["A", "B", "C"]}
        specs = {
            seed: next(
                design
                for design in designs.values()
                if design["language"]["key"] == language and design["seedLabel"] == seed
            )
            for seed in ["A", "B", "C"]
        }
        pair_results = {}
        for left, right in PAIRS:
            image_metrics = edge_metrics(edges[left], edges[right])
            spec_result = spec_metrics(specs[left], specs[right])
            only_tone = (
                image_metrics["edgeMean"] < MIN_EDGE_MEAN
                and image_metrics["edgeXor"] < MIN_EDGE_XOR
                and spec_result["structuralFieldCount"] < MIN_SPEC_FIELDS
            )
            structural_pass = (not only_tone) and (
                image_metrics["edgeMean"] >= MIN_EDGE_MEAN
                or image_metrics["edgeXor"] >= MIN_EDGE_XOR
                or spec_result["structuralFieldCount"] >= MIN_SPEC_FIELDS
            )
            pair_results[f"{left}-{right}"] = {
                "image": image_metrics,
                "spec": spec_result,
                "onlyTone": only_tone,
                "structuralPass": structural_pass,
            }
        report["languages"][language] = {
            "label": label,
            "pairs": pair_results,
            "pass": all(result["structuralPass"] for result in pair_results.values()),
        }

    (AUDIT / "comparison.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

    lines = [
        "# ABC 结构对比报告",
        "",
        "本报告使用颜色无关的边缘结构差异、区域占用向量和设计规格字段差异进行判断。",
        "",
        f"阈值：edgeMean ≥ {MIN_EDGE_MEAN}，edgeXor ≥ {MIN_EDGE_XOR}，或结构字段差异 ≥ {MIN_SPEC_FIELDS}。",
        "",
        "| 设计语言 | 对比 | edgeMean | edgeXor | 区域占用 L1 | 布局差异 | 控件差异 | 界面差异 | 语言差异 | 仅换色 | 结构通过 |",
        "|---|---|---:|---:|---:|---:|---:|---:|---:|---|---|",
    ]
    for language, result in report["languages"].items():
        for pair, values in result["pairs"].items():
            image = values["image"]
            spec = values["spec"]
            lines.append(
                f"| {result['label']} | {pair} | {image['edgeMean']:.4f} | {image['edgeXor']:.4f} | {image['regionOccupancyL1']:.4f} | {len(spec['layoutFields'])} | {len(spec['controlFields'])} | {len(spec['interfaceFields'])} | {len(spec['languageFields'])} | {'是' if values['onlyTone'] else '否'} | {'通过' if values['structuralPass'] else '失败'} |"
            )
    lines.extend(["", "## 分组截图", ""])
    for language, label in LANGUAGES.items():
        lines.append(f"- [{label} A|B|C](<compare-{language}-abc.png>)")
    lines.extend(["", "## 结论", ""])
    for language, result in report["languages"].items():
        lines.append(f"- {result['label']}：{'结构差异有效' if result['pass'] else '仍偏色调差异，需要加强布局/控件变体'}。")
    (AUDIT / "COMPARISON.md").write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()
