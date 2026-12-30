/**
 * 无操作 UI 低刷新率策略（对齐 Android UiIdlePolicy.kt）纯逻辑单测。
 */
import {
  LEVEL_ACTIVE_MIN_STEP_DEG,
  LEVEL_IDLE_MIN_INTERVAL_MS,
  LEVEL_IDLE_MIN_STEP_DEG,
  LEVEL_WAKE_JUMP_DEG,
  LUMA_ACTIVE_PERIOD_MS,
  LUMA_IDLE_PERIOD_MS,
  STATUS_ACTIVE_INTERVAL_MS,
  STATUS_IDLE_INTERVAL_MS,
  UI_IDLE_TIMEOUT_MS,
  expectedXComponentFpsOf,
  selectIdleRefreshRateHz,
  shouldEmitLevelSample
} from '../../entry/src/main/ets/core/UiIdlePolicy';

test('空闲低刷_常量口径与Android对齐', () => {
  assertEq(3000, UI_IDLE_TIMEOUT_MS);
  assertEq(100, LEVEL_IDLE_MIN_INTERVAL_MS);
  assertEq(0.25, LEVEL_IDLE_MIN_STEP_DEG);
  assertEq(1.5, LEVEL_WAKE_JUMP_DEG);
  assertEq(0.05, LEVEL_ACTIVE_MIN_STEP_DEG);
  assertEq(250, LUMA_ACTIVE_PERIOD_MS);
  assertEq(1000, LUMA_IDLE_PERIOD_MS);
  assertEq(500, STATUS_ACTIVE_INTERVAL_MS);
  assertEq(1000, STATUS_IDLE_INTERVAL_MS);
});

test('空闲低刷_多档屏选择不高于60且不低于预览帧率_单档屏返回undefined', () => {
  assertEq(60, selectIdleRefreshRateHz([60, 90, 120], 30));
  assertEq(60, selectIdleRefreshRateHz([60, 120], 60));
  assertEq(30, selectIdleRefreshRateHz([30, 48, 60, 120], 30));
  assertEq(60, selectIdleRefreshRateHz([48, 60, 120], 50));
  assertEq(undefined, selectIdleRefreshRateHz([60], 30));
  assertEq(undefined, selectIdleRefreshRateHz([120], 30));
  // 预览帧率高于所有低刷档：无候选档
  assertEq(undefined, selectIdleRefreshRateHz([60, 90], 120));
  // 重复/非法值去重过滤
  assertEq(60, selectIdleRefreshRateHz([60, 60, 120, 120, -1, Number.NaN], 30));
  assertEq(undefined, selectIdleRefreshRateHz([], 30));
});

test('水平仪采样门控_活跃显著变化放行_空闲降频且大幅转动直通', () => {
  // 活跃态：>= 0.05° 即放行，不受时间间隔限制
  assertTrue(shouldEmitLevelSample(0, 0.05, 0, false));
  assertFalse(shouldEmitLevelSample(0, 0.01, 16, false));
  // 空闲态：微抖 + 未到 100ms 过滤
  assertFalse(shouldEmitLevelSample(0, 0.1, 50, true));
  // 空闲态：超过 100ms 且 >= 0.25° 放行，低于 0.25° 仍过滤
  assertTrue(shouldEmitLevelSample(0, 0.25, 100, true));
  assertFalse(shouldEmitLevelSample(0, 0.2, 500, true));
  // 空闲态：大幅转动 >= 1.5° 无视时间间隔即时直通
  assertTrue(shouldEmitLevelSample(0, 1.5, 0, true));
  assertTrue(shouldEmitLevelSample(0, -1.5, 0, true));
});

test('XComponent期望帧率_活跃交还默认_空闲锁预览帧率30到60', () => {
  assertEq(0, expectedXComponentFpsOf(false, 24));
  assertEq(0, expectedXComponentFpsOf(false, 60));
  assertEq(30, expectedXComponentFpsOf(true, 24));
  assertEq(30, expectedXComponentFpsOf(true, 30));
  assertEq(60, expectedXComponentFpsOf(true, 60));
  assertEq(60, expectedXComponentFpsOf(true, 120));
  assertEq(30, expectedXComponentFpsOf(true, 0));
  assertEq(30, expectedXComponentFpsOf(true, Number.NaN));
});
