# WotaGeiCam 设计备份（2026-12-08）

## 这里有什么
- `../canvases/NN-名称.png`：86 块画布，**2× 原分辨率**位图（当前 Pixso 画布的真实渲染）
- `../backup-svg/NN-名称.svg`：81 块画布的**可编辑矢量**（少 5 块，见下）
- `index.json`：每块画布的序号、名称、位图尺寸、是否有 SVG

## 重要限制（请先读）
1. **Pixso 不提供 `.pixso` 原生文件的导出接口**（MCP 只支持 PNG/JPG/SVG/PDF/EPS/TIFF/WEBP，Sketch 导出返回不支持；页面级 SVG 同样不支持）。
   所以这里没有原生工程文件；云端那份 Pixso 文档仍是唯一真源。
2. 逐块 SVG 导出有 5 块失败（内容含 SVG 不支持的填充/效果）：
   01 内置相册、02 内置播放器、13 规范·提示与站位提示、18 播放器状态、23 设置·更新（3 态）。
   这 5 块只有 2× PNG。
3. 若要在 Pixso 里继续改：直接改云端文档；想在本机另存，请在 Pixso 客户端里手动「文件 → 另存为本地 / 导出」。

## 怎么用
- 只想看图：开 `canvases/`。
- 想改矢量：把 `backup-svg/*.svg` 拖进 Pixso / Figma / Illustrator 即可编辑（文字会转为路径或按导入器规则保留，视工具而定）。
- 需要一个整体：`../WotaGeiCam-canvases-2x.zip` 是 86 张 PNG 的打包。

## 重新生成
- 整板由各画布 2× PNG 按文档绝对坐标 1× 合成（分块流式写 PNG/PDF，峰值内存 < 150MB，143.7MP 画布也可在本机生成）；旧的「4 段 band 拼版」依赖已清理的临时容器，不再可复现。
  画布由 `harmonyos/kt/` 下的规范与 Pixso 插件脚本生成；`make_planet_gif.py`（行星环动画）仍有效，`stitch_board.py` / `build_board_pdf.py` 为旧版拼版流程，已被上述绝对坐标合成取代。
- 逐块导出走 Pixso MCP `get_export_image`（scale=2 / SVG），失败块需单独重试。

