#!/usr/bin/env python3
"""Generate nine isolated WotaGeiCam Android UI language studies.

Frontend: dependency-free HTML/CSS/JavaScript.
Each design is a self-contained review file with an embedded machine-readable
Compose porting specification. No Android application source is read or written.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import math
from datetime import datetime, timedelta
from html import escape
from pathlib import Path
from string import Template

DEFAULT_BASE_TIME = "2026-12-07T19:21:42+08:00"
SCHEMA = "wotageicam-ui-design/v2"

LANGUAGES = {
    "cinema": {
        "name": "电影机监视器",
        "en": "Cinema Monitor",
        "description": "无胶囊、低遮挡、以文字/图标/暗衬表达的电影机取景器语言。",
    },
    "hardware": {
        "name": "实体相机硬件",
        "en": "Hardware Console",
        "description": "以实体键、拨盘、LCD 与刻度表达的专业相机控制台语言。",
    },
    "industrial": {
        "name": "工业仪表",
        "en": "Industrial Instrument",
        "description": "以固定网格、分段控件、细线、仪表条表达的高密度工业语言。",
    },
}


# Configurable seed-variant defaults. Edit these option pools to change the
# design variant space without touching rendering logic. Every selection is
# derived from sha256(seed|language|dimension|option_count), never from time,
# process state, or Python's global RNG.
DEFAULT_VARIANT_RULES = {
    "version": 1,
    "selection": "sha256(seed|language|dimension|option_count)",
    "notes": [
        "All option pools are configurable defaults; renderers consume semantic values, not raw option indices.",
        "Touch targets are clamped to at least 48dp after variant selection.",
        "Capsule radii are excluded from every control radius pool; circle is reserved for shutter/dial/status dots.",
    ],
    "dimensions": {
        "palette": {
            "accentHue": {"options": [8, 18, 28, 42, 52, 96, 142, 168, 188, 208, 232, 258, 282, 318, 338], "jitter": 7},
            "secondaryOffset": {"options": [28, 42, 120, 150, 180, 210]},
            "accentSaturation": {"options": [72, 78, 84, 90, 94]},
            "accentLightness": {"options": [54, 58, 62, 66]},
            "secondarySaturation": {"options": [58, 66, 74, 82]},
            "secondaryLightness": {"options": [42, 48, 54, 58]},
            "backgroundHue": {"options": [18, 24, 30, 36]},
            "backgroundSaturation": {"options": [4, 6, 8, 10]},
            "backgroundLightness": {"options": [5, 6, 7, 8]},
        },
        "layout": {
            "density": {"options": ["compact", "balanced", "airy"]},
            "safeAreaDp": {"options": [8, 12, 16]},
            "gapDp": {"options": [4, 6, 8]},
            "railSide": {"options": ["left", "right"]},
            "bottomDockLayout": {"options": ["classic", "compact", "expanded"]},
            "topBarLayout": {"options": ["minimal", "split", "stacked"]},
            "readoutArrangement": {"options": ["stacked", "two-column", "inline"]},
            "toolCount": {"options": [4, 5, 6]},
            "toolColumns": {"options": [1, 2, 3]},
            "meterLayout": {"options": ["stack", "split", "rail"]},
        },
        "controlStyle": {
            "visualHeightDp": {"options": [34, 36, 38, 40, 42, 44, 46, 48]},
            "radiusDp": {"options": [0, 2, 4, 6, 8, 10, 12]},
            "surface": {"options": ["flat", "outline", "raised", "inset"]},
            "pressedExpression": {"options": ["scale", "translate", "dim", "scale+translate"]},
            "labelPlacement": {"options": ["below", "inline", "hidden"]},
            "iconStyle": {"options": ["outline", "solid", "mixed"]},
            "pressMs": {"options": [70, 90, 110]},
            "stateMs": {"options": [100, 120, 160]},
            "enterMs": {"options": [160, 180, 220]},
        },
        "controlStyleByLanguage": {
            "cinema": {
                "visualHeightDp": {"options": [34, 36, 38, 40]},
                "radiusDp": {"options": [0, 2, 4]},
                "selectedExpression": {"options": ["color", "indicator", "color+indicator"]},
            },
            "hardware": {
                "visualHeightDp": {"options": [42, 44, 46, 48]},
                "radiusDp": {"options": [6, 8, 10, 12]},
                "selectedExpression": {"options": ["border", "fill", "glow", "border+indicator"]},
            },
            "industrial": {
                "visualHeightDp": {"options": [32, 34, 36, 38]},
                "radiusDp": {"options": [0, 2, 4]},
                "selectedExpression": {"options": ["underline", "fill", "left-bar", "corner"]},
            },
        },
        "interfaceStyle": {
            "texture": {"options": ["none", "grain", "grid", "scanline"]},
            "scrimStrength": {"options": [0.18, 0.28, 0.40, 0.55]},
            "glow": {"options": [0.0, 0.12, 0.24, 0.36]},
            "fontScale": {"options": [0.95, 1.0, 1.05]},
            "fontFamily": {"options": ["system", "mono", "humanist"]},
            "borderStrength": {"options": [0.12, 0.16, 0.20, 0.26]},
            "sceneMood": {"options": ["stage", "studio", "street", "abstract"]},
        },
        "cinema": {
            "railMode": {"options": ["icon-label", "icon-only", "text-only"]},
            "scrimMode": {"options": ["top-bottom", "left-right", "full"]},
            "panelPlacement": {"options": ["left", "right", "bottom"]},
            "panelSizeSideDp": {"options": [240, 280, 320]},
            "panelSizeBottomDp": {"options": [120, 144, 168]},
            "panelStyle": {"options": ["solid", "separated", "inset"]},
        },
        "hardware": {
            "deckSide": {"options": ["left", "right"]},
            "deckColumns": {"options": [2, 3]},
            "dialPlacement": {"options": ["top", "side", "bottom"]},
            "keyStyle": {"options": ["raised", "low-profile", "metal"]},
            "lcdTint": {"options": ["green", "amber", "ice"]},
        },
        "industrial": {
            "gridSide": {"options": ["left", "right"]},
            "gridColumns": {"options": [2, 3, 4]},
            "meterStyle": {"options": ["bar", "segmented", "needle"]},
            "topBarCells": {"options": [3, 4, 5]},
        },
    },
}

COMPARISON_POLICY = {
    "method": "color-independent edge structure + region occupancy + design-spec field diff",
    "script": "audit/compare_designs.py",
    "thresholds": {"minEdgeMean": 0.005, "minEdgeXor": 0.010, "minSpecFields": 3},
    "groupedScreenshots": [
        "audit/compare-cinema-abc.png",
        "audit/compare-hardware-abc.png",
        "audit/compare-industrial-abc.png",
    ],
    "structuralDimensions": [
        "layout",
        "controlStyle",
        "interfaceStyle",
        "typography",
        "motion",
        "scene",
        "languageVariant",
    ],
}


class SeededChooser:
    """Deterministic dimension selector backed only by the supplied SHA-256 seed."""

    def __init__(self, seed: str, namespace: str):
        self.seed = seed
        self.namespace = namespace

    def _digest(self, dimension: str, option_count: int) -> bytes:
        payload = f"{self.seed}|{self.namespace}|{dimension}|{option_count}".encode("utf-8")
        return hashlib.sha256(payload).digest()

    def choose(self, dimension: str, options: list):
        if not options:
            raise ValueError(f"Empty option pool for {self.namespace}.{dimension}")
        digest = self._digest(dimension, len(options))
        return options[int.from_bytes(digest[:8], "big") % len(options)]

    def randint(self, dimension: str, low: int, high: int) -> int:
        if high < low:
            raise ValueError(f"Invalid integer range for {dimension}: {low}..{high}")
        digest = self._digest(dimension, high - low + 1)
        return low + int.from_bytes(digest[:8], "big") % (high - low + 1)

    def uniform(self, dimension: str, low: float, high: float) -> float:
        digest = self._digest(dimension, 1_000_000)
        return low + (high - low) * int.from_bytes(digest[:8], "big") / 1_000_000



def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-time", default=DEFAULT_BASE_TIME, help="ISO-8601 timestamp for seed A")
    parser.add_argument(
        "--output",
        type=Path,
        default=Path(__file__).resolve().parent,
        help="Output directory (default: directory containing this script)",
    )
    return parser.parse_args()


def hsl_to_hex(h: float, s: float, l: float) -> str:
    h %= 360
    s /= 100
    l /= 100
    c = (1 - abs(2 * l - 1)) * s
    x = c * (1 - abs((h / 60) % 2 - 1))
    m = l - c / 2
    if h < 60:
        r, g, b = c, x, 0
    elif h < 120:
        r, g, b = x, c, 0
    elif h < 180:
        r, g, b = 0, c, x
    elif h < 240:
        r, g, b = 0, x, c
    elif h < 300:
        r, g, b = x, 0, c
    else:
        r, g, b = c, 0, x
    return "#{:02X}{:02X}{:02X}".format(
        round((r + m) * 255), round((g + m) * 255), round((b + m) * 255)
    )


def hex_to_rgb(hex_color: str) -> tuple[int, int, int]:
    value = hex_color.lstrip("#")
    return tuple(int(value[i : i + 2], 16) for i in (0, 2, 4))


def rgba(hex_color: str, alpha: float) -> str:
    r, g, b = hex_to_rgb(hex_color)
    return f"rgba({r}, {g}, {b}, {alpha:.3f})"


def argb(hex_color: str, alpha: float = 1.0) -> str:
    a = max(0, min(255, round(alpha * 255)))
    return f"0x{a:02X}{hex_color.lstrip('#').upper()}"


def sha256_seed(timestamp: str) -> str:
    payload = f"WotaGeiCam-UI-Design|{timestamp}|v1".encode("utf-8")
    return hashlib.sha256(payload).hexdigest()


def derive_spec(seed: str, timestamp: str, seed_label: str, lang_key: str) -> dict:
    lang = LANGUAGES[lang_key]
    rules = DEFAULT_VARIANT_RULES["dimensions"]
    pick = SeededChooser(seed, lang_key)

    def options(group: str, name: str, lang_override: bool = False) -> list:
        table = rules[group]
        if lang_override and group == "controlStyle":
            table = {**table, **rules["controlStyleByLanguage"][lang_key]}
        return table[name]["options"]

    def choose(group: str, name: str, lang_override: bool = False):
        return pick.choose(f"{group}.{name}", options(group, name, lang_override))

    # Palette: seed-driven hue, saturation, lightness and neutral temperature.
    accent_h = (choose("palette", "accentHue") + pick.randint("palette.accentHueJitter", -7, 7)) % 360
    secondary_h = (accent_h + choose("palette", "secondaryOffset")) % 360
    accent_s = choose("palette", "accentSaturation")
    accent_l = choose("palette", "accentLightness")
    secondary_s = choose("palette", "secondarySaturation")
    secondary_l = choose("palette", "secondaryLightness")
    bg_h = choose("palette", "backgroundHue")
    bg_s = choose("palette", "backgroundSaturation")
    bg_l = choose("palette", "backgroundLightness")
    surface_l = bg_l + pick.randint("palette.surfaceDelta", 5, 8)
    surface2_l = surface_l + pick.randint("palette.surface2Delta", 3, 6)
    border_strength = choose("interfaceStyle", "borderStrength")

    accent = hsl_to_hex(accent_h, accent_s, accent_l)
    accent2 = hsl_to_hex(secondary_h, secondary_s, secondary_l)
    bg = hsl_to_hex(bg_h, bg_s, bg_l)
    surface = hsl_to_hex(bg_h, bg_s, surface_l)
    surface2 = hsl_to_hex(bg_h, bg_s, surface2_l)
    text = "#F4F1EC"
    text_dim = "#B7B1A9"
    rec = "#FF4D4F"
    warn = "#F5A524"
    ok = "#4CD07D"

    # Layout: seed-driven density, safe area, rails, dock, readout and tool grid.
    density = choose("layout", "density")
    safe_area = choose("layout", "safeAreaDp")
    gap = choose("layout", "gapDp")
    rail_side = choose("layout", "railSide")
    readout_side = "right" if rail_side == "left" else "left"
    if lang_key == "hardware":
        rail_side = choose("hardware", "deckSide")
        readout_side = "right" if rail_side == "left" else "left"
    elif lang_key == "industrial":
        rail_side = choose("industrial", "gridSide")
        readout_side = "right" if rail_side == "left" else "left"
    parameter_panel_placement = None
    parameter_panel_size = None
    parameter_panel_style = None
    viewfinder_stage_rect = {"left": 0.0, "top": 0.0, "right": 1.0, "bottom": 1.0}
    if lang_key == "cinema":
        parameter_panel_placement = choose("cinema", "panelPlacement")
        parameter_panel_style = choose("cinema", "panelStyle")
        if parameter_panel_placement == "bottom":
            parameter_panel_size = choose("cinema", "panelSizeBottomDp")
            readout_side = "bottom"
            viewfinder_stage_rect = {"left": 0.0, "top": 0.0, "right": 1.0, "bottom": 1 - parameter_panel_size / 900}
        else:
            parameter_panel_size = choose("cinema", "panelSizeSideDp")
            readout_side = parameter_panel_placement
            rail_side = "right" if parameter_panel_placement == "left" else "left"
            if parameter_panel_placement == "left":
                viewfinder_stage_rect = {"left": parameter_panel_size / 1600, "top": 0.0, "right": 1.0, "bottom": 1.0}
            else:
                viewfinder_stage_rect = {"left": 0.0, "top": 0.0, "right": 1 - parameter_panel_size / 1600, "bottom": 1.0}
    bottom_dock = choose("layout", "bottomDockLayout")
    top_bar = choose("layout", "topBarLayout")
    readout_arrangement = choose("layout", "readoutArrangement")
    tool_count = choose("layout", "toolCount")
    tool_columns = choose("layout", "toolColumns")
    meter_layout = choose("layout", "meterLayout")

    # Control style: seed-driven geometry, surface, selection, press and labels.
    control_height = choose("controlStyle", "visualHeightDp", lang_override=True)
    control_radius = choose("controlStyle", "radiusDp", lang_override=True)
    panel_radius = max(control_radius, pick.choose("controlStyle.panelRadius", [4, 6, 8, 10, 12, 14, 16]))
    control_surface = choose("controlStyle", "surface")
    selected_expression = choose("controlStyle", "selectedExpression", lang_override=True)
    pressed_expression = choose("controlStyle", "pressedExpression")
    label_placement = choose("controlStyle", "labelPlacement")
    icon_style = choose("controlStyle", "iconStyle")
    hit_height = max(48, control_height)

    # Interface style: seed-driven texture, scrim, typography, motion and scene mood.
    texture = choose("interfaceStyle", "texture")
    scrim_strength = choose("interfaceStyle", "scrimStrength")
    glow = choose("interfaceStyle", "glow")
    font_scale = choose("interfaceStyle", "fontScale")
    font_family = choose("interfaceStyle", "fontFamily")
    scene_mood = choose("interfaceStyle", "sceneMood")
    readout_size = pick.choose("typography.readoutSize", [17, 18, 19, 20, 21, 22, 24])
    label_size = pick.choose("typography.labelSize", [9, 10, 11, 12])
    icon_size = pick.choose("typography.iconSize", [20, 21, 22, 23, 24])
    press_ms = choose("controlStyle", "pressMs")
    state_ms = choose("controlStyle", "stateMs")
    enter_ms = choose("controlStyle", "enterMs")

    # Language-specific variants remain inside each design language's grammar.
    language_variant = {}
    if lang_key == "cinema":
        language_variant = {
            "railMode": choose("cinema", "railMode"),
            "scrimMode": choose("cinema", "scrimMode"),
            "panelPlacement": parameter_panel_placement,
            "panelSizeDp": parameter_panel_size,
            "panelStyle": parameter_panel_style,
        }
    elif lang_key == "hardware":
        language_variant = {
            "deckColumns": choose("hardware", "deckColumns"),
            "dialPlacement": choose("hardware", "dialPlacement"),
            "keyStyle": choose("hardware", "keyStyle"),
            "lcdTint": choose("hardware", "lcdTint"),
        }
    else:
        language_variant = {
            "gridColumns": choose("industrial", "gridColumns"),
            "meterStyle": choose("industrial", "meterStyle"),
            "topBarCells": choose("industrial", "topBarCells"),
        }

    dial_value = round(pick.uniform("scene.dialValue", 0.2, 0.8), 3)
    scene_shift_x = pick.randint("scene.shiftX", -120, 120)
    scene_shift_y = pick.randint("scene.shiftY", -50, 50)

    colors = {
        "bg": bg,
        "surface": surface,
        "surface2": surface2,
        "text": text,
        "textDim": text_dim,
        "accent": accent,
        "accent2": accent2,
        "rec": rec,
        "warn": warn,
        "ok": ok,
        "border": rgba(text, border_strength),
    }

    spacing = {"xxs": 2, "xs": 4, "s": 8, "m": 12, "l": 16, "xl": 24, "xxl": 32}
    typography = {
        "fontFamily": font_family,
        "scale": font_scale,
        "labelSp": label_size,
        "bodySp": 13,
        "readoutSp": readout_size,
        "titleSp": 19,
        "iconSizePx": icon_size,
        "numericFont": "monospace",
    }

    layout = {
        "referenceViewportPx": [1600, 900],
        "safeAreaDp": safe_area,
        "gridUnitDp": 8,
        "gapDp": gap,
        "railSide": rail_side,
        "readoutSide": readout_side,
        "bottomDockLayout": bottom_dock,
        "topBarLayout": top_bar,
        "readoutArrangement": readout_arrangement,
        "toolCount": tool_count,
        "toolColumns": tool_columns,
        "meterLayout": meter_layout,
        "density": density,
        "texture": texture,
        "dialValue": dial_value,
        "parameterPanelPlacement": parameter_panel_placement,
        "parameterPanelSizeDp": parameter_panel_size,
        "parameterPanelStyle": parameter_panel_style,
        "viewfinderStageRectPct": viewfinder_stage_rect,
    }

    components = {
        "actionButton": {
            "visualHeightDp": control_height,
            "hitHeightDp": hit_height,
            "minHitWidthDp": 48,
            "radiusDp": control_radius,
            "surface": control_surface,
            "selectedExpression": selected_expression,
            "pressedExpression": pressed_expression,
            "labelPlacement": label_placement,
            "iconStyle": icon_style,
        },
        "readout": {
            "container": "reserved-panel" if lang_key == "cinema" else ("lcd" if lang_key == "hardware" else "grid-cell"),
            "labelSp": label_size,
            "valueSp": readout_size,
            "numericFont": "monospace",
            "alignment": "baseline",
            "arrangement": readout_arrangement,
        },
        "status": {
            "container": "none",
            "expression": "text + colored dot",
            "recColor": rec,
        },
        "primaryRecord": {
            "shape": "rectangle" if lang_key == "industrial" else "circle",
            "visualSizeDp": 48 if lang_key == "industrial" else 72,
            "hitSizeDp": 48 if lang_key == "industrial" else 72,
            "color": rec,
        },
        "toolRail": {
            "container": "none" if lang_key == "cinema" else ("physical-deck" if lang_key == "hardware" else "fixed-grid"),
            "itemCount": tool_count,
            "hitHeightDp": 48,
            "mode": language_variant.get("railMode", "fixed-grid"),
        },
    }

    interface_style = {
        "texture": texture,
        "scrimStrength": scrim_strength,
        "glow": glow,
        "fontFamily": font_family,
        "fontScale": font_scale,
        "borderStrength": border_strength,
        "sceneMood": scene_mood,
    }

    viewfinder_policy = {
        "primaryRegion": "center",
        "clearRectPct": {"left": 0.22, "top": 0.12, "right": 0.78, "bottom": 0.82},
        "targetMaxUiOcclusionPct": 30,
        "controlZones": ["top", "left", "right", "bottom"],
        "reservedPanel": {
            "placement": parameter_panel_placement,
            "sizeDp": parameter_panel_size,
            "style": parameter_panel_style,
            "outsideViewfinder": True,
        },
        "stageRectPct": viewfinder_stage_rect,
        "rules": [
            "No interactive control may intrude into the central clear rectangle.",
            "Top bar, side rails and bottom dock must remain inside their assigned edge zones.",
            "Expanded bottom docks must use a four-column grid so no control wraps to a second row.",
            "Primary record action must remain fully visible and unobstructed.",
            "Readouts must not cover the subject or the central practice area.",
            "Cinema parameter panel must be laid out outside the viewfinder stage, never overlaid on it.",
        ],
    }

    variant_payload = json.dumps(
        {"layout": layout, "control": components["actionButton"], "interface": interface_style, "language": language_variant},
        ensure_ascii=False,
        sort_keys=True,
    )
    variant_id = hashlib.sha256(f"{seed}|{lang_key}|{variant_payload}".encode("utf-8")).hexdigest()[:12]
    layout["variantId"] = variant_id

    seed_impact = {
        "dimensions": ["palette", "layout", "controlStyle", "interfaceStyle", "typography", "motion", "scene", "languageVariant"],
        "selected": {
            "layout": {k: layout[k] for k in ["density", "safeAreaDp", "gapDp", "railSide", "readoutSide", "bottomDockLayout", "topBarLayout", "readoutArrangement", "toolCount", "toolColumns", "meterLayout", "parameterPanelPlacement", "parameterPanelSizeDp", "parameterPanelStyle", "viewfinderStageRectPct"]},
            "controlStyle": components["actionButton"],
            "interfaceStyle": interface_style,
            "typography": typography,
            "motionMs": {"press": press_ms, "state": state_ms, "enter": enter_ms},
            "languageVariant": language_variant,
        },
        "rulesVersion": DEFAULT_VARIANT_RULES["version"],
        "selection": DEFAULT_VARIANT_RULES["selection"],
    }

    compose_mapping = {
        "screen": "CameraScreen",
        "hudLayer": "HudLayer",
        "tokens": {
            "color": "WotaColor",
            "spacing": "WotaSpace",
            "shape": "WotaShape",
            "type": "WotaType",
        },
        "variant": "layout + components.actionButton + interfaceStyle + languageVariant",
        "viewfinderPolicy": "Keep central clearRect free of controls; enforce edge zones and occlusion budget",
        "parameterPanel": "Row/Column layout: viewfinder stage weight(1f) + reserved parameter panel; never overlay",
        "components": {
            "actionButton": "Box/Row + Modifier.sizeIn(minHeight=48.dp) + clickable; apply surface/selected/pressed variant",
            "readout": "Column(Text(label), Text(value, MonoStyle)); apply arrangement variant",
            "status": "Row(Box(8.dp dot), Text(status))",
            "primaryRecord": "Box(size(72.dp)) + CircleShape + clickable; industrial uses rectangular grid cell",
            "toolRail": "Column/Row/Grid of fixed 48dp hit targets; apply languageVariant",
        },
        "doNotPort": ["review header", "spec drawer", "page background outside app viewport"],
    }

    spec = {
        "schema": SCHEMA,
        "id": f"{lang_key}-{seed_label.lower()}-{seed[:8]}",
        "language": {"key": lang_key, "name": lang["name"], "en": lang["en"], "description": lang["description"]},
        "seedLabel": seed_label,
        "seed": seed,
        "timestamp": timestamp,
        "frontend": "dependency-free HTML/CSS/JavaScript",
        "variantId": variant_id,
        "seedImpact": seed_impact,
        "comparisonPolicy": COMPARISON_POLICY,
        "tokens": {
            "color": colors,
            "colorArgb": {
                "bg": argb(bg),
                "surface": argb(surface),
                "surface2": argb(surface2),
                "text": argb(text),
                "textDim": argb(text_dim),
                "accent": argb(accent),
                "accent2": argb(accent2),
                "rec": argb(rec),
                "warn": argb(warn),
                "ok": argb(ok),
                "border": argb(text, border_strength),
            },
            "spacingDp": spacing,
            "radiusDp": {"control": control_radius, "panel": panel_radius, "circle": 999},
            "typography": typography,
            "motionMs": {"press": press_ms, "state": state_ms, "enter": enter_ms},
        },
        "layout": layout,
        "components": components,
        "interfaceStyle": interface_style,
        "languageVariant": language_variant,
        "viewfinderPolicy": viewfinder_policy,
        "states": ["default", "selected", "pressed", "disabled", "recording"],
        "composeMapping": compose_mapping,
        "scene": {
            "mood": scene_mood,
            "accent": accent,
            "accent2": accent2,
            "glow": glow,
            "shiftX": scene_shift_x,
            "shiftY": scene_shift_y,
        },
    }
    return spec


def icon(name: str, cls: str = "icon") -> str:
    return f'<svg class="{cls}" aria-hidden="true"><use href="#i-{name}"></use></svg>'


def scene_svg(spec: dict) -> str:
    s = spec["scene"]
    accent = s["accent"]
    accent2 = s["accent2"]
    sx = s["shiftX"]
    sy = s["shiftY"]
    glow = s["glow"]
    return f'''
<svg class="scene" viewBox="0 0 1600 720" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
  <defs>
    <linearGradient id="scene-bg" x1="0" y1="0" x2="1" y2="1">
      <stop offset="0" stop-color="#050607"/>
      <stop offset="0.55" stop-color="#0B0D10"/>
      <stop offset="1" stop-color="#030405"/>
    </linearGradient>
    <radialGradient id="spot-a">
      <stop offset="0" stop-color="{accent}" stop-opacity="{0.42 + glow}"/>
      <stop offset="0.45" stop-color="{accent}" stop-opacity="0.12"/>
      <stop offset="1" stop-color="{accent}" stop-opacity="0"/>
    </radialGradient>
    <radialGradient id="spot-b">
      <stop offset="0" stop-color="{accent2}" stop-opacity="{0.32 + glow}"/>
      <stop offset="0.5" stop-color="{accent2}" stop-opacity="0.08"/>
      <stop offset="1" stop-color="{accent2}" stop-opacity="0"/>
    </radialGradient>
    <filter id="blur-40"><feGaussianBlur stdDeviation="40"/></filter>
    <filter id="blur-16"><feGaussianBlur stdDeviation="16"/></filter>
    <linearGradient id="floor" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#111418"/>
      <stop offset="1" stop-color="#050607"/>
    </linearGradient>
  </defs>
  <rect width="1600" height="720" fill="url(#scene-bg)"/>
  <ellipse cx="{430 + sx}" cy="{250 + sy}" rx="360" ry="300" fill="url(#spot-a)" filter="url(#blur-40)"/>
  <ellipse cx="{1190 + sx}" cy="{330 + sy}" rx="330" ry="260" fill="url(#spot-b)" filter="url(#blur-40)"/>
  <path d="M0 520 L1600 470 L1600 720 L0 720 Z" fill="url(#floor)"/>
  <g opacity="0.35" stroke="#8FA0B5" stroke-width="2">
    <path d="M80 0 L80 520"/>
    <path d="M1520 0 L1520 500"/>
    <path d="M0 120 L1600 90"/>
  </g>
  <g filter="url(#blur-16)">
    <ellipse cx="{760 + sx}" cy="390" rx="120" ry="210" fill="#090A0C"/>
    <circle cx="{765 + sx}" cy="205" r="58" fill="#0B0C0E"/>
    <path d="M{680 + sx} 410 Q{760 + sx} 330 {850 + sx} 410 L900 720 L620 720 Z" fill="#070809"/>
  </g>
  <g opacity="0.9">
    <path d="M{560 + sx} 500 L{610 + sx} 260" stroke="{accent}" stroke-width="9" stroke-linecap="round" filter="url(#blur-16)"/>
    <path d="M{560 + sx} 500 L{610 + sx} 260" stroke="{accent}" stroke-width="3" stroke-linecap="round"/>
    <path d="M{980 + sx} 470 L{930 + sx} 220" stroke="{accent2}" stroke-width="8" stroke-linecap="round" filter="url(#blur-16)"/>
    <path d="M{980 + sx} 470 L{930 + sx} 220" stroke="{accent2}" stroke-width="3" stroke-linecap="round"/>
  </g>
  <rect width="1600" height="720" fill="none" stroke="#FFFFFF" stroke-opacity="0.04" stroke-width="2"/>
</svg>
'''


def dial_svg(spec: dict) -> str:
    accent = spec["tokens"]["color"]["accent"]
    dim = spec["tokens"]["color"]["textDim"]
    value = spec["layout"]["dialValue"]
    ticks = []
    for i in range(25):
        angle = -120 + i * 10
        import math

        rad = math.radians(angle)
        r1 = 82 if i % 4 else 74
        r2 = 90
        x1 = 100 + math.cos(rad) * r1
        y1 = 100 + math.sin(rad) * r1
        x2 = 100 + math.cos(rad) * r2
        y2 = 100 + math.sin(rad) * r2
        opacity = 0.9 if i % 4 == 0 else 0.35
        ticks.append(
            f'<line x1="{x1:.2f}" y1="{y1:.2f}" x2="{x2:.2f}" y2="{y2:.2f}" stroke="{dim}" stroke-opacity="{opacity}" stroke-width="{2 if i % 4 == 0 else 1}"/>'
        )
    needle_angle = -120 + value * 240
    rad = math.radians(needle_angle)
    nx = 100 + math.cos(rad) * 62
    ny = 100 + math.sin(rad) * 62
    return f'''
<svg class="dial-svg" viewBox="0 0 200 200" aria-hidden="true">
  <circle cx="100" cy="100" r="96" fill="#0A0C0E" stroke="{dim}" stroke-opacity="0.35"/>
  <circle cx="100" cy="100" r="70" fill="#111418" stroke="{accent}" stroke-opacity="0.35"/>
  {''.join(ticks)}
  <line x1="100" y1="100" x2="{nx:.2f}" y2="{ny:.2f}" stroke="{accent}" stroke-width="4" stroke-linecap="round"/>
  <circle cx="100" cy="100" r="8" fill="{accent}"/>
  <text x="100" y="154" text-anchor="middle" fill="{dim}" font-size="10" font-family="monospace" letter-spacing="2">EXPOSURE</text>
</svg>
'''


def level_svg(spec: dict) -> str:
    accent = spec["tokens"]["color"]["accent"]
    dim = spec["tokens"]["color"]["textDim"]
    return f'''
<svg class="level-svg" viewBox="0 0 220 54" aria-hidden="true">
  <rect x="1" y="1" width="218" height="52" fill="#0A0C0E" stroke="{dim}" stroke-opacity="0.35"/>
  <line x1="110" y1="8" x2="110" y2="46" stroke="{accent}" stroke-width="2"/>
  <line x1="20" y1="27" x2="200" y2="27" stroke="{dim}" stroke-opacity="0.45"/>
  <circle cx="110" cy="27" r="8" fill="{accent}"/>
  <text x="12" y="18" fill="{dim}" font-size="8" font-family="monospace">L</text>
  <text x="202" y="18" fill="{dim}" font-size="8" font-family="monospace">R</text>
</svg>
'''


def safe_guides() -> str:
    return '''
<div class="safe-guides" aria-hidden="true">
  <div class="guide-v"></div><div class="guide-h"></div>
  <span class="guide-label">SAFE AREA</span>
</div>
'''


def render_cinema(spec: dict) -> str:
    layout = spec["layout"]
    variant = spec["languageVariant"]
    rail_side = layout["railSide"]
    rail_mode = variant["railMode"]
    panel_placement = variant["panelPlacement"]
    panel_style = variant["panelStyle"]
    all_tools = [
        ("grid", "参考线", True),
        ("curve", "曲线", False),
        ("monitor", "监看", False),
        ("glow", "光晕", False),
        ("tone", "色调", False),
        ("echo", "残影", False),
    ]
    tools = all_tools[: layout["toolCount"]]

    def tool_content(name: str, label: str) -> str:
        if rail_mode == "icon-only":
            return icon(name)
        if rail_mode == "text-only":
            return f"<span>{label}</span>"
        return f"{icon(name)}<span>{label}</span>"

    rail_html = "".join(
        f'<button class="rail-item {"selected" if selected else ""}" data-component="ToolButton" data-state="{"selected" if selected else "default"}">{tool_content(name, label)}</button>'
        for name, label, selected in tools
    )
    return f'''
<div class="app-ui cinema panel-{panel_placement} panel-style-{panel_style}" data-language="cinema">
  <div class="viewfinder-stage" data-component="ViewfinderStage">
    {scene_svg(spec)}
  </div>
  <div class="cinema-stage-ui">
    <div class="scrim top"></div><div class="scrim bottom"></div>
    <div class="scrim left"></div><div class="scrim right"></div>
    {safe_guides()}
    <div class="cinema-top left topbar-{layout["topBarLayout"]}">
      <div class="res-readout" data-component="Readout">1920×1080 <span>16:9</span></div>
    </div>
    <div class="cinema-top right topbar-{layout["topBarLayout"]}">
      <div class="rec-status" data-component="Status"><span class="rec-dot"></span>REC <span class="timecode">00:12</span></div>
      <button class="bare-icon" data-component="ActionButton" aria-label="媒体库">{icon("gallery")}</button>
      <button class="bare-icon" data-component="ActionButton" aria-label="设置">{icon("settings")}</button>
    </div>
    <div class="cinema-rail {rail_side}" data-component="ToolRail">
      {rail_html}
    </div>
    <div class="cinema-status" data-component="Status"><span class="status-dot"></span>已回正</div>
    <div class="cinema-bottom dock-{layout["bottomDockLayout"]}" data-component="BottomDock">
      <div class="bitrate" data-component="Readout">5M <span>码率</span></div>
      <button class="gallery-thumb" data-component="ActionButton" aria-label="媒体库"><span></span></button>
      <button class="shutter" data-component="PrimaryRecord" aria-label="开始录制"><span></span></button>
      <button class="lens-selector" data-component="ActionButton" data-state="selected">广角 <small>13mm</small></button>
    </div>
  </div>
  <aside class="parameter-panel" data-component="ParameterPanel">
    <div class="panel-label"><span>PARAMETERS</span><b>04</b></div>
    <div class="cinema-readouts arrangement-{layout["readoutArrangement"]}" data-component="ReadoutGroup">
      <div class="readout"><span>快门</span><strong>1/24</strong></div>
      <div class="readout"><span>ISO</span><strong>400</strong></div>
      <div class="readout"><span>EV</span><strong>+0.3</strong></div>
      <div class="readout"><span>帧率</span><strong>24※</strong></div>
    </div>
  </aside>
</div>
'''


def render_hardware(spec: dict) -> str:
    layout = spec["layout"]
    variant = spec["languageVariant"]
    all_tools = [
        ("grid", "REF", True),
        ("curve", "RGB", False),
        ("monitor", "MON", False),
        ("glow", "GLOW", False),
        ("focus", "AF", False),
        ("flash", "FLASH", False),
        ("tone", "TONE", False),
        ("echo", "ECHO", False),
    ]
    tools = all_tools[: layout["toolCount"]]
    tool_html = "".join(
        f'<button class="hw-key {"selected" if selected else ""}" data-component="HardwareKey" data-state="{"selected" if selected else "default"}">{icon(name)}<span>{label}</span></button>'
        for name, label, selected in tools
    )
    return f'''
<div class="app-ui hardware" data-language="hardware">
  {scene_svg(spec)}
  <div class="hw-vignette"></div>
  {safe_guides()}
  <div class="hw-topbar topbar-{layout["topBarLayout"]}" data-component="TopBar">
    <div class="hw-brand">WOTA<span>/</span>CAM</div>
    <div class="hw-status-cell"><span class="led"></span>REC <b>00:12</b></div>
    <div class="hw-status-cell">1920×1080 <b>24p</b></div>
    <button class="hw-key small" data-component="HardwareKey" aria-label="设置">{icon("settings")}</button>
  </div>
  <div class="hw-left-deck deck-{variant["deckColumns"]} {layout["railSide"]}" data-component="HardwareDeck">
    <div class="hw-deck-label">TOOL BANK</div>
    {tool_html}
  </div>
  <div class="hw-right-cluster dial-{variant["dialPlacement"]} {layout["readoutSide"]}" data-component="InstrumentCluster">
    <div class="hw-dial">{dial_svg(spec)}</div>
    <div class="hw-lcd"><span>SHUTTER</span><strong>1/24</strong></div>
    <div class="hw-lcd-row">
      <div class="hw-lcd"><span>ISO</span><strong>400</strong></div>
      <div class="hw-lcd"><span>EV</span><strong>+0.3</strong></div>
    </div>
    <div class="hw-level">{level_svg(spec)}</div>
  </div>
  <div class="hw-bottom-deck dock-{layout["bottomDockLayout"]}" data-component="BottomDock">
    <button class="hw-gallery" data-component="HardwareKey" aria-label="媒体库"><span></span></button>
    <button class="hw-shutter" data-component="PrimaryRecord" aria-label="开始录制"><span></span></button>
    <div class="hw-rocker" data-component="SegmentedControl">
      <button class="selected" data-state="selected">广角</button>
      <button data-state="default">长焦</button>
    </div>
    <div class="hw-audio" data-component="Readout"><span>AUDIO</span><b>40%</b></div>
  </div>
</div>
'''


def render_industrial(spec: dict) -> str:
    layout = spec["layout"]
    variant = spec["languageVariant"]
    all_tools = [
        ("01", "REF", True),
        ("02", "RGB", False),
        ("03", "MON", False),
        ("04", "GLOW", False),
        ("05", "AF", False),
        ("06", "FLASH", False),
        ("07", "TONE", False),
        ("08", "ECHO", False),
    ]
    tools = all_tools[: layout["toolCount"]]
    tool_html = "".join(
        f'<button class="ind-cell tool {"selected" if selected else ""}" data-component="GridButton" data-state="{"selected" if selected else "default"}"><b>{code}</b><span>{label}</span></button>'
        for code, label, selected in tools
    )

    top_all = [
        ("RES", "1920×1080", False),
        ("FPS", "24※", False),
        ("BITRATE", "5M", False),
        ("REC", "00:12:08", True),
        ("AUDIO", "40%", False),
    ]
    if variant["topBarCells"] == 3:
        top_cells = [top_all[0], top_all[1], top_all[3]]
    elif variant["topBarCells"] == 4:
        top_cells = [top_all[0], top_all[1], top_all[2], top_all[3]]
    else:
        top_cells = top_all
    top_html = "".join(
        f'<div class="ind-cell {"rec-cell" if is_rec else ""}"><span>{"● " if is_rec else ""}{label}</span><b>{value}</b></div>'
        for label, value, is_rec in top_cells
    )

    if variant["meterStyle"] == "segmented":
        meter_html = '<div class="meter segmented"><i style="width:72%"></i></div>'
    elif variant["meterStyle"] == "needle":
        meter_html = '<div class="meter needle"><i style="left:72%"></i></div>'
    else:
        meter_html = '<div class="meter"><i style="width:72%"></i></div>'

    return f'''
<div class="app-ui industrial" data-language="industrial">
  {scene_svg(spec)}
  <div class="ind-veil"></div>
  {safe_guides()}
  <div class="ind-top-grid cells-{variant["topBarCells"]}" data-component="StatusGrid">
    {top_html}
  </div>
  <div class="ind-left-grid grid-{variant["gridColumns"]} {layout["railSide"]}" data-component="ToolGrid">
    <div class="ind-cell section-cell"><span>TOOL BANK</span><b>{len(tools):02d}</b></div>
    {tool_html}
  </div>
  <div class="ind-right-grid meters-{layout["meterLayout"]} {layout["readoutSide"]}" data-component="MeterGrid">
    <div class="ind-cell wide"><span>AUDIO L/R</span>{meter_html}</div>
    <div class="ind-cell"><span>LEVEL</span><b>0.0°</b></div>
    <div class="ind-cell"><span>SHUTTER</span><b>1/24</b></div>
    <div class="ind-cell"><span>ISO</span><b>400</b></div>
    <div class="ind-cell"><span>EV</span><b>+0.3</b></div>
    <div class="ind-cell"><span>WB</span><b>AUTO</b></div>
  </div>
  <div class="ind-bottom-grid dock-{layout["bottomDockLayout"]}" data-component="ControlStrip">
    <div class="ind-cell"><span>STORAGE</span><b>82%</b></div>
    <button class="ind-cell" data-component="GridButton"><span>GALLERY</span><b>012</b></button>
    <button class="ind-cell rec-cell" data-component="PrimaryRecord"><span>● RECORD</span><b>START</b></button>
    <button class="ind-cell selected" data-component="GridButton" data-state="selected"><span>LENS</span><b>WIDE</b></button>
  </div>
</div>
'''


COMMON_CSS = r'''
* { box-sizing: border-box; }
html, body { height: 100%; }
body {
  margin: 0;
  background: #0A0C0F;
  color: #EDE9E3;
  font-family: Inter, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif;
  overflow-x: hidden;
}
button { font: inherit; color: inherit; border: 0; background: none; cursor: pointer; }
button:focus-visible { outline: 2px solid var(--accent); outline-offset: 3px; }
.icon { width: var(--icon-size); height: var(--icon-size); fill: none; stroke: currentColor; stroke-width: 1.7; stroke-linecap: round; stroke-linejoin: round; flex: none; }
.review-shell { min-height: 100vh; display: flex; flex-direction: column; }
.review-header {
  display: flex; align-items: flex-end; justify-content: space-between; gap: 24px;
  padding: 22px 28px 16px; border-bottom: 1px solid rgba(255,255,255,.08);
  background: linear-gradient(180deg, #111419, #0A0C0F);
}
.eyebrow { color: #8D959F; font-size: 11px; letter-spacing: .16em; text-transform: uppercase; }
.review-header h1 { margin: 6px 0 4px; font-size: 22px; font-weight: 650; letter-spacing: -.02em; }
.review-header p { margin: 0; color: #8D959F; font: 11px/1.6 ui-monospace, SFMono-Regular, Consolas, monospace; }
.review-actions { display: flex; gap: 8px; flex: none; }
.review-actions button {
  min-height: 38px; padding: 0 14px; border: 1px solid rgba(255,255,255,.14);
  border-radius: 6px; background: #15191F; color: #D7D9DD; font-size: 12px;
}
.review-actions button:hover { border-color: rgba(255,255,255,.28); background: #1B2027; }
.viewport-wrap { flex: 1; display: grid; place-items: center; padding: 24px; }
.viewport {
  position: relative; width: min(1280px, 96vw); aspect-ratio: 16 / 9; overflow: hidden;
  border-radius: 10px; background: #000; border: 1px solid rgba(255,255,255,.12);
  box-shadow: 0 30px 90px rgba(0,0,0,.55), 0 0 0 8px rgba(255,255,255,.02);
}
.review-footer { padding: 12px 28px 18px; color: #707783; font-size: 11px; display: flex; justify-content: space-between; gap: 16px; }
.scene { position: absolute; inset: 0; width: 100%; height: 100%; }
.app-ui { position: absolute; inset: 0; color: var(--text); user-select: none; }
.scrim { position: absolute; left: 0; right: 0; pointer-events: none; }
.safe-guides { position: absolute; inset: var(--edge); border: 1px dashed rgba(255,255,255,.42); display: none; pointer-events: none; z-index: 50; }
body.show-guides .safe-guides { display: block; }
.guide-v { position: absolute; left: 50%; top: 0; bottom: 0; border-left: 1px dashed rgba(255,255,255,.22); }
.guide-h { position: absolute; top: 50%; left: 0; right: 0; border-top: 1px dashed rgba(255,255,255,.22); }
.guide-label { position: absolute; left: 6px; top: 6px; color: rgba(255,255,255,.65); font: 9px ui-monospace, monospace; letter-spacing: .12em; }
.spec-drawer {
  position: fixed; z-index: 100; top: 0; right: 0; bottom: 0; width: min(620px, 94vw);
  background: #0E1116; border-left: 1px solid rgba(255,255,255,.14); box-shadow: -30px 0 80px rgba(0,0,0,.55);
  transform: translateX(102%); transition: transform .18s ease; display: flex; flex-direction: column;
}
.spec-drawer.open { transform: translateX(0); }
.spec-head { padding: 18px 20px; border-bottom: 1px solid rgba(255,255,255,.1); display: flex; justify-content: space-between; align-items: center; }
.spec-head h2 { margin: 0; font-size: 16px; }
.spec-head button { width: 36px; height: 36px; border-radius: 6px; background: #1A1F26; }
.spec-body { overflow: auto; padding: 18px 20px 28px; }
.spec-body p { color: #AAB0B8; font-size: 12px; line-height: 1.7; }
.spec-body pre { margin: 0; padding: 16px; background: #080A0D; border: 1px solid rgba(255,255,255,.08); border-radius: 6px; color: #C9D1DC; font: 11px/1.55 ui-monospace, SFMono-Regular, Consolas, monospace; white-space: pre-wrap; }
body.embed .review-header, body.embed .review-footer { display: none; }
body.embed .viewport-wrap { padding: 0; display: block; }
body.embed .viewport { width: 100vw; height: 100vh; aspect-ratio: auto; border: 0; border-radius: 0; box-shadow: none; }
'''

CINEMA_CSS = r'''
.cinema .scrim.top { top: 0; height: 24%; background: linear-gradient(180deg, rgba(0,0,0,.62), transparent); }
.cinema .scrim.bottom { bottom: 0; height: 28%; background: linear-gradient(0deg, rgba(0,0,0,.72), transparent); }
.cinema-top { position: absolute; top: var(--edge); display: flex; align-items: center; gap: 6px; }
.cinema-top.left { left: var(--edge); }
.cinema-top.right { right: var(--edge); }
.res-readout { font: 600 13px/1 ui-monospace, SFMono-Regular, Consolas, monospace; letter-spacing: .04em; text-shadow: 0 1px 8px #000; }
.res-readout span { margin-left: 8px; color: var(--text-dim); font-weight: 400; }
.rec-status { display: flex; align-items: center; gap: 8px; margin-right: 8px; font: 600 12px/1 ui-monospace, SFMono-Regular, Consolas, monospace; letter-spacing: .1em; text-shadow: 0 1px 8px #000; }
.rec-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--rec); box-shadow: 0 0 14px var(--rec); }
.timecode { color: var(--text); letter-spacing: .04em; }
.bare-icon { width: 48px; height: 48px; display: grid; place-items: center; border-radius: var(--radius-control); color: rgba(255,255,255,.86); }
.bare-icon:hover { background: rgba(255,255,255,.08); }
.bare-icon:active { background: rgba(255,255,255,.14); transform: scale(.97); }
.cinema-rail { position: absolute; top: 50%; transform: translateY(-50%); display: flex; flex-direction: column; gap: var(--gap); }
.cinema-rail.left { left: var(--edge); }
.cinema-rail.right { right: var(--edge); }
.rail-item { position: relative; width: 58px; min-height: 48px; display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 3px; color: var(--text-dim); border-radius: var(--radius-control); text-shadow: 0 1px 6px #000; }
.rail-item span { font-size: var(--label-size); letter-spacing: .04em; }
.rail-item:hover { color: var(--text); background: rgba(255,255,255,.05); }
.rail-item.selected { color: var(--accent); }
.rail-item.selected::before { content: ""; position: absolute; left: -7px; top: 12px; bottom: 12px; width: 2px; background: var(--accent); box-shadow: 0 0 10px var(--accent); }
.cinema-rail.right .rail-item.selected::before { left: auto; right: -7px; }
.cinema-readouts { position: absolute; top: 50%; transform: translateY(-50%); display: flex; flex-direction: column; gap: calc(var(--gap) + 4px); min-width: 132px; }
.cinema-readouts.left { left: calc(var(--edge) + 76px); align-items: flex-start; }
.cinema-readouts.right { right: var(--edge); align-items: flex-end; text-align: right; }
.readout { display: flex; align-items: baseline; gap: 12px; text-shadow: 0 1px 8px #000; }
.cinema-readouts.right .readout { flex-direction: row-reverse; }
.readout span { color: var(--text-dim); font-size: var(--label-size); letter-spacing: .1em; }
.readout strong { font: 600 var(--readout-size)/1 ui-monospace, SFMono-Regular, Consolas, monospace; letter-spacing: -.02em; }
.cinema-status { position: absolute; right: var(--edge); bottom: calc(var(--edge) + 86px); display: flex; align-items: center; gap: 7px; color: var(--text-dim); font-size: 11px; letter-spacing: .06em; text-shadow: 0 1px 6px #000; }
.status-dot { width: 6px; height: 6px; border-radius: 50%; background: var(--ok); }
.cinema-bottom { position: absolute; left: var(--edge); right: var(--edge); bottom: var(--edge); display: flex; align-items: center; justify-content: space-between; }
.bitrate { font: 600 15px/1 ui-monospace, SFMono-Regular, Consolas, monospace; text-shadow: 0 1px 8px #000; }
.bitrate span { margin-left: 6px; color: var(--text-dim); font: 400 10px/1 sans-serif; letter-spacing: .08em; }
.gallery-thumb { width: 48px; height: 48px; display: grid; place-items: center; border: 1px solid rgba(255,255,255,.5); border-radius: var(--radius-control); background: linear-gradient(135deg, rgba(255,255,255,.16), rgba(0,0,0,.35)); overflow: hidden; }
.gallery-thumb span { width: 30px; height: 22px; border: 1px solid rgba(255,255,255,.55); background: linear-gradient(135deg, var(--accent2), transparent 60%), #111; opacity: .85; }
.shutter { width: 72px; height: 72px; display: grid; place-items: center; border: 3px solid rgba(255,255,255,.9); border-radius: 50%; background: rgba(0,0,0,.18); box-shadow: 0 4px 22px rgba(0,0,0,.45); }
.shutter span { width: 54px; height: 54px; border-radius: 50%; background: var(--rec); box-shadow: inset 0 0 0 1px rgba(255,255,255,.2); }
.shutter:active { transform: scale(.96); }
.lens-selector { min-width: 76px; min-height: 48px; padding: 6px 2px 4px; border-bottom: 1px solid var(--accent); text-align: center; font-size: 13px; text-shadow: 0 1px 8px #000; }
.lens-selector small { display: block; margin-top: 2px; color: var(--text-dim); font: 10px ui-monospace, monospace; }
'''

HARDWARE_CSS = r'''
.hardware .hw-vignette { position: absolute; inset: 0; pointer-events: none; box-shadow: inset 0 0 140px rgba(0,0,0,.55); }
.hw-topbar { position: absolute; top: 0; left: 0; right: 0; height: 64px; display: flex; align-items: center; gap: 10px; padding: 0 var(--edge); background: linear-gradient(180deg, #1A1D21, #0B0D10); border-bottom: 1px solid rgba(255,255,255,.16); box-shadow: 0 8px 24px rgba(0,0,0,.35); }
.hw-brand { margin-right: auto; font: 700 14px ui-monospace, monospace; letter-spacing: .18em; color: #D9D5CE; }
.hw-brand span { color: var(--accent); }
.hw-status-cell { height: 36px; display: flex; align-items: center; gap: 8px; padding: 0 12px; border: 1px solid rgba(255,255,255,.18); border-radius: var(--radius-control); background: linear-gradient(180deg, #24282D, #111418); box-shadow: inset 0 1px 0 rgba(255,255,255,.08), 0 2px 4px rgba(0,0,0,.35); font: 11px ui-monospace, monospace; letter-spacing: .06em; }
.hw-status-cell b { color: var(--accent); font-weight: 600; }
.led { width: 7px; height: 7px; border-radius: 50%; background: var(--rec); box-shadow: 0 0 10px var(--rec); }
.hw-key { min-width: 64px; height: var(--control-h); display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; border: 1px solid rgba(255,255,255,.2); border-radius: var(--radius-control); background: linear-gradient(180deg, #30353B, #171A1E); box-shadow: inset 0 1px 0 rgba(255,255,255,.12), 0 3px 0 #050607, 0 5px 10px rgba(0,0,0,.4); color: #C9C6C0; }
.hw-key span { font: 9px ui-monospace, monospace; letter-spacing: .08em; }
.hw-key.small { min-width: 48px; width: 48px; }
.hw-key:hover { color: #fff; border-color: rgba(255,255,255,.34); }
.hw-key:active { transform: translateY(2px); box-shadow: inset 0 1px 0 rgba(255,255,255,.08), 0 1px 0 #050607; }
.hw-key.selected { color: var(--accent); border-color: var(--accent); box-shadow: inset 0 0 0 1px var(--accent), inset 0 1px 0 rgba(255,255,255,.12), 0 3px 0 #050607, 0 0 16px rgba(0,0,0,.35); }
.hw-left-deck { position: absolute; left: var(--edge); top: 86px; display: grid; grid-template-columns: repeat(2, 68px); gap: 10px; }
.hw-deck-label { grid-column: 1 / -1; color: #8E949B; font: 9px ui-monospace, monospace; letter-spacing: .18em; margin-bottom: 2px; }
.hw-right-cluster { position: absolute; right: var(--edge); top: 86px; width: 224px; display: grid; gap: 8px; }
.hw-dial { width: 200px; height: 200px; margin: 0 auto; filter: drop-shadow(0 12px 20px rgba(0,0,0,.55)); }
.dial-svg { width: 100%; height: 100%; }
.hw-lcd { min-height: 52px; padding: 8px 10px; border: 1px solid rgba(255,255,255,.18); border-radius: var(--radius-control); background: linear-gradient(180deg, #071613, #0A0D0C); box-shadow: inset 0 0 18px rgba(0,0,0,.75), 0 2px 0 rgba(255,255,255,.05); font-family: ui-monospace, SFMono-Regular, Consolas, monospace; }
.hw-lcd span { display: block; color: #6F8F86; font-size: 8px; letter-spacing: .16em; }
.hw-lcd strong { display: block; margin-top: 3px; color: #C8F5E8; font-size: 22px; line-height: 1; letter-spacing: .02em; text-shadow: 0 0 10px rgba(76,208,125,.25); }
.hw-lcd-row { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; }
.hw-level { opacity: .92; }
.level-svg { width: 100%; height: auto; display: block; }
.hw-bottom-deck { position: absolute; left: var(--edge); right: var(--edge); bottom: var(--edge); display: flex; align-items: center; justify-content: space-between; }
.hw-gallery { width: 52px; height: 48px; display: grid; place-items: center; border: 1px solid rgba(255,255,255,.24); border-radius: var(--radius-control); background: linear-gradient(180deg, #2A2F35, #111418); box-shadow: 0 3px 0 #050607; }
.hw-gallery span { width: 32px; height: 24px; border: 1px solid rgba(255,255,255,.5); background: linear-gradient(135deg, var(--accent2), transparent 65%), #0B0D10; }
.hw-shutter { width: 76px; height: 76px; display: grid; place-items: center; border: 4px solid #2B2F34; border-radius: 50%; background: radial-gradient(circle at 35% 30%, #4A5057, #171A1E 70%); box-shadow: 0 5px 0 #050607, 0 10px 22px rgba(0,0,0,.55), inset 0 1px 0 rgba(255,255,255,.18); }
.hw-shutter span { width: 50px; height: 50px; border-radius: 50%; background: radial-gradient(circle at 35% 30%, #FF7A7C, var(--rec) 65%); box-shadow: inset 0 0 0 1px rgba(255,255,255,.25); }
.hw-shutter:active { transform: translateY(2px); }
.hw-rocker { display: flex; padding: 3px; border: 1px solid rgba(255,255,255,.18); border-radius: var(--radius-control); background: #0B0D10; box-shadow: inset 0 2px 6px rgba(0,0,0,.7); }
.hw-rocker button { min-width: 64px; height: 38px; border-radius: calc(var(--radius-control) - 2px); color: #8F959C; font-size: 12px; }
.hw-rocker button.selected { color: #111; background: linear-gradient(180deg, #E6E2DB, #B9B4AC); box-shadow: 0 1px 3px rgba(0,0,0,.5); }
.hw-audio { min-width: 92px; font-family: ui-monospace, monospace; text-align: right; }
.hw-audio span { display: block; color: #8F959C; font-size: 8px; letter-spacing: .16em; }
.hw-audio b { color: var(--accent); font-size: 20px; }
'''

INDUSTRIAL_CSS = r'''
.industrial { font-family: ui-monospace, SFMono-Regular, Consolas, "Liberation Mono", monospace; }
.industrial .ind-veil { position: absolute; inset: 0; background: rgba(0,0,0,.28); pointer-events: none; }
.ind-top-grid { position: absolute; top: 0; left: 0; right: 0; display: grid; grid-template-columns: 2fr 1fr 1fr 2fr; border-bottom: 1px solid var(--border); background: rgba(6,8,10,.86); }
.ind-cell { min-height: 46px; padding: 7px 10px; border-right: 1px solid var(--border); border-bottom: 1px solid var(--border); background: rgba(10,12,15,.9); color: var(--text); text-align: left; }
.ind-cell:last-child { border-right: 0; }
.ind-cell span { display: block; color: var(--text-dim); font-size: var(--label-size); letter-spacing: .12em; }
.ind-cell b { display: block; margin-top: 3px; font-size: 13px; font-weight: 600; letter-spacing: .02em; }
.ind-cell.selected { color: var(--accent); box-shadow: inset 0 -2px 0 var(--accent); background: rgba(10,12,15,.96); }
.ind-cell.selected b { color: var(--accent); }
.rec-cell { background: var(--rec) !important; color: #180708 !important; }
.rec-cell span, .rec-cell b { color: #180708 !important; }
.ind-left-grid { position: absolute; left: var(--edge); top: 82px; display: grid; grid-template-columns: repeat(2, 96px); gap: 1px; background: var(--border); border: 1px solid var(--border); }
.ind-left-grid .ind-cell { min-height: 48px; background: rgba(8,10,12,.92); }
.ind-left-grid .section-cell { grid-column: 1 / -1; min-height: 36px; display: flex; align-items: center; justify-content: space-between; }
.ind-left-grid .section-cell b { margin: 0; color: var(--accent); }
.ind-left-grid .tool b { color: var(--text-dim); font-size: 9px; }
.ind-left-grid .tool span { margin-top: 4px; color: var(--text); font-size: 12px; }
.ind-left-grid .tool.selected b, .ind-left-grid .tool.selected span { color: var(--accent); }
.ind-right-grid { position: absolute; right: var(--edge); top: 82px; width: 252px; display: grid; grid-template-columns: 1fr 1fr; gap: 1px; background: var(--border); border: 1px solid var(--border); }
.ind-right-grid .ind-cell { min-height: 52px; background: rgba(8,10,12,.92); }
.ind-right-grid .wide { grid-column: 1 / -1; }
.meter { height: 8px; margin-top: 9px; background: #24282D; border: 1px solid var(--border); }
.meter i { display: block; height: 100%; background: var(--accent); box-shadow: 0 0 10px rgba(255,255,255,.08); }
.ind-bottom-grid { position: absolute; left: var(--edge); right: var(--edge); bottom: var(--edge); display: grid; grid-template-columns: 1fr 1fr 2fr 1fr; gap: 1px; background: var(--border); border: 1px solid var(--border); }
.ind-bottom-grid .ind-cell { min-height: 54px; background: rgba(8,10,12,.94); }
.ind-bottom-grid button:hover { background: rgba(255,255,255,.06); }
'''

ICON_SYMBOLS = r'''
<svg width="0" height="0" style="position:absolute" aria-hidden="true">
  <defs>
    <symbol id="i-grid" viewBox="0 0 24 24"><rect x="3" y="3" width="18" height="18" rx="1"/><path d="M9 3v18M15 3v18M3 9h18M3 15h18"/></symbol>
    <symbol id="i-curve" viewBox="0 0 24 24"><path d="M3 19V5M3 19h18M6 16c3 0 3-8 6-8s3 8 6 8"/></symbol>
    <symbol id="i-monitor" viewBox="0 0 24 24"><circle cx="12" cy="12" r="8"/><path d="M12 4v16M4 12h16"/></symbol>
    <symbol id="i-glow" viewBox="0 0 24 24"><circle cx="12" cy="12" r="4"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M5 5l2 2M17 17l2 2M19 5l-2 2M7 17l-2 2"/></symbol>
    <symbol id="i-tone" viewBox="0 0 24 24"><path d="M4 7h16M4 17h16"/><circle cx="9" cy="7" r="2"/><circle cx="15" cy="17" r="2"/></symbol>
    <symbol id="i-echo" viewBox="0 0 24 24"><path d="M4 12c3-6 5 6 8 0s5 6 8 0M4 18c3-6 5 6 8 0s5 6 8 0"/></symbol>
    <symbol id="i-settings" viewBox="0 0 24 24"><circle cx="12" cy="12" r="3"/><path d="M19 13.5v-3l-2-.6a7 7 0 0 0-.7-1.6l1-1.8-2.1-2.1-1.8 1A7 7 0 0 0 11.8 5L11.2 3H8.2l-.6 2a7 7 0 0 0-1.6.7l-1.8-1-2.1 2.1 1 1.8a7 7 0 0 0-.7 1.6l-2 .6v3l2 .6a7 7 0 0 0 .7 1.6l-1 1.8 2.1 2.1 1.8-1a7 7 0 0 0 1.6.7l.6 2h3l.6-2a7 7 0 0 0 1.6-.7l1.8 1 2.1-2.1-1-1.8a7 7 0 0 0 .7-1.6z"/></symbol>
    <symbol id="i-gallery" viewBox="0 0 24 24"><rect x="3" y="4" width="18" height="16" rx="2"/><circle cx="8" cy="9" r="1.5"/><path d="M4 17l5-5 4 4 3-3 4 4"/></symbol>
    <symbol id="i-focus" viewBox="0 0 24 24"><path d="M8 3H3v5M16 3h5v5M21 16v5h-5M8 21H3v-5"/><circle cx="12" cy="12" r="3"/></symbol>
    <symbol id="i-flash" viewBox="0 0 24 24"><path d="M13 2 4 14h7l-1 8 9-12h-7z"/></symbol>
  </defs>
</svg>
'''

PAGE_TEMPLATE = Template('''<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>$title</title>
<style>
:root {
  --bg: $bg; --surface: $surface; --surface2: $surface2;
  --text: $text; --text-dim: $text_dim; --accent: $accent; --accent2: $accent2;
  --rec: $rec; --warn: $warn; --ok: $ok; --border: $border;
  --radius-control: $radius_control; --radius-panel: $radius_panel;
  --control-h: $control_h; --readout-size: $readout_size; --label-size: $label_size;
  --gap: $gap; --edge: $edge; --icon-size: $icon_size; --font-scale: $font_scale; --panel-size: $panel_size;
  --font-mono: ui-monospace, SFMono-Regular, Consolas, "Liberation Mono", monospace;
}
$common_css
$language_css
$variant_css
</style>
</head>
<body class="$body_classes" data-design-id="$design_id">
$icons
<div class="review-shell">
  <header class="review-header">
    <div>
      <div class="eyebrow">WotaGeiCam · Android UI Language Study</div>
      <h1>$language_name · Seed $seed_label</h1>
      <p>$timestamp · sha256 $seed</p>
    </div>
    <div class="review-actions">
      <button id="toggle-guides" type="button">显示标注</button>
      <button id="toggle-spec" type="button">AI 移植规格</button>
    </div>
  </header>
  <main class="viewport-wrap">
    <section class="viewport" aria-label="$language_name 界面预览">
$body
    </section>
  </main>
  <footer class="review-footer">
    <span>无依赖 HTML/CSS/JS · 内嵌 Compose 移植规格 · 未写入 App 源码</span>
    <span>$language_en / $seed_short</span>
  </footer>
</div>
<aside class="spec-drawer" id="spec-drawer" aria-hidden="true">
  <div class="spec-head"><h2>AI 移植规格</h2><button id="close-spec" type="button" aria-label="关闭">×</button></div>
  <div class="spec-body">
    <p>只移植 <code>.app-ui</code> 内的界面语义与令牌；不要移植审阅页头、规格抽屉或外层背景。所有尺寸同时提供 dp 与 ARGB，状态包括 default / selected / pressed / disabled / recording。</p>
    <pre id="spec-json"></pre>
  </div>
</aside>
<script type="application/json" id="design-spec">$spec_json</script>
<script>
const spec = JSON.parse(document.getElementById('design-spec').textContent);
document.getElementById('spec-json').textContent = JSON.stringify(spec, null, 2);
const drawer = document.getElementById('spec-drawer');
const openSpec = () => { drawer.classList.add('open'); drawer.setAttribute('aria-hidden', 'false'); };
const closeSpec = () => { drawer.classList.remove('open'); drawer.setAttribute('aria-hidden', 'true'); };
document.getElementById('toggle-spec').addEventListener('click', openSpec);
document.getElementById('close-spec').addEventListener('click', closeSpec);
document.getElementById('toggle-guides').addEventListener('click', (event) => {
  document.body.classList.toggle('show-guides');
  event.currentTarget.textContent = document.body.classList.contains('show-guides') ? '隐藏标注' : '显示标注';
});
document.addEventListener('keydown', (event) => { if (event.key === 'Escape') closeSpec(); });
const params = new URLSearchParams(location.search);
if (params.get('embed') === '1') document.body.classList.add('embed');
</script>
</body>
</html>
''')


def _slug(value: object) -> str:
    return str(value).replace("+", "-").replace("_", "-").replace(" ", "-")


def _font_stack(name: str) -> str:
    if name == "mono":
        return 'ui-monospace, SFMono-Regular, Consolas, "Liberation Mono", monospace'
    if name == "humanist":
        return 'Aptos, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif'
    return 'Inter, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif'


def body_classes(spec: dict) -> str:
    layout = spec["layout"]
    control = spec["components"]["actionButton"]
    interface = spec["interfaceStyle"]
    variant = spec["languageVariant"]
    classes = [
        f"texture-{_slug(interface['texture'])}",
        f"scene-{_slug(interface['sceneMood'])}",
        f"font-{_slug(interface['fontFamily'])}",
        f"control-{_slug(control['surface'])}",
        f"press-{_slug(control['pressedExpression'])}",
        f"selected-{_slug(control['selectedExpression'])}",
        f"label-{_slug(control['labelPlacement'])}",
        f"icon-{_slug(control['iconStyle'])}",
        f"readouts-{_slug(layout['readoutArrangement'])}",
        f"dock-{_slug(layout['bottomDockLayout'])}",
        f"topbar-{_slug(layout['topBarLayout'])}",
    ]
    if spec["language"]["key"] == "cinema":
        classes += [f"rail-{_slug(variant['railMode'])}", f"scrim-{_slug(variant['scrimMode'])}"]
    elif spec["language"]["key"] == "hardware":
        classes += [
            f"deck-{_slug(variant['deckColumns'])}",
            f"dial-{_slug(variant['dialPlacement'])}",
            f"keys-{_slug(variant['keyStyle'])}",
            f"lcd-{_slug(variant['lcdTint'])}",
        ]
    else:
        classes += [
            f"grid-{_slug(variant['gridColumns'])}",
            f"meter-{_slug(variant['meterStyle'])}",
            f"cells-{_slug(variant['topBarCells'])}",
            f"meters-{_slug(layout['meterLayout'])}",
        ]
    return " ".join(classes)


def variant_css(spec: dict) -> str:
    interface = spec["interfaceStyle"]
    return f"""
/* Seed variant: {spec['variantId']} | {spec['seedImpact']['selection']} */
body {{ font-family: {_font_stack(interface['fontFamily'])}; }}
.app-ui {{ --scrim-strength: {interface['scrimStrength']}; }}
.texture-grain .app-ui::after,
.texture-grid .app-ui::after,
.texture-scanline .app-ui::after {{ content: ""; position: absolute; inset: 0; pointer-events: none; z-index: 40; }}
.texture-grain .app-ui::after {{ opacity: .16; mix-blend-mode: soft-light; background-image: repeating-radial-gradient(circle at 20% 30%, rgba(255,255,255,.22) 0 1px, transparent 1px 4px); background-size: 7px 7px; }}
.texture-grid .app-ui::after {{ opacity: .10; background-image: linear-gradient(rgba(255,255,255,.16) 1px, transparent 1px), linear-gradient(90deg, rgba(255,255,255,.16) 1px, transparent 1px); background-size: 32px 32px; }}
.texture-scanline .app-ui::after {{ opacity: .08; background-image: repeating-linear-gradient(0deg, rgba(255,255,255,.22) 0 1px, transparent 1px 4px); }}
.scene-stage .scene {{ filter: saturate(1.12) contrast(1.05); }}
.scene-studio .scene {{ filter: saturate(.72) brightness(1.10); }}
.scene-street .scene {{ filter: saturate(.92) contrast(1.16); }}
.scene-abstract .scene {{ filter: hue-rotate(14deg) saturate(1.28); }}

.cinema .scrim.top {{ background: linear-gradient(180deg, rgba(0,0,0,var(--scrim-strength)), transparent); }}
.cinema .scrim.bottom {{ background: linear-gradient(0deg, rgba(0,0,0,var(--scrim-strength)), transparent); }}
.cinema .scrim.left, .cinema .scrim.right {{ display: none; top: 0; bottom: 0; width: 30%; }}
.cinema .scrim.left {{ left: 0; background: linear-gradient(90deg, rgba(0,0,0,var(--scrim-strength)), transparent); }}
.cinema .scrim.right {{ right: 0; background: linear-gradient(270deg, rgba(0,0,0,var(--scrim-strength)), transparent); }}
body.scrim-left-right .cinema .scrim.top, body.scrim-left-right .cinema .scrim.bottom {{ display: none; }}
body.scrim-left-right .cinema .scrim.left, body.scrim-left-right .cinema .scrim.right {{ display: block; }}
body.scrim-full .cinema .scrim {{ display: none; }}
body.scrim-full .cinema {{ background: rgba(0,0,0,var(--scrim-strength)); }}

body.control-outline .rail-item, body.control-outline .bare-icon {{ border: 1px solid var(--border); }}
body.control-raised .rail-item {{ background: linear-gradient(180deg, rgba(255,255,255,.14), rgba(0,0,0,.28)); border: 1px solid var(--border); box-shadow: 0 3px 10px rgba(0,0,0,.28); }}
body.control-inset .rail-item {{ background: rgba(0,0,0,.34); box-shadow: inset 0 2px 8px rgba(0,0,0,.45); }}
body.press-scale .app-ui button:active {{ transform: scale(.97); }}
body.press-translate .app-ui button:active {{ transform: translateY(2px); }}
body.press-dim .app-ui button:active {{ opacity: .68; }}
body.press-scale-translate .app-ui button:active {{ transform: translateY(1px) scale(.98); }}
body.selected-color .rail-item.selected {{ color: var(--accent); }}
body.selected-indicator .rail-item.selected {{ color: var(--accent); }}
body.selected-color-indicator .rail-item.selected {{ color: var(--accent); }}
body.selected-fill .rail-item.selected, body.selected-fill .hw-key.selected, body.selected-fill .ind-cell.selected {{ background: var(--accent) !important; color: #111 !important; border-color: var(--accent) !important; box-shadow: none !important; }}
body.selected-fill .rail-item.selected span, body.selected-fill .hw-key.selected span, body.selected-fill .ind-cell.selected span, body.selected-fill .ind-cell.selected b {{ color: #111 !important; }}
body.selected-border .hw-key.selected, body.selected-border .ind-cell.selected {{ border-color: var(--accent) !important; box-shadow: inset 0 0 0 1px var(--accent) !important; }}
body.selected-glow .hw-key.selected, body.selected-glow .ind-cell.selected {{ box-shadow: 0 0 18px var(--accent), inset 0 0 0 1px var(--accent) !important; }}
body.selected-underline .ind-cell.selected {{ box-shadow: inset 0 -3px 0 var(--accent) !important; }}
body.selected-left-bar .ind-cell.selected {{ box-shadow: inset 4px 0 0 var(--accent) !important; }}
body.selected-corner .ind-cell.selected {{ box-shadow: inset 3px 3px 0 var(--accent) !important; }}
body.label-inline .rail-item {{ flex-direction: row; width: auto; min-width: 58px; padding: 0 8px; gap: 6px; }}
body.label-hidden .rail-item span {{ display: none; }}
body.icon-solid .icon {{ fill: currentColor; stroke-width: 1.2; }}
body.icon-mixed .rail-item.selected .icon {{ fill: currentColor; }}

body.readouts-two-column .cinema-readouts {{ display: grid; grid-template-columns: repeat(2, minmax(96px, 1fr)); min-width: 240px; }}
body.readouts-inline .cinema-readouts {{ flex-direction: row; min-width: 0; }}
body.readouts-inline .readout {{ flex-direction: column; gap: 2px; align-items: flex-start; }}
body.readouts-inline .cinema-readouts.right .readout {{ align-items: flex-end; }}

body.dock-compact .cinema-bottom {{ justify-content: center; gap: 32px; }}
body.dock-compact .cinema-bottom .bitrate {{ position: absolute; left: 0; }}
body.dock-expanded .cinema-bottom {{ display: grid; grid-template-columns: 1fr auto auto 1fr; }}
body.dock-expanded .cinema-bottom .gallery-thumb {{ justify-self: start; }}
body.dock-expanded .cinema-bottom .lens-selector {{ justify-self: end; }}
body.dock-compact .hw-bottom-deck {{ justify-content: center; gap: 28px; }}
body.dock-compact .hw-bottom-deck .hw-audio {{ position: absolute; right: 0; }}
body.dock-expanded .hw-bottom-deck {{ display: grid; grid-template-columns: 1fr auto 1fr auto; }}
body.dock-expanded .hw-bottom-deck .hw-gallery {{ justify-self: start; }}
body.dock-expanded .hw-bottom-deck .hw-audio {{ justify-self: end; }}
body.dock-compact .ind-bottom-grid {{ grid-template-columns: 1fr 2fr 1fr; }}
body.dock-compact .ind-bottom-grid .ind-cell:first-child {{ display: none; }}
body.dock-expanded .ind-bottom-grid {{ grid-template-columns: 1fr 1fr 2fr 1fr; }}
body.dock-expanded .ind-bottom-grid .rec-cell {{ grid-column: auto; }}

body.topbar-split .cinema-top.right {{ flex-direction: column; align-items: flex-end; }}
body.topbar-stacked .cinema-top.left {{ top: calc(var(--edge) + 34px); }}
body.topbar-split .hw-topbar {{ height: 78px; flex-wrap: wrap; align-content: center; }}
body.topbar-stacked .hw-topbar {{ display: grid; grid-template-columns: auto 1fr auto; grid-template-rows: 20px 36px; height: 80px; row-gap: 4px; align-content: center; }}
body.topbar-stacked .hw-brand {{ grid-column: 1 / -1; }}

body.deck-2 .hw-left-deck {{ grid-template-columns: repeat(2, 68px); }}
body.deck-3 .hw-left-deck {{ grid-template-columns: repeat(3, 68px); }}
body.dial-side .hw-right-cluster {{ width: 340px; grid-template-columns: 140px 1fr; }}
body.dial-side .hw-dial {{ grid-row: 1 / 4; width: 140px; height: 140px; }}
body.dial-bottom .hw-right-cluster {{ display: flex; flex-direction: column-reverse; }}
body.keys-low-profile .hw-key {{ box-shadow: inset 0 1px 0 rgba(255,255,255,.08), 0 1px 0 #050607; }}
body.keys-metal .hw-key {{ background: linear-gradient(180deg, #4A5057, #202429 55%, #121518); border-color: rgba(255,255,255,.28); }}
body.lcd-amber .hw-lcd {{ background: linear-gradient(180deg, #1B1205, #0D0A06); border-color: rgba(245,165,36,.35); }}
body.lcd-amber .hw-lcd span {{ color: #B98532; }}
body.lcd-amber .hw-lcd strong {{ color: #FFD18A; text-shadow: 0 0 10px rgba(245,165,36,.28); }}
body.lcd-ice .hw-lcd {{ background: linear-gradient(180deg, #07121B, #060B10); border-color: rgba(120,190,255,.35); }}
body.lcd-ice .hw-lcd span {{ color: #6FA3C7; }}
body.lcd-ice .hw-lcd strong {{ color: #C7E9FF; text-shadow: 0 0 10px rgba(120,190,255,.28); }}

body.grid-2 .ind-left-grid {{ grid-template-columns: repeat(2, 96px); }}
body.grid-3 .ind-left-grid {{ grid-template-columns: repeat(3, 88px); }}
body.grid-4 .ind-left-grid {{ grid-template-columns: repeat(4, 78px); }}
body.cells-3 .ind-top-grid {{ grid-template-columns: repeat(3, 1fr); }}
body.cells-4 .ind-top-grid {{ grid-template-columns: repeat(4, 1fr); }}
body.cells-5 .ind-top-grid {{ grid-template-columns: repeat(5, 1fr); }}
body.meter-segmented .meter {{ background: repeating-linear-gradient(90deg, #24282D 0 8px, #0B0D10 8px 10px); }}
body.meter-segmented .meter i {{ background: repeating-linear-gradient(90deg, var(--accent) 0 8px, transparent 8px 10px); }}
body.meter-needle .meter {{ position: relative; height: 10px; background: #0B0D10; }}
body.meter-needle .meter i {{ position: absolute; top: -5px; width: 2px; height: 20px; background: var(--accent); box-shadow: 0 0 8px var(--accent); }}
body.meters-stack .ind-right-grid {{ grid-template-columns: 1fr; }}
body.meters-split .ind-right-grid {{ grid-template-columns: 1fr 1fr; }}
body.meters-rail .ind-right-grid {{ grid-template-columns: 1fr 1fr; width: 300px; }}

.cinema .viewfinder-stage, .cinema .cinema-stage-ui {{ position: absolute; inset: 0; }}
.cinema .viewfinder-stage {{ overflow: hidden; background: #000; }}
.cinema .cinema-stage-ui {{ z-index: 2; }}
.cinema.panel-left .viewfinder-stage, .cinema.panel-left .cinema-stage-ui {{ right: var(--panel-size); }}
.cinema.panel-right .viewfinder-stage, .cinema.panel-right .cinema-stage-ui {{ left: var(--panel-size); }}
.cinema.panel-bottom .viewfinder-stage, .cinema.panel-bottom .cinema-stage-ui {{ bottom: var(--panel-size); }}
.cinema .parameter-panel {{ position: absolute; z-index: 3; background: var(--surface); color: var(--text); }}
.cinema.panel-left .parameter-panel {{ left: 0; top: 0; bottom: 0; width: var(--panel-size); border-right: 1px solid var(--border); }}
.cinema.panel-right .parameter-panel {{ right: 0; top: 0; bottom: 0; width: var(--panel-size); border-left: 1px solid var(--border); }}
.cinema.panel-bottom .parameter-panel {{ left: 0; right: 0; bottom: 0; height: var(--panel-size); border-top: 1px solid var(--border); }}
.cinema.panel-style-separated .parameter-panel {{ background: var(--bg); }}
.cinema.panel-style-inset .parameter-panel {{ background: var(--surface2); box-shadow: inset 0 0 28px rgba(0,0,0,.45); }}
.cinema .parameter-panel .panel-label {{ display: flex; align-items: center; justify-content: space-between; color: var(--text-dim); font: 10px ui-monospace, monospace; letter-spacing: .16em; }}
.cinema .parameter-panel .panel-label b {{ color: var(--accent); font-weight: 600; }}
.cinema.panel-left .parameter-panel, .cinema.panel-right .parameter-panel {{ display: flex; flex-direction: column; justify-content: space-between; gap: 22px; padding: 22px 18px; }}
.cinema.panel-left .parameter-panel .cinema-readouts, .cinema.panel-right .parameter-panel .cinema-readouts {{ margin: auto 0; }}
.cinema.panel-bottom .parameter-panel {{ display: flex; align-items: center; gap: 28px; padding: 14px 22px; }}
.cinema.panel-bottom .parameter-panel .panel-label {{ min-width: 120px; }}
.cinema .parameter-panel .cinema-readouts {{ position: static; transform: none; min-width: 0; flex: 1; }}
.cinema.panel-bottom .parameter-panel .cinema-readouts {{ flex-direction: row; justify-content: space-between; gap: 18px; }}
.cinema.panel-bottom .parameter-panel .readout {{ flex-direction: column; gap: 3px; align-items: flex-start; }}
.cinema .parameter-panel .readout {{ text-shadow: none; }}

.hw-left-deck.right {{ left: auto; right: var(--edge); }}
.hw-right-cluster.left {{ right: auto; left: var(--edge); }}
.ind-left-grid.right {{ left: auto; right: var(--edge); }}
.ind-right-grid.left {{ right: auto; left: var(--edge); }}

body.control-outline .hw-key {{ background: transparent; box-shadow: none; }}
body.control-raised .hw-key {{ background: linear-gradient(180deg, #30353B, #171A1E); box-shadow: inset 0 1px 0 rgba(255,255,255,.12), 0 3px 0 #050607, 0 5px 10px rgba(0,0,0,.4); }}
body.control-inset .hw-key {{ background: #0B0D10; box-shadow: inset 0 2px 8px rgba(0,0,0,.65); }}
body.label-inline .hw-key {{ flex-direction: row; width: auto; min-width: 72px; padding: 0 8px; gap: 6px; }}
body.label-hidden .hw-key span {{ display: none; }}
body.control-outline .ind-cell {{ background: transparent; }}
body.control-raised .ind-cell {{ background: linear-gradient(180deg, rgba(255,255,255,.10), rgba(0,0,0,.18)); }}
body.control-inset .ind-cell {{ background: #07090B; box-shadow: inset 0 2px 8px rgba(0,0,0,.55); }}
body.label-inline .ind-cell span, body.label-inline .ind-cell b {{ display: inline; margin-right: 6px; }}
body.label-hidden .ind-cell span {{ display: none; }}

"""


def css_vars(spec: dict) -> dict:
    c = spec["tokens"]["color"]
    r = spec["tokens"]["radiusDp"]
    t = spec["tokens"]["typography"]
    layout = spec["layout"]
    interface = spec["interfaceStyle"]
    return {
        "bg": c["bg"],
        "surface": c["surface"],
        "surface2": c["surface2"],
        "text": c["text"],
        "text_dim": c["textDim"],
        "accent": c["accent"],
        "accent2": c["accent2"],
        "rec": c["rec"],
        "warn": c["warn"],
        "ok": c["ok"],
        "border": c["border"],
        "radius_control": f'{r["control"]}px',
        "radius_panel": f'{r["panel"]}px',
        "control_h": f'{spec["components"]["actionButton"]["visualHeightDp"]}px',
        "readout_size": f'{t["readoutSp"]}px',
        "label_size": f'{t["labelSp"]}px',
        "gap": f'{layout["gapDp"]}px',
        "edge": f'{layout["safeAreaDp"]}px',
        "icon_size": f'{t.get("iconSizePx", 22)}px',
        "font_scale": str(t["scale"]),
        "font_family": _font_stack(interface["fontFamily"]),
        "scrim_strength": str(interface["scrimStrength"]),
        "border_strength": str(interface["borderStrength"]),
        "panel_size": f'{layout.get("parameterPanelSizeDp") or 0}px',
    }


def render_page(spec: dict) -> str:
    lang_key = spec["language"]["key"]
    if lang_key == "cinema":
        body = render_cinema(spec)
        language_css = CINEMA_CSS
    elif lang_key == "hardware":
        body = render_hardware(spec)
        language_css = HARDWARE_CSS
    else:
        body = render_industrial(spec)
        language_css = INDUSTRIAL_CSS

    values = css_vars(spec)
    values.update(
        {
            "title": f'{spec["language"]["name"]} · Seed {spec["seedLabel"]} · WotaGeiCam',
            "design_id": spec["id"],
            "language_name": spec["language"]["name"],
            "language_en": spec["language"]["en"],
            "seed_label": spec["seedLabel"],
            "seed": spec["seed"],
            "seed_short": spec["seed"][:12],
            "timestamp": spec["timestamp"],
            "common_css": COMMON_CSS,
            "language_css": language_css,
            "variant_css": variant_css(spec),
            "body_classes": body_classes(spec),
            "icons": ICON_SYMBOLS,
            "body": body,
            "spec_json": json.dumps(spec, ensure_ascii=False, indent=2).replace("</", "<\\/"),
        }
    )
    return PAGE_TEMPLATE.substitute(values)


def render_index(designs: list[dict]) -> str:
    cards = []
    for spec in designs:
        filename = f'{spec["language"]["key"]}-seed-{spec["seedLabel"].lower()}.html'
        cards.append(
            f'''
<article class="card" data-lang="{spec['language']['key']}" data-seed="{spec['seedLabel']}">
  <div class="preview"><iframe src="{filename}?embed=1" loading="lazy" tabindex="-1" title="{spec['language']['name']} Seed {spec['seedLabel']}"></iframe></div>
  <div class="meta">
    <div><h2>{spec['language']['name']} · {spec['seedLabel']}</h2><p>{spec['seed'][:12]} · {spec['layout']['density']}/{spec['layout']['railSide']}/{spec['layout']['bottomDockLayout']} · panel {spec['layout']['parameterPanelPlacement'] or '-'} · {spec['components']['actionButton']['surface']}/{spec['components']['actionButton']['selectedExpression']} · {spec['interfaceStyle']['texture']}/{spec['interfaceStyle']['sceneMood']}</p></div>
    <a href="{filename}">单独审阅 →</a>
  </div>
</article>'''
        )
    return f'''<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>WotaGeiCam · 9 套界面语言审阅</title>
<style>
* {{ box-sizing: border-box; }}
body {{ margin: 0; background: #090B0E; color: #ECE8E2; font-family: Inter, "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif; }}
header {{ padding: 34px 36px 24px; border-bottom: 1px solid rgba(255,255,255,.08); background: radial-gradient(circle at 20% 0%, rgba(80,120,180,.12), transparent 45%); }}
.eyebrow {{ color: #858D98; font-size: 11px; letter-spacing: .18em; text-transform: uppercase; }}
h1 {{ margin: 8px 0 8px; font-size: 30px; letter-spacing: -.03em; }}
header p {{ margin: 0; max-width: 860px; color: #9AA1AB; font-size: 13px; line-height: 1.7; }}
.toolbar {{ display: flex; flex-wrap: wrap; gap: 8px; padding: 18px 36px; position: sticky; top: 0; z-index: 10; background: rgba(9,11,14,.92); backdrop-filter: blur(12px); border-bottom: 1px solid rgba(255,255,255,.07); }}
.filter {{ min-height: 36px; padding: 0 14px; border: 1px solid rgba(255,255,255,.12); border-radius: 5px; background: #12161B; color: #AAB0B8; font-size: 12px; }}
.filter.active {{ color: #fff; border-color: rgba(255,255,255,.34); background: #20262E; }}
main {{ padding: 24px 36px 60px; display: grid; grid-template-columns: repeat(auto-fit, minmax(420px, 1fr)); gap: 22px; }}
.card {{ border: 1px solid rgba(255,255,255,.1); border-radius: 8px; overflow: hidden; background: #0E1116; }}
.preview {{ aspect-ratio: 16/9; background: #000; overflow: hidden; }}
.preview iframe {{ width: 200%; height: 200%; border: 0; transform: scale(.5); transform-origin: top left; pointer-events: none; }}
.meta {{ display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 14px 16px; }}
.meta h2 {{ margin: 0; font-size: 15px; font-weight: 600; }}
.meta p {{ margin: 4px 0 0; color: #737C88; font: 10px ui-monospace, monospace; }}
.meta a {{ color: #9FC2FF; font-size: 12px; text-decoration: none; white-space: nowrap; }}
.meta a:hover {{ color: #fff; }}
@media (max-width: 720px) {{ main {{ grid-template-columns: 1fr; padding: 16px; }} header, .toolbar {{ padding-left: 16px; padding-right: 16px; }} }}
</style>
</head>
<body>
<header>
  <div class="eyebrow">WotaGeiCam · Android UI Review Lab</div>
  <h1>3 套设计语言 × 3 个 SHA-256 种子</h1>
  <p>全部为独立 HTML/CSS/JavaScript 审阅文件，不依赖构建工具，不写入 Android App 源码。点击“单独审阅”可查看完整尺寸、切换安全区标注，并打开内嵌的 AI/Compose 移植规格。</p>
</header>
<div class="toolbar">
  <button class="filter active" data-filter="all">全部 9</button>
  <button class="filter" data-filter="cinema">电影机监视器</button>
  <button class="filter" data-filter="hardware">实体相机硬件</button>
  <button class="filter" data-filter="industrial">工业仪表</button>
</div>
<main>
{''.join(cards)}
</main>
<script>
const buttons = document.querySelectorAll('.filter');
const cards = document.querySelectorAll('.card');
buttons.forEach((button) => button.addEventListener('click', () => {{
  buttons.forEach((item) => item.classList.remove('active'));
  button.classList.add('active');
  const filter = button.dataset.filter;
  cards.forEach((card) => {{ card.style.display = filter === 'all' || card.dataset.lang === filter ? '' : 'none'; }});
}}));
</script>
</body>
</html>'''


def render_readme(seeds: list[dict], designs: list[dict]) -> str:
    seed_lines = "\n".join(
        f'- **{item["label"]}**：`{item["timestamp"]}` → `{item["seed"]}`' for item in seeds
    )
    file_lines = "\n".join(
        f'- `{spec["language"]["key"]}-seed-{spec["seedLabel"].lower()}.html` — {spec["language"]["name"]} / Seed {spec["seedLabel"]}'
        for spec in designs
    )
    variant_lines = "\n".join(
        f'| {spec["language"]["name"]} · {spec["seedLabel"]} | `{spec["layout"]["density"]}` / `{spec["layout"]["railSide"]}` / `{spec["layout"]["bottomDockLayout"]}` / `{spec["layout"]["readoutArrangement"]}` / panel `{spec["layout"]["parameterPanelPlacement"] or "-"}` | `{spec["components"]["actionButton"]["surface"]}` / `{spec["components"]["actionButton"]["selectedExpression"]}` / `{spec["components"]["actionButton"]["pressedExpression"]}` | `{spec["interfaceStyle"]["texture"]}` / `{spec["interfaceStyle"]["sceneMood"]}` / `{spec["interfaceStyle"]["fontFamily"]}` | `{json.dumps(spec["languageVariant"], ensure_ascii=False, sort_keys=True)}` |'
        for spec in designs
    )
    return f'''# WotaGeiCam Android UI 语言审阅

本目录是**独立设计审阅产物**，没有读取或修改 Android App 源码，不会与另一编程会话冲突。

## 前端选择

采用无依赖原生 **HTML/CSS/JavaScript**：

- 人类可直接用浏览器打开，无需安装依赖或构建；
- 每套文件自包含，颜色、间距、圆角、字号、控件高度均为 CSS 变量；
- 每套文件内嵌 `application/json` 设计规格，包含 ARGB、dp、状态与 Compose 映射；
- 审阅页支持安全区标注与 AI 规格抽屉；
- `index.html` 提供 9 套并排缩略审阅。

## 三个 SHA-256 种子

种子只由时间戳决定；三套语言共享同一时间戳对应的种子。

{seed_lines}

种子生成式保持不变：

```text
sha256("WotaGeiCam-UI-Design|" + timestamp + "|v1")
```

## 种子实际影响的设计维度

种子不再只用于随机颜色。生成器通过 `SeededChooser` 为每个维度独立选择变体：

```text
sha256(seed | language | dimension | option_count) → option index
```

| 维度 | 种子驱动内容 |
|---|---|
| `palette` | 强调色相/饱和度/亮度、辅助色相、背景中性色温度、表面明度 |
| `layout` | 密度、安全区、间距、工具栏左右位置、底栏布局、顶栏布局、读数排列、工具数量/列数、仪表布局 |
| `controlStyle` | 控件视觉高度、圆角、表面样式、选中表达、按压表达、标签位置、图标风格、动效时长 |
| `interfaceStyle` | 纹理、暗衬强度、光晕、字体族、字号缩放、描边强度、场景氛围 |
| `typography` | 标签/读数/图标尺寸 |
| `motion` | 按压、状态、进场时长 |
| `scene` | 拨盘值、场景光位、氛围滤镜 |
| `languageVariant` | 电影机轨道/暗衬/参数面板位置与尺寸；硬件键列数/拨盘位置/键帽/LCD；工业网格/仪表/顶栏格数 |

所有选项池集中在生成器的 `DEFAULT_VARIANT_RULES` 中，属于**可配置默认值**。修改选项池即可改变变体空间，不需要改渲染逻辑。触控高度在变体选择后强制钳制到至少 48dp；控件圆角池不包含胶囊半径。

## 9 套实际变体

| 设计 | 布局 | 控件 | 界面 | 语言专属 |
|---|---|---|---|---|
{variant_lines}

## 9 套设计文件

{file_lines}

## 审阅建议

1. 先看 `index.html`，筛选你喜欢的设计语言。
2. 单独打开文件，开启“显示标注”检查安全区与对齐。
3. 打开“AI 移植规格”查看机器可读令牌与 `seedImpact`。
4. 最终只移植 `.app-ui` 内的界面，不移植审阅页头、抽屉和外层背景。

## 视觉验收

9 套界面的逐套截图位于 `audit/`，验收标准同时写入每套 JSON 的 `viewfinderPolicy`：

- 中央净空矩形为画面 `22%..78%` 横向、`12%..82%` 纵向；
- 电影机参数面板必须位于取景器舞台之外，实际舞台占比记录在 `layout.viewfinderStageRectPct`；
- 控件只允许出现在顶部、左侧、右侧、底部边缘分区；
- 交互控件不得侵入中央净空区；
- 展开底栏必须使用四列网格，禁止控件换行；
- 录制主操作必须完整可见、无遮挡；
- 目标 UI 遮挡面积不超过画面 30%。

## 结构对比

`audit/compare_designs.py` 使用颜色无关的边缘结构、区域占用向量和设计规格字段差异比较 ABC 三套界面，避免把换色误判为布局变化。

- [电影机监视器 A|B|C](<audit/compare-cinema-abc.png>)
- [实体相机硬件 A|B|C](<audit/compare-hardware-abc.png>)
- [工业仪表 A|B|C](<audit/compare-industrial-abc.png>)
- [脚本对比报告](<audit/COMPARISON.md>)
- [机器可读对比结果](<audit/comparison.json>)

每套 JSON 与 `manifest.json` 均包含 `comparisonPolicy`，记录阈值、脚本和结构维度。

## 确定性

同一 `seed + language + DEFAULT_VARIANT_RULES` 重复生成时，所有维度、HTML、JSON 与文档保持一致。生成过程不使用系统时间、全局随机数或进程状态。

## 重新生成

```powershell
python generate_ui_designs.py --base-time "2026-12-07T19:21:42+08:00"
```

默认输出到脚本所在目录。所有产物均位于 E 盘项目目录内。
'''


def render_porting_guide() -> str:
    return '''# AI 移植说明：HTML 设计 → Jetpack Compose

## 1. 只移植应用界面

每个 HTML 文件中：

- `.review-header`、`.review-footer`、`.spec-drawer` 不属于 App；
- `.viewport` 是审阅画框；
- `.app-ui` 才是需要移植的界面根；
- `.safe-guides` 仅用于审阅，不移植。

## 2. 令牌与变体映射

| HTML / JSON | Compose |
|---|---|
| `tokens.colorArgb` | `WotaColor` |
| `tokens.spacingDp` | `WotaSpace` |
| `tokens.radiusDp` | `WotaShape` |
| `tokens.typography` | `WotaType` / `MonoStyle` |
| `tokens.motionMs` | `MotionSpec` / `tween` 时长 |
| `layout.safeAreaDp` | `safeDrawingPadding()` 内的设计留白 |
| `layout.gridUnitDp` | 8dp 栅格 |
| `layout.bottomDockLayout` | 底栏 `Row` / `Grid` 布局分支 |
| `layout.topBarLayout` | 顶栏 `Row` / `Column` / `Grid` 分支 |
| `layout.readoutArrangement` | 读数 `Column` / `Grid` / `Row` 分支 |
| `layout.railSide` / `layout.readoutSide` | 工具栏与仪表簇的左右布局分支 |
| `layout.parameterPanelPlacement` | 电影机参数面板左/右/底部预留布局 |
| `layout.parameterPanelSizeDp` | 参数面板固定尺寸 |
| `layout.viewfinderStageRectPct` | 取景器舞台实际占比 |
| `components.actionButton.hitHeightDp` | `Modifier.sizeIn(minHeight = 48.dp)` |
| `components.actionButton.surface` | `flat` / `outline` / `raised` / `inset` 绘制分支 |
| `components.actionButton.selectedExpression` | 选中态颜色/填充/描边/指示线分支 |
| `components.actionButton.pressedExpression` | 按压缩放/位移/透明度分支 |
| `components.readout` | `Column { Text(label); Text(value) }` + arrangement |
| `components.status` | `Row { Box(8.dp dot); Text(status) }` |
| `interfaceStyle` | 纹理、暗衬、场景滤镜、字体族 |
| `languageVariant` | 各设计语言专属布局分支 |
| `seedImpact` | 种子实际影响的维度与选中值，用于验收 |
| `variantId` | 当前变体的稳定标识 |

## 3. 种子变体必须一起移植

不要只移植 `tokens.color`。每套设计的身份由以下部分共同决定：

```text
variantId = hash(seed + language + layout + controlStyle + interfaceStyle + languageVariant)
```

AI 移植时应逐项读取：

1. `layout`：安全区、密度、左右位置、底栏、顶栏、读数、工具网格；
2. `components.actionButton`：高度、圆角、表面、选中、按压、标签、图标；
3. `interfaceStyle`：纹理、暗衬、光晕、字体、场景氛围；
4. `languageVariant`：三套语言各自的专属变体；
5. `seedImpact.selected`：用于核对是否完整实现种子维度。

`manifest.json` 顶层的 `variantRules` 是选项池真源；HTML 内嵌规格是单套设计的最终值。

## 4. 三套语言的组件语义

### 电影机监视器

- 操作按钮无胶囊外壳；
- `railMode` 决定图标+文字、纯图标或纯文字；
- `scrimMode` 决定上下、左右或全屏暗衬；
- `panelPlacement` 决定参数面板位于左侧、右侧或底部；
- `panelSizeDp` 与 `panelStyle` 决定参数面板尺寸和表面风格；
- 参数面板必须位于取景器舞台之外，不能覆盖画面；
- 读数按 `readoutArrangement` 在独立面板内排布；
- 图标轨道保持至少 48dp 命中区；
- 只保留中央快门为强容器。

### 实体相机硬件

- `layout.railSide` 决定实体键位于左侧还是右侧；
- `layout.readoutSide` 决定仪表簇位于另一侧；
- `deckColumns` 决定实体键列数；
- `dialPlacement` 决定拨盘位于上、侧或下；
- `keyStyle` 决定凸起、低矮或金属键帽；
- `lcdTint` 决定绿、琥珀或冰蓝 LCD；
- 镜头选择使用分段 rocker；
- 选中与按压表达来自 `components.actionButton`。

### 工业仪表

- `layout.railSide` 决定工具格位于左侧还是右侧；
- `layout.readoutSide` 决定仪表区位于另一侧；
- `gridColumns` 决定工具格列数；
- `meterStyle` 决定条形、分段或指针仪表；
- `topBarCells` 决定顶栏状态格数量；
- `meterLayout` 决定仪表区堆叠、拆分或横向展开；
- 单元格使用细线分隔，不使用胶囊；
- 录制主操作使用红色实底矩形格。

## 5. 取景器净空与遮挡验收

每套 JSON 都包含 `viewfinderPolicy`，Compose 移植必须实现同样的空间约束：

- 中央净空矩形：横向 `22%..78%`，纵向 `12%..82%`；
- 电影机参数面板必须位于 `viewfinderStageRectPct` 定义的舞台之外；
- 控件只能位于顶部、左侧、右侧、底部边缘分区；
- 任何交互控件不得侵入中央净空矩形；
- 展开底栏使用四列网格，四个控件各占一列，禁止换行；
- 录制主操作必须完整可见、无遮挡；
- 目标 UI 遮挡面积不超过画面 30%。

建议在 Compose 中用 `BoxWithConstraints` 计算中央净空矩形，并在布局阶段拒绝把交互控件移入该区域。HUD 自定义拖动时，中央净空区应成为不可放置区。

## 6. 结构对比验收

每套 JSON 的 `comparisonPolicy` 定义了颜色无关的结构对比方法：

- `edgeMean`：边缘结构平均差异；
- `edgeXor`：边缘占位差异；
- `regionOccupancyL1`：分区占用向量差异；
- `structuralFieldCount`：布局、控件、界面与语言变体字段差异。

默认阈值为 `edgeMean ≥ 0.005`、`edgeXor ≥ 0.010`，或结构字段差异 ≥ 3。低于阈值且规格结构字段也一致时，判定为“仅换色”，必须加强布局或控件变体。

分组截图与脚本结果位于 `audit/`。Compose 移植验收必须同时满足视觉结构差异和 `seedImpact` 维度，不得只复刻颜色。

## 7. 状态矩阵

每套设计都必须实现：

- `default`
- `selected`
- `pressed`
- `disabled`
- `recording`

不要只移植静态颜色。选中、按压、禁用、录制态必须来自 JSON 中的组件规格与 `interfaceStyle`。

## 8. 验收标准

- 画面中不存在胶囊式操作按钮；
- 所有可点击区域至少 48dp；
- 读数与操作控件在语义上分离；
- 颜色、间距、圆角、字号、动效全部来自设计规格；
- `layout`、`controlStyle`、`interfaceStyle`、`languageVariant` 全部实现；
- `viewfinderPolicy` 的中央净空、边缘分区、四列底栏和遮挡预算全部满足；
- `comparisonPolicy` 的结构对比通过，ABC 之间不能仅存在色调差异；
- 同一 `variantId` 的重复生成结果一致；
- 横竖屏、挖孔、手势区均使用安全区实测；
- 不引入 HTML 审阅框架中的任何元素。
'''


def main() -> None:
    args = parse_args()
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)

    base = datetime.fromisoformat(args.base_time)
    offsets = [timedelta(0), timedelta(days=-1), timedelta(days=-2)]
    labels = ["A", "B", "C"]
    seeds = []
    for label, offset in zip(labels, offsets):
        timestamp = (base + offset).isoformat(timespec="seconds")
        seeds.append({"label": label, "timestamp": timestamp, "seed": sha256_seed(timestamp)})

    designs = []
    for seed_info in seeds:
        for lang_key in LANGUAGES:
            spec = derive_spec(seed_info["seed"], seed_info["timestamp"], seed_info["label"], lang_key)
            filename = f'{lang_key}-seed-{seed_info["label"].lower()}.html'
            (output / filename).write_text(render_page(spec), encoding="utf-8")
            designs.append(spec)

    (output / "index.html").write_text(render_index(designs), encoding="utf-8")
    (output / "README.md").write_text(render_readme(seeds, designs), encoding="utf-8")
    (output / "PORTING.md").write_text(render_porting_guide(), encoding="utf-8")
    (output / "manifest.json").write_text(
        json.dumps({"schema": SCHEMA, "variantRules": DEFAULT_VARIANT_RULES, "comparisonPolicy": COMPARISON_POLICY, "seeds": seeds, "designs": designs}, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    print(f"Output: {output}")
    for item in seeds:
        print(f'{item["label"]}: {item["timestamp"]} -> {item["seed"]}')
    print(f"Generated {len(designs)} design files plus index.html, README.md, PORTING.md, manifest.json")


if __name__ == "__main__":
    main()
