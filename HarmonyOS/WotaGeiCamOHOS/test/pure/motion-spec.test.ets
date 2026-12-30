/**
 * 三档动效规格（MotionSpec）纯层测试：
 * 对齐上游 Motion.kt / WotaSpring.kt / MotionSpecScaleTest.kt / MotionCapsuleSpecTest.kt /
 * WotaMenuPopupMotionTest.kt 的全部数值断言，并源码守卫纯层零平台 Kit 依赖。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  MotionCurveKind, MotionMode, MotionSpec, MotionTiming, WotaMenuMotionParams, WotaSpring,
  menuMotionParamsFor, parseMotionMode
} from '../../entry/src/main/ets/core/MotionSpec';
import { WotaMotion } from '../../entry/src/main/ets/ui/WotaTokens';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/core/MotionSpec.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function codeOnly(src: string): string {
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function assertTiming(
  t: MotionTiming,
  kind: MotionCurveKind,
  durationMs: number,
  msg: string
): void {
  assertEq(kind, t.kind, msg + ' kind');
  assertEq(durationMs, t.durationMs, msg + ' durationMs');
}

function assertSpring(t: MotionTiming, response: number, damping: number, msg: string): void {
  assertEq(MotionCurveKind.SPRING, t.kind, msg + ' kind');
  assertEq(0, t.durationMs, msg + ' spring has no fixed duration');
  assertEq(response, t.response, msg + ' response');
  assertEq(damping, t.damping, msg + ' damping');
}

test('parseMotionMode_三档合法值与坏串回退FLUENT', () => {
  assertEq(MotionMode.PLAIN, parseMotionMode('PLAIN'));
  assertEq(MotionMode.FLUENT, parseMotionMode('FLUENT'));
  assertEq(MotionMode.LIQUID, parseMotionMode('LIQUID'));
  assertEq('PLAIN', MotionMode.PLAIN as string);
  assertEq('FLUENT', MotionMode.FLUENT as string);
  assertEq('LIQUID', MotionMode.LIQUID as string);
  // 坏串/未知/大小写不符一律回 FLUENT
  assertEq(MotionMode.FLUENT, parseMotionMode(''));
  assertEq(MotionMode.FLUENT, parseMotionMode('fluent'));
  assertEq(MotionMode.FLUENT, parseMotionMode('UNKNOWN'));
  assertEq(MotionMode.FLUENT, parseMotionMode('LIQUID '));
});

test('WotaSpring_v2点3三槽位值', () => {
  assertEq(0.32, WotaSpring.FLOAT.response);
  assertEq(0.65, WotaSpring.FLOAT.dampingFraction);
  assertEq(0.42, WotaSpring.OFFSET.response);
  assertEq(0.80, WotaSpring.OFFSET.dampingFraction);
  assertEq(0.20, WotaSpring.PRESS.response);
  assertEq(0.90, WotaSpring.PRESS.dampingFraction);
});

test('FLUENT档_415ms全工程S缓动与各项令牌', () => {
  const m = new MotionSpec(MotionMode.FLUENT, 1, false);
  assertEq(MotionMode.FLUENT, m.mode);
  assertFalse(m.reduced);
  assertEq(1, m.scale);

  assertEq(WotaMotion.COMMIT_MS, m.durationMs);
  assertEq(415, m.durationMs);
  assertEq(750, m.enterMs);
  assertEq(240, m.interactMs);
  assertEq(180, m.exitMs);
  assertEq(240, m.intSizeDurationMs);
  assertEq(120, m.wiggleHalfDurationMs);

  assertTiming(m.floatTiming, MotionCurveKind.EASING, 415, 'float');
  assertTiming(m.offsetTiming, MotionCurveKind.EASING, 415, 'offset');
  assertTiming(m.enterTiming, MotionCurveKind.EASING, 750, 'enter');
  assertTiming(m.interactTiming, MotionCurveKind.EASING, 240, 'interact');
  assertTiming(m.exitTiming, MotionCurveKind.EASING, 180, 'exit');
  assertTiming(m.intSizeTiming, MotionCurveKind.EASING, 240, 'intSize');
  assertTiming(m.pressTiming, MotionCurveKind.EASING, 240, 'press');
  assertTiming(m.permBreathHalfTiming, MotionCurveKind.EASING, 800, 'permBreathHalf');
  assertTiming(m.staggerInTiming, MotionCurveKind.EASING, 180, 'staggerIn');
  assertTiming(m.magneticTiming, MotionCurveKind.EASING, 415, 'magnetic');
  assertTiming(m.toastRiseTiming, MotionCurveKind.EASING, 415, 'toastRise');
  assertTiming(m.wiggleHalfTiming, MotionCurveKind.EASING, 120, 'wiggleHalf');

  assertTrue(m.magneticEnabled);
  assertEq(4, m.toastRiseDp);
  assertEq(4, m.titleRiseDp);
  assertTrue(m.permBreathEnabled);
  assertTrue(m.emberSliderEnabled);
  assertTrue(m.wiggleEnabled);
  assertEq(0.97, m.pressScale);
});

test('PLAIN档_120ms线性降级且形变与燃薪关闭', () => {
  const m = new MotionSpec(MotionMode.PLAIN, 1, false);
  assertEq(120, m.durationMs);
  assertEq(750, m.enterMs);
  assertEq(240, m.interactMs);
  assertEq(180, m.exitMs);
  assertEq(240, m.intSizeDurationMs);
  assertEq(120, m.wiggleHalfDurationMs);

  // PLAIN 专属线性槽位
  assertTiming(m.floatTiming, MotionCurveKind.LINEAR, 120, 'float');
  assertTiming(m.offsetTiming, MotionCurveKind.LINEAR, 120, 'offset');
  assertTiming(m.staggerInTiming, MotionCurveKind.LINEAR, 120, 'staggerIn');
  assertTiming(m.magneticTiming, MotionCurveKind.LINEAR, 120, 'magnetic');
  assertTiming(m.toastRiseTiming, MotionCurveKind.LINEAR, 120, 'toastRise');
  assertTiming(m.permBreathHalfTiming, MotionCurveKind.LINEAR, 0, 'permBreathHalf');
  // 方向词汇表与上游 Motion.kt 同口径：fluentEasing 仅 reduced 才切 Linear
  assertTiming(m.enterTiming, MotionCurveKind.EASING, 750, 'enter');
  assertTiming(m.interactTiming, MotionCurveKind.EASING, 240, 'interact');
  assertTiming(m.exitTiming, MotionCurveKind.EASING, 180, 'exit');
  assertTiming(m.intSizeTiming, MotionCurveKind.EASING, 240, 'intSize');
  assertTiming(m.pressTiming, MotionCurveKind.EASING, 240, 'press');
  assertTiming(m.wiggleHalfTiming, MotionCurveKind.EASING, 120, 'wiggleHalf');

  assertTrue(m.magneticEnabled);
  assertEq(0, m.toastRiseDp);
  assertEq(0, m.titleRiseDp);
  assertFalse(m.permBreathEnabled);
  assertFalse(m.emberSliderEnabled);
  assertFalse(m.wiggleEnabled);
  assertEq(0.98, m.pressScale);
  // PLAIN 无错峰
  assertEq(0, m.staggerDelayMs(0));
  assertEq(0, m.staggerDelayMs(3));
});

test('LIQUID档_260ms账面与弹簧槽位逐项', () => {
  const m = new MotionSpec(MotionMode.LIQUID, 1, false);
  assertEq(260, m.durationMs);
  assertEq(750, m.enterMs);
  assertEq(240, m.interactMs);
  assertEq(180, m.exitMs);
  assertEq(240, m.intSizeDurationMs);
  assertEq(120, m.wiggleHalfDurationMs);

  // 弹簧槽位（对应 WotaSpring）
  assertSpring(m.floatTiming, 0.32, 0.65, 'float');
  assertSpring(m.offsetTiming, 0.42, 0.80, 'offset');
  assertSpring(m.pressTiming, 0.20, 0.90, 'press');
  assertSpring(m.permBreathHalfTiming, 0.32, 0.65, 'permBreathHalf');
  assertSpring(m.staggerInTiming, 0.18, 0.65, 'staggerIn');
  assertSpring(m.magneticTiming, 0.42, 0.80, 'magnetic');
  assertSpring(m.toastRiseTiming, 0.32, 0.65, 'toastRise');
  // 方向词汇表仍是 S 缓动固定时长（上游 Motion.kt 同款）
  assertTiming(m.enterTiming, MotionCurveKind.EASING, 750, 'enter');
  assertTiming(m.interactTiming, MotionCurveKind.EASING, 240, 'interact');
  assertTiming(m.exitTiming, MotionCurveKind.EASING, 180, 'exit');
  assertTiming(m.intSizeTiming, MotionCurveKind.EASING, 240, 'intSize');
  assertTiming(m.wiggleHalfTiming, MotionCurveKind.EASING, 120, 'wiggleHalf');

  assertTrue(m.magneticEnabled);
  assertEq(8, m.toastRiseDp);
  assertEq(8, m.titleRiseDp);
  assertTrue(m.permBreathEnabled);
  assertTrue(m.emberSliderEnabled);
  assertTrue(m.wiggleEnabled);
  assertEq(0.97, m.pressScale);
  assertEq(0, m.staggerDelayMs(0));
  assertEq(20, m.staggerDelayMs(1));
  assertEq(40, m.staggerDelayMs(2));
  assertEq(60, m.staggerDelayMs(3));
  assertEq(60, m.staggerDelayMs(9));
  assertEq(0, m.staggerDelayMs(-3));
});

test('时间倍率_乘每项时长且非法值回退1', () => {
  // FLUENT ×20：415ms → 8300ms；INTERACT_MS ×20 = 4800
  const twenty = new MotionSpec(MotionMode.FLUENT, 20, false);
  assertEq(20, twenty.scale);
  assertEq(WotaMotion.COMMIT_MS * 20, twenty.durationMs);
  assertEq(8300, twenty.durationMs);
  assertEq(WotaMotion.INTERACT_MS * 20, twenty.intSizeDurationMs);
  assertEq(4800, twenty.intSizeDurationMs);
  assertEq(750 * 20, twenty.enterMs);
  assertEq(180 * 20, twenty.exitMs);
  assertEq(8300, twenty.floatTiming.durationMs);
  assertEq(2400, twenty.wiggleHalfDurationMs);
  assertEq(2400, twenty.wiggleHalfTiming.durationMs);

  // PLAIN 用比值钉（PLAIN_MS 私有常量）与 LIQUID durationMs 同乘
  assertEq(new MotionSpec(MotionMode.PLAIN, 1, false).durationMs * 2,
    new MotionSpec(MotionMode.PLAIN, 2, false).durationMs);
  assertEq(new MotionSpec(MotionMode.LIQUID, 1, false).durationMs * 3,
    new MotionSpec(MotionMode.LIQUID, 3, false).durationMs);
  assertEq(780, new MotionSpec(MotionMode.LIQUID, 3, false).durationMs);

  // 非法倍率（0 / 负数 / NaN / ±Infinity）必须退回 1
  const badScales: Array<number> = [0, -1, -20, Number.NaN, Number.POSITIVE_INFINITY, Number.NEGATIVE_INFINITY];
  for (const bad of badScales) {
    const spec = new MotionSpec(MotionMode.FLUENT, bad, false);
    assertEq(1, spec.scale, '非法倍率回落 1：' + bad);
    assertEq(WotaMotion.COMMIT_MS, spec.durationMs, '非法倍率不改变时长：' + bad);
  }
});

test('reduced系统减少动效_时长归零与形变停用', () => {
  const f = new MotionSpec(MotionMode.FLUENT, 1, true);
  assertTrue(f.reduced);
  assertEq(0, f.durationMs);
  assertEq(0, f.enterMs);
  assertEq(0, f.interactMs);
  assertEq(0, f.exitMs);
  assertEq(0, f.intSizeDurationMs);
  // 上游 wiggleSpec 的 scaled(120).coerceAtLeast(1)
  assertEq(1, f.wiggleHalfDurationMs);
  assertEq(1, f.wiggleHalfTiming.durationMs);

  const allTimings: Array<MotionTiming> = [
    f.floatTiming, f.offsetTiming, f.enterTiming, f.interactTiming, f.exitTiming,
    f.intSizeTiming, f.pressTiming, f.permBreathHalfTiming, f.staggerInTiming,
    f.magneticTiming, f.toastRiseTiming
  ];
  for (const t of allTimings) {
    assertEq(MotionCurveKind.LINEAR, t.kind, 'reduced 缓动统一线性');
    assertEq(0, t.durationMs, 'reduced 时长归零');
  }

  assertFalse(f.magneticEnabled);
  assertEq(0, f.toastRiseDp);
  assertEq(0, f.titleRiseDp);
  assertFalse(f.permBreathEnabled);
  assertFalse(f.emberSliderEnabled);
  assertFalse(f.wiggleEnabled);
  assertEq(1, f.pressScale);
  assertEq(0, f.staggerDelayMs(3));

  // LIQUID + reduced：弹簧全部退化为 0ms 线性，capsuleTiming 亦直达
  const l = new MotionSpec(MotionMode.LIQUID, 1, true);
  assertEq(0, l.durationMs);
  assertTiming(l.floatTiming, MotionCurveKind.LINEAR, 0, 'float reduced');
  assertTiming(l.offsetTiming, MotionCurveKind.LINEAR, 0, 'offset reduced');
  assertTiming(l.pressTiming, MotionCurveKind.LINEAR, 0, 'press reduced');
  assertTiming(l.permBreathHalfTiming, MotionCurveKind.LINEAR, 0, 'permBreathHalf reduced');
  assertTiming(l.staggerInTiming, MotionCurveKind.LINEAR, 0, 'staggerIn reduced');
  assertTiming(l.magneticTiming, MotionCurveKind.LINEAR, 0, 'magnetic reduced');
  assertTiming(l.toastRiseTiming, MotionCurveKind.LINEAR, 0, 'toastRise reduced');
  assertTiming(l.capsuleTiming(MotionMode.LIQUID), MotionCurveKind.LINEAR, 0, 'capsule reduced');
  assertEq(1, l.pressScale);
  assertEq(0, l.toastRiseDp);
  assertFalse(l.magneticEnabled);
  assertFalse(l.emberSliderEnabled);
  assertFalse(l.wiggleEnabled);
});

test('capsuleTiming_过渡由被点选项自身风格决定', () => {
  const liquid = new MotionSpec(MotionMode.LIQUID, 1, false);
  // 被点液态：spring 0.42 / 0.65
  const cLiquid = liquid.capsuleTiming(MotionMode.LIQUID);
  assertSpring(cLiquid, 0.42, 0.65, 'capsule LIQUID');
  // 被点流畅：415ms S 曲线
  const cFluent = liquid.capsuleTiming(MotionMode.FLUENT);
  assertTiming(cFluent, MotionCurveKind.EASING, 415, 'capsule FLUENT');
  assertEq(WotaMotion.COMMIT_MS, cFluent.durationMs);
  // 被点无动画：120ms 线性
  const cPlain = liquid.capsuleTiming(MotionMode.PLAIN);
  assertTiming(cPlain, MotionCurveKind.LINEAR, 120, 'capsule PLAIN');

  // reduced 时被点液态也 0ms 线性
  const reducedLiquid = new MotionSpec(MotionMode.LIQUID, 1, true);
  assertTiming(reducedLiquid.capsuleTiming(MotionMode.LIQUID), MotionCurveKind.LINEAR, 0, 'capsule LIQUID reduced');

  // timeScale 同样作用于流畅迁格时长
  const fluent20 = new MotionSpec(MotionMode.FLUENT, 20, false);
  assertTiming(fluent20.capsuleTiming(MotionMode.FLUENT), MotionCurveKind.EASING, 8300, 'capsule FLUENT x20');
  assertSpring(fluent20.capsuleTiming(MotionMode.LIQUID), 0.42, 0.65, 'capsule LIQUID from FLUENT');
});

test('menuMotionParamsFor_四组参数对齐WotaMenuPopupMotionTest', () => {
  const plain: WotaMenuMotionParams =
    menuMotionParamsFor(new MotionSpec(MotionMode.PLAIN, 1, false));
  assertFalse(plain.animateEntrance);
  assertEq(1, plain.initialScale);
  assertEq(0, plain.riseDp);
  assertFalse(plain.staggerRows);
  assertEq(0.98, plain.rowPressScale);

  const fluent: WotaMenuMotionParams =
    menuMotionParamsFor(new MotionSpec(MotionMode.FLUENT, 1, false));
  assertTrue(fluent.animateEntrance);
  assertEq(0.95, fluent.initialScale);
  assertEq(4, fluent.riseDp);
  assertFalse(fluent.staggerRows);
  assertEq(0.97, fluent.rowPressScale);

  const liquid: WotaMenuMotionParams =
    menuMotionParamsFor(new MotionSpec(MotionMode.LIQUID, 1, false));
  assertTrue(liquid.animateEntrance);
  assertEq(0.88, liquid.initialScale);
  assertEq(8, liquid.riseDp);
  assertTrue(liquid.staggerRows);
  assertEq(0.97, liquid.rowPressScale);

  // 系统减少动效：即使 LIQUID 也立即降级为无入场、无错峰、无按压缩放
  const reducedLiquid: WotaMenuMotionParams =
    menuMotionParamsFor(new MotionSpec(MotionMode.LIQUID, 1, true));
  assertFalse(reducedLiquid.animateEntrance);
  assertEq(1, reducedLiquid.initialScale);
  assertEq(0, reducedLiquid.riseDp);
  assertFalse(reducedLiquid.staggerRows);
  assertEq(1, reducedLiquid.rowPressScale);

  // FLUENT + reduced 同走无入场分支
  const reducedFluent: WotaMenuMotionParams =
    menuMotionParamsFor(new MotionSpec(MotionMode.FLUENT, 1, true));
  assertFalse(reducedFluent.animateEntrance);
  assertEq(1, reducedFluent.initialScale);
  assertEq(0, reducedFluent.riseDp);
  assertEq(1, reducedFluent.rowPressScale);
});

test('MotionSpec纯层零平台Kit依赖', () => {
  const raw: string = readFileSync(resolve(srcRoot(), 'entry/src/main/ets/core/MotionSpec.ets'), 'utf8');
  const code: string = codeOnly(raw);
  assertEq(-1, code.indexOf('@kit.'), 'MotionSpec.ets 不得 import 平台 Kit');
  assertEq(-1, code.indexOf('@ohos.'), 'MotionSpec.ets 不得 import 平台 Kit');
  assertTrue(code.indexOf('emberSliderEnabled') >= 0, '单一总闸 emberSliderEnabled 必须在场');
});
