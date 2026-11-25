/**
 * 取景 HUD 胶囊的**纯文案层**（2026-11-25 五容器对齐安卓批）。
 *
 * 直译上游 `ui/dialog/CameraDialogs.kt` / `core/Constants.kt` / `core/VideoSizePicker.kt` 的
 * 文案规则，零平台 import；五容器 HUD（ui/HudZones.ets）与录制页都从这里取，不许各写一份。
 *
 * - 画幅胶囊（CamPill.SIZE）：`宽x高 比例`，比例先认常用比例（±0.02）否则 gcd 约分；
 * - 变焦胶囊 / 读数（CamPill.ZOOM / HudItem.ZOOM）：`%.1f`，例如 `1.0x`；
 * - 剩余空间（CamPill.STORAGE）：三档 `96.2G · 3h18m` / `96.2G · 3h` / `96.2G`，
 *   由可用宽决定档位（上游按实测文字宽 + 2dp 选档，这里用字宽估算 + 余量）。
 */
import { aspectOf } from './VideoSizePicker';

/**
 * `%.1f`（Locale.US）：四舍五入到一位小数、恒带一位小数位。
 * 不用 `Number.prototype.toFixed` 的 binary 浮点边界结果（2.45 之类），走整数缩放后回除。
 */
export function fixed1Us(v: number): string {
  const scaled: number = Math.round(v * 10);
  const whole: number = Math.trunc(scaled / 10);
  const frac: number = Math.abs(scaled % 10);
  const sign: string = scaled < 0 && whole === 0 ? '-' : '';
  return `${sign}${whole}.${frac}`;
}

/** 画幅胶囊：`1920x1080 16:9`；非法尺寸 `-` */
export function sizePillText(width: number, height: number): string {
  if (!(width > 0) || !(height > 0)) {
    return '-';
  }
  return `${width}x${height} ${aspectOf(width, height)}`;
}

/**
 * 画幅短名（旧 Dock/读数里放不下 `宽x高 比例` 的位置用）：按短边归档，不谎报。
 * 4K 判据与上游一致看宽度（≥3840），其余按短边（1080/720/480）。
 */
export function sizeTierShort(width: number, height: number): string {
  if (!(width > 0) || !(height > 0)) {
    return '-';
  }
  if (width >= 3840) {
    return '4K';
  }
  const short: number = Math.min(width, height);
  if (short >= 1080) {
    return '1080p';
  }
  if (short >= 720) {
    return '720p';
  }
  if (short >= 480) {
    return '480p';
  }
  return `${short}p`;
}

/** 变焦文案：`1.0x`（上游 `String.format("%.1fx", zoom)`，Locale.US） */
export function zoomPillText(zoom: number): string {
  return `${fixed1Us(Number.isFinite(zoom) && zoom > 0 ? zoom : 1)}x`;
}

/** 剩余空间短名：≥1024MB 走一位小数 G，否则直接 MB（`512M`） */
export function freeSpaceShort(mb: number): string {
  if (!(mb >= 0)) {
    return '—';
  }
  if (mb >= 1024) {
    return `${fixed1Us(mb / 1024)}G`;
  }
  return `${Math.trunc(mb)}M`;
}

/**
 * 剩余可录时长：`<60s → <1m`；`<1h → Nm`；否则 `NhMMm`（上游 Constants.kt:351-358）。
 * 负值/非有限 = 未知，返回空串（调用方就不拼这一段）。
 */
export function recordRemainText(sec: number): string {
  if (!Number.isFinite(sec) || sec < 0) {
    return '';
  }
  if (sec < 60) {
    return '<1m';
  }
  if (sec < 3600) {
    return `${Math.trunc(sec / 60)}m`;
  }
  const h: number = Math.trunc(sec / 3600);
  const m: number = Math.trunc((sec % 3600) / 60);
  return `${h}h${m < 10 ? '0' : ''}${m}m`;
}

/**
 * 容量三档（上游 `capacityTierText`）：
 * 1. 可用宽 ≥ 满档宽 + 2dp：`96.2G · 3h18m`
 * 2. 否则 ≥ 小时档宽 + 2dp：`96.2G · 3h`
 * 3. 否则仅 `96.2G`
 * 上游按实测文字宽选档；这里用 `WotaType.labelMedium` 13sp 等宽字估算：
 * 满档 14 字符 ≈ 118dp、小时档 11 字符 ≈ 93dp（每字符 ≈ 8.4dp，含余量），量不到宽（≤0）按满档。
 */
export function capacityTierText(freeMb: number, remainSec: number, roomWidthDp: number): string {
  const sizePart: string = freeMb >= 0 ? freeSpaceShort(freeMb) : '—';
  const remain: string = recordRemainText(remainSec);
  if (remain === '') {
    return sizePart;
  }
  const hasHourMinute: boolean = remain.indexOf('h') >= 0;
  const widthEstimate: number = (sizePart.length + 3 + remain.length) * 8.4;
  const hourOnly: string = hasHourMinute ? `${remain.substring(0, remain.indexOf('h'))}h`
    : (remain === '<1m' ? '<1h' : `${remain}`);
  const hourEstimate: number = (sizePart.length + 3 + hourOnly.length) * 8.4;
  if (roomWidthDp <= 0 || widthEstimate + 2 <= roomWidthDp) {
    return `${sizePart} · ${remain}`;
  }
  if (hourEstimate + 2 <= roomWidthDp) {
    return `${sizePart} · ${hourOnly}`;
  }
  return sizePart;
}

/**
 * 按码率估剩余可录秒数：`freeMb * 8 / Mbps`。码率 ≤0 / 未知返回 -1（不拼时长段）。
 */
export function recordRemainSecOf(freeMb: number, bitrateBps: number): number {
  if (!(freeMb >= 0) || !(bitrateBps > 0)) {
    return -1;
  }
  return freeMb * 8 * 1_000_000 / bitrateBps;
}
