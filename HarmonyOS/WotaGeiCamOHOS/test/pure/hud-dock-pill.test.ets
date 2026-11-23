/**
 * 竖屏 Dock 胶囊两行形态守卫（2026-11-23）。
 *
 * 真机症状：360vp 竖屏下第二行 6 颗等分，「快门:AUTO / ISO:12800 / 闪光:常亮」这类
 * 单行「名:值」每颗文本区只剩约 39vp，必截字。根因不是字号，而是胶囊只承载一段文本：
 * 上游 WotaChip 是「小字名 + 大字值」两段，宽度只由较长一段决定。本守卫钉住：
 * ① HudPill 具备 secondary 两行形态；② 竖屏 Dock 两个 Row 都走两行形态；
 * ③ dockValue 不再拼「名:」前缀（值单独成段）；④ 单行调用点保持原有单行形态。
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

function sliceBetween(src: string, startNeedle: string, endNeedle: string): string {
  const start: number = src.indexOf(startNeedle);
  if (start < 0) {
    return '';
  }
  const end: number = src.indexOf(endNeedle, start + startNeedle.length);
  return end < 0 ? src.substring(start) : src.substring(start, end);
}

test('HudPill_两行形态_secondary非空时渲染名与值两段', () => {
  const pill: string = sourceText('entry/src/main/ets/ui/HudPill.ets');
  assertTrue(pill.indexOf('@Prop secondary: string') >= 0, 'secondary 副标签在册');
  assertTrue(pill.indexOf('if (this.secondary !== \'\')') >= 0, '空串退回单行形态');
  assertTrue(pill.indexOf('Text(this.secondary)') >= 0, '小字名单独一段');
  assertTrue(pill.indexOf('Text(this.label)') >= 0, '大字值单独一段');
  assertTrue(pill.indexOf('fontSize(HudType.LABEL)') >= 0, '副标签走 11fp 字阶');
  assertTrue(pill.indexOf('fontSize(HudType.PILL)') >= 0, '值走胶囊字阶');
});

test('竖屏Dock两行都走两行形态_不复用单行全标签', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertEq((cam.match(/secondary: this\.dockLabelName\(key\)/g) ?? []).length, 2,
    'DOCK_ROW1 与 DOCK_ROW2 两个 Row 都必须传 secondary');
  assertEq((cam.match(/label: this\.dockValue\(key\)/g) ?? []).length, 2,
    '两个 Row 的 label 都必须是纯值');
  assertEq(cam.indexOf('label: this.dockLabel(key)'), -1,
    '竖屏 Dock 不得再用单行「名:值」全标签（6 等分必截字）');
});

test('Dock值单独成段_不再拼名值冒号', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const body: string = sliceBetween(cam, 'private dockValue(', 'private dockEnabled(');
  assertTrue(body.length > 0, 'dockValue 体内可定位');
  assertEq(body.indexOf('镜头:'), -1, '值段不拼「镜头:」');
  assertEq(body.indexOf('画幅:'), -1, '值段不拼「画幅:」');
  assertEq(body.indexOf('ISO:'), -1, '值段不拼「ISO:」');
  const names: string = sliceBetween(cam, 'private dockLabelName(', 'private dockValue(');
  assertTrue(names.indexOf("return '镜头';") >= 0 && names.indexOf("return 'ISO';") >= 0,
    '名段只给短名');
});

test('非Dock胶囊保持单行形态', () => {
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  const bitrate: string = sliceBetween(cam, 'label: this.bitratePillLabel(),', 'onTap:');
  assertTrue(bitrate.length > 0, '码率胶囊调用点仍在');
  assertEq(bitrate.indexOf('secondary:'), -1, '码率胶囊无副标签（固定 76vp 单行）');
});
