/**
 * 取景胶囊形态守卫（2026-11-25 五容器对齐上游批，替代旧 T31 两行 Dock 规格）。
 *
 * 旧症状（360vp 竖屏 6 等分「名:值」单行必截字）在五容器里换了承载：安卓 `WotaChip` 是
 * 「主值 + 副名」同排两段、左右各自内边距，宽度只由较长一段决定。本守卫钉住：
 * ① `HudChip` 具备 main/secondary 两段与安卓令牌（28dp 高 / 圆角 18 / 13sp+11sp）；
 * ② 值变了 **ForEach 键必变**（`HudChipModel.key()` 含内容）——同键不重渲染是 2026-11-25
 *    「点按后数值不更新」的结构性根因之一；
 * ③ 读数块七档都带副名；码率在底栏伴随带且带「码率」副名；
 * ④ 旧的单行「名:值」`dockValue` 不再被五容器渲染路径引用。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { HudChipModel } from '../../entry/src/main/ets/ui/HudChipModel';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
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

function sliceBetween(src: string, startNeedle: string, endNeedle: string): string {
  const start: number = src.indexOf(startNeedle);
  if (start < 0) {
    return '';
  }
  const end: number = src.indexOf(endNeedle, start + startNeedle.length);
  return end < 0 ? src.substring(start) : src.substring(start, end);
}

test('HudChip_主值与副名同排_安卓WotaChip令牌', () => {
  const zones: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  const chip: string = sliceBetween(zones, 'export struct HudChip', 'export struct HudIconButton');
  assertTrue(chip.length > 0, 'HudChip 在册');
  assertTrue(chip.indexOf('@Prop secondary: string') >= 0, '副名一段在册');
  assertTrue(chip.indexOf('if (this.secondary !== \'\')') >= 0, '空串退回单值形态');
  assertTrue(chip.indexOf('Text(this.secondary)') >= 0, '副名单独一段');
  assertTrue(chip.indexOf('Text(this.main)') >= 0, '主值单独一段');
  assertTrue(chip.indexOf('CHIP_MIN_H') >= 0 && chip.indexOf('CHIP_RADIUS') >= 0,
    '最小高 28 / 圆角 18 走令牌');
  assertTrue(chip.indexOf('CHIP_SEC_GAP') >= 0, '主副之间 5dp');
});

test('内容键_值变了ForEach必重建', () => {
  const a: HudChipModel = new HudChipModel('H0', 'AUTO', '快门', false, true, true);
  const b: HudChipModel = new HudChipModel('H0', '1/50', '快门', false, true, true);
  const c: HudChipModel = new HudChipModel('H0', 'AUTO', '快门', true, true, true);
  assertTrue(a.key() !== b.key(), '主值变化必须换键');
  assertTrue(a.key() !== c.key(), '选中态变化必须换键');
  assertEq(a.key(), new HudChipModel('H0', 'AUTO', '快门', false, true, true).key(),
    '同内容同键（避免无谓重建）');
});

test('读数块七档都带副名', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private hudReadoutModel(', 'private hudLeftDockModels(');
  assertTrue(body.length > 0, 'hudReadoutModel 可定位');
  assertTrue(body.indexOf("'快门'") >= 0, '快门副名');
  assertTrue(body.indexOf("'帧率'") >= 0, '帧率副名');
  assertTrue(body.indexOf("'感光度'") >= 0, '感光度副名');
  assertTrue(body.indexOf("'EV'") >= 0, 'EV 副名');
  assertTrue(body.indexOf("'白平衡'") >= 0, '白平衡副名');
  assertTrue(body.indexOf("'变焦'") >= 0, '变焦副名');
  assertTrue(body.indexOf("'码率'") >= 0, '码率副名（兜底分支）');
});

test('码率在底栏伴随带_带副名', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private hudBandModels(', 'private hudLensMain(');
  assertTrue(body.indexOf("this.hudBitrateText(), '码率'") >= 0, '伴随带码率 chip 带副名');
  assertTrue(body.indexOf('HudItems.isOn(this.hudItemsMask, HudItem.BITRATE)') >= 0,
    '码率显隐吃 hud_items 掩码（与安卓同源）');
});

test('五容器不再读旧单行dockValue', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const zones: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  // 旧函数可以保留（历史引用），但新渲染路径（HudZones 组件 + 模型函数）不得再拼「名:值」
  assertEq(zones.indexOf('dockValue'), -1, 'HudZones 不引用旧 dockValue');
  const left: string = sliceBetween(cam, 'private hudLeftDockModels(', 'private hudRightDockModels(');
  assertEq(left.indexOf('dockValue'), -1, '左 Dock 模型不读旧 dockValue');
});
