/**
 * 预览档选择纯逻辑（2026-11-25「画面模糊」根因修复）。
 *
 * 旧实现（GlCameraEngine.previewProfileFor）：**先按 RGBA_8888 过滤档池**，再在池里找尺寸；
 * 未命中回退 1080p、再回退 `pool[0]`，**从不回全表找高清 YUV 档**。设备 RGBA 档只到 720p/480p
 * 时，用户选 1080p/4K 实际拿到的是低分辨率缓冲，放大到全屏必糊，且静默无提示。
 *
 * 新规则（与安卓「按录制尺寸挑预览档」同语义，只多一步格式偏好）：
 * 1. **尺寸优先**：全表里与请求尺寸容差内命中的档；
 * 2. 未命中：取**不超过请求像素量**的最大档（同等像素时取画幅更接近请求的）；
 * 3. 再未命中：取全表最小档（标注 `up`）；
 * 4. 同尺寸多格式并列时才偏向 RGBA_8888（直通 OES，省一次 CPU YUV→RGBA；两种格式的消费链
 *    本侧都已支持：RGBA 走 NativeImage 直采，YUV 走 CPU 转 RGBA 喂入面）。
 *
 * 纯函数：格式用 number 传入（RGBA_8888 的 CameraFormat 值由调用方给），便于 `test/pure` 直接跑。
 */

/** 一枚候选预览档（像素尺寸 + 像素格式） */
export class PreviewCandidate {
  readonly width: number;
  readonly height: number;
  /** OHOS CameraFormat 数值（3 = RGBA_8888、1003 = YUV_420_SP 等；纯逻辑不关心具体值） */
  readonly format: number;

  constructor(width: number, height: number, format: number) {
    this.width = width;
    this.height = height;
    this.format = format;
  }

  get pixels(): number {
    return this.width * this.height;
  }
}

/** 选档结果：`index` 进 candidates 的下标；`kind` = exact / down / up（页面据此如实提示） */
export class PreviewSelection {
  readonly index: number;
  readonly kind: string;

  constructor(index: number, kind: string) {
    this.index = index;
    this.kind = kind;
  }
}

function near(a: number, b: number, tol: number): boolean {
  return Math.abs(a - b) <= tol;
}

function aspectDiffOf(c: PreviewCandidate, wantAspect: number): number {
  if (!(c.height > 0)) {
    return Number.MAX_VALUE;
  }
  return Math.abs(c.width / c.height - wantAspect);
}

/** 同一尺寸的候选里偏 RGBA（`rgbaFormat`）；没有就取首个 */
function preferRgbaIndex(candidates: Array<PreviewCandidate>, sameSize: Array<number>, rgbaFormat: number): number {
  for (const idx of sameSize) {
    if (candidates[idx].format === rgbaFormat) {
      return idx;
    }
  }
  return sameSize[0];
}

/**
 * 选档主函数。`tolerancePx` 与上游 `VideoSizeCandidates.TOLERANCE_PX` 同口径（HAL 常给
 * 4032×2268 之类近似档）。空表返回 undefined。
 */
export function pickPreviewIndex(candidates: Array<PreviewCandidate>, wantWidth: number, wantHeight: number,
  tolerancePx: number, rgbaFormat: number): PreviewSelection | undefined {
  if (candidates.length === 0) {
    return undefined;
  }
  // 1) 容差内精确命中（多档同尺寸时偏向 RGBA）
  const exact: Array<number> = [];
  for (let i: number = 0; i < candidates.length; i++) {
    if (near(candidates[i].width, wantWidth, tolerancePx) && near(candidates[i].height, wantHeight, tolerancePx)) {
      exact.push(i);
    }
  }
  if (exact.length > 0) {
    return new PreviewSelection(preferRgbaIndex(candidates, exact, rgbaFormat), 'exact');
  }
  const wantPx: number = wantWidth * wantHeight;
  const wantAspect: number = wantHeight > 0 ? wantWidth / wantHeight : 0;
  // 2) 不超过请求像素量的最大档；同等像素看画幅接近度
  let bestIdx: number = -1;
  let bestPx: number = -1;
  let bestAspect: number = Number.MAX_VALUE;
  // 排序键：画幅接近度优先、同画幅取像素更大；见下方比较分支的注释
  for (let i: number = 0; i < candidates.length; i++) {
    const px: number = candidates[i].pixels;
    if (px > wantPx) {
      continue;
    }
    const ad: number = aspectDiffOf(candidates[i], wantAspect);
    // 画幅优先于像素：预览档必须与录制档同画幅（否则 letterbox/成片画幅与取景分叉），
    // 同画幅内再取最大像素档。
    if (ad < bestAspect - 1e-6 || (Math.abs(ad - bestAspect) <= 1e-6 && px > bestPx)) {
      bestIdx = i;
      bestPx = px;
      bestAspect = ad;
    }
  }
  let kind: string = 'down';
  if (bestIdx < 0) {
    // 3) 全部比请求大：取最小档
    kind = 'up';
    let minPx: number = Number.MAX_VALUE;
    for (let i: number = 0; i < candidates.length; i++) {
      const px: number = candidates[i].pixels;
      const ad: number = aspectDiffOf(candidates[i], wantAspect);
      if (ad < bestAspect - 1e-6 || (Math.abs(ad - bestAspect) <= 1e-6 && px < minPx)) {
        bestIdx = i;
        minPx = px;
        bestAspect = ad;
      }
    }
  }
  if (bestIdx < 0) {
    return undefined;
  }
  // 4) 同尺寸并列时偏向 RGBA
  const peers: Array<number> = [];
  for (let i: number = 0; i < candidates.length; i++) {
    if (candidates[i].width === candidates[bestIdx].width && candidates[i].height === candidates[bestIdx].height) {
      peers.push(i);
    }
  }
  return new PreviewSelection(preferRgbaIndex(candidates, peers, rgbaFormat), kind);
}
