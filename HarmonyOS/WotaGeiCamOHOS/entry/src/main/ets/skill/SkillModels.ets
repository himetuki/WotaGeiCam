/**
 * 选择技数据模型与纯函数（直译上游 Android skill/SkillModels.kt，零平台依赖）。
 *
 * - SkillSource：Wiki 拉取列表 / 用户自建「我的」列表；
 * - WikiSkillEntry / MySkillEntry / SelectedSkillRef / SkillStoreState；
 * - WikiSkillNameParser：Wiki 标题 → 通用显示名、消歧后缀清洗、模糊搜索、文件名清洗与 160 字节保护；
 * - reorderSubsetInGlobal：仅重排某一来源子集在全局已选顺序中的占位。
 */

/** 技名称来源 */
export enum SkillSource {
  WIKI = 'WIKI',
  MY = 'MY'
}

/** 解析持久化来源字符串（坏值返回 null） */
export function parseSkillSource(raw: string): SkillSource | null {
  if (raw === 'WIKI') {
    return SkillSource.WIKI;
  }
  if (raw === 'MY') {
    return SkillSource.MY;
  }
  return null;
}

/** 引用按值唯一键（TS/ArkTS 对象按引用比较，集合/去重统一用该键） */
export function skillRefKey(ref: SelectedSkillRef): string {
  return `${ref.source}\u001F${ref.key}`;
}

export function skillRefEquals(a: SelectedSkillRef, b: SelectedSkillRef): boolean {
  return a.source === b.source && a.key === b.key;
}

/** 技条目来源列表 */
export class WikiSkillEntry {
  rawTitle: string;
  canonicalName: string;
  customName: string | null;

  constructor(rawTitle: string, canonicalName: string, customName: string | null = null) {
    this.rawTitle = rawTitle;
    this.canonicalName = canonicalName;
    this.customName = customName;
  }

  /** 展示名：用户重命名非空优先，否则通用名 */
  get displayName(): string {
    if (this.customName !== null && this.customName.trim().length > 0) {
      return this.customName;
    }
    return this.canonicalName;
  }
}

/** 「我的」技条目 */
export class MySkillEntry {
  id: string;
  name: string;

  constructor(id: string, name: string) {
    this.id = id;
    this.name = name;
  }
}

/** 已选技引用（顺序即文件名前缀拼接顺序） */
export class SelectedSkillRef {
  source: SkillSource;
  key: string;

  constructor(source: SkillSource, key: string) {
    this.source = source;
    this.key = key;
  }
}

/** 技选择器完整状态（不可变快照） */
export class SkillStoreState {
  wikiFetched: boolean;
  wikiEntries: Array<WikiSkillEntry>;
  myEntries: Array<MySkillEntry>;
  selectedRefs: Array<SelectedSkillRef>;

  constructor(
    wikiFetched: boolean = false,
    wikiEntries: Array<WikiSkillEntry> = [],
    myEntries: Array<MySkillEntry> = [],
    selectedRefs: Array<SelectedSkillRef> = []
  ) {
    this.wikiFetched = wikiFetched;
    this.wikiEntries = wikiEntries;
    this.myEntries = myEntries;
    this.selectedRefs = selectedRefs;
  }
}

/** 尖括号译名解析项 */
class AnglePair {
  start: number;
  endExclusive: number;
  inner: string;

  constructor(start: number, endExclusive: number, inner: string) {
    this.start = start;
    this.endExclusive = endExclusive;
    this.inner = inner;
  }
}

/** Wiki 技标题 → 通用显示名解析与搜索/文件名前缀纯函数 */
export class WikiSkillNameParser {
  /** 消歧后缀：(技) / (wota艺) / (WOTAGEI) / (ヲタ芸) 等，全半角括号 */
  private static readonly DISAMBIG_SUFFIX: RegExp =
    /[\s]*[（(](?:技|wota艺|WOTAGEI|ヲタ芸)[)）]\s*$/i;

  /** 文件名非法字符（跨 Android/MediaStore/通用文件系统） */
  private static readonly ILLEGAL_FILE_CHARS: RegExp = /[\\/:*?"<>|\u0000-\u001F\u007F]/;

  /**
   * 解析 Wiki 原标题的通用显示名：
   * - `サンダースネイク〈雷蛇〉` → `雷蛇`
   * - `サンダースネイク〈雷蛇〉改` → `雷蛇改`
   * - `A〈甲〉/B〈乙〉` → `甲/乙`
   * - 无 `〈〉` 的标题清洗消歧后缀后原样保留
   * - 空标题返回空串
   */
  static parseCanonicalName(rawTitle: string): string {
    const trimmed: string = rawTitle.trim();
    if (trimmed.length === 0) {
      return '';
    }
    let base: string = trimmed;
    while (true) {
      const next: string = base.replace(WikiSkillNameParser.DISAMBIG_SUFFIX, '').trim();
      if (next === base) {
        break;
      }
      base = next;
    }
    const pairs: Array<AnglePair> = WikiSkillNameParser.extractAngleTranslations(base);
    if (pairs.length > 0) {
      if (pairs.length === 1) {
        const p: AnglePair = pairs[0];
        const before: string = base.substring(0, p.start).trim();
        const after: string = base.substring(p.endExclusive).trim();
        const inner: string = p.inner.trim();
        if (inner.length > 0) {
          if (before.length === 0 || after.length === 0) {
            return inner + after;
          }
          return inner + after;
        }
      } else {
        let sb: string = '';
        for (let i: number = 0; i < pairs.length; i++) {
          const p: AnglePair = pairs[i];
          if (i > 0) {
            const prevEnd: number = pairs[i - 1].endExclusive;
            const between: string = base.substring(prevEnd, p.start);
            let sepChars: string = '';
            for (let j: number = 0; j < between.length; j++) {
              const ch: string = between.charAt(j);
              if ('/・&、,|+·'.indexOf(ch) >= 0) {
                sepChars += ch;
              }
            }
            sb += sepChars.length > 0 ? sepChars : '/';
          }
          sb += p.inner.trim();
        }
        const translated: string = sb.trim();
        if (translated.length > 0) {
          return translated;
        }
      }
    }
    return base.trim().length > 0 ? base : trimmed;
  }

  private static extractAngleTranslations(text: string): Array<AnglePair> {
    const out: Array<AnglePair> = [];
    let i: number = 0;
    while (i < text.length) {
      const open: string = text.charAt(i);
      if (open !== '〈') {
        i++;
        continue;
      }
      const closeIdx: number = text.indexOf('〉', i + 1);
      if (closeIdx < 0) {
        break;
      }
      out.push(new AnglePair(i, closeIdx + 1, text.substring(i + 1, closeIdx)));
      i = closeIdx + 1;
    }
    return out;
  }

  /** 输入归一化：去所有空白、全角 ASCII 转半角、转小写 */
  static normalizeForSearch(text: string): string {
    let sb: string = '';
    for (let i: number = 0; i < text.length; i++) {
      const ch: string = text.charAt(i);
      if (/^\s$/.test(ch)) {
        continue;
      }
      const code: number = text.charCodeAt(i);
      if (code >= 0xFF01 && code <= 0xFF5E) {
        sb += String.fromCharCode(code - 0xFEE0).toLowerCase();
      } else {
        sb += ch.toLowerCase();
      }
    }
    return sb;
  }

  private static isOrderedSubsequence(needle: string, haystack: string): boolean {
    if (needle.length === 0) {
      return true;
    }
    let i: number = 0;
    for (let j: number = 0; j < haystack.length; j++) {
      if (haystack.charAt(j) === needle.charAt(i)) {
        i++;
        if (i === needle.length) {
          return true;
        }
      }
    }
    return false;
  }

  /** 模糊搜索匹配：大小写不敏感、忽略空白、支持子串包含与有序子序列模糊匹配 */
  static matchesSkillQuery(query: string, displayName: string, rawTitle: string | null = null): boolean {
    const q: string = WikiSkillNameParser.normalizeForSearch(query);
    if (q.length === 0) {
      return true;
    }
    const candidates: Array<string> = rawTitle !== null ? [displayName, rawTitle] : [displayName];
    for (let c: number = 0; c < candidates.length; c++) {
      const n: string = WikiSkillNameParser.normalizeForSearch(candidates[c]);
      if (n.indexOf(q) >= 0 || WikiSkillNameParser.isOrderedSubsequence(q, n)) {
        return true;
      }
    }
    return false;
  }

  /** 清洗单个文件名片段：非法字符替换为「·」，去首尾空白与尾部点 */
  static sanitizeFileNameSegment(text: string): string {
    return text.replace(/[\\/:*?"<>|\u0000-\u001F\u007F]/g, '·').trim().replace(/\.+$/, '');
  }

  /**
   * 生成录制文件名前缀：`<技1>→<技2>_`。
   * UTF-8 总长受 maxUtf8Bytes（默认 160 字节）保护；超长时保留尽量多完整名称并以 `…等N技_` 收尾；
   * 单个名称仍超长时按 UTF-8 码点安全截断并以 `…_` 收尾。
   */
  static buildSkillFileNamePrefix(names: Array<string>, maxUtf8Bytes: number = 160): string {
    const cleaned: Array<string> = [];
    for (let i: number = 0; i < names.length; i++) {
      const s: string = WikiSkillNameParser.sanitizeFileNameSegment(names[i]);
      if (s.length > 0) {
        cleaned.push(s);
      }
    }
    if (cleaned.length === 0) {
      return '';
    }
    const limit: number = Math.max(16, maxUtf8Bytes);
    const full: string = cleaned.join('→') + '_';
    if (WikiSkillNameParser.utf8ByteCount(full) <= limit) {
      return full;
    }
    const ellipsisSuffix: string = `…等${cleaned.length}技_`;
    const ellipsisBytes: number = WikiSkillNameParser.utf8ByteCount(ellipsisSuffix);
    const kept: Array<string> = [];
    let used: number = 0;
    for (let i: number = 0; i < cleaned.length; i++) {
      const name: string = cleaned[i];
      const sepBytes: number = kept.length === 0 ? 0 : WikiSkillNameParser.utf8ByteCount('→');
      const add: number = sepBytes + WikiSkillNameParser.utf8ByteCount(name);
      if (used + add + ellipsisBytes <= limit) {
        kept.push(name);
        used += add;
      } else {
        break;
      }
    }
    if (kept.length > 0 && cleaned.length > 1) {
      const candidate: string = kept.join('→') + ellipsisSuffix;
      if (WikiSkillNameParser.utf8ByteCount(candidate) <= limit) {
        return candidate;
      }
    }
    const tail: string = '…_';
    const budget: number = Math.max(0, limit - WikiSkillNameParser.utf8ByteCount(tail));
    const head: string = WikiSkillNameParser.truncateUtf8Safe(cleaned[0], budget);
    return head + tail;
  }

  /** UTF-8 字节数统计（手写码点计算，不依赖平台 TextEncoder/Buffer） */
  static utf8ByteCount(text: string): number {
    let bytes: number = 0;
    let i: number = 0;
    while (i < text.length) {
      const cp: number = WikiSkillNameParser.codePointAt(text, i);
      const charCount: number = cp > 0xFFFF ? 2 : 1;
      if (cp <= 0x7F) {
        bytes += 1;
      } else if (cp <= 0x7FF) {
        bytes += 2;
      } else if (cp <= 0xFFFF) {
        bytes += 3;
      } else {
        bytes += 4;
      }
      i += charCount;
    }
    return bytes;
  }

  private static codePointAt(text: string, index: number): number {
    const hi: number = text.charCodeAt(index);
    if (hi >= 0xD800 && hi <= 0xDBFF && index + 1 < text.length) {
      const lo: number = text.charCodeAt(index + 1);
      if (lo >= 0xDC00 && lo <= 0xDFFF) {
        return ((hi - 0xD800) << 10) + (lo - 0xDC00) + 0x10000;
      }
    }
    return hi;
  }

  private static truncateUtf8Safe(text: string, maxBytes: number): string {
    if (maxBytes <= 0) {
      return '';
    }
    let bytes: number = 0;
    let sb: string = '';
    let i: number = 0;
    while (i < text.length) {
      const cp: number = WikiSkillNameParser.codePointAt(text, i);
      const charCount: number = cp > 0xFFFF ? 2 : 1;
      const part: string = text.substring(i, i + charCount);
      const b: number = WikiSkillNameParser.utf8ByteCount(part);
      if (bytes + b > maxBytes) {
        break;
      }
      sb += part;
      bytes += b;
      i += charCount;
    }
    return sb;
  }
}

/**
 * 仅重排某一来源子集在全局已选顺序中的占位：
 * 保持该来源在全局中的槽位位置不变，把来源子集内保留下来的引用按 newSubsetOrder 填入这些槽位；
 * 另一来源的槽位与顺序一动不动。
 */
export function reorderSubsetInGlobal(
  global: Array<SelectedSkillRef>,
  source: SkillSource,
  newSubsetOrder: Array<SelectedSkillRef>
): Array<SelectedSkillRef> {
  const slots: Array<number> = [];
  for (let i: number = 0; i < global.length; i++) {
    if (global[i].source === source) {
      slots.push(i);
    }
  }
  if (slots.length === 0) {
    return global;
  }
  const subsetFiltered: Array<SelectedSkillRef> = [];
  for (let i: number = 0; i < newSubsetOrder.length; i++) {
    if (newSubsetOrder[i].source === source) {
      subsetFiltered.push(newSubsetOrder[i]);
    }
  }
  const pool: Array<SelectedSkillRef> = subsetFiltered.slice();
  for (let i: number = subsetFiltered.length; i < slots.length; i++) {
    pool.push(global[slots[i]]);
  }
  const result: Array<SelectedSkillRef> = global.slice();
  for (let i: number = 0; i < slots.length; i++) {
    if (i < pool.length) {
      result[slots[i]] = pool[i];
    }
  }
  return result;
}
