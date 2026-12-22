# exports/tools —— 导出与校验脚本（v2.3）

| 脚本 | 作用 | 用法 |
|---|---|---|
| `update_index.py` | 依据磁盘实际文件刷新 `exports/backup/index.json`：重算 PNG 尺寸、追加 103–108、补 `canvasName`/`version`/`updated`、按 `backup-svg/` 实际文件回填 `svg`、重算 `count`/`with_svg` | `python exports/tools/update_index.py` |
| `validate.py` | 校验 index ↔ PNG 尺寸 ↔ SVG 存在 ↔ with_svg；输出 raster-only 列表 | `python exports/tools/validate.py`（0=PASS） |
| `pixso_check.js` | 在 Pixso MCP `eval_script` 粘贴执行：越界（子节点超画框）、画框重叠、文本旧值统计（415/450/750/0.55） | 复制内容到 `mcp__Pixso-MCP__eval_script` 的 `script` |

## 交付前顺序（§9.19）

1. 改画布 → 导出 PNG（2×）到 `exports/canvases/`（文件名 = index `name` + `.png`）
2. 导出 SVG 到 `exports/backup-svg/`（文件名 = index `name` + `.svg`；导出失败者保留 null → raster-only）
3. `python exports/tools/update_index.py`
4. `python exports/tools/validate.py` → PASS
5. Pixso 端粘贴 `pixso_check.js` → `oobFrames=[]`、`overlaps=[]`
6. 旧值扫描（`oldHits`；允许语境：历史记录 / 批注 / 旧值对照）
7. 重发 artifact（`magpie-artifacts publish_artifact`）并 `open_artifact`
8. 更新 `HARMONYOS_SPEC.md §9.18/§9.19`
