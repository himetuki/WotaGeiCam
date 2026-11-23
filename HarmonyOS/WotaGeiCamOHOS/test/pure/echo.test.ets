/**
 * Echo（R2 高光拖影）纯函数全表（上游 core/Echo.kt 逐项对拍）。
 *
 * 覆盖：出厂默认、sanitize 幂等、倍数→衰减、双模式补丁门（mask/tint）、
 * 持久化串往返与坏串回默认、状态行优先级。
 */
import {
  ECHO_DEFAULT, ECHO_GAIN_MAX, ECHO_MULTIPLIER_MAX, ECHO_MULTIPLIER_MIN, ECHO_THRESHOLD_MAX,
  ECHO_THRESHOLD_MIN, ECHO_TRAIL_COLOR_DEFAULT, ECHO_TRAIL_TOL_MAX, ECHO_TRAIL_TOL_MIN,
  EchoParams, EchoStatus, EchoMode, EchoTrailColorMode, decodeEcho, echoDecayOf, echoModeName,
  echoStatusNote, echoTrailColorModeName, echoTrailMaskOf, echoTrailTintOf, echoTrailTintRgbOf,
  echoTrailTolOf, encodeEcho
} from '../../entry/src/main/ets/core/Echo';

test('Echo出厂默认_关_保持亮度_2倍_白补丁关', () => {
  const d: EchoParams = ECHO_DEFAULT;
  assertFalse(d.enabled, '出厂必须关（零代价口径：源码逐字不变、离屏链零调用）');
  assertEq(EchoMode.KEEP_BRIGHTNESS, d.mode, '出厂保持亮度（B 站脚本默认档）');
  assertEq(2, d.multiplier, '出厂 2 倍');
  assertEq(0.9, d.threshold);
  assertEq(1.0, d.gain);
  assertEq(EchoTrailColorMode.OFF, d.trailColorMode);
  assertEq(ECHO_TRAIL_COLOR_DEFAULT, d.trailColor);
  assertEq(0.3, d.trailTol);
  assertEq(2, ECHO_MULTIPLIER_MIN);
  assertEq(10, ECHO_MULTIPLIER_MAX, '倍数封顶 10（100× 翻车经验）');
});

test('Echo_sanitize钳进安全域且幂等', () => {
  const wild: EchoParams = new EchoParams({
    multiplier: 99, threshold: 9, gain: 9, trailTol: 9, trailColor: -1
  }).sanitize();
  assertEq(2, wild.multiplier, '倍数域外回 2（上游 if in MIN..MAX else 2，不夹到端点）');
  assertEq(ECHO_THRESHOLD_MAX, wild.threshold);
  assertEq(ECHO_GAIN_MAX, wild.gain);
  assertEq(ECHO_TRAIL_TOL_MAX, wild.trailTol);
  assertEq(0xFFFFFFFF, wild.trailColor, '负 ARGB 模 2^32 回白');
  assertEq(ECHO_THRESHOLD_MIN, new EchoParams({ threshold: 0.1 }).sanitize().threshold);
  assertEq(ECHO_TRAIL_TOL_MIN, new EchoParams({ trailTol: 0.01 }).sanitize().trailTol);
  const inRange: EchoParams = ECHO_DEFAULT;
  assertTrue(inRange.sameAs(inRange.sanitize()), '域内值 sanitize 不动');
  assertTrue(inRange.sameAs(inRange.sanitize().sanitize()), '幂等');
});

test('Echo倍数到衰减_0_5的1除N减1次方', () => {
  assertEq(0.5, echoDecayOf(2), 'N=2 → 0.5');
  assertTrue(Math.abs(echoDecayOf(3) - 0.70710678) < 1e-6, 'N=3 → ≈0.7071');
  assertTrue(Math.abs(echoDecayOf(10) - 0.925875) < 1e-5, 'N=10 → ≈0.9259');
  assertEq(0.5, echoDecayOf(1), '域外按 2 处理（1 倍 = 没有拖影，关掉才是正解）');
  assertTrue(echoDecayOf(6) > echoDecayOf(3), '拖尾长度随 N 单调变长');
});

test('Echo拖尾补丁门_只在TRAIL档参与', () => {
  const kb: EchoParams = new EchoParams({
    enabled: true, mode: EchoMode.KEEP_BRIGHTNESS, trailColorMode: EchoTrailColorMode.ONLY
  });
  assertEq(0, echoTrailMaskOf(kb), 'KB 档恒 0');
  assertEq(0, echoTrailTintOf(kb), 'KB 档恒 0');
  const only: EchoParams = new EchoParams({ mode: EchoMode.TRAIL, trailColorMode: EchoTrailColorMode.ONLY });
  assertEq(1, echoTrailMaskOf(only), '择 → mask=1');
  const except: EchoParams = new EchoParams({ mode: EchoMode.TRAIL, trailColorMode: EchoTrailColorMode.EXCEPT });
  assertEq(2, echoTrailMaskOf(except), '除 → mask=2');
  const add: EchoParams = new EchoParams({ mode: EchoMode.TRAIL, trailColorMode: EchoTrailColorMode.ADD });
  assertEq(1, echoTrailTintOf(add), '加 → tint=1');
  const sub: EchoParams = new EchoParams({ mode: EchoMode.TRAIL, trailColorMode: EchoTrailColorMode.SUBTRACT });
  assertEq(2, echoTrailTintOf(sub), '减 → tint=2');
  assertEq(0, echoTrailMaskOf(add), '加/减不筛源');
  assertEq(0, echoTrailTintOf(only), '择/除不染色');
});

test('Echo补丁色与容差_uniform口径', () => {
  const p: EchoParams = new EchoParams({ trailColor: 0xFFFF8000, trailTol: 0.42 });
  const rgb: Array<number> = echoTrailTintRgbOf(p);
  assertTrue(Math.abs(rgb[0] - 1) < 1e-6 && Math.abs(rgb[1] - 128 / 255) < 1e-6 &&
    Math.abs(rgb[2] - 0) < 1e-6, 'ARGB → RGB 只取低 24 位');
  assertEq(0.42, echoTrailTolOf(p));
  assertEq(ECHO_TRAIL_TOL_MAX, echoTrailTolOf(new EchoParams({ trailTol: 9 })), '容差先 sanitize');
});

test('Echo持久化串_往返精确且键序固定', () => {
  const p: EchoParams = new EchoParams({
    enabled: true, mode: EchoMode.TRAIL, multiplier: 7, threshold: 0.85, gain: 1.5,
    trailColorMode: EchoTrailColorMode.SUBTRACT, trailColor: 0xFF00FF00, trailTol: 0.55
  }).sanitize();
  const raw: string = encodeEcho(p);
  assertEq('enabled=1;mode=TRAIL;multiplier=7;threshold=0.85;gain=1.5;tcm=SUBTRACT;tc=FF00FF00;ttol=0.55',
    raw, '键序/枚举名/大写十六进制与上游逐字');
  assertTrue(p.sameAs(decodeEcho(raw)), '往返精确');
  assertEq('KEEP_BRIGHTNESS', echoModeName(EchoMode.KEEP_BRIGHTNESS));
  assertEq('OFF', echoTrailColorModeName(EchoTrailColorMode.OFF));
});

test('Echo持久化串_坏值整串回默认_旧串缺可选键回补丁关', () => {
  assertTrue(ECHO_DEFAULT.sameAs(decodeEcho('')), '空串回默认');
  assertTrue(ECHO_DEFAULT.sameAs(decodeEcho('enabled=1')), '缺必填键回默认');
  assertTrue(ECHO_DEFAULT.sameAs(decodeEcho('enabled=1;mode=WAT;multiplier=2;threshold=0.9;gain=1')),
    '模式不认识回默认');
  assertTrue(ECHO_DEFAULT.sameAs(
    decodeEcho('enabled=1;mode=TRAIL;multiplier=2;threshold=0.9;gain=1;tcm=NOPE')),
    'tcm 在册但不认识 ⇒ 整串回默认（坏值不猜）');
  const old: EchoParams = decodeEcho('enabled=1;mode=TRAIL;multiplier=3;threshold=0.8;gain=1');
  assertEq(EchoTrailColorMode.OFF, old.trailColorMode, '旧串缺 tcm = 补丁关');
  assertEq(ECHO_TRAIL_COLOR_DEFAULT, old.trailColor, '旧串缺 tc = 白');
  assertEq(0.3, old.trailTol, '旧串缺 ttol = 出厂');
});

test('Echo状态行_直通优先_关着不显示_停用必可见', () => {
  assertTrue(echoStatusNote(undefined, true, false).indexOf('直通') >= 0, 'DIRECT 先说清楚');
  assertEq('', echoStatusNote(undefined, false, true), '关着不显示');
  assertEq('', echoStatusNote(new EchoStatus(true, true, false), true, true), '正常不刷状态行');
  assertTrue(echoStatusNote(new EchoStatus(false, true, true), true, true).indexOf('停用') >= 0,
    '链停用必须可见');
});
