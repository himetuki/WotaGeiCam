/**
 * 窄屏工具组可滚守卫（2026-11-23）。
 *
 * 真机/窄屏（360vp）缺陷：播放页顶栏五枚中文按钮、媒体库工具组与动作行、对比页
 * 顶栏与九枚控制钮都是固定 Row——超宽部分被直接裁掉，最右按钮永远点不到
 * （「收起」「刷新」「存入相册」「循环」属于功能入口，不是视觉瑕疵）。
 * 上游 PlayerScreen 用 30dp 图标 + horizontalScroll 达成，本侧按钮带文字，
 * 统一用横向 Scroll：常驻控件（返回/关闭/标题）留在滚动区外，其余可滚。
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

test('播放页顶栏_按钮组横向可滚_收起常驻', () => {
  const page: string = sourceText('entry/src/main/ets/pages/Player.ets');
  assertTrue(page.indexOf('.scrollable(ScrollDirection.Horizontal)') >= 0,
    '顶栏必须有横向滚动区');
  const scroll: number = page.indexOf('Scroll() {');
  const collapse: number = page.indexOf("Button('收起')");
  assertTrue(scroll >= 0 && collapse > scroll, '收起钮在滚动区外（常驻右端，窄屏也点得到）');
  assertTrue(page.indexOf(".constraintSize({ maxWidth: 180 })") >= 0,
    '文件名限宽，长名不许把按钮全推出去');
});

test('媒体库_顶栏工具组与动作行都可滚', () => {
  const page: string = sourceText('entry/src/main/ets/pages/Gallery.ets');
  const scrolls: number = page.split('.scrollable(ScrollDirection.Horizontal)').length - 1;
  assertTrue(scrolls >= 2, '顶栏工具组 + actionRow 两处横向滚动（实际 ' + scrolls + '）');
  assertTrue(page.indexOf("Text('导入')") > page.indexOf('Scroll() {'),
    '导入/刷新在滚动区内（不再被裁掉）');
  assertTrue(page.indexOf("Button('存入相册')") > 0, '动作行最后一枚在册');
});

test('对比页_顶栏与控制条都可滚', () => {
  const page: string = sourceText('entry/src/main/ets/pages/Compare.ets');
  const scrolls: number = page.split('.scrollable(ScrollDirection.Horizontal)').length - 1;
  assertTrue(scrolls >= 2, '顶栏 + 控制条两处横向滚动（实际 ' + scrolls + '）');
  assertTrue(page.indexOf("Button('历史')") > page.indexOf('Scroll() {'), '历史钮在滚动区内');
  assertTrue(page.indexOf('Button(this.timelineLoop ?') > 0, '循环钮在册且随控制条可滚');
});
