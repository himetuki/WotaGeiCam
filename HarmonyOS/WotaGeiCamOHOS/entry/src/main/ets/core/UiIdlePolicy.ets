/**
 * 无操作 UI 低刷新率策略（鸿蒙端对齐 Android UiIdlePolicy.kt）：
 * - 无触摸且无弹层/交互超过 UI_IDLE_TIMEOUT_MS 后切入空闲低刷态；
 * - 空闲态下水平俯仰仪降频到 10Hz 且过滤微抖，大幅转动 >= LEVEL_WAKE_JUMP_DEG 即时直通；
 * - 交互态恢复高刷，XComponent 期望帧率与状态轮询随之切回活跃周期。
 */
export const UI_IDLE_TIMEOUT_MS: number = 3000;
export const LEVEL_IDLE_MIN_INTERVAL_MS: number = 100;
export const LEVEL_IDLE_MIN_STEP_DEG: number = 0.25;
export const LEVEL_WAKE_JUMP_DEG: number = 1.5;
export const LEVEL_ACTIVE_MIN_STEP_DEG: number = 0.05;
export const LUMA_ACTIVE_PERIOD_MS: number = 250;
export const LUMA_IDLE_PERIOD_MS: number = 1000;
export const STATUS_ACTIVE_INTERVAL_MS: number = 500;
export const STATUS_IDLE_INTERVAL_MS: number = 1000;

/**
 * 为支持多刷新率档位的屏幕挑选空闲低刷新率目标（Hz）。
 * 返回 undefined 表示单档屏（如仅 60Hz）或不存在满足预览帧率下限的低刷档，调用方不改写窗口刷新率。
 */
export function selectIdleRefreshRateHz(supportedRatesHz: Array<number>, previewFps: number): number | undefined {
  const distinct: Array<number> = [];
  for (const rate of supportedRatesHz) {
    if (Number.isFinite(rate) && rate > 0 && distinct.indexOf(rate) < 0) {
      distinct.push(rate);
    }
  }
  distinct.sort((a: number, b: number): number => a - b);
  if (distinct.length < 2) {
    return undefined;
  }
  const maxRate: number = distinct[distinct.length - 1];
  const floorHz: number = Math.max(30, previewFps);
  const candidates: Array<number> = [];
  for (const rate of distinct) {
    if (rate < maxRate - 1 && rate >= floorHz) {
      candidates.push(rate);
    }
  }
  if (candidates.length === 0) {
    return undefined;
  }
  for (const c of candidates) {
    if (c <= 60.5) {
      return c;
    }
  }
  return candidates[0];
}

/**
 * 水平仪/俯仰仪单个通道是否应发布本次采样给 UI：
 * - 活跃态：变化 >= LEVEL_ACTIVE_MIN_STEP_DEG 即放行；
 * - 空闲态：大幅转动（>= LEVEL_WAKE_JUMP_DEG）即时放行；其余需满足
 *   距上次发布 >= LEVEL_IDLE_MIN_INTERVAL_MS 且变化 >= LEVEL_IDLE_MIN_STEP_DEG。
 */
export function shouldEmitLevelSample(
  prevValue: number,
  nextValue: number,
  elapsedSinceEmitMs: number,
  idleLowRate: boolean
): boolean {
  const delta: number = Math.abs(nextValue - prevValue);
  if (!idleLowRate) {
    return delta >= LEVEL_ACTIVE_MIN_STEP_DEG;
  }
  if (delta >= LEVEL_WAKE_JUMP_DEG) {
    return true;
  }
  return elapsedSinceEmitMs >= LEVEL_IDLE_MIN_INTERVAL_MS && delta >= LEVEL_IDLE_MIN_STEP_DEG;
}

/**
 * 计算 XComponent 期望帧率参数：
 * - 活跃态：0 = 交给 native 恢复默认活跃区间（30..120，expected 60）；
 * - 空闲低刷：按预览帧率（缺省 30）锁定在 30..60Hz，降低无操作时的上屏唤醒。
 */
export function expectedXComponentFpsOf(idleLowRate: boolean, previewFps: number): number {
  if (!idleLowRate) {
    return 0;
  }
  const base: number = Number.isFinite(previewFps) && previewFps > 0 ? Math.round(previewFps) : 30;
  return Math.max(30, Math.min(60, base));
}
