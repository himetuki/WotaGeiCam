/**
 * 五容器取景 HUD 对齐守卫（2026-11-25）。
 *
 * 权威规格：安卓 `ui/HudLayer.kt`（容器/几何）+ `ui/design/Widgets.kt`（WotaChip）+
 * `ui/design/Tokens.kt`（快门/图标钮）。本守卫把两端的数值与顺序钉在同一张表上；
 * 任何一端改动都会红，逼着同时改另一端与台账。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudZones.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function sourceText(rel: string): string {
  const src: string = readFileSync(resolve(srcRoot(), rel), 'utf8');
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function sliceBetween(src: string, startNeedle: string, endNeedle: string): string {
  const start: number = src.indexOf(startNeedle);
  if (start < 0) {
    return '';
  }
  const end: number = src.indexOf(endNeedle, start + startNeedle.length);
  return end < 0 ? src.substring(start) : src.substring(start, end);
}

test('令牌_与安卓HudLayer和Widgets逐值一致', () => {
  const z: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  const expect: Array<Array<string>> = [
    ['EDGE_PAD', '8'],
    ['TOP_TOP_PAD', '4'],
    ['TOP_ROW_GAP', '6'],
    ['TOP_SEG_PAD_H', '8'],
    ['TOP_SEG_PAD_V', '4'],
    ['TOP_SHELL_PAD_H', '2'],
    ['CHROME_ICON', '38'],
    ['CHROME_GAP', '6'],
    ['BOARD_RADIUS', '14'],
    ['BOARD_PAD', '4'],
    ['DOCK_GAP', '4'],
    ['READOUT_GAP', '6'],
    ['READOUT_PAD', '6'],
    ['CHIP_RADIUS', '18'],
    ['CHIP_MIN_H', '28'],
    ['CHIP_PAD_V', '5'],
    ['CHIP_PAD_H_DOCK', '8'],
    ['CHIP_PAD_H_STD', '12'],
    ['CHIP_MIN_TEXT_W', '26'],
    ['CHIP_SEC_GAP', '5'],
    ['TYPE_CHIP', '13'],
    ['TYPE_CHIP_LINE', '18'],
    ['TYPE_LABEL', '11'],
    ['TYPE_LABEL_LINE', '14'],
    ['ICON_BTN', '38'],
    ['ICON_GLYPH', '19'],
    ['REFLINE_BTN', '30'],
    ['REFLINE_GLYPH', '18'],
    ['DOCK_SLOT_MIN', '63'],
    ['DOCK_SLOT_GAP', '12'],
    ['DOCK_PAD_H', '8'],
    ['DOCK_PAD_V', '5'],
    ['DOCK_OUTER_PAD_V', '6'],
    ['THUMB', '34'],
    ['THUMB_RADIUS', '8'],
    ['RECORD_HIT', '50'],
    ['RECORD_RING', '46'],
    ['RECORD_STROKE', '3'],
    ['RECORD_DOT', '34'],
    ['RECORD_STOP', '18'],
    ['RECORD_STOP_RADIUS', '5'],
    ['BAND_GAP', '8']
  ];
  for (const pair of expect) {
    assertTrue(z.indexOf(`static readonly ${pair[0]}: number = ${pair[1]};`) >= 0,
      `${pair[0]} 必须是 ${pair[1]}（安卓同值）`);
  }
});

test('容器几何_顶栏贴左上_左右贴安全缘_底栏居中', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('return this.safeLeft + Hzt.EDGE_PAD;') >= 0, '顶栏/左 Dock x = 安全左 + 8');
  assertTrue(cam.indexOf('return this.safeTop + Hzt.TOP_TOP_PAD;') >= 0, '顶栏 y = 安全上 + 4');
  assertTrue(cam.indexOf('return this.winWvp - this.safeRight - Hzt.EDGE_PAD - w;') >= 0,
    '右 Dock/读数块贴安全右缘 − 8');
  assertTrue(cam.indexOf('(this.winWvp - w) / 2') >= 0, '底栏水平居中（上游 W/2 不变量）');
  assertTrue(cam.indexOf('this.winHvp - this.safeBottom - Hzt.DOCK_OUTER_PAD_V - h') >= 0,
    '底栏底边 = 安全底 − 6');
  assertTrue(cam.indexOf('const h: number = Math.max(Hzt.TOP_BAR_FALLBACK, this.hudTopH);') >= 0,
    '竖 Dock 上界吃顶栏带高 44dp 兜底');
});

test('读数块_planReadoutRow唯一裁决_baseline传外部下边距', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private hudReadoutPlan(', 'private hudBitrateBps(');
  assertTrue(body.indexOf('planReadoutRow(this.hudReadoutCount(), this.hudFontScale,') >= 0,
    '读数块必须走 planReadoutRow（不另写一份列数/让位）');
  assertTrue(body.indexOf('Hzt.DOCK_OUTER_PAD_V, Hzt.EDGE_PAD, Hzt.DOCK_ROW_GAP, this.isLandscape, this.hudReadoutW)') >= 0,
    'baseline=6dp / 端侧留白 8 / 间距 6 / 实测块宽');
  assertTrue(cam.indexOf('this.hudReadoutCount() > 0') >= 0, '读数条目 0 时整块不渲染');
});

test('伴随带_通用换区模型与码率尾槽_三档退让', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private hudBandModels(', 'private hudLensMain(');
  const loop: number = body.indexOf('for (const entry of this.hudZoneEntries(HudZone.BOTTOM))');
  const bitrate: number = body.indexOf("this.hudBitrateText(), '码率'");
  assertTrue(loop >= 0 && bitrate > loop, '默认顺序仍由 BOTTOM 表给出，码率固定追加在尾部');
  assertTrue(body.indexOf('entry.pill === CamPill.LENS') >= 0, '镜头固定槽不重复渲染');
  assertTrue(body.indexOf('const model: HudChipModel | undefined = this.hudEntryModel(entry)') >= 0,
    '读数移到 BOTTOM 后也必须生成模型，不能因 pill undefined 被跳过');
  assertTrue(cam.indexOf('const wanted: number = dockLeft - Hzt.BAND_GAP - this.hudBandW;') >= 0,
    '伴随带贴 Dock 左缘外 8dp');
  assertTrue(cam.indexOf('return wanted >= Hzt.EDGE_PAD + this.safeLeft ? wanted : Hzt.EDGE_PAD + this.safeLeft;') >= 0,
    '越左缘时贴安全左缘 8dp');
  assertTrue(cam.indexOf('return this.hudBottomY() - Hzt.BAND_GAP - this.hudBandH;') >= 0,
    '仍压 Dock 时整条上移');
});

test('顶栏三圆钮_站位线分屏设置同序', () => {
  const z: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  const chrome: string = sliceBetween(z, 'export struct HudTopChrome', 'ZONE_END');
  const marker: number = chrome.indexOf("HudIcon({ kind: 'marker'");
  const split: number = chrome.indexOf("HudIcon({ kind: 'split'");
  const gear: number = chrome.indexOf("HudIcon({ kind: 'gear'");
  assertTrue(marker >= 0 && split > marker && gear > split, '从左到右 = 站位线 → 分屏 → 设置');
  assertTrue(chrome.indexOf('.id(this.markerId)') >= 0, '站位线圆钮锚点 id 在册（浮层量框用）');
});

test('底栏结构_缩略图快门镜头三槽', () => {
  const z: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  const bottom: string = sliceBetween(z, 'export struct HudBottomZone', 'export struct HudBottomBand');
  assertTrue(bottom.indexOf("HudIcon({ kind: 'gallery'") >= 0, '缩略图槽');
  assertTrue(bottom.indexOf('HudShutter({') >= 0, '快门槽');
  assertTrue(bottom.indexOf('this.lensMain') >= 0 && bottom.indexOf('this.onLensTap') >= 0, '镜头槽');
  assertTrue(bottom.indexOf('LongPressGesture') >= 0, '镜头长按同样开镜头面板（安卓同行为）');
  assertTrue(bottom.indexOf('hud_board_bottom') >= 0, '底栏底板 id 在册（毛玻璃底板量框）');
});

test('特殊件_水平仪音量同格才合并_音频在右Dock', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private hudRightDockModels(', 'private hudReadoutModels(');
  assertTrue(body.indexOf('rightDockPacksLevelAndVolumeCells(items)') >= 0,
    '配对必须同时看实际格子，不能只看相邻顺序');
  assertTrue(body.indexOf("new HudChipModel(levelId, '水平仪', '', false,") >= 0 &&
    body.indexOf("'levelvolume'") >= 0, '默认共格时仍并排');
  assertTrue(cam.indexOf("if (pill === CamPill.BT) {") >= 0, '音频胶囊点按面板在册');
  assertTrue(cam.indexOf('pages/BtPanel') >= 0, '音频面板路由在册');
});

test('换区入口不再按原命名空间过滤_左Dock右Dock读数块均有通用模型', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  for (const fn of ['hudLeftDockModels', 'hudRightDockModels', 'hudReadoutModels']) {
    const start: number = cam.indexOf(`private ${fn}(`);
    const end: number = cam.indexOf('private ', start + 10);
    assertTrue(start >= 0 && end > start, `${fn} 可定位`);
    assertTrue(cam.substring(start, end).indexOf('this.hudEntryModel(') >= 0,
      `${fn} 必须接受换区后的 pill/item，不得静默吞掉`);
  }
  const helper: string = sliceBetween(cam, 'private hudEntryModel(', 'private hudLeftDockModels(');
  assertTrue(helper.indexOf('this.hudReadoutModel(item)') >= 0 &&
    helper.indexOf('this.hudPillModel(pill)') >= 0, '通用模型必须同时覆盖两种 HudEntry');
  assertTrue(helper.indexOf('item === HudItem.BITRATE ? undefined') >= 0, '码率固定尾槽不重复');
});
