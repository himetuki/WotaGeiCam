/**
 * 统一提示条语义模型（上游 ui/design/Notice.kt 直译，画布 13/14，2026-12-21 全界面改造）。
 * 纯逻辑，不 import 平台 Kit。
 */
import { WotaColor } from '../ui/WotaTokens';

/** 提示语义色：信息=brand，完成=confirm，次级警示=alert，失败=warning，中性=#A6A6A6 */
export enum NoticeTone {
  INFO = 'INFO',
  SUCCESS = 'SUCCESS',
  WARN = 'WARN',
  ERROR = 'ERROR',
  NEUTRAL = 'NEUTRAL'
}

export function noticeToneColor(tone: NoticeTone): string {
  switch (tone) {
    case NoticeTone.INFO:
      return WotaColor.BRAND;
    case NoticeTone.SUCCESS:
      return WotaColor.CONFIRM;
    case NoticeTone.WARN:
      return WotaColor.ALERT;
    case NoticeTone.ERROR:
      return WotaColor.WARNING;
    default:
      return '#FFA6A6A6';
  }
}

/** 提示条默认规格常量（画布 13/14） */
export class NoticeSpec {
  static readonly DEFAULT_DURATION_MS: number = 2600;
  static readonly MAX_VISIBLE: number = 2;
  static readonly STACK_GAP: number = 8;
  static readonly NOTICE_MIN_HEIGHT: number = 40;
  static readonly NOTICE_MAX_WIDTH: number = 420;
  static readonly BANNER_MIN_HEIGHT: number = 44;
  static readonly FULL_STATE_ICON_SIZE: number = 48;
}

/** 一条提示数据（key 用于堆叠同一性与生命周期绑定） */
export class WotaNoticeData {
  key: number;
  text: string;
  tone: NoticeTone;
  maxLines: number;

  constructor(
    key: number,
    text: string,
    tone: NoticeTone = NoticeTone.NEUTRAL,
    maxLines: number = 2
  ) {
    this.key = key;
    this.text = text;
    this.tone = tone;
    this.maxLines = maxLines;
  }
}

/** 截取最近 maxVisible 条（对应上游 items.takeLast(maxVisible)） */
export function trimVisibleNotices(
  items: Array<WotaNoticeData>,
  maxVisible: number = NoticeSpec.MAX_VISIBLE
): Array<WotaNoticeData> {
  const cap: number = Math.max(0, Math.floor(maxVisible));
  if (cap === 0 || items.length === 0) {
    return [];
  }
  const start: number = Math.max(0, items.length - cap);
  return items.slice(start);
}
