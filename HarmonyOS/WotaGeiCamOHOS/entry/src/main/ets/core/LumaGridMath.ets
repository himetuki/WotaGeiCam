/**
 * 预览画面的 2D 局部亮度网格与录制页逐控件明暗自适应纯函数核心。
 * 直译自上游 Android core/LumaGridMath.kt（零平台依赖，便于 pure-test 单测）。
 *
 * 坐标约定：屏幕左上原点行主序（row = 0 最顶行，col = 0 最左列）。
 * Native GL 侧已把水平镜像/旋转烘焙进 64×64 FBO，读回仅剩 OpenGL 左下原点 → 屏幕左上原点 Y 翻转。
 */

export class LumaGrid {
  readonly cols: number;
  readonly rows: number;
  readonly values: Array<number>;

  constructor(cols: number, rows: number, values: Array<number>) {
    if (cols <= 0 || rows <= 0) {
      throw new Error(`LumaGrid dimensions must be positive: ${cols}x${rows}`);
    }
    if (values.length !== cols * rows) {
      throw new Error(`LumaGrid values length ${values.length} != ${cols * rows}`);
    }
    this.cols = cols;
    this.rows = rows;
    this.values = values;
  }

  /** 读取指定格（超界钳制至合法索引），返回 0..1 归一化亮度 */
  at(col: number, row: number): number {
    const c: number = clampInt(col, 0, this.cols - 1);
    const r: number = clampInt(row, 0, this.rows - 1);
    return this.values[r * this.cols + c];
  }

  /** 全画面平均亮度（0..1） */
  mean(): number {
    let sum: number = 0;
    for (let i = 0; i < this.values.length; i++) {
      sum += this.values[i];
    }
    return clamp01(sum / this.values.length);
  }
}

function clamp01(v: number): number {
  return Math.max(0, Math.min(1, v));
}

function clampFloat(v: number, lo: number, hi: number): number {
  return Math.max(lo, Math.min(hi, v));
}

function clampInt(v: number, lo: number, hi: number): number {
  return Math.max(lo, Math.min(hi, v));
}

export class LumaGridMath {
  static readonly DEFAULT_COLS: number = 16;
  static readonly DEFAULT_ROWS: number = 16;
  static readonly DEFAULT_EMA_ALPHA: number = 0.55;
  /** 进入「深色模式（亮背景）」的亮度阈值 */
  static readonly BRIGHT_ENTER_THRESHOLD: number = 0.44;
  /** 退回「浅色模式（暗背景）」的亮度阈值 */
  static readonly BRIGHT_EXIT_THRESHOLD: number = 0.38;

  /**
   * 将 OpenGL glReadPixels(GL_RGBA, GL_UNSIGNED_BYTE) 读出的左下原点像素数组
   * 下采样为屏幕左上原点的 cols × rows 归一亮度网格（Rec.709），并可选逐格 EMA 平滑。
   */
  static fromGlRgbaBottomUp(
    rgba: Uint8Array,
    srcW: number,
    srcH: number,
    cols: number = LumaGridMath.DEFAULT_COLS,
    rows: number = LumaGridMath.DEFAULT_ROWS,
    prev: LumaGrid | null = null,
    emaAlpha: number = LumaGridMath.DEFAULT_EMA_ALPHA
  ): LumaGrid {
    if (srcW <= 0 || srcH <= 0) {
      throw new Error(`Source dimensions must be positive: ${srcW}x${srcH}`);
    }
    if (cols <= 0 || rows <= 0) {
      throw new Error(`Grid dimensions must be positive: ${cols}x${rows}`);
    }
    if (rgba.length < srcW * srcH * 4) {
      throw new Error(`RGBA buffer too small: ${rgba.length} < ${srcW * srcH * 4}`);
    }
    const cellCount: number = cols * rows;
    const sums: Array<number> = new Array<number>(cellCount).fill(0);
    const counts: Array<number> = new Array<number>(cellCount).fill(0);
    for (let glY = 0; glY < srcH; glY++) {
      const screenY: number = srcH - 1 - glY;
      const row: number = clampInt(Math.floor((screenY * rows) / srcH), 0, rows - 1);
      const rowOffset: number = row * cols;
      let byteIdx: number = glY * srcW * 4;
      for (let x = 0; x < srcW; x++) {
        const col: number = clampInt(Math.floor((x * cols) / srcW), 0, cols - 1);
        const r: number = rgba[byteIdx] & 0xFF;
        const g: number = rgba[byteIdx + 1] & 0xFF;
        const b: number = rgba[byteIdx + 2] & 0xFF;
        const luma: number = (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0;
        const cellIdx: number = rowOffset + col;
        sums[cellIdx] += luma;
        counts[cellIdx]++;
        byteIdx += 4;
      }
    }
    const alpha: number = clamp01(emaAlpha);
    const hasPrev: boolean = prev !== null && prev.cols === cols && prev.rows === rows;
    const out: Array<number> = new Array<number>(cellCount).fill(0);
    for (let i = 0; i < cellCount; i++) {
      const cur: number = counts[i] > 0 ? clamp01(sums[i] / counts[i]) : 0;
      if (!hasPrev || prev === null) {
        out[i] = cur;
      } else {
        out[i] = clamp01(prev.values[i] * (1 - alpha) + cur * alpha);
      }
    }
    return new LumaGrid(cols, rows, out);
  }

  /**
   * 从 native 采样得到的 16×16 亮度网格（Float32Array/Array，左上原点，0..1）构建 LumaGrid。
   * 长度不符/非法尺寸返回 null（供 UI 侧在缺失样本时保守回落暗背景）。
   */
  static fromFloatGrid(
    values: Float32Array | Array<number>,
    cols: number = LumaGridMath.DEFAULT_COLS,
    rows: number = LumaGridMath.DEFAULT_ROWS
  ): LumaGrid | null {
    if (cols <= 0 || rows <= 0) {
      return null;
    }
    const expected: number = cols * rows;
    if (values.length !== expected) {
      return null;
    }
    const copied: Array<number> = new Array<number>(expected).fill(0);
    for (let i = 0; i < expected; i++) {
      // 非法数值按 0 钳制，避免 NaN 污染后续滞回
      const v: number = values[i];
      copied[i] = Number.isFinite(v) ? clamp01(v) : 0;
    }
    return new LumaGrid(cols, rows, copied);
  }

  /**
   * 按控件窗口矩形与预览内容 FIT 矩形计算真实平均亮度（0..1）：
   * - grid == null 或空矩形 → 0（暗背景 → 浅色模式）；
   * - 超出预览内容区的黑边像素严格按 luma = 0 计入；
   * - 跨黑边/画面边界的控件按实际重叠面积加权平均；完全在黑边上的恒返回 0。
   */
  static sampleRectLuma(
    rectLeft: number,
    rectTop: number,
    rectRight: number,
    rectBottom: number,
    previewLeft: number,
    previewTop: number,
    previewRight: number,
    previewBottom: number,
    grid: LumaGrid | null
  ): number {
    if (grid === null) {
      return 0;
    }
    const rectW: number = rectRight - rectLeft;
    const rectH: number = rectBottom - rectTop;
    if (rectW <= 0 || rectH <= 0) {
      return 0;
    }
    const previewW: number = previewRight - previewLeft;
    const previewH: number = previewBottom - previewTop;
    if (previewW <= 0 || previewH <= 0) {
      return 0;
    }
    const ix0: number = Math.max(rectLeft, previewLeft);
    const iy0: number = Math.max(rectTop, previewTop);
    const ix1: number = Math.min(rectRight, previewRight);
    const iy1: number = Math.min(rectBottom, previewBottom);
    if (ix1 <= ix0 || iy1 <= iy0) {
      return 0;
    }
    const gx0: number = clampFloat(((ix0 - previewLeft) / previewW) * grid.cols, 0, grid.cols);
    const gx1: number = clampFloat(((ix1 - previewLeft) / previewW) * grid.cols, 0, grid.cols);
    const gy0: number = clampFloat(((iy0 - previewTop) / previewH) * grid.rows, 0, grid.rows);
    const gy1: number = clampFloat(((iy1 - previewTop) / previewH) * grid.rows, 0, grid.rows);
    if (gx1 <= gx0 || gy1 <= gy0) {
      return 0;
    }
    const cStart: number = clampInt(Math.floor(gx0), 0, grid.cols - 1);
    const cEnd: number = clampInt(Math.ceil(gx1) - 1, cStart, grid.cols - 1);
    const rStart: number = clampInt(Math.floor(gy0), 0, grid.rows - 1);
    const rEnd: number = clampInt(Math.ceil(gy1) - 1, rStart, grid.rows - 1);
    let weightedSum: number = 0;
    let gridArea: number = 0;
    for (let r = rStart; r <= rEnd; r++) {
      const h: number = Math.max(0, Math.min(gy1, r + 1) - Math.max(gy0, r));
      if (h <= 0) {
        continue;
      }
      for (let c = cStart; c <= cEnd; c++) {
        const w: number = Math.max(0, Math.min(gx1, c + 1) - Math.max(gx0, c));
        if (w <= 0) {
          continue;
        }
        const cellArea: number = w * h;
        weightedSum += grid.at(c, r) * cellArea;
        gridArea += cellArea;
      }
    }
    if (gridArea <= 1e-6) {
      return 0;
    }
    const interMean: number = weightedSum / gridArea;
    const coverage: number = clamp01(((ix1 - ix0) * (iy1 - iy0)) / (rectW * rectH));
    return clamp01(interMean * coverage);
  }

  /**
   * 独立滞回状态转移：
   * - 当前浅色（暗背景 prevBright=false）仅当 luma > enterBright 切入深色（true）；
   * - 当前深色（亮背景 prevBright=true）仅当 luma <= exitBright 退回浅色（false）。
   */
  static hysteresisBright(
    prevBright: boolean,
    luma: number,
    enterBright: number = LumaGridMath.BRIGHT_ENTER_THRESHOLD,
    exitBright: number = LumaGridMath.BRIGHT_EXIT_THRESHOLD
  ): boolean {
    return prevBright ? luma > exitBright : luma > enterBright;
  }
}
