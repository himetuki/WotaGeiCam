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
