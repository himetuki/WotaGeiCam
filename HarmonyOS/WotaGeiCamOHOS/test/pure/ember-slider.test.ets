/**
 * 全站「燃薪拖动」纯数学与状态机测试：
 * 对齐上游 EmberSliderEffectTest.kt 的全部纯函数断言 +
 * UI 接线源码守卫（EmberSlider / WotaSwitch / PillPopup / WotaGlass / WotaNotice）。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  EmberFlameTail, EmberPalette, EmberSliderPhysics, EmberSparkParticle, EmberTailStreak,
  argbToArkUiHex, argbToRgba, computeEmberFlameTail, computeEmberRakeSparkles, lerpArgb,
  shouldUseEmberSlider, stepEmberHeat, stepEmberTailEnergy
} from '../../entry/src/main/ets/core/EmberSliderMath';
import { MotionMode, MotionSpec } from '../../entry/src/main/ets/core/MotionSpec';

function redOf(argb: number): number {
  return (argb >>> 16) & 0xFF;
}

function greenOf(argb: number): number {
  return (argb >>> 8) & 0xFF;
}

function blueOf(argb: number): number {
  return argb & 0xFF;
}

function brightness(argb: number): number {
  return redOf(argb) + greenOf(argb) + blueOf(argb);
}

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/EmberSlider.ets'))) {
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

function existingSourcePath(rel: string): string {
  return resolve(srcRoot(), rel);
}

function structBodyOf(src: string, marker: string): string | undefined {
  const start: number = src.indexOf(marker);
  if (start < 0) {
    return undefined;
  }
  const from: number = start + marker.length;
  const nextDoc: number = src.indexOf('\n/**', from);
  const nextStruct: number = src.indexOf('\nexport struct', from);
  let end: number = src.length;
  if (nextDoc >= 0 && nextDoc < end) {
    end = nextDoc;
  }
  if (nextStruct >= 0 && nextStruct < end) {
    end = nextStruct;
  }
  return src.slice(start, end);
}

// ------------------------------------------------------------------ 颜色与插值

test('lerpArgb与Argb桥函数按向零截断与clamp', () => {
  assertEq(0xFF000000, lerpArgb(0xFF000000, 0xFFFFFFFF, 0));
  assertEq(0xFFFFFFFF, lerpArgb(0xFF000000, 0xFFFFFFFF, 1));
  assertEq(0xFF7F7F7F, lerpArgb(0xFF000000, 0xFFFFFFFF, 0.5));
  // 越界 t 钳回 0..1；NaN 按 0
  assertEq(0xFF000000, lerpArgb(0xFF000000, 0xFFFFFFFF, -1));
  assertEq(0xFFFFFFFF, lerpArgb(0xFF000000, 0xFFFFFFFF, 2));
  assertEq(0xFF000000, lerpArgb(0xFF000000, 0xFFFFFFFF, Number.NaN));
  // 不同通道独立插值
  assertEq(0xFF7F3F1F, lerpArgb(0xFF000000, 0xFFFF7E3E, 0.5));

  assertEq('#FF1F71FF', argbToArkUiHex(0xFF1F71FF));
  assertEq('#4DFFFFFF', argbToArkUiHex(0x4DFFFFFF));
  assertEq('#00102030', argbToArkUiHex(0x00102030));

  assertEq('rgba(31, 113, 255, 1.000)', argbToRgba(0xFF1F71FF, 1));
  assertEq('rgba(255, 255, 255, 0.502)', argbToRgba(0x80FFFFFF, 1));
  assertEq('rgba(255, 255, 255, 0.000)', argbToRgba(0xFFFFFFFF, 0));
  assertEq('rgba(255, 255, 255, 1.000)', argbToRgba(0xFFFFFFFF, 2));
});

test('EmberPalette_暗红到暖橙静止渐变与升温提亮', () => {
  assertEq(0xFF7A161B, EmberPalette.COOL_START);
  assertEq(0xFFBA3A14, EmberPalette.COOL_MID);
  assertEq(0xFFE4761E, EmberPalette.COOL_END);
  assertEq(0xFF9A1B1E, EmberPalette.HOT_START);
  assertEq(0xFFE85012, EmberPalette.HOT_MID);
  assertEq(0xFFFBA42C, EmberPalette.HOT_END);
  assertEq(0xFFC2410C, EmberPalette.CORE_IDLE);
  assertEq(0xFFFB923C, EmberPalette.CORE_HOT);
  assertEq(0xFFFDE68A, EmberPalette.CORE_HIGHLIGHT);
  assertEq(0xFFF97316, EmberPalette.GLOW);
  assertEq(0xFFB91C1C, EmberPalette.TAIL_END_DARK);
  assertEq(0xFFFFF4CC, EmberPalette.TAIL_HEAD_BRIGHT);

  // 静止态：起点暗红、终点暖橙
  const coolStart = EmberPalette.trackStartArgb(0);
  const coolEnd = EmberPalette.trackEndArgb(0);
  assertEq(EmberPalette.COOL_START, coolStart);
  assertEq(EmberPalette.COOL_END, coolEnd);
  assertTrue(redOf(coolStart) > greenOf(coolStart) + 40, '静止起点暗红(r>g)');
  assertTrue(redOf(coolStart) < 0xC0, '静止起点克制(非荧光亮红)');
  assertTrue(redOf(coolEnd) > greenOf(coolEnd) && greenOf(coolEnd) > blueOf(coolEnd) + 40, '静止终点暖橙(r>g>b)');
  assertTrue(redOf(coolEnd) >= 0xD0, '静止终点暖橙清晰可辨');

  // 升温态：起/中/终三段色温与亮度均高于静止态
  const hotStart = EmberPalette.trackStartArgb(1);
  const hotMid = EmberPalette.trackMidArgb(1);
  const coolMid = EmberPalette.trackMidArgb(0);
  const hotEnd = EmberPalette.trackEndArgb(1);
  assertEq(EmberPalette.HOT_START, hotStart);
  assertEq(EmberPalette.HOT_MID, hotMid);
  assertEq(EmberPalette.HOT_END, hotEnd);
  assertTrue(brightness(hotStart) > brightness(coolStart), '升温起点更亮');
  assertTrue(brightness(hotMid) > brightness(coolMid), '升温中段更亮');
  assertTrue(brightness(hotEnd) > brightness(coolEnd), '升温终点更暖亮');

  // 越界 heat 夹取
  assertEq(EmberPalette.HOT_START, EmberPalette.trackStartArgb(2));
  assertEq(EmberPalette.COOL_START, EmberPalette.trackStartArgb(-1));

  // 推子炭芯：拖动升温后更明亮
  assertTrue(
    brightness(EmberPalette.thumbCoreArgb(1)) > brightness(EmberPalette.thumbCoreArgb(0)),
    '推子内芯须随拖动升温变亮'
  );

  // 银白珠与火星三档
  assertEq(0xFFFAFAFC, EmberPalette.pearlArgb(0));
  assertEq(lerpArgb(0xFFFAFAFC, 0xFFFFF2E2, 0.55), EmberPalette.pearlArgb(1, 0.55));
  assertEq(3, EmberPalette.SPARK_TIERS.length);
  assertEq(0xFFFFE0A3, EmberPalette.sparkColorArgb(0));
  assertEq(0xFFFDAA58, EmberPalette.sparkColorArgb(1));
  assertEq(0xFFF97316, EmberPalette.sparkColorArgb(2));
  assertEq(0xFFFFE0A3, EmberPalette.sparkColorArgb(-5));
  assertEq(0xFFF97316, EmberPalette.sparkColorArgb(99));
  assertEq(0xFFFDAA58, EmberPalette.sparkColorArgb(1.4));
  assertEq(0xFFF97316, EmberPalette.sparkColorArgb(1.5));
});

test('shouldUseEmberSlider_仅PLAIN与reduced关闭', () => {
  assertFalse(shouldUseEmberSlider(new MotionSpec(MotionMode.PLAIN, 1, false)));
  assertFalse(shouldUseEmberSlider(new MotionSpec(MotionMode.FLUENT, 1, true)));
  assertFalse(shouldUseEmberSlider(new MotionSpec(MotionMode.LIQUID, 1, true)));
  assertFalse(shouldUseEmberSlider(new MotionSpec(MotionMode.PLAIN, 1, true)));
  assertTrue(shouldUseEmberSlider(new MotionSpec(MotionMode.FLUENT, 1, false)));
  assertTrue(shouldUseEmberSlider(new MotionSpec(MotionMode.LIQUID, 1, false)));
});

// ------------------------------------------------------------------ 微粒 / 焰尾

test('静止零粒子且拖动6颗微弱炭烬微粒严格留在安全边界内', () => {
  assertTrue(computeEmberRakeSparkles(0.3, 0, 0).length === 0, '静止 heat=0 必须零粒子');
  assertTrue(computeEmberRakeSparkles(0.3, 0.02, 0).length === 0, '低于起燃阈值必须零粒子');

  const phases: Array<number> = [0, 0.17, 0.39, 0.63, 0.84, 0.96];
  const wideOptions: Array<boolean> = [false, true];
  for (const wide of wideOptions) {
    let minAlpha: number = 1;
    let maxAlpha: number = 0;
    for (const ph of phases) {
      const list: Array<EmberSparkParticle> = computeEmberRakeSparkles(ph, 1, 0.8, wide);
      assertEq(6, list.length, '必须为 6 颗微粒');
      const maxDx: number = wide ? 12.5 : 10.5;
      const minDy: number = wide ? -10.5 : -14.0;
      const maxDy: number = wide ? 4.5 : 4.0;
      for (const sp of list) {
        assertTrue(Math.abs(sp.dxDp) <= maxDx + 0.001, `横向不得越界: dx=${sp.dxDp}`);
        assertTrue(sp.dyDp >= minDy - 0.001 && sp.dyDp <= maxDy + 0.001,
          `纵向不得越界: dy=${sp.dyDp}`);
        assertTrue(sp.radiusDp >= 0.45 && sp.radiusDp <= 1.35, `半径须极微弱: ${sp.radiusDp}`);
        assertTrue(sp.alpha >= 0 && sp.alpha <= 0.88, `透明度须克制: ${sp.alpha}`);
        assertTrue(sp.colorTier >= 0 && sp.colorTier <= 2, `色调档位 0..2: ${sp.colorTier}`);
        if (sp.alpha < minAlpha) {
          minAlpha = sp.alpha;
        }
        if (sp.alpha > maxAlpha) {
          maxAlpha = sp.alpha;
        }
      }
    }
    assertTrue(maxAlpha - minAlpha > 0.25, `跨相位须有明暗生灭变化: range=${maxAlpha - minAlpha}`);
  }
});

test('拖动方向产生反方向微尾迹散逸', () => {
  const phase: number = 0.31;
  let rightSum: number = 0;
  let leftSum: number = 0;
  for (let i: number = 0; i < 6; i++) {
    const ph: number = (phase + i * 0.07) % 1;
    const rightList: Array<EmberSparkParticle> = computeEmberRakeSparkles(ph, 1, 1, false);
    const leftList: Array<EmberSparkParticle> = computeEmberRakeSparkles(ph, 1, -1, false);
    let r: number = 0;
    let l: number = 0;
    for (const sp of rightList) {
      r += sp.dxDp;
    }
    for (const sp of leftList) {
      l += sp.dxDp;
    }
    rightSum += r / rightList.length;
    leftSum += l / leftList.length;
  }
  const rightSamples: number = rightSum / 6;
  const leftSamples: number = leftSum / 6;
  assertTrue(
    rightSamples < leftSamples - 1.0,
    `向右拖动微粒应偏推子左后方：right=${rightSamples} left=${leftSamples}`
  );
});

test('短焰尾按住不动零绘制且拖动方向反向拉出4颗短细拉丝焰粒', () => {
  assertNull(computeEmberFlameTail(0.2, 0, 0.8, 1), '静止无焰尾');
  assertNull(computeEmberFlameTail(0.2, 1, 0, 1), '按住不动(tailEnergy=0)不得长假尾巴');
  assertNull(computeEmberFlameTail(0.2, 1, 0.8, 0), '无明确拖动方向不得出焰尾');
  // h*e <= 0.025 时无焰尾
  assertNull(computeEmberFlameTail(0.2, 0.1, 0.1, 0.5), '能量过弱不出焰尾');

  const wideOptions: Array<boolean> = [false, true];
  for (const wide of wideOptions) {
    // 向右拖动：尾巴严格落在推子左后方（dx < 0，尾端比前端更靠左）
    const rightTail: EmberFlameTail | null = computeEmberFlameTail(0.37, 1, 0.85, 1, wide);
    assertTrue(rightTail !== null, '向右拖动必须产生短焰尾');
    if (rightTail === null) {
      continue;
    }
    assertEq(1, rightTail.dirSign);
    assertTrue(rightTail.glowLengthDp >= 13.0 && rightTail.glowLengthDp <= 29.5,
      `热尾晕短促克制: ${rightTail.glowLengthDp}`);
    assertTrue(rightTail.glowAlpha >= 0.22 && rightTail.glowAlpha <= 0.46,
      `热尾晕透明度克制: ${rightTail.glowAlpha}`);
    assertEq(4, rightTail.streaks.length);
    for (const s of rightTail.streaks) {
      assertTrue(s.endDxDp < s.startDxDp && s.startDxDp < 0,
        `向右拖尾巴必须位于推子左侧: start=${s.startDxDp}, end=${s.endDxDp}`);
      const len: number = Math.abs(s.endDxDp - s.startDxDp);
      assertTrue(len >= 4.0 && len <= 11.0, `单颗拉丝长度须短促清晰: ${len}`);
      assertTrue(s.strokeDp >= 1.0 && s.strokeDp <= 1.7, `拉丝粗细须精细: ${s.strokeDp}`);
      assertTrue(Math.abs(s.startDyDp) <= 4.2 && Math.abs(s.endDyDp) <= 4.2,
        `须贴近轨道窄带: ${s.startDyDp}, ${s.endDyDp}`);
      assertTrue(s.alpha >= 0 && s.alpha <= 0.92, `透明度克制: ${s.alpha}`);
    }

    // 向左拖动：尾巴严格落在推子右后方（dx > 0，尾端比前端更靠右）
    const leftTail: EmberFlameTail | null = computeEmberFlameTail(0.37, 1, 0.85, -1, wide);
    assertTrue(leftTail !== null, '向左拖动必须产生短焰尾');
    if (leftTail === null) {
      continue;
    }
    assertEq(-1, leftTail.dirSign);
    for (const s of leftTail.streaks) {
      assertTrue(s.endDxDp > s.startDxDp && s.startDxDp > 0,
        `向左拖尾巴必须位于推子右侧: start=${s.startDxDp}, end=${s.endDxDp}`);
    }
  }
});

// ------------------------------------------------------------------ 热度 / 尾能 / 状态机

test('按住约起燃且松手240ms内快速熄灭', () => {
  let heat: number = 0;
  for (let i: number = 0; i < 12; i++) {
    heat = stepEmberHeat(heat, true, 0.5, 16);
  }
  assertTrue(heat > 0.85, `按住拖动须快速起燃: ${heat}`);

  for (let i: number = 0; i < 15; i++) {
    heat = stepEmberHeat(heat, false, 0, 16);
  }
  assertTrue(heat < 0.08, `松手 240ms 后须快速熄灭: ${heat}`);

  for (let i: number = 0; i < 8; i++) {
    heat = stepEmberHeat(heat, false, 0, 16);
  }
  assertEq(0, heat, '最终必须完全归零');

  // dt 夹取在 1..48ms
  assertEq(stepEmberHeat(0.5, true, 0.2, 1), stepEmberHeat(0.5, true, 0.2, 0));
  assertEq(stepEmberHeat(0.5, true, 0.2, -10), stepEmberHeat(0.5, true, 0.2, 1));
  assertEq(stepEmberHeat(0.5, true, 0.2, 48), stepEmberHeat(0.5, true, 0.2, 100));
  assertTrue(stepEmberHeat(2, true, 0.3, 48) <= 1, 'heat 上限不超过 1');
  assertTrue(stepEmberHeat(0, true, 2, 16) <= 1, 'speed 越界亦钳制');
});

test('短焰尾跟手拉出且停手或松手约160ms迅速收短熄灭', () => {
  let energy: number = 0;
  // 横向拖动 5 帧（80ms）：迅速拉出
  for (let i: number = 0; i < 5; i++) {
    energy = stepEmberTailEnergy(energy, 0.9, true, 16);
  }
  assertTrue(energy > 0.72, `80ms 内须迅速拉出短焰尾: ${energy}`);

  // 拖动中手指停住不动（target=0）经 14 帧（224ms）：迅速收短
  let holdStill: number = energy;
  for (let i: number = 0; i < 14; i++) {
    holdStill = stepEmberTailEnergy(holdStill, 0, true, 16);
  }
  assertTrue(holdStill < 0.06, `停手约 220ms 内须迅速收短: ${holdStill}`);

  // 松手经 11 帧（176ms）：更干脆熄灭
  let released: number = energy;
  for (let i: number = 0; i < 11; i++) {
    released = stepEmberTailEnergy(released, 0, false, 16);
  }
  assertTrue(released < 0.04, `松手 176ms 后须基本熄灭: ${released}`);
  for (let i: number = 0; i < 6; i++) {
    released = stepEmberTailEnergy(released, 0, false, 16);
  }
  assertEq(0, released, '短焰尾最终必须完全归零');

  // dt 夹取在 1..48ms
  assertEq(stepEmberTailEnergy(0.5, 0.9, true, 1), stepEmberTailEnergy(0.5, 0.9, true, 0));
  assertEq(stepEmberTailEnergy(0.5, 0.9, true, 48), stepEmberTailEnergy(0.5, 0.9, true, 100));
});

test('状态机按住不动零尾巴_拖动注入尾能_折返折减_熄灭停帧', () => {
  const state = new EmberSliderPhysics();
  state.onDragStart();
  state.onValueChanged(0.40); // 按下首点无位移
  assertEq(0, state.tailImpulse, '按住不动首点不得产生焰尾动能');

  // 向右滑动
  state.onValueChanged(0.46);
  assertTrue(state.tailImpulse > 0.25, '向右滑动应注入焰尾动能');
  assertTrue(state.tailDir > 0.4, '向右滑动 tailDir 应为正');

  // 满尾能后突然反向折返向左
  state.tailEnergy = 0.90;
  state.onValueChanged(0.40);
  assertTrue(state.tailEnergy < 0.40, '反向折返须立刻折减旧方向尾能');

  // 指针增量：右滑注能 → 步进积累 → 折返衰减
  const drag = new EmberSliderPhysics();
  drag.onDragStart();
  drag.onPointerDeltaFraction(0.2);
  for (let i: number = 0; i < 5; i++) {
    drag.step(16);
  }
  const beforeReverse: number = drag.tailEnergy;
  assertTrue(beforeReverse > 0.5, `步进后尾能应已积累: ${beforeReverse}`);
  drag.onPointerDeltaFraction(-0.4);
  assertTrue(drag.tailEnergy < beforeReverse * 0.5, '折返后尾能应按 0.35 折减');
  assertTrue(drag.tailEnergy < 0.40);

  // resetImmediate 全清零
  drag.resetImmediate();
  assertFalse(drag.active);
  assertEq(0, drag.heat);
  assertEq(0, drag.phase);
  assertEq(0, drag.dragDir);
  assertEq(0, drag.tailEnergy);
  assertEq(0, drag.tailDir);
  assertEq(0, drag.speed);
  assertEq(0, drag.tailImpulse);
  assertEq(0, drag.tailHoldMs);

  // 起燃 → 松手 → step 循环最终返回 false（可停帧循环）且全部归零
  const loop = new EmberSliderPhysics();
  loop.onDragStart();
  loop.onPointerDeltaFraction(0.25);
  loop.step(16);
  loop.step(16);
  loop.step(16);
  assertTrue(loop.heat > 0.2, `起燃后 heat 应升高: ${loop.heat}`);
  assertTrue(loop.tailEnergy > 0.3, `拖动后尾能应升高: ${loop.tailEnergy}`);
  loop.onDragEnd();
  let keep: boolean = true;
  let frames: number = 0;
  while (keep && frames < 200) {
    keep = loop.step(16);
    frames++;
  }
  assertFalse(keep, '最终必须熄灭返回 false 以停掉帧循环');
  assertTrue(frames < 200, `应在有限帧内熄灭: ${frames}`);
  assertEq(0, loop.heat);
  assertEq(0, loop.tailEnergy);
  assertEq(0, loop.phase);
  assertEq(0, loop.dragDir);
  assertEq(0, loop.tailDir);
  // 静止后再步进仍保持 false
  assertFalse(loop.step(16), '静止后 continue step 恒为 false');
});

// ------------------------------------------------------------------ UI 源码守卫

test('EmberSlider组件API20兼容且消费燃薪纯层与降级绘制', () => {
  const code: string = sourceText('entry/src/main/ets/ui/EmberSlider.ets');
  assertTrue(code.indexOf('export struct EmberSlider') >= 0, '必须导出 EmberSlider 组件');
  assertEq(-1, code.indexOf('.roundRect('), 'API 20 兼容：不得使用 canvas roundRect');
  assertTrue(code.indexOf('arcTo(') >= 0, '圆角矩形须手写 arcTo 路径');
  assertTrue(code.indexOf('shouldUseEmberSlider(') >= 0, '必须用 shouldUseEmberSlider 总闸');
  assertTrue(code.indexOf('EmberPalette') >= 0, '必须消费燃薪色板');
  assertTrue(code.indexOf('drawLegacy(') >= 0, 'PLAIN/reduced 必须有旧版蓝滑杆降级');
  assertTrue(code.indexOf('setInterval(') >= 0 && code.indexOf('clearInterval(') >= 0,
    '帧循环须可停可清');
});

test('WotaSwitch去除Circle_fill并接入MotionSpec三档', () => {
  const code: string = sourceText('entry/src/main/ets/ui/WotaSwitch.ets');
  assertEq(-1, code.indexOf('.fill('), '不得使用 Circle.fill（SDK 26 API）');
  assertEq(-1, code.indexOf('Circle('), '球体改用 Column 圆角块');
  assertTrue(code.indexOf('MotionModeStore') >= 0, '必须从 MotionModeStore 读取动效档');
  assertTrue(code.indexOf('curves.springCurve(') >= 0, 'LIQUID 档须用 springCurve 继承速度');
  assertTrue(code.indexOf('curves.cubicBezierCurve(') >= 0, 'FLUENT 档须用 WotaEasing S 曲线');
  assertTrue(code.indexOf('motion.pressScale') >= 0, '按压反馈须消费 pressScale');
  assertTrue(code.indexOf('MotionMode.PLAIN') >= 0, 'PLAIN 档须零动画直达');
});

test('PillPopup接入WotaGlassSurface与EmberSlider且无原生Slider残留', () => {
  const code: string = sourceText('entry/src/main/ets/ui/PillPopup.ets');
  assertTrue(code.indexOf('WotaGlassSurface(') >= 0, '面板须用 WotaGlassSurface 玻璃容器');
  assertTrue(code.indexOf('menuMotionParamsFor(') >= 0, '须用 menuMotionParamsFor 驱动显形');
  assertTrue(code.indexOf('#FF10151F') >= 0, '面板 tint 须为深蓝黑 #10151F');
  assertTrue(code.indexOf('EmberSlider(') >= 0, 'PillSlider 须改用 EmberSlider');

  const slider: string | undefined = structBodyOf(code, 'export struct PillSlider');
  assertTrue(slider !== undefined, '必须定位到 PillSlider 结构体');
  if (slider !== undefined) {
    const plainSliderRe = /(?<![A-Za-z])Slider\(/;
    assertFalse(plainSliderRe.test(slider), 'PillSlider 不得残留原生 Slider(');
    assertTrue(slider.indexOf('sliderContinuousKeys(') >= 0, '保留滑杆吸附开关读取');
    assertTrue(slider.indexOf('effectiveLadder(this.ladder, this.continuous)') >= 0, '保留吸附开关桥函数');
  }
});

test('玻璃与提示承载件源码锚点齐全', () => {
  const glass: string = sourceText('entry/src/main/ets/ui/WotaGlass.ets');
  assertTrue(glass.indexOf('backdropBlur(') >= 0, 'WotaGlassSurface 须有 backdropBlur');
  assertTrue(glass.indexOf('glassEdgeAlphas(') >= 0, '须用 glassEdgeAlphas 计算 45° 描边');
  assertTrue(glass.indexOf('menuMotionParamsFor(') >= 0, 'WotaGlassDialog 须接 menuMotionParamsFor');
  assertTrue(glass.indexOf('export struct WotaGlassSurface') >= 0);
  assertTrue(glass.indexOf('export struct WotaGlassDialog') >= 0);

  const notice: string = sourceText('entry/src/main/ets/ui/WotaNotice.ets');
  assertTrue(notice.indexOf('export struct WotaNotice') >= 0);
  assertTrue(notice.indexOf('export struct WotaNoticeStack') >= 0);
  assertTrue(notice.indexOf('export struct WotaBanner') >= 0);
  assertTrue(notice.indexOf('export struct WotaInlineNote') >= 0);
  assertTrue(notice.indexOf('export struct WotaFullState') >= 0);
  assertTrue(existingSourcePath('entry/src/main/ets/ui/WotaNotice.ets').length > 0);
});
