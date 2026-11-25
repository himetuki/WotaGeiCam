/**
 * VIS 批（2026-10-25）：WIKO 真机安卓版界面走查后的视觉对齐守卫——
 * 仿照安卓版信息架构、以鸿蒙视觉语言（令牌胶囊/Tabs 指示条/描边圆钮）承载。
 * 参考截图：baseline/wiko-ref/（本地资产，不入库）。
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

test('媒体库页签_Tabs形态_指示条与强调字', () => {
  const gal: string = sourceText('entry/src/main/ets/pages/Gallery.ets');
  assertTrue(gal.indexOf('PageColor.ACCENT_BLUE : PageColor.TEXT_FAINT') >= 0,
    '选中页签强调字（未选弱化）');
  assertTrue(gal.indexOf('.backgroundColor(this.selectedTab === index ? PageColor.ACCENT_BLUE : Color.Transparent)') >= 0,
    '下划线指示条随选中切换');
  assertTrue(gal.indexOf(".backgroundColor(this.selectedTab === index ? '#2E7D32'") < 0,
    '旧绿底页签按钮必须移除');
});

test('媒体库顶栏_×圆钮与工具胶囊', () => {
  const gal: string = sourceText('entry/src/main/ets/pages/Gallery.ets');
  // 缩进不该成为断言的一部分（工具组已进横向 Scroll，层级变深）：按空白归一化匹配
  const flat: string = gal.replace(/\s+/g, ' ');
  assertTrue(flat.indexOf('.width(36) .height(36) .borderRadius(18) .backgroundColor(PageColor.CHIP)') >= 0,
    '关闭必须为圆形钮（对齐安卓右上圆钮）');
  assertTrue(flat.indexOf('.borderRadius(15) .backgroundColor(PageColor.CHIP)') >= 0,
    '顶栏工具必须胶囊化（CHIP 令牌）');
  assertTrue(gal.indexOf("Button('返回')") < 0 && gal.indexOf("Button('刷新')") < 0,
    '裸文本按钮必须移除');
});

test('取景页_右上三圆钮_安卓同排同序', () => {
  // 2026-11-25 五容器对齐：右上固定件 = 站位线 / 分屏 / 设置，各 38dp 圆形、间距 6dp；
  // 旧的五枚单字圆钮（分/位/曲/设/库）撤销：曲线归左 Dock，媒体库归底栏缩略图。
  const hud: string = sourceText('entry/src/main/ets/ui/HudZones.ets');
  assertTrue(hud.indexOf("HudIcon({ kind: 'marker'") >= 0, '站位线钮在册');
  assertTrue(hud.indexOf("HudIcon({ kind: 'split'") >= 0, '分屏钮在册');
  assertTrue(hud.indexOf("HudIcon({ kind: 'gear'") >= 0, '设置钮在册');
  assertTrue(hud.indexOf('CHROME_ICON') >= 0, '38dp 圆形令牌在册');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('HudTopChrome({') >= 0, '取景页挂载三圆钮');
  assertEq(cam.indexOf("Text('分')"), -1, '旧单字圆钮必须消失');
});

test('更多面板_曲线编辑可见入口', () => {
  const sheet: string = sourceText('entry/src/main/ets/ui/HudMoreSheet.ets');
  assertTrue(sheet.indexOf("Text('编辑')") >= 0 &&
    sheet.indexOf('this.onEditCurve();') >= 2,
    '曲线编辑必须有可见点按入口（点按直开与长按并存）');
});
