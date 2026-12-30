/**
 * 鸿蒙端 XComponent 硬件直出策略与运行时健康守卫（对齐 Android SurfaceViewDirectPolicy.kt）：
 * - SURFACE（硬件直出）默认开启，仅 GPU 渲染、用户开关开启、非分屏、未降级时生效；
 * - 运行时若发生 EGL 窗口面创建失败、短窗内连续 swap 失败或相机出帧但上屏停滞，
 *   自动置位降级并切回 TEXTURE（纹理合成），录制期间延迟切换以免中断录像。
 */

export enum PreviewRenderMode {
  GPU = 0,
  DIRECT = 1
}

export function resolveUseSurfaceDirect(
  renderMode: PreviewRenderMode,
  userEnabled: boolean,
  splitOn: boolean,
  splitProgress: number,
  degradedToTextureView: boolean
): boolean {
  if (renderMode !== PreviewRenderMode.GPU) {
    return false;
  }
  if (!userEnabled) {
    return false;
  }
  if (splitOn || splitProgress >= 0.001) {
    return false;
  }
  if (degradedToTextureView) {
    return false;
  }
  return true;
}

/** 原生上屏健康串解析结果："ready(0/1),createErr,swapDrops,swappedFrames,consumedFrames" */
export class DisplayHealthSnapshot {
  ready: boolean;
  createErr: number;
  swapDrops: number;
  swappedFrames: number;
  consumedFrames: number;

  constructor(ready: boolean, createErr: number, swapDrops: number, swappedFrames: number,
    consumedFrames: number) {
    this.ready = ready;
    this.createErr = createErr;
    this.swapDrops = swapDrops;
    this.swappedFrames = swappedFrames;
    this.consumedFrames = consumedFrames;
  }
}

export function parseDisplayHealth(raw: string): DisplayHealthSnapshot | undefined {
  if (typeof raw !== 'string' || raw === '') {
    return undefined;
  }
  const parts: Array<string> = raw.split(',');
  if (parts.length !== 5) {
    return undefined;
  }
  const createErr: number = Number.parseInt(parts[1], 10);
  const swapDrops: number = Number.parseInt(parts[2], 10);
  const swappedFrames: number = Number.parseInt(parts[3], 10);
  const consumedFrames: number = Number.parseInt(parts[4], 10);
  if (!Number.isFinite(createErr) || !Number.isFinite(swapDrops) ||
    !Number.isFinite(swappedFrames) || !Number.isFinite(consumedFrames)) {
    return undefined;
  }
  return new DisplayHealthSnapshot(parts[0] === '1', createErr, swapDrops, swappedFrames, consumedFrames);
}

/**
 * XComponent SURFACE 硬件直出的运行时设备支持与健康自动降级守卫。
 * 任何 EGL 建面失败、短窗内连续窗口 swap 失败、或相机出帧但上屏停滞达到阈值，
 * 均置位降级并返回 true（仅首次触发），调用方据此切回 TEXTURE 并重建承载视图。
 */
export class SurfaceDirectHealthGuard {
  readonly swapDropWindowMs: number;
  readonly maxSwapDropsInWindow: number;
  readonly maxDisplayStalls: number;
  private degradedFlag: boolean = false;
  private degradeReasonText: string = '';
  private swapDropTimestamps: Array<number> = [];
  private stallCount: number = 0;

  constructor(swapDropWindowMs: number = 10000, maxSwapDropsInWindow: number = 2,
    maxDisplayStalls: number = 2) {
    this.swapDropWindowMs = swapDropWindowMs;
    this.maxSwapDropsInWindow = maxSwapDropsInWindow;
    this.maxDisplayStalls = maxDisplayStalls;
  }

  get degraded(): boolean {
    return this.degradedFlag;
  }

  get degradeReason(): string {
    return this.degradeReasonText;
  }

  onWindowSurfaceCreateFailed(eglError: number): boolean {
    if (this.degradedFlag) {
      return false;
    }
    this.degradedFlag = true;
    const code: string = (eglError >>> 0).toString(16);
    this.degradeReasonText = `egl_create_failed_0x${code}`;
    return true;
  }

  onWindowSwapDropped(nowMs: number): boolean {
    if (this.degradedFlag) {
      return false;
    }
    while (this.swapDropTimestamps.length > 0 &&
      nowMs - this.swapDropTimestamps[0] > this.swapDropWindowMs) {
      this.swapDropTimestamps.shift();
    }
    this.swapDropTimestamps.push(nowMs);
    if (this.swapDropTimestamps.length >= this.maxSwapDropsInWindow) {
      this.degradedFlag = true;
      this.degradeReasonText = 'window_swap_dropped';
      return true;
    }
    return false;
  }

  onDisplayStall(hasWindowSurface: boolean): boolean {
    if (this.degradedFlag) {
      return false;
    }
    this.stallCount++;
    if (this.stallCount >= this.maxDisplayStalls) {
      this.degradedFlag = true;
      this.degradeReasonText = hasWindowSurface
        ? 'display_stall_with_surface' : 'display_stall_no_surface';
      return true;
    }
    return false;
  }

  onDisplayHealthy(): void {
    this.stallCount = 0;
  }

  reset(): void {
    this.degradedFlag = false;
    this.degradeReasonText = '';
    this.stallCount = 0;
    this.swapDropTimestamps = [];
  }
}
