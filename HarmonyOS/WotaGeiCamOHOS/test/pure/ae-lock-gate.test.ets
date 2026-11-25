/**
 * AE 锁定能力门控（2026-11-25 真机 ALN-AL00 报错闭环）。
 *
 * 现场：`手动对焦档本身即锁定，无需再锁（参数下发失败: exposureMode(Error: Operation not
 * allowed: Feature or mode unsupported.`）——手动对焦提示只是同屏文案，真正失败的是每次
 * 参数下发都无条件 `setExposureMode(LOCKED)`。
 *
 * 根因：OHOS 的 MANUAL 与 LOCK 都映射到 `EXPOSURE_MODE_LOCKED`；部分设备 ISO/快门范围
 * 可读，但 LOCKED 档本身不可用（能力假设）。`manualExposurePossible()` 只看了两个范围，
 * 于是 UI 允许进入手动曝光，下发侧每次抛错并被当成 failed 提示。
 *
 * 修法：会话期探测 `isExposureModeSupported(EXPOSURE_MODE_LOCKED)` → `aeLockSupported`；
 * 能力闸（UI 与总线）关 MANUAL/LOCK；下发侧再探测一次，不支持则 skipped（不是 failed），
 * 且不写只有 LOCKED 才生效的 SENSOR 键。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { CameraAbility, CameraAbilityArgs, RangeI } from '../../entry/src/main/ets/core/CameraAbility';
import { Rect, Size } from '../../entry/src/main/ets/core/Constants';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/core/CameraAbility.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function codeOnly(src: string): string {
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function sourceText(rel: string): string {
  return codeOnly(readFileSync(resolve(srcRoot(), rel), 'utf8'));
}

function ability(aeLockSupported: boolean | undefined): CameraAbility {
  const args: CameraAbilityArgs = {
    hardwareLevel: 1,
    sensorOrientation: 90,
    activeArray: new Rect(0, 0, 4000, 3000),
    jpegSizes: [],
    highSpeedSizes: [],
    videoSizes: [new Size(1920, 1080)],
    fpsRanges: [new RangeI(24, 24), new RangeI(30, 30)],
    highSpeedFps: new Map<Size, Array<RangeI>>(),
    iso: new RangeI(100, 3200),
    exposureNs: new RangeI(1000, 33_000_000),
    evRange: new RangeI(-4, 4),
    evStep: 1,
    afModes: new Set<number>([1]),
    awbModes: new Set<number>([1]),
    flashAvailable: true,
    maxRegionsAf: 1,
    maxRegionsAe: 1,
    minFocusDistanceDiopter: 1.0,
    zoomRatioRange: undefined,
    maxDigitalZoom: 8,
    oisAvailable: false,
    eisAvailable: true,
    highSpeedCapable: false,
    availableSurfaceFormats: [],
    aeLockSupported: aeLockSupported
  };
  return new CameraAbility(args);
}

test('AE锁定_设备不支持_范围可读也不可手动', () => {
  const a: CameraAbility = ability(false);
  assertFalse(a.aeLockPossible(), 'aeLockSupported=false ⇒ 不可锁');
  assertTrue(a.iso.ok() && a.exposureNs.ok(), '范围本身仍可读（这正是旧实现的误判来源）');
  assertFalse(a.manualExposurePossible(), '范围可读 ≠ 能锁：手动曝光必须关闸');
});

test('AE锁定_设备支持_手动可用', () => {
  const a: CameraAbility = ability(true);
  assertTrue(a.aeLockPossible());
  assertTrue(a.manualExposurePossible());
});

test('AE锁定_未探测_保持既有行为', () => {
  // undefined = 旧路径/探针失败：不因「查不到」把用户已选的手动档弹掉（与 WB 同口径）
  const a: CameraAbility = ability(undefined);
  assertTrue(a.aeLockPossible());
  assertTrue(a.manualExposurePossible());
});

test('接线_会话探测AE锁定能力并写入能力表', () => {
  const kit: string = sourceText('entry/src/main/ets/camera/KitAbility.ets');
  assertTrue(kit.indexOf('session.isExposureModeSupported(camera.ExposureMode.EXPOSURE_MODE_LOCKED)') >= 0,
    '会话期必须探测 EXPOSURE_MODE_LOCKED');
  assertTrue(kit.indexOf('aeLockSupported: aeLockSupported') >= 0, '探针结果写入 CameraAbilityArgs');
  const cap: string = sourceText('entry/src/main/ets/core/CameraAbility.ets');
  assertTrue(cap.indexOf('aeLockSupported: boolean | undefined;') >= 0, '能力字段在册');
  assertTrue(cap.indexOf('return this.aeLockPossible() && this.iso.ok() && this.exposureNs.ok();') >= 0,
    'manualExposurePossible 必须把 AE 锁定能力算进去');
});

test('接线_UI与总线关闸MANUAL与LOCK', () => {
  const pills: string = sourceText('entry/src/main/ets/ui/ParamPills.ets');
  assertTrue(pills.indexOf('new PillOption(AeMode.LOCK as number, aeLabel(AeMode.LOCK), this.lockPossible)') >= 0,
    'LOCK 选项必须过能力闸（不许恒 true）');
  assertTrue(pills.indexOf('lockPossible: this.ability !== undefined && this.ability.aeLockPossible()') >= 0,
    '三处 AeModeRow 都必须传 lockPossible');
  const params: string = sourceText('entry/src/main/ets/core/WotaParams.ets');
  assertTrue(params.indexOf('this.aeMode.value === AeMode.LOCK && !a.aeLockPossible()') >= 0,
    '已选 LOCK 但设备不支持时必须回 AUTO');
});

test('接线_能力闸自动降级必须提示', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('refined.aeLockSupported === false') >= 0,
    '降级提示按 AE 锁定能力分支');
  assertTrue(cam.indexOf('本机不支持 AE 锁定/手动曝光，曝光模式已回到自动') >= 0,
    '自动降级必须给用户可见提示（不许静默弹回 AUTO）');
});

test('接线_下发侧先探测_不支持是skipped不是failed', () => {
  const src: string = sourceText('entry/src/main/ets/camera/RequestApplier.ets');
  assertTrue(src.indexOf('if (!session.isExposureModeSupported(desiredExposureMode))') >= 0,
    'setExposureMode 前必须探测目标档');
  assertTrue(src.indexOf('report.skipped.push(`exposureMode:unsupported(${desiredExposureMode})`)') >= 0,
    '不支持进 skipped（不是 failed，不弹「参数下发失败」）');
  assertFalse(src.indexOf('session.setExposureMode(exposureModeFor(p.aeMode));') >= 0,
    '无条件 setExposureMode（旧根因）必须消失');
  assertTrue(src.indexOf('if (manual && exposureLockActive)') >= 0,
    '只有 LOCKED 真正生效时才写 SENSOR 三件套');
  assertTrue(src.indexOf('report.skipped.push(\'iso: aeLockUnsupported\');') >= 0,
    '不支持时 ISO 自曝跳过');
});