/**
 * 全站燃薪滑块（上游 Android ui/design/EmberSlider.kt 的 ArkUI 自绘版）。
 *
 * - 激活轨道：暗红→暖橙炭火渐变；拖动时炭火升温、推子泛暖橙余热晕、6 颗极微炭烬火星、
 *   横向拖动反方向 4 颗短细拉丝焰尾；松手约 220~260ms 柔和熄灭，静止零粒子零帧循环；
 * - PLAIN 或 reduced（MotionSpec.emberSliderEnabled=false）时自动切回旧版蓝→冰蓝胶囊滑杆；
 * - 圆角矩形手写 arcTo 路径（API 20 兼容，不用 roundRect）；帧循环仅在起燃/余温期间运行。
 */
import { common } from '@kit.AbilityKit';
import {
  EmberFlameTail, EmberPalette, EmberSliderPhysics, EmberSparkParticle, EmberTailStreak,
  EmberThumbStyle, argbToRgba, computeEmberFlameTail, computeEmberRakeSparkles, lerpArgb, shouldUseEmberSlider
} from '../core/EmberSliderMath';
import { MotionSpec } from '../core/MotionSpec';
import { readAppMotion } from './WotaGlass';

function clampNum(v: number, lo: number, hi: number): number {
  if (!Number.isFinite(v)) {
    return lo;
  }
  return Math.min(hi, Math.max(lo, v));
}

function clamp01Num(v: number): number {
  return clampNum(v, 0, 1);
}

/** 手写圆角矩形路径（API 20 兼容：不使用 ctx.roundRect） */
function roundRectPath(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number): void {
  if (!(w > 0) || !(h > 0)) {
    return;
  }
  const rr: number = Math.min(Math.max(0, r), w / 2, h / 2);
  ctx.beginPath();
  ctx.moveTo(x + rr, y);
  ctx.lineTo(x + w - rr, y);
  ctx.arcTo(x + w, y, x + w, y + rr, rr);
  ctx.lineTo(x + w, y + h - rr);
  ctx.arcTo(x + w, y + h, x + w - rr, y + h, rr);
  ctx.lineTo(x + rr, y + h);
  ctx.arcTo(x, y + h, x, y + h - rr, rr);
  ctx.lineTo(x, y + rr);
  ctx.arcTo(x, y, x + rr, y, rr);
  ctx.closePath();
}

/** 单帧几何（vp 坐标） */
class SliderGeometry {
  startX: number;
  endX: number;
  cy: number;
  thumbX: number;
  span: number;
  height: number;

  constructor(startX: number, endX: number, cy: number, thumbX: number, span: number, height: number) {
    this.startX = startX;
    this.endX = endX;
    this.cy = cy;
    this.thumbX = thumbX;
    this.span = span;
    this.height = height;
  }
}

@Component
export struct EmberSlider {
  @Prop @Watch('onValuePropChanged') value: number = 0;
  @Prop @Watch('onTicksPropChanged') tickFractions: Array<number> = [];
  @Prop @Watch('onActivePropChanged') active: boolean = true;
  min: number = 0;
  max: number = 1;
  /** 量化步长（0 = 不量化；吸附态传 1 即整数索引） */
  step: number = 0;
  thumbStyle: EmberThumbStyle = EmberThumbStyle.LIQUID_PEARL;
  wideSparkSpread: boolean = false;
  sliderHeight: number = 40;
  trackHeight: number = 3.5;
  thumbRadius: number = 6.5;
  onChange: (v: number, isEnd: boolean) => void = (_v: number, _isEnd: boolean): void => {};

  private settings: RenderingContextSettings = new RenderingContextSettings(true);
  private canvasCtx: CanvasRenderingContext2D = new CanvasRenderingContext2D(this.settings);
  private ready: boolean = false;
  private physics: EmberSliderPhysics = new EmberSliderPhysics();
  private motion: MotionSpec = new MotionSpec();
  private emberEnabled: boolean = true;
  private liveValue: number = 0;
  private frameTimer: number = -1;
  private lastFrameMs: number = 0;
  private prevTouchX: number = 0;
  private grabOffset: number = 0;
  private touched: boolean = false;
  private moved: boolean = false;

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    this.motion = readAppMotion(ctx);
    this.emberEnabled = shouldUseEmberSlider(this.motion);
    this.liveValue = clampNum(this.value, this.min, this.max);
  }

  aboutToDisappear(): void {
    this.stopFrameLoop();
  }

  private onValuePropChanged(): void {
    this.liveValue = clampNum(this.value, this.min, this.max);
    this.draw();
  }

  private onTicksPropChanged(): void {
    this.draw();
  }

  private onActivePropChanged(): void {
    if (!this.active) {
      this.touched = false;
      this.moved = false;
      this.physics.onDragEnd();
      this.physics.resetImmediate();
      this.stopFrameLoop();
    }
    this.draw();
  }

  private ratio(): number {
    const span: number = this.max - this.min;
    if (!(span > 0)) {
      return 0;
    }
    return clamp01Num((this.liveValue - this.min) / span);
  }

  private quantize(raw: number): number {
    let v: number = clampNum(raw, this.min, this.max);
    if (this.step > 0) {
      v = this.min + Math.round((v - this.min) / this.step) * this.step;
      v = clampNum(v, this.min, this.max);
    }
    return v;
  }

  private computeGeometry(): SliderGeometry {
    const w: number = this.canvasCtx.width;
    const h: number = this.canvasCtx.height;
    const inset: number = this.thumbRadius + 3;
    const startX: number = Math.min(inset, Math.max(0, w / 2));
    const endX: number = Math.max(startX, w - inset);
    const cy: number = h / 2;
    const span: number = Math.max(1, endX - startX);
    const thumbX: number = clampNum(startX + (endX - startX) * this.ratio(), startX, endX);
    return new SliderGeometry(startX, endX, cy, thumbX, span, h);
  }

  private thumbXNow(): number {
    return this.computeGeometry().thumbX;
  }

  private ensureFrameLoop(): void {
    if (!this.emberEnabled || this.frameTimer >= 0) {
      return;
    }
    this.lastFrameMs = Date.now();
    this.frameTimer = setInterval((): void => {
      const now: number = Date.now();
      const dt: number = Math.min(48, Math.max(1, now - this.lastFrameMs));
      this.lastFrameMs = now;
      const keep: boolean = this.physics.step(dt);
      this.draw();
      if (!keep) {
        this.stopFrameLoop();
      }
    }, 16);
  }

  private stopFrameLoop(): void {
    if (this.frameTimer >= 0) {
      clearInterval(this.frameTimer);
      this.frameTimer = -1;
    }
  }

  private onTouchEvent(event: TouchEvent): void {
    if (!this.active) {
      return;
    }
    const isEndType: boolean = event.type === TouchType.Up || event.type === TouchType.Cancel;
    if (isEndType) {
      if (!this.touched) {
        return;
      }
      const x: number = event.touches.length > 0 ? event.touches[0].x : this.prevTouchX;
      this.touched = false;
      const moved: boolean = this.moved;
      this.moved = false;
      if (event.type === TouchType.Up && !moved) {
        // 纯点击（未拖动）：跳到点击位置
        const geo: SliderGeometry = this.computeGeometry();
        const frac: number = clamp01Num((x - geo.startX) / geo.span);
        const nextVal: number = this.quantize(this.min + frac * (this.max - this.min));
        if (Math.abs(nextVal - this.liveValue) > 1e-9) {
          this.liveValue = nextVal;
          this.onChange(nextVal, true);
        } else {
          this.onChange(this.liveValue, true);
        }
      } else {
        this.onChange(this.liveValue, true);
      }
      if (this.emberEnabled) {
        this.physics.onDragEnd();
      }
      this.draw();
      return;
    }
    if (event.touches.length === 0) {
      return;
    }
    const x: number = event.touches[0].x;
    if (event.type === TouchType.Down) {
      this.touched = true;
      this.moved = false;
      this.prevTouchX = x;
      const thumbX: number = this.thumbXNow();
      if (Math.abs(x - thumbX) <= this.thumbRadius + 8) {
        // 抓住推子：保持相对偏移，按下不跳值
        this.grabOffset = x - thumbX;
      } else {
        // 按在轨道上：立即跳到该位置并跟手
        this.grabOffset = 0;
        const geo: SliderGeometry = this.computeGeometry();
        const frac: number = clamp01Num((x - geo.startX) / geo.span);
        const nextVal: number = this.quantize(this.min + frac * (this.max - this.min));
        if (Math.abs(nextVal - this.liveValue) > 1e-9) {
          this.liveValue = nextVal;
          this.onChange(nextVal, false);
        }
      }
      if (this.emberEnabled) {
        this.physics.onDragStart();
        this.ensureFrameLoop();
      }
      this.draw();
      return;
    }
    if (event.type === TouchType.Move) {
      if (!this.touched) {
        this.touched = true;
        this.moved = false;
        this.prevTouchX = x;
        this.grabOffset = x - this.thumbXNow();
        if (this.emberEnabled) {
          this.physics.onDragStart();
          this.ensureFrameLoop();
        }
      }
      const dx: number = x - this.prevTouchX;
      const width: number = Math.max(1, this.canvasCtx.width);
      if (Math.abs(dx) >= 0.5) {
        this.moved = true;
        if (this.emberEnabled) {
          this.physics.onPointerDeltaFraction(dx / width);
        }
        this.prevTouchX = x;
      }
      const geo: SliderGeometry = this.computeGeometry();
      const frac: number = clamp01Num((x - this.grabOffset - geo.startX) / geo.span);
      const nextVal: number = this.quantize(this.min + frac * (this.max - this.min));
      if (this.emberEnabled) {
        this.physics.onValueChanged(frac);
      }
      if (Math.abs(nextVal - this.liveValue) > 1e-9) {
        this.liveValue = nextVal;
        this.onChange(nextVal, false);
      }
      this.draw();
    }
  }

  private draw(): void {
    if (!this.ready) {
      return;
    }
    const ctx: CanvasRenderingContext2D = this.canvasCtx;
    const w: number = ctx.width;
    const h: number = ctx.height;
    if (!(w > 0) || !(h > 0)) {
      return;
    }
    ctx.clearRect(0, 0, w, h);
    const geo: SliderGeometry = this.computeGeometry();
    if (!this.emberEnabled) {
      this.drawLegacy(ctx, geo);
      return;
    }
    this.drawEmber(ctx, geo);
  }

  private drawEmber(ctx: CanvasRenderingContext2D, geo: SliderGeometry): void {
    const startX: number = geo.startX;
    const endX: number = geo.endX;
    const thumbX: number = geo.thumbX;
    const cy: number = geo.cy;
    const span: number = geo.span;
    const th: number = this.trackHeight;
    const tr: number = this.thumbRadius;
    const active: boolean = this.active;
    const h: number = active ? clamp01Num(this.physics.heat) : 0;

    // 1. 未激活槽轨
    ctx.fillStyle = active ? 'rgba(255,255,255,0.220)' : 'rgba(255,255,255,0.121)';
    roundRectPath(ctx, startX, cy - th / 2, span, th, th / 2);
    ctx.fill();

    // 2. 激活段：暗红→暖橙炭火渐变 + 拖动升温柔光晕
    const activeSpan: number = Math.max(0, thumbX - startX);
    if (activeSpan > 0.5 && active) {
      if (h > 0.02) {
        const glowW: number = th + 2.8;
        ctx.fillStyle = argbToRgba(EmberPalette.GLOW, 0.24 * h);
        roundRectPath(ctx, startX, cy - glowW / 2, activeSpan, glowW, glowW / 2);
        ctx.fill();
        const coreShift: number = -clampNum(this.physics.dragDir, -1, 1) * 2.5;
        const hotX: number = clampNum(thumbX + coreShift, startX, endX);
        const hotR: number = Math.max(1, tr * 2.45);
        const rad: CanvasGradient = ctx.createRadialGradient(hotX, cy, 0, hotX, cy, hotR);
        rad.addColorStop(0, argbToRgba(EmberPalette.GLOW, 0.26 * h));
        rad.addColorStop(1, argbToRgba(EmberPalette.GLOW, 0));
        ctx.fillStyle = rad;
        ctx.beginPath();
        ctx.arc(hotX, cy, hotR, 0, Math.PI * 2);
        ctx.fill();
      }
      const gradEnd: number = Math.max(startX + 1, startX + activeSpan);
      const grad: CanvasGradient = ctx.createLinearGradient(startX, 0, gradEnd, 0);
      grad.addColorStop(0, argbToRgba(EmberPalette.trackStartArgb(h), 1));
      grad.addColorStop(0.5, argbToRgba(EmberPalette.trackMidArgb(h), 1));
      grad.addColorStop(1, argbToRgba(EmberPalette.trackEndArgb(h), 1));
      ctx.fillStyle = grad;
      roundRectPath(ctx, startX, cy - th / 2, activeSpan, th, th / 2);
      ctx.fill();
    }

    // 3. 精密刻度光点
    if (this.tickFractions.length >= 2) {
      const dotR: number = 1.1;
      for (let i: number = 0; i < this.tickFractions.length; i++) {
        const tf: number = clamp01Num(this.tickFractions[i]);
        const tx: number = startX + span * tf;
        const passed: boolean = tx <= thumbX + 0.5;
        if (!active) {
          ctx.fillStyle = 'rgba(255,255,255,0.225)';
        } else if (passed) {
          ctx.fillStyle = 'rgba(255,255,255,0.640)';
        } else {
          ctx.fillStyle = 'rgba(255,255,255,0.300)';
        }
        ctx.beginPath();
        ctx.arc(tx, cy, dotR, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // 4. 短焰尾热尾晕（在推子本体之下）
    if (active && h > 0.02 && this.physics.tailEnergy > 0.03) {
      this.drawFlameTailGlow(ctx, geo, h);
    }

    // 5. 推子余热晕与本体
    if (!active) {
      if (this.thumbStyle === EmberThumbStyle.DUAL_RING) {
        ctx.fillStyle = 'rgba(255,255,255,0.65)';
        ctx.beginPath();
        ctx.arc(thumbX, cy, tr, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = '#475569';
        ctx.beginPath();
        ctx.arc(thumbX, cy, tr * 0.37, 0, Math.PI * 2);
        ctx.fill();
      } else {
        ctx.fillStyle = 'rgba(255,255,255,0.14)';
        ctx.beginPath();
        ctx.arc(thumbX, cy, tr * 1.40, 0, Math.PI * 2);
        ctx.fill();
        ctx.fillStyle = 'rgba(255,255,255,0.62)';
        ctx.beginPath();
        ctx.arc(thumbX, cy, tr * 0.90, 0, Math.PI * 2);
        ctx.fill();
      }
      return;
    }
    if (h > 0.015) {
      ctx.fillStyle = argbToRgba(EmberPalette.GLOW, 0.28 * h);
      ctx.beginPath();
      ctx.arc(thumbX, cy, tr * (1.38 + 0.14 * h), 0, Math.PI * 2);
      ctx.fill();
    }
    if (h < 0.96) {
      ctx.fillStyle = argbToRgba(0xFFFFFFFF, (1 - h) * 0.24);
      ctx.beginPath();
      ctx.arc(thumbX, cy, tr * 1.42, 0, Math.PI * 2);
      ctx.fill();
    }
    if (this.thumbStyle === EmberThumbStyle.DUAL_RING) {
      ctx.fillStyle = argbToRgba(lerpArgb(0xFFF8FAFC, 0xFFFFF5E8, h * 0.65), 1);
      ctx.beginPath();
      ctx.arc(thumbX, cy, tr, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = argbToRgba(EmberPalette.thumbCoreArgb(h), 1);
      ctx.beginPath();
      ctx.arc(thumbX, cy, tr * 0.37, 0, Math.PI * 2);
      ctx.fill();
      if (h > 0.06) {
        ctx.fillStyle = argbToRgba(EmberPalette.CORE_HIGHLIGHT, 0.78 * h);
        ctx.beginPath();
        ctx.arc(thumbX, cy, tr * 0.16, 0, Math.PI * 2);
        ctx.fill();
      }
    } else {
      ctx.fillStyle = argbToRgba(lerpArgb(0xFFFAFAFC, 0xFFFFF2E2, h * 0.55), 1);
      ctx.beginPath();
      ctx.arc(thumbX, cy, tr * 0.92, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = argbToRgba(EmberPalette.thumbCoreArgb(h), 0.48 + 0.34 * h);
      ctx.beginPath();
      ctx.arc(thumbX, cy, tr * 0.34, 0, Math.PI * 2);
      ctx.fill();
      if (h > 0.06) {
        ctx.fillStyle = argbToRgba(EmberPalette.CORE_HIGHLIGHT, 0.72 * h);
        ctx.beginPath();
        ctx.arc(thumbX, cy, tr * 0.15, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    // 6. 短细拉丝焰粒 + 上飘炭烬火星微粒
    if (h > 0.02) {
      if (this.physics.tailEnergy > 0.03) {
        this.drawFlameTailStreaks(ctx, geo, h);
      }
      this.drawSparkles(ctx, geo, h);
    }
  }

  private drawFlameTailGlow(ctx: CanvasRenderingContext2D, geo: SliderGeometry, h: number): void {
    const tail: EmberFlameTail | null = computeEmberFlameTail(
      this.physics.phase, h, this.physics.tailEnergy, this.physics.tailDir, this.wideSparkSpread);
    if (tail === null) {
      return;
    }
    const tailSide: number = -tail.dirSign;
    const minX: number = geo.startX - 3;
    const maxX: number = geo.endX + 3;
    const headX: number = clampNum(geo.thumbX + tailSide * (this.thumbRadius * 0.72), minX, maxX);
    const endTailX: number = clampNum(headX + tailSide * tail.glowLengthDp, minX, maxX);
    if (Math.abs(endTailX - headX) < 1.5) {
      return;
    }
    const outerGrad: CanvasGradient = ctx.createLinearGradient(headX, geo.cy, endTailX, geo.cy);
    outerGrad.addColorStop(0, argbToRgba(EmberPalette.TAIL_HEAD_BRIGHT, tail.glowAlpha * 0.92));
    outerGrad.addColorStop(1 / 3, argbToRgba(EmberPalette.GLOW, tail.glowAlpha));
    outerGrad.addColorStop(2 / 3, argbToRgba(EmberPalette.TAIL_END_DARK, tail.glowAlpha * 0.45));
    outerGrad.addColorStop(1, argbToRgba(EmberPalette.GLOW, 0));
    ctx.strokeStyle = outerGrad;
    ctx.lineWidth = Math.min(this.trackHeight * 2.35, this.thumbRadius * 1.38);
    ctx.lineCap = 'round';
    ctx.beginPath();
    ctx.moveTo(headX, geo.cy);
    ctx.lineTo(endTailX, geo.cy);
    ctx.stroke();

    const midX: number = headX + (endTailX - headX) * 0.72;
    const innerGrad: CanvasGradient = ctx.createLinearGradient(headX, geo.cy, midX, geo.cy);
    innerGrad.addColorStop(0, argbToRgba(EmberPalette.TAIL_HEAD_BRIGHT, Math.min(0.62, tail.glowAlpha * 1.15)));
    innerGrad.addColorStop(0.5, argbToRgba(EmberPalette.GLOW, tail.glowAlpha * 0.65));
    innerGrad.addColorStop(1, argbToRgba(EmberPalette.GLOW, 0));
    ctx.strokeStyle = innerGrad;
    ctx.lineWidth = Math.max(1.4, this.trackHeight * 1.05);
    ctx.beginPath();
    ctx.moveTo(headX, geo.cy);
    ctx.lineTo(midX, geo.cy);
    ctx.stroke();
  }

  private drawFlameTailStreaks(ctx: CanvasRenderingContext2D, geo: SliderGeometry, h: number): void {
    const tail: EmberFlameTail | null = computeEmberFlameTail(
      this.physics.phase, h, this.physics.tailEnergy, this.physics.tailDir, this.wideSparkSpread);
    if (tail === null) {
      return;
    }
    const minX: number = geo.startX - 4;
    const maxX: number = geo.endX + 4;
    for (let i: number = 0; i < tail.streaks.length; i++) {
      const s: EmberTailStreak = tail.streaks[i];
      if (s.alpha <= 0.02) {
        continue;
      }
      const sx: number = clampNum(geo.thumbX + s.startDxDp, minX, maxX);
      const sy: number = geo.cy + s.startDyDp;
      const ex: number = clampNum(geo.thumbX + s.endDxDp, minX, maxX);
      const ey: number = geo.cy + s.endDyDp;
      if (Math.abs(ex - sx) < 0.8) {
        continue;
      }
      const strokePx: number = Math.max(1.2, s.strokeDp);
      const headColor: number = s.colorTier === 0
        ? EmberPalette.TAIL_HEAD_BRIGHT : EmberPalette.sparkColorArgb(s.colorTier);

      const glowGrad: CanvasGradient = ctx.createLinearGradient(sx, sy, ex, ey);
      glowGrad.addColorStop(0, argbToRgba(EmberPalette.GLOW, s.alpha * 0.36));
      glowGrad.addColorStop(0.5, argbToRgba(EmberPalette.TAIL_END_DARK, s.alpha * 0.14));
      glowGrad.addColorStop(1, argbToRgba(EmberPalette.GLOW, 0));
      ctx.strokeStyle = glowGrad;
      ctx.lineWidth = strokePx * 2.2;
      ctx.lineCap = 'round';
      ctx.beginPath();
      ctx.moveTo(sx, sy);
      ctx.lineTo(ex, ey);
      ctx.stroke();

      const bodyGrad: CanvasGradient = ctx.createLinearGradient(sx, sy, ex, ey);
      bodyGrad.addColorStop(0, argbToRgba(headColor, s.alpha));
      bodyGrad.addColorStop(1 / 3, argbToRgba(EmberPalette.GLOW, s.alpha * 0.68));
      bodyGrad.addColorStop(2 / 3, argbToRgba(EmberPalette.TAIL_END_DARK, s.alpha * 0.22));
      bodyGrad.addColorStop(1, argbToRgba(EmberPalette.TAIL_END_DARK, 0));
      ctx.strokeStyle = bodyGrad;
      ctx.lineWidth = strokePx;
      ctx.beginPath();
      ctx.moveTo(sx, sy);
      ctx.lineTo(ex, ey);
      ctx.stroke();
    }
  }

  private drawSparkles(ctx: CanvasRenderingContext2D, geo: SliderGeometry, h: number): void {
    const particles: Array<EmberSparkParticle> = computeEmberRakeSparkles(
      this.physics.phase, h, this.physics.dragDir, this.wideSparkSpread);
    if (particles.length === 0) {
      return;
    }
    const minX: number = geo.startX - 4;
    const maxX: number = geo.endX + 4;
    for (let i: number = 0; i < particles.length; i++) {
      const p: EmberSparkParticle = particles[i];
      if (p.alpha <= 0.015) {
        continue;
      }
      const px: number = clampNum(geo.thumbX + p.dxDp, minX, maxX);
      const py: number = geo.cy + p.dyDp;
      const rPx: number = Math.max(0.6, p.radiusDp);
      ctx.fillStyle = argbToRgba(EmberPalette.GLOW, p.alpha * 0.30);
      ctx.beginPath();
      ctx.arc(px, py, rPx * 2.05, 0, Math.PI * 2);
      ctx.fill();
      ctx.fillStyle = argbToRgba(EmberPalette.sparkColorArgb(p.colorTier), p.alpha);
      ctx.beginPath();
      ctx.arc(px, py, rPx, 0, Math.PI * 2);
      ctx.fill();
    }
  }

  /** PLAIN / reduced 降级：旧版电影蓝 → 冰蓝胶囊滑杆 */
  private drawLegacy(ctx: CanvasRenderingContext2D, geo: SliderGeometry): void {
    const startX: number = geo.startX;
    const endX: number = geo.endX;
    const thumbX: number = geo.thumbX;
    const cy: number = geo.cy;
    const span: number = geo.span;
    const th: number = this.trackHeight;
    const tr: number = this.thumbRadius;
    const active: boolean = this.active;

    ctx.fillStyle = active ? 'rgba(255,255,255,0.220)' : 'rgba(255,255,255,0.110)';
    roundRectPath(ctx, startX, cy - th / 2, span, th, th / 2);
    ctx.fill();

    const activeLen: number = Math.max(0, thumbX - startX);
    if (activeLen > 0.5) {
      const gradEnd: number = Math.max(startX + 1, startX + activeLen);
      const grad: CanvasGradient = ctx.createLinearGradient(startX, 0, gradEnd, 0);
      if (active) {
        grad.addColorStop(0, '#2563EB');
        grad.addColorStop(1, '#60A5FA');
      } else {
        grad.addColorStop(0, 'rgba(255,255,255,0.38)');
        grad.addColorStop(1, 'rgba(255,255,255,0.38)');
      }
      ctx.fillStyle = grad;
      roundRectPath(ctx, startX, cy - th / 2, activeLen, th, th / 2);
      ctx.fill();
    }
    if (this.tickFractions.length >= 2) {
      for (let i: number = 0; i < this.tickFractions.length; i++) {
        const tf: number = clamp01Num(this.tickFractions[i]);
        const tx: number = startX + span * tf;
        if (active) {
          ctx.fillStyle = tx <= thumbX + 0.5 ? 'rgba(255,255,255,0.580)' : 'rgba(255,255,255,0.300)';
        } else {
          ctx.fillStyle = 'rgba(255,255,255,0.280)';
        }
        ctx.beginPath();
        ctx.arc(tx, cy, 1.1, 0, Math.PI * 2);
        ctx.fill();
      }
    }
    ctx.fillStyle = active ? '#F8FAFC' : 'rgba(255,255,255,0.65)';
    ctx.beginPath();
    ctx.arc(thumbX, cy, tr, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = active ? '#2563EB' : '#475569';
    ctx.beginPath();
    ctx.arc(thumbX, cy, 2.2, 0, Math.PI * 2);
    ctx.fill();
  }

  build() {
    Stack({ alignContent: Alignment.Center }) {
      Canvas(this.canvasCtx)
        .width('100%')
        .height(this.sliderHeight)
        .onReady((): void => {
          this.ready = true;
          this.draw();
        })
        .onAreaChange((_old: Area, _new: Area): void => {
          this.draw();
        })
    }
    .width('100%')
    .height(this.sliderHeight)
    .onTouch((event: TouchEvent): void => {
      this.onTouchEvent(event);
    })
  }
}
