/**
 * 上游等价补齐守卫（2026-11-23）：防抖胶囊与毛玻璃背板。
 *
 * 真缺口证据：① stabilize 三门控/applyAbility 回落/RequestApplier 下发全在册，但页面
 * 零写点 ⇒ OIS/EIS 永远选不了（上游 CameraPills.kt StabPill）；② 霜链 native 在册，
 * T31 重做后生产页丢失开关，只剩 GlPreview 试验页（上游 frost_blur）。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudSpec.ets'))) {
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

test('防抖_四档在册且写总线', () => {
  const pills: string = sourceText('entry/src/main/ets/ui/ParamPills.ets');
  assertTrue(pills.indexOf("'OIS+EIS'") >= 0, 'OIS+EIS 档在册');
  assertTrue(pills.indexOf('this.ability.oisAvailable') >= 0, 'OIS 能力门控在册');
  assertTrue(pills.indexOf('this.ability.eisAvailable') >= 0, 'EIS 能力门控在册');
  assertTrue(pills.indexOf('this.params.stabilize.value = opt.value as Stabilize;') >= 0,
    '选择写回 stabilize 总线（此前零写点 = 功能永远不可用）');
  assertTrue(pills.indexOf("groupLabel: '防抖'") >= 0, '分组标题在册');
});

test('毛玻璃_设置页开关与生产页下发', () => {
  const settings: string = sourceText('entry/src/main/ets/pages/Settings.ets');
  assertTrue(settings.indexOf("this.switchRow('毛玻璃背板'") >= 0, '设置页开关在册');
  assertTrue(settings.indexOf('this.settings.frostBlur = on;') >= 0, '开关写设置');
  const store: string = sourceText('entry/src/main/ets/ui/SettingsStore.ets');
  assertTrue(store.indexOf("const KEY_FROST_BLUR: string = 'frost_blur';") >= 0, '键名与上游一致');
  assertTrue(store.indexOf('frostBlur: boolean = false;') >= 0, '设置字段在册');
  assertTrue(store.indexOf('store.put(KEY_FROST_BLUR, s.frostBlur)') >= 0, '持久化写链在册');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('lib.setFrostEnabled(this.settings.frostBlur);') >= 0,
    '生产页唯一复位点下发霜链开关');
});

test('对比页_镜像旋转与倍率角标在册', () => {
  const cmp: string = sourceText('entry/src/main/ets/pages/Compare.ets');
  assertTrue(cmp.indexOf('private mirrorL: boolean') >= 0, '左窗镜像态在册');
  assertTrue(cmp.indexOf('private mirrorR: boolean') >= 0, '右窗镜像态在册');
  assertTrue(cmp.indexOf('private rotateR: number') >= 0, '右窗旋转态在册');
  assertTrue(cmp.indexOf("this.rotateR = (this.rotateR + 90) % 360;") >= 0, '四分之一圈循环');
  assertTrue(cmp.indexOf('this.zoomL !== 1') >= 0 && cmp.indexOf('this.zoomR !== 1') >= 0,
    '倍率角标只在非 1x 显示');
  assertTrue(cmp.indexOf('mirror ? -zoom : zoom') >= 0, '镜像以显示变换实现');
});

test('监看参数_四可调项走设置真值且默认与上游一致', () => {
  const settings: string = sourceText('entry/src/main/ets/pages/Settings.ets');
  assertTrue(settings.indexOf("this.sliderRow('斑马阈值'") >= 0, '斑马阈值滑杆在册');
  assertTrue(settings.indexOf("this.optionRow('斑马密度'") >= 0, '斑马密度在册');
  assertTrue(settings.indexOf("this.sliderRow('峰值强度'") >= 0, '峰值强度滑杆在册');
  assertTrue(settings.indexOf("this.optionRow('峰值颜色'") >= 0, '峰值颜色在册');
  const store: string = sourceText('entry/src/main/ets/ui/SettingsStore.ets');
  assertTrue(store.indexOf('zebraThresholdPct: number = 80;') >= 0, '阈值默认 80（上游）');
  assertTrue(store.indexOf('zebraDensity: number = 2;') >= 0, '密度默认 2（上游）');
  assertTrue(store.indexOf('peakingStrengthPct: number = 60;') >= 0, '强度默认 60（上游）');
  assertTrue(store.indexOf('peakingColor: number = 4;') >= 0, '颜色默认 RED（上游）');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('lib.setZebraParams(this.settings.zebraThresholdPct / 100, this.settings.zebraDensity);') >= 0,
    '斑马参数下发走设置真值');
  assertTrue(cam.indexOf('lib.setPeakingParams(this.settings.peakingStrengthPct / 100, this.settings.peakingColor);') >= 0,
    '峰值参数下发走设置真值');
});

test('补弧死区_设置页可调_同键单一真源并发布到总线', () => {
  const settings: string = sourceText('entry/src/main/ets/pages/Settings.ets');
  assertTrue(settings.indexOf("this.sliderRow('补弧死区'") >= 0, '补弧死区滑杆在册（上游 FPS 弹层同款）');
  assertTrue(settings.indexOf('this.settings.arcMode === 1') >= 0, '只在补弧模式显示（抽帧不参与像素合并）');
  const store: string = sourceText('entry/src/main/ets/ui/SettingsStore.ets');
  assertTrue(store.indexOf('arcMergeDeadband: number = ArcMergeDeadband.DEFAULT;') >= 0,
    '默认值取 ArcMergeDeadband.DEFAULT（不散写 12）');
  assertTrue(store.indexOf('KEY_DEFAULT_ARC_MERGE_DEADBAND') >= 0,
    '存储键复用 ParamsPersist 的上游键（单一盘上真源）');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('this.params.setArcMergeDeadband(s.arcMergeDeadband);') >= 0,
    '回页把盘上真值发布给 GL/离线消费方');
});
