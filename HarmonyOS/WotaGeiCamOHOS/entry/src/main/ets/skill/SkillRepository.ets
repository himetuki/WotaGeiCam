/**
 * 技数据仓库纯逻辑层（直译上游 Android skill/SkillRepository.kt 的纯层，零平台依赖）。
 *
 * 平台持久化（@kit.ArkData preferences）与网络拉取（@kit.NetworkKit）拆在 skill/SkillStore.ets；
 * 本文件包含 SkillStorage 接口、InMemorySkillStorage、记录编解码与 SkillRepository 全部业务方法。
 */
import {
  MySkillEntry, SelectedSkillRef, SkillSource, SkillStoreState, WikiSkillEntry,
  WikiSkillNameParser, parseSkillSource, reorderSubsetInGlobal, skillRefKey
} from './SkillModels';

/** 技数据持久化接口（生产用 PrefsSkillStorage，单测用内存实现） */
export interface SkillStorage {
  load(): SkillStoreState;
  save(state: SkillStoreState): void;
}

/** 内存存储实现（pure-test 直打） */
export class InMemorySkillStorage implements SkillStorage {
  private stored: SkillStoreState;

  constructor(initial: SkillStoreState = new SkillStoreState()) {
    this.stored = initial;
  }

  load(): SkillStoreState {
    return this.stored;
  }

  save(state: SkillStoreState): void {
    this.stored = state;
  }
}

const REC_SEP: string = '\u001E';
const FIELD_SEP: string = '\u001F';
const HEX: string = '0123456789ABCDEF';

/** 手写 UTF-8 编码（返回字节数组，供 escapeToken 零平台依赖使用） */
function encodeUtf8(text: string): Array<number> {
  const out: Array<number> = [];
  let i: number = 0;
  while (i < text.length) {
    const hi: number = text.charCodeAt(i);
    let cp: number = hi;
    let units: number = 1;
    if (hi >= 0xD800 && hi <= 0xDBFF && i + 1 < text.length) {
      const lo: number = text.charCodeAt(i + 1);
      if (lo >= 0xDC00 && lo <= 0xDFFF) {
        cp = ((hi - 0xD800) << 10) + (lo - 0xDC00) + 0x10000;
        units = 2;
      }
    }
    if (cp <= 0x7F) {
      out.push(cp);
    } else if (cp <= 0x7FF) {
      out.push(0xC0 | (cp >> 6));
      out.push(0x80 | (cp & 0x3F));
    } else if (cp <= 0xFFFF) {
      out.push(0xE0 | (cp >> 12));
      out.push(0x80 | ((cp >> 6) & 0x3F));
      out.push(0x80 | (cp & 0x3F));
    } else {
      out.push(0xF0 | (cp >> 18));
      out.push(0x80 | ((cp >> 12) & 0x3F));
      out.push(0x80 | ((cp >> 6) & 0x3F));
      out.push(0x80 | (cp & 0x3F));
    }
    i += units;
  }
  return out;
}

/** 手写 UTF-8 解码（非法序列替换 U+FFFD） */
function decodeUtf8(bytes: Array<number>): string {
  let out: string = '';
  let i: number = 0;
  while (i < bytes.length) {
    const b0: number = bytes[i] & 0xFF;
    if (b0 < 0x80) {
      out += String.fromCharCode(b0);
      i++;
      continue;
    }
    if ((b0 & 0xE0) === 0xC0 && i + 1 < bytes.length) {
      const b1: number = bytes[i + 1] & 0xFF;
      if ((b1 & 0xC0) === 0x80) {
        const cp: number = ((b0 & 0x1F) << 6) | (b1 & 0x3F);
        out += String.fromCharCode(cp);
        i += 2;
        continue;
      }
    }
    if ((b0 & 0xF0) === 0xE0 && i + 2 < bytes.length) {
      const b1: number = bytes[i + 1] & 0xFF;
      const b2: number = bytes[i + 2] & 0xFF;
      if ((b1 & 0xC0) === 0x80 && (b2 & 0xC0) === 0x80) {
        const cp: number = ((b0 & 0x0F) << 12) | ((b1 & 0x3F) << 6) | (b2 & 0x3F);
        out += String.fromCharCode(cp);
        i += 3;
        continue;
      }
    }
    if ((b0 & 0xF8) === 0xF0 && i + 3 < bytes.length) {
      const b1: number = bytes[i + 1] & 0xFF;
      const b2: number = bytes[i + 2] & 0xFF;
      const b3: number = bytes[i + 3] & 0xFF;
      if ((b1 & 0xC0) === 0x80 && (b2 & 0xC0) === 0x80 && (b3 & 0xC0) === 0x80) {
        const cp: number = ((b0 & 0x07) << 18) | ((b1 & 0x3F) << 12) | ((b2 & 0x3F) << 6) | (b3 & 0x3F);
        const v: number = cp - 0x10000;
        out += String.fromCharCode(0xD800 + (v >> 10), 0xDC00 + (v & 0x3FF));
        i += 4;
        continue;
      }
    }
    out += '\uFFFD';
    i++;
  }
  return out;
}

function hexDigit(ch: string): number {
  const code: number = ch.charCodeAt(0);
  if (code >= 48 && code <= 57) {
    return code - 48;
  }
  if (code >= 65 && code <= 70) {
    return code - 55;
  }
  if (code >= 97 && code <= 102) {
    return code - 87;
  }
  return -1;
}

export function encodeRecords(records: Array<Array<string>>): string {
  if (records.length === 0) {
    return '';
  }
  const rows: Array<string> = [];
  for (let i: number = 0; i < records.length; i++) {
    const fields: Array<string> = [];
    const rec: Array<string> = records[i];
    for (let j: number = 0; j < rec.length; j++) {
      fields.push(escapeToken(rec[j]));
    }
    rows.push(fields.join(FIELD_SEP));
  }
  return rows.join(REC_SEP);
}

export function decodeRecords(raw: string | null): Array<Array<string>> {
  if (raw === null || raw.length === 0) {
    return [];
  }
  const out: Array<Array<string>> = [];
  const recs: Array<string> = raw.split(REC_SEP);
  for (let i: number = 0; i < recs.length; i++) {
    const parts: Array<string> = recs[i].split(FIELD_SEP);
    const fields: Array<string> = [];
    for (let j: number = 0; j < parts.length; j++) {
      fields.push(unescapeToken(parts[j]));
    }
    out.push(fields);
  }
  return out;
}

function escapeToken(text: string): string {
  let sb: string = '';
  const bytes: Array<number> = encodeUtf8(text);
  for (let i: number = 0; i < bytes.length; i++) {
    const v: number = bytes[i] & 0xFF;
    if (v < 0x20 || v >= 0x7F || v === 0x25 || v === 0x1E || v === 0x1F || v === 0x0A || v === 0x0D) {
      sb += '%';
      sb += HEX.charAt((v >> 4) & 0xF);
      sb += HEX.charAt(v & 0xF);
    } else {
      sb += String.fromCharCode(v);
    }
  }
  return sb;
}

function unescapeToken(encoded: string): string {
  const bytes: Array<number> = [];
  let i: number = 0;
  while (i < encoded.length) {
    const c: string = encoded.charAt(i);
    if (c === '%' && i + 2 < encoded.length) {
      const hi: number = hexDigit(encoded.charAt(i + 1));
      const lo: number = hexDigit(encoded.charAt(i + 2));
      if (hi >= 0 && lo >= 0) {
        bytes.push(((hi << 4) | lo) & 0xFF);
        i += 3;
        continue;
      }
    }
    const charBytes: Array<number> = encodeUtf8(c);
    for (let j: number = 0; j < charBytes.length; j++) {
      bytes.push(charBytes[j]);
    }
    i++;
  }
  return decodeUtf8(bytes);
}

function nextMySeq(entries: Array<MySkillEntry>): number {
  let max: number = 0;
  for (let i: number = 0; i < entries.length; i++) {
    const id: string = entries[i].id;
    if (id.startsWith('my_')) {
      const tail: string = id.substring(3);
      if (/^\d+$/.test(tail)) {
        const n: number = parseInt(tail, 10);
        if (n > max) {
          max = n;
        }
      }
    }
  }
  return max + 1;
}

function sameRefOrder(a: Array<SelectedSkillRef>, b: Array<SelectedSkillRef>): boolean {
  if (a.length !== b.length) {
    return false;
  }
  for (let i: number = 0; i < a.length; i++) {
    if (skillRefKey(a[i]) !== skillRefKey(b[i])) {
      return false;
    }
  }
  return true;
}

function sameMyOrder(a: Array<MySkillEntry>, b: Array<MySkillEntry>): boolean {
  if (a.length !== b.length) {
    return false;
  }
  for (let i: number = 0; i < a.length; i++) {
    if (a[i].id !== b[i].id) {
      return false;
    }
  }
  return true;
}

/**
 * 技数据仓库（纯逻辑与状态管理，不碰网络、不碰生命周期）：
 * - Wiki 列表：按需由 WikiCategoryFetcher 拉取后调用 mergeFetchedWikiTitles 写入；
 * - 我的列表：用户创建/存到我的/删除/重排；
 * - 已选列表：录制文件名前缀按 selectedRefs 顺序实时生成，录制结束后不清空。
 */
export class SkillRepository {
  private storage: SkillStorage;
  private current: SkillStoreState;
  private listeners: Array<(state: SkillStoreState) => void> = [];

  constructor(storage: SkillStorage) {
    this.storage = storage;
    const loaded: SkillStoreState = storage.load();
    this.current = loaded !== undefined && loaded !== null ? loaded : new SkillStoreState();
  }

  getState(): SkillStoreState {
    return this.current;
  }

  /** 状态变更订阅（供弹窗/录制页刷新文件名前缀与已选态） */
  subscribe(listener: (state: SkillStoreState) => void): void {
    if (this.listeners.indexOf(listener) < 0) {
      this.listeners.push(listener);
    }
  }

  unsubscribe(listener: (state: SkillStoreState) => void): void {
    const idx: number = this.listeners.indexOf(listener);
    if (idx >= 0) {
      this.listeners.splice(idx, 1);
    }
  }

  private commit(next: SkillStoreState): void {
    this.current = next;
    this.storage.save(next);
    const snapshot: Array<(state: SkillStoreState) => void> = this.listeners.slice();
    for (let i: number = 0; i < snapshot.length; i++) {
      snapshot[i](next);
    }
  }

  private update(transform: (cur: SkillStoreState) => SkillStoreState): boolean {
    const next: SkillStoreState = transform(this.current);
    if (next === this.current) {
      return false;
    }
    this.commit(next);
    return true;
  }

  /** 合并拉取到的 Wiki 原始标题：按 rawTitle 去重；已存在条目保留用户 customName */
  mergeFetchedWikiTitles(rawTitles: Array<string>): number {
    let added: number = 0;
    this.update((st: SkillStoreState): SkillStoreState => {
      const existing: Set<string> = new Set<string>();
      for (let i: number = 0; i < st.wikiEntries.length; i++) {
        existing.add(st.wikiEntries[i].rawTitle);
      }
      const list: Array<WikiSkillEntry> = st.wikiEntries.slice();
      for (let i: number = 0; i < rawTitles.length; i++) {
        const key: string = rawTitles[i].trim();
        if (key.length === 0 || existing.has(key)) {
          continue;
        }
        existing.add(key);
        const canonical: string = WikiSkillNameParser.parseCanonicalName(key);
        list.push(new WikiSkillEntry(key, canonical.length > 0 ? canonical : key, null));
        added++;
      }
      return new SkillStoreState(true, list, st.myEntries, st.selectedRefs);
    });
    return added;
  }

  /** 重命名 Wiki 技显示名（不影响已选引用 key=rawTitle） */
  renameWikiEntry(rawTitle: string, newName: string): boolean {
    const clean: string = newName.trim();
    if (clean.length === 0 || clean.length > 60) {
      return false;
    }
    let changed: boolean = false;
    this.update((st: SkillStoreState): SkillStoreState => {
      let idx: number = -1;
      for (let i: number = 0; i < st.wikiEntries.length; i++) {
        if (st.wikiEntries[i].rawTitle === rawTitle) {
          idx = i;
          break;
        }
      }
      if (idx < 0) {
        return st;
      }
      const old: WikiSkillEntry = st.wikiEntries[idx];
      const nextCustom: string | null = clean === old.canonicalName ? null : clean;
      if (nextCustom === old.customName) {
        return st;
      }
      changed = true;
      const list: Array<WikiSkillEntry> = st.wikiEntries.slice();
      list[idx] = new WikiSkillEntry(old.rawTitle, old.canonicalName, nextCustom);
      return new SkillStoreState(st.wikiFetched, list, st.myEntries, st.selectedRefs);
    });
    return changed;
  }

  /** 批量将 Wiki 技保存到「我的」（同名跳过，返回新增数量） */
  saveWikiToMy(rawTitles: Array<string>): number {
    let added: number = 0;
    this.update((st: SkillStoreState): SkillStoreState => {
      const existingNames: Set<string> = new Set<string>();
      for (let i: number = 0; i < st.myEntries.length; i++) {
        existingNames.add(st.myEntries[i].name);
      }
      const list: Array<MySkillEntry> = st.myEntries.slice();
      let seq: number = nextMySeq(list);
      for (let i: number = 0; i < rawTitles.length; i++) {
        const raw: string = rawTitles[i];
        let entry: WikiSkillEntry | null = null;
        for (let j: number = 0; j < st.wikiEntries.length; j++) {
          if (st.wikiEntries[j].rawTitle === raw) {
            entry = st.wikiEntries[j];
            break;
          }
        }
        if (entry === null) {
          continue;
        }
        const name: string = entry.displayName.trim();
        if (name.length === 0 || existingNames.has(name)) {
          continue;
        }
        existingNames.add(name);
        list.push(new MySkillEntry(`my_${seq}`, name));
        seq++;
        added++;
      }
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, list, st.selectedRefs);
    });
    return added;
  }

  /** 创建「我的」技条目；空/过长/重名返回 null */
  createMyEntry(rawName: string): MySkillEntry | null {
    const name: string = rawName.trim();
    if (name.length === 0 || name.length > 40) {
      return null;
    }
    let created: MySkillEntry | null = null;
    this.update((st: SkillStoreState): SkillStoreState => {
      const lower: string = name.toLowerCase();
      for (let i: number = 0; i < st.myEntries.length; i++) {
        if (st.myEntries[i].name.toLowerCase() === lower) {
          return st;
        }
      }
      const entry: MySkillEntry = new MySkillEntry(`my_${nextMySeq(st.myEntries)}`, name);
      created = entry;
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, st.myEntries.concat([entry]),
        st.selectedRefs);
    });
    return created;
  }

  /** 从「我的」删除条目，并同步清理已选项中指向它们的失效引用 */
  deleteMyEntries(ids: Set<string>): void {
    if (ids.size === 0) {
      return;
    }
    this.update((st: SkillStoreState): SkillStoreState => {
      const myEntries: Array<MySkillEntry> =
        st.myEntries.filter((e: MySkillEntry): boolean => !ids.has(e.id));
      const selectedRefs: Array<SelectedSkillRef> =
        st.selectedRefs.filter((r: SelectedSkillRef): boolean =>
          !(r.source === SkillSource.MY && ids.has(r.key)));
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, myEntries, selectedRefs);
    });
  }

  /** 重排「我的」列表 */
  reorderMyEntries(orderedIds: Array<string>): void {
    this.update((st: SkillStoreState): SkillStoreState => {
      const byId: Map<string, MySkillEntry> = new Map<string, MySkillEntry>();
      for (let i: number = 0; i < st.myEntries.length; i++) {
        byId.set(st.myEntries[i].id, st.myEntries[i]);
      }
      const out: Array<MySkillEntry> = [];
      const seen: Set<string> = new Set<string>();
      for (let i: number = 0; i < orderedIds.length; i++) {
        const id: string = orderedIds[i];
        if (seen.has(id)) {
          continue;
        }
        const e: MySkillEntry | undefined = byId.get(id);
        if (e === undefined) {
          continue;
        }
        seen.add(id);
        out.push(e);
      }
      for (let i: number = 0; i < st.myEntries.length; i++) {
        const e: MySkillEntry = st.myEntries[i];
        if (seen.has(e.id)) {
          continue;
        }
        seen.add(e.id);
        out.push(e);
      }
      if (sameMyOrder(out, st.myEntries)) {
        return st;
      }
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, out, st.selectedRefs);
    });
  }

  /** 切换已选：未选则按顺序追加到末尾，已选则移除 */
  toggleSelect(ref: SelectedSkillRef): void {
    this.update((st: SkillStoreState): SkillStoreState => {
      const k: string = skillRefKey(ref);
      let exists: boolean = false;
      for (let i: number = 0; i < st.selectedRefs.length; i++) {
        if (skillRefKey(st.selectedRefs[i]) === k) {
          exists = true;
          break;
        }
      }
      const next: Array<SelectedSkillRef> = exists
        ? st.selectedRefs.filter((r: SelectedSkillRef): boolean => skillRefKey(r) !== k)
        : st.selectedRefs.concat([ref]);
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, st.myEntries, next);
    });
  }

  /** 确认当前是否已选 */
  isSelected(ref: SelectedSkillRef): boolean {
    const k: string = skillRefKey(ref);
    const cur: Array<SelectedSkillRef> = this.current.selectedRefs;
    for (let i: number = 0; i < cur.length; i++) {
      if (skillRefKey(cur[i]) === k) {
        return true;
      }
    }
    return false;
  }

  /** 仅从已选中移除（不改动 Wiki / 我的源列表） */
  removeFromSelected(refs: Array<SelectedSkillRef>): void {
    if (refs.length === 0) {
      return;
    }
    const drop: Set<string> = new Set<string>();
    for (let i: number = 0; i < refs.length; i++) {
      drop.add(skillRefKey(refs[i]));
    }
    this.update((st: SkillStoreState): SkillStoreState => {
      const filtered: Array<SelectedSkillRef> =
        st.selectedRefs.filter((r: SelectedSkillRef): boolean => !drop.has(skillRefKey(r)));
      if (filtered.length === st.selectedRefs.length) {
        return st;
      }
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, st.myEntries, filtered);
    });
  }

  /** 根「已选」全局重排 */
  reorderGlobalSelected(newOrder: Array<SelectedSkillRef>): void {
    this.update((st: SkillStoreState): SkillStoreState => {
      const valid: Set<string> = new Set<string>();
      for (let i: number = 0; i < st.selectedRefs.length; i++) {
        valid.add(skillRefKey(st.selectedRefs[i]));
      }
      const clean: Array<SelectedSkillRef> = [];
      const seen: Set<string> = new Set<string>();
      for (let i: number = 0; i < newOrder.length; i++) {
        const k: string = skillRefKey(newOrder[i]);
        if (!valid.has(k) || seen.has(k)) {
          continue;
        }
        seen.add(k);
        clean.push(newOrder[i]);
      }
      const remaining: Array<SelectedSkillRef> =
        st.selectedRefs.filter((r: SelectedSkillRef): boolean => !seen.has(skillRefKey(r)));
      const merged: Array<SelectedSkillRef> = clean.concat(remaining);
      if (sameRefOrder(merged, st.selectedRefs)) {
        return st;
      }
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, st.myEntries, merged);
    });
  }

  /** 子列表（Wiki 本页已选 / 我的本页已选）保占位重排 */
  reorderSourceSelected(source: SkillSource, newSubsetOrder: Array<SelectedSkillRef>): void {
    this.update((st: SkillStoreState): SkillStoreState => {
      const merged: Array<SelectedSkillRef> =
        reorderSubsetInGlobal(st.selectedRefs, source, newSubsetOrder);
      if (sameRefOrder(merged, st.selectedRefs)) {
        return st;
      }
      return new SkillStoreState(st.wikiFetched, st.wikiEntries, st.myEntries, merged);
    });
  }

  /** 解析一条已选引用的当前显示名（找不到返回 null） */
  resolveDisplayName(state: SkillStoreState, ref: SelectedSkillRef): string | null {
    if (ref.source === SkillSource.WIKI) {
      for (let i: number = 0; i < state.wikiEntries.length; i++) {
        if (state.wikiEntries[i].rawTitle === ref.key) {
          return state.wikiEntries[i].displayName;
        }
      }
      return null;
    }
    for (let i: number = 0; i < state.myEntries.length; i++) {
      if (state.myEntries[i].id === ref.key) {
        return state.myEntries[i].name;
      }
    }
    return null;
  }

  /** 当前已选列表按顺序解析出的显示名列表（有效且非空） */
  selectedDisplayNames(state: SkillStoreState | null = null): Array<string> {
    const st: SkillStoreState = state !== null ? state : this.current;
    const out: Array<string> = [];
    for (let i: number = 0; i < st.selectedRefs.length; i++) {
      const name: string | null = this.resolveDisplayName(st, st.selectedRefs[i]);
      if (name !== null && name.trim().length > 0) {
        out.push(name);
      }
    }
    return out;
  }

  /** 当前录制文件名前缀（UTF-8 160 字节保护） */
  currentFileNamePrefix(): string {
    return WikiSkillNameParser.buildSkillFileNamePrefix(this.selectedDisplayNames(this.current));
  }

  /** 当前已选引用的 1-based 全局序号表（key = skillRefKey(ref)） */
  globalIndices(state: SkillStoreState | null = null): Map<string, number> {
    const st: SkillStoreState = state !== null ? state : this.current;
    const map: Map<string, number> = new Map<string, number>();
    for (let i: number = 0; i < st.selectedRefs.length; i++) {
      map.set(skillRefKey(st.selectedRefs[i]), i + 1);
    }
    return map;
  }

  /** 单条已选引用的 1-based 全局序号（未选返回 0） */
  globalIndexOf(ref: SelectedSkillRef, state: SkillStoreState | null = null): number {
    const idx: number | undefined = this.globalIndices(state).get(skillRefKey(ref));
    return idx !== undefined ? idx : 0;
  }

  /** 搜索过滤 Wiki 列表：未经拉取过时绝不返回任何远端/缓存搜索结果 */
  static filterWiki(state: SkillStoreState, query: string): Array<WikiSkillEntry> {
    if (!state.wikiFetched) {
      return [];
    }
    const out: Array<WikiSkillEntry> = [];
    for (let i: number = 0; i < state.wikiEntries.length; i++) {
      const e: WikiSkillEntry = state.wikiEntries[i];
      if (WikiSkillNameParser.matchesSkillQuery(query, e.displayName, e.rawTitle)) {
        out.push(e);
      }
    }
    return out;
  }

  /** 搜索过滤「我的」列表 */
  static filterMy(state: SkillStoreState, query: string): Array<MySkillEntry> {
    const out: Array<MySkillEntry> = [];
    for (let i: number = 0; i < state.myEntries.length; i++) {
      const e: MySkillEntry = state.myEntries[i];
      if (WikiSkillNameParser.matchesSkillQuery(query, e.name, null)) {
        out.push(e);
      }
    }
    return out;
  }
}

/** 供 SkillStore 解码持久化记录（Wiki 条目） */
export function decodeWikiEntries(raw: string | null): Array<WikiSkillEntry> {
  const out: Array<WikiSkillEntry> = [];
  const rows: Array<Array<string>> = decodeRecords(raw);
  for (let i: number = 0; i < rows.length; i++) {
    const f: Array<string> = rows[i];
    if (f.length < 2) {
      continue;
    }
    const rawTitle: string = f[0];
    const canonical: string = f[1].length > 0 ? f[1] : rawTitle;
    const custom: string | null = f.length >= 3 && f[2].length > 0 ? f[2] : null;
    if (rawTitle.length > 0) {
      out.push(new WikiSkillEntry(rawTitle, canonical, custom));
    }
  }
  return out;
}

/** 供 SkillStore 解码持久化记录（「我的」条目） */
export function decodeMyEntries(raw: string | null): Array<MySkillEntry> {
  const out: Array<MySkillEntry> = [];
  const rows: Array<Array<string>> = decodeRecords(raw);
  for (let i: number = 0; i < rows.length; i++) {
    const f: Array<string> = rows[i];
    if (f.length < 2) {
      continue;
    }
    if (f[0].length > 0 && f[1].length > 0) {
      out.push(new MySkillEntry(f[0], f[1]));
    }
  }
  return out;
}

/** 供 SkillStore 解码持久化记录（已选引用） */
export function decodeSelectedRefs(raw: string | null): Array<SelectedSkillRef> {
  const out: Array<SelectedSkillRef> = [];
  const rows: Array<Array<string>> = decodeRecords(raw);
  for (let i: number = 0; i < rows.length; i++) {
    const f: Array<string> = rows[i];
    if (f.length < 2) {
      continue;
    }
    const source: SkillSource | null = parseSkillSource(f[0]);
    if (source === null) {
      continue;
    }
    if (f[1].length > 0) {
      out.push(new SelectedSkillRef(source, f[1]));
    }
  }
  return out;
}

/** 供 SkillStore 编码 SkillStoreState 到 4 个持久化键 */
export function encodeWikiEntries(entries: Array<WikiSkillEntry>): string {
  const rows: Array<Array<string>> = [];
  for (let i: number = 0; i < entries.length; i++) {
    rows.push([entries[i].rawTitle, entries[i].canonicalName,
      entries[i].customName !== null ? entries[i].customName as string : '']);
  }
  return encodeRecords(rows);
}

export function encodeMyEntries(entries: Array<MySkillEntry>): string {
  const rows: Array<Array<string>> = [];
  for (let i: number = 0; i < entries.length; i++) {
    rows.push([entries[i].id, entries[i].name]);
  }
  return encodeRecords(rows);
}

export function encodeSelectedRefs(refs: Array<SelectedSkillRef>): string {
  const rows: Array<Array<string>> = [];
  for (let i: number = 0; i < refs.length; i++) {
    rows.push([refs[i].source, refs[i].key]);
  }
  return encodeRecords(rows);
}
