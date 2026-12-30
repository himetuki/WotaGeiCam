/**
 * 轻量纯逻辑 MediaWiki 分类解析器（直译上游 Android skill/WikiCategoryJson.kt，零平台依赖）。
 *
 * - 兼容 categorymembers JSON 解析（parseCategoryMembersPage / parseStringArray）；
 * - 支持解析公开分类 HTML 页的 `#mw-pages` 条目与 `pagefrom=` 翻页链接；
 * - 识别 Cloudflare 中英文挑战页与灰机 Wiki 匿名 API 封锁响应；
 * - 白名单校验人机验证主机。
 */

/** MediaWiki categorymembers API 分页解析结果 */
export class CategoryMembersPage {
  titles: Array<string>;
  nextContinue: string | null;

  constructor(titles: Array<string> = [], nextContinue: string | null = null) {
    this.titles = titles;
    this.nextContinue = nextContinue;
  }
}

/** MediaWiki 分类 HTML 页面（#mw-pages）解析结果 */
export class CategoryHtmlPage {
  titles: Array<string>;
  nextPagePath: string | null;

  constructor(titles: Array<string> = [], nextPagePath: string | null = null) {
    this.titles = titles;
    this.nextPagePath = nextPagePath;
  }
}

enum JsonKind {
  NULL = 0,
  BOOL = 1,
  NUMBER = 2,
  STRING = 3,
  ARRAY = 4,
  OBJECT = 5
}

class JsonNode {
  kind: JsonKind;
  boolVal: boolean = false;
  numVal: number = 0;
  strVal: string = '';
  arrVal: Array<JsonNode> = [];
  objVal: Map<string, JsonNode> = new Map<string, JsonNode>();

  constructor(kind: JsonKind) {
    this.kind = kind;
  }

  static ofNull(): JsonNode {
    return new JsonNode(JsonKind.NULL);
  }

  static ofBool(v: boolean): JsonNode {
    const n: JsonNode = new JsonNode(JsonKind.BOOL);
    n.boolVal = v;
    return n;
  }

  static ofNumber(v: number): JsonNode {
    const n: JsonNode = new JsonNode(JsonKind.NUMBER);
    n.numVal = v;
    return n;
  }

  static ofString(v: string): JsonNode {
    const n: JsonNode = new JsonNode(JsonKind.STRING);
    n.strVal = v;
    return n;
  }

  static ofArray(v: Array<JsonNode>): JsonNode {
    const n: JsonNode = new JsonNode(JsonKind.ARRAY);
    n.arrVal = v;
    return n;
  }

  static ofObject(v: Map<string, JsonNode>): JsonNode {
    const n: JsonNode = new JsonNode(JsonKind.OBJECT);
    n.objVal = v;
    return n;
  }
}

/** 极简递归下降 JSON 解析器：仅支持标准 JSON 对象/数组/字符串/数字/布尔/null */
class SimpleJsonParser {
  private src: string;
  private pos: number = 0;

  constructor(src: string) {
    this.src = src;
  }

  parse(): JsonNode {
    this.skipWs();
    const value: JsonNode = this.parseValue();
    this.skipWs();
    if (this.pos !== this.src.length) {
      throw new Error(`JSON 尾部有多余内容 pos=${this.pos}`);
    }
    return value;
  }

  private parseValue(): JsonNode {
    this.skipWs();
    if (this.pos >= this.src.length) {
      throw new Error('JSON 意外结束');
    }
    const c: string = this.src.charAt(this.pos);
    if (c === '{') {
      return this.parseObject();
    }
    if (c === '[') {
      return this.parseArray();
    }
    if (c === '"') {
      return JsonNode.ofString(this.parseString());
    }
    if (c === 't') {
      this.expectLiteral('true');
      return JsonNode.ofBool(true);
    }
    if (c === 'f') {
      this.expectLiteral('false');
      return JsonNode.ofBool(false);
    }
    if (c === 'n') {
      this.expectLiteral('null');
      return JsonNode.ofNull();
    }
    if (c === '-' || (c >= '0' && c <= '9')) {
      return JsonNode.ofNumber(this.parseNumber());
    }
    throw new Error(`未知 JSON 字符 '${c}' at ${this.pos}`);
  }

  private parseObject(): JsonNode {
    this.expect('{');
    const map: Map<string, JsonNode> = new Map<string, JsonNode>();
    this.skipWs();
    if (this.peek() === '}') {
      this.pos++;
      return JsonNode.ofObject(map);
    }
    while (true) {
      this.skipWs();
      const key: string = this.parseString();
      this.skipWs();
      this.expect(':');
      const value: JsonNode = this.parseValue();
      map.set(key, value);
      this.skipWs();
      const sep: string = this.peek();
      if (sep === ',') {
        this.pos++;
        continue;
      }
      if (sep === '}') {
        this.pos++;
        return JsonNode.ofObject(map);
      }
      throw new Error(`对象分隔符非法 at ${this.pos}`);
    }
  }

  private parseArray(): JsonNode {
    this.expect('[');
    const list: Array<JsonNode> = [];
    this.skipWs();
    if (this.peek() === ']') {
      this.pos++;
      return JsonNode.ofArray(list);
    }
    while (true) {
      list.push(this.parseValue());
      this.skipWs();
      const sep: string = this.peek();
      if (sep === ',') {
        this.pos++;
        continue;
      }
      if (sep === ']') {
        this.pos++;
        return JsonNode.ofArray(list);
      }
      throw new Error(`数组分隔符非法 at ${this.pos}`);
    }
  }

  private parseString(): string {
    this.expect('"');
    let sb: string = '';
    while (this.pos < this.src.length) {
      const c: string = this.src.charAt(this.pos);
      this.pos++;
      if (c === '"') {
        return sb;
      }
      if (c === '\\') {
        if (this.pos >= this.src.length) {
          throw new Error('字符串转义未结束');
        }
        const esc: string = this.src.charAt(this.pos);
        this.pos++;
        if (esc === '"') {
          sb += '"';
        } else if (esc === '\\') {
          sb += '\\';
        } else if (esc === '/') {
          sb += '/';
        } else if (esc === 'b') {
          sb += '\b';
        } else if (esc === 'f') {
          sb += '\u000C';
        } else if (esc === 'n') {
          sb += '\n';
        } else if (esc === 'r') {
          sb += '\r';
        } else if (esc === 't') {
          sb += '\t';
        } else if (esc === 'u') {
          if (this.pos + 4 > this.src.length) {
            throw new Error('\\u 转义不完整');
          }
          const hex: string = this.src.substring(this.pos, this.pos + 4);
          this.pos += 4;
          if (!/^[0-9a-fA-F]{4}$/.test(hex)) {
            throw new Error(`非法 \\u 转义 ${hex}`);
          }
          const code: number = parseInt(hex, 16);
          sb += String.fromCharCode(code);
        } else {
          throw new Error(`未知转义 \\${esc}`);
        }
      } else {
        sb += c;
      }
    }
    throw new Error('字符串未闭合');
  }

  private parseNumber(): number {
    const start: number = this.pos;
    if (this.src.charAt(this.pos) === '-') {
      this.pos++;
    }
    while (this.pos < this.src.length && this.isDigit(this.src.charAt(this.pos))) {
      this.pos++;
    }
    if (this.pos < this.src.length && this.src.charAt(this.pos) === '.') {
      this.pos++;
      while (this.pos < this.src.length && this.isDigit(this.src.charAt(this.pos))) {
        this.pos++;
      }
    }
    if (this.pos < this.src.length &&
      (this.src.charAt(this.pos) === 'e' || this.src.charAt(this.pos) === 'E')) {
      this.pos++;
      if (this.pos < this.src.length &&
        (this.src.charAt(this.pos) === '+' || this.src.charAt(this.pos) === '-')) {
        this.pos++;
      }
      while (this.pos < this.src.length && this.isDigit(this.src.charAt(this.pos))) {
        this.pos++;
      }
    }
    const token: string = this.src.substring(start, this.pos);
    const value: number = Number(token);
    if (token.length === 0 || !Number.isFinite(value)) {
      throw new Error(`非法数字 ${token}`);
    }
    return value;
  }

  private isDigit(c: string): boolean {
    return c >= '0' && c <= '9';
  }

  private expectLiteral(lit: string): void {
    if (this.src.substring(this.pos, this.pos + lit.length) !== lit) {
      throw new Error(`期望 ${lit} at ${this.pos}`);
    }
    this.pos += lit.length;
  }

  private expect(ch: string): void {
    if (this.pos >= this.src.length || this.src.charAt(this.pos) !== ch) {
      throw new Error(`期望 '${ch}' at ${this.pos}`);
    }
    this.pos++;
  }

  private peek(): string {
    return this.pos < this.src.length ? this.src.charAt(this.pos) : '';
  }

  private skipWs(): void {
    while (this.pos < this.src.length && /^\s$/.test(this.src.charAt(this.pos))) {
      this.pos++;
    }
  }
}

/** Wiki 分类 JSON/HTML 解析与识别纯函数 */
export class WikiCategoryJson {
  private static readonly CF_MARKERS: Array<string> = [
    'just a moment',
    '_cf_chl_opt',
    'cf-chl-',
    'challenge-platform',
    'cf-browser-verification',
    'enable javascript and cookies to continue',
    '请稍候',
    '启用 javascript 和 cookie',
    '进行安全验证',
    'challenges.cloudflare-cn.com',
    'challenges.cloudflare.com',
    'cf-mitigated'
  ];
  private static readonly SITE_ORIGIN: string = 'https://wotagei.huijiwiki.com';
  private static readonly SECTION_END_MARKERS: Array<string> = [
    'id="catlinks"',
    'id=\'catlinks\'',
    'id="printfooter"',
    'id=\'printfooter\'',
    'class="printfooter"',
    'class=\'printfooter\'',
    '<footer',
    '</main>'
  ];
  private static readonly NAMESPACE_PREFIX_REGEX: RegExp =
    /^(?:分类|分类讨论|Category|Category talk|Special|Help|Help talk|File|Image|File talk|Template|Template talk|Talk|User|User talk|Project|Project talk|WikiProject|MediaWiki|MediaWiki talk|Module|Module talk|Portal|Portal talk)\s*[:：]/i;

  /** 响应是否为 Cloudflare 人机验证页 */
  static isCloudflareChallenge(body: string): boolean {
    const lower: string = body.toLowerCase();
    for (let i: number = 0; i < WikiCategoryJson.CF_MARKERS.length; i++) {
      if (lower.indexOf(WikiCategoryJson.CF_MARKERS[i]) >= 0) {
        return true;
      }
    }
    return false;
  }

  /** 灰机 Wiki 匿名 API 封锁响应（huiji-gate-denied） */
  static isHuijiGateDenied(body: string): boolean {
    const lower: string = body.toLowerCase();
    return lower.indexOf('huiji-gate-denied') >= 0 || body.indexOf('本接口不对匿名程序化访问开放') >= 0;
  }

  /** 人机验证面板允许访问的主机（灰机 Wiki 及其 Cloudflare 验证域） */
  static isAllowedVerifyHost(host: string | null): boolean {
    if (host === null) {
      return false;
    }
    const h: string = host.trim().toLowerCase();
    if (h.length === 0 || h.startsWith('.')) {
      return false;
    }
    return h === 'huijiwiki.com' || h.endsWith('.huijiwiki.com') ||
      h === 'cloudflare.com' || h.endsWith('.cloudflare.com') ||
      h === 'cloudflare-cn.com' || h.endsWith('.cloudflare-cn.com');
  }

  /**
   * 解析公开分类 HTML 页面的 #mw-pages 区块：
   * - 只读取本分类的成员页条目（不读取 #mw-subcategories）；
   * - 提取下一页 pagefrom= 路径（去掉 #anchor，仅接受同站相对路径或白名单绝对 URL）；
   * - 无 #mw-pages 时返回空列表与 null。
   */
  static parseCategoryHtmlPage(html: string): CategoryHtmlPage {
    const openRe: RegExp =
      /<(?:div|section)\b[^>]*(?:\bid\s*=\s*["']mw-pages["']|\bclass\s*=\s*["'](?:[^"']*\s)?mw-pages(?=[\s"']))[^>]*>/i;
    openRe.lastIndex = 0;
    const openMatch: RegExpExecArray | null = openRe.exec(html);
    if (openMatch === null) {
      return new CategoryHtmlPage([], null);
    }
    const regionStart: number = openMatch.index + openMatch[0].length;
    let regionEnd: number = html.length;
    const lowerHtml: string = html.toLowerCase();
    for (let i: number = 0; i < WikiCategoryJson.SECTION_END_MARKERS.length; i++) {
      const idx: number = lowerHtml.indexOf(WikiCategoryJson.SECTION_END_MARKERS[i].toLowerCase(), regionStart);
      if (idx >= regionStart && idx < regionEnd) {
        regionEnd = idx;
      }
    }
    const region: string = html.substring(regionStart, regionEnd);

    const titles: Array<string> = [];
    const seen: Set<string> = new Set<string>();
    const liRe: RegExp = /<li\b[^>]*>([\s\S]*?)<\/li>/gi;
    let liMatch: RegExpExecArray | null = liRe.exec(region);
    while (liMatch !== null) {
      const liInner: string = liMatch[1];
      const anchor: RegExpExecArray | null =
        firstRegex(/<a\b([^>]*)>([\s\S]*?)<\/a>/i, liInner);
      if (anchor !== null) {
        const attrs: string = anchor[1];
        const innerHtml: string = anchor[2];
        const hrefMatch: RegExpExecArray | null =
          firstRegex(/\bhref\s*=\s*(?:"([^"]*)"|'([^']*)')/i, attrs);
        const href: string = hrefMatch !== null ? WikiCategoryJson.htmlUnescape(attrValue(hrefMatch)).trim() : '';
        if (!href.startsWith('#') && href.toLowerCase().indexOf('pagefrom=') < 0) {
          const titleMatch: RegExpExecArray | null =
            firstRegex(/\btitle\s*=\s*(?:"([^"]*)"|'([^']*)')/i, attrs);
          let raw: string = '';
          if (titleMatch !== null) {
            const titleVal: string = WikiCategoryJson.htmlUnescape(attrValue(titleMatch)).trim();
            if (titleVal.length > 0) {
              raw = titleVal;
            }
          }
          if (raw.length === 0) {
            raw = WikiCategoryJson.htmlUnescape(innerHtml.replace(/<[^>]+>/g, ' '));
          }
          const decoded: string = raw.replace(/\s+/g, ' ').trim();
          if (decoded.length > 0 && !WikiCategoryJson.NAMESPACE_PREFIX_REGEX.test(decoded)) {
            if (!seen.has(decoded)) {
              seen.add(decoded);
              titles.push(decoded);
            }
          }
        }
      }
      liMatch = liRe.exec(region);
    }

    let nextPagePath: string | null = null;
    const aRe: RegExp = /<a\b([^>]*)>([\s\S]*?)<\/a>/gi;
    let aMatch: RegExpExecArray | null = aRe.exec(region);
    while (aMatch !== null) {
      const attrs: string = aMatch[1];
      const hrefMatch: RegExpExecArray | null =
        firstRegex(/\bhref\s*=\s*(?:"([^"]*)"|'([^']*)')/i, attrs);
      const href: string = hrefMatch !== null ? WikiCategoryJson.htmlUnescape(attrValue(hrefMatch)).trim() : '';
      if (href.toLowerCase().indexOf('pagefrom=') >= 0) {
        const cleaned: string = href.split('#')[0].trim();
        if (cleaned.startsWith('/') && !cleaned.startsWith('//')) {
          nextPagePath = cleaned;
          break;
        }
        if (cleaned.toLowerCase().startsWith(WikiCategoryJson.SITE_ORIGIN + '/')) {
          nextPagePath = cleaned;
          break;
        }
      }
      aMatch = aRe.exec(region);
    }

    return new CategoryHtmlPage(titles, nextPagePath);
  }

  /** 解析 action=query&list=categorymembers 的一页结果（非法 JSON 抛错） */
  static parseCategoryMembersPage(json: string): CategoryMembersPage {
    const root: JsonNode = new SimpleJsonParser(json).parse();
    if (root.kind !== JsonKind.OBJECT) {
      throw new Error('JSON 根节点不是对象');
    }
    const titles: Array<string> = [];
    const query: JsonNode | undefined = root.objVal.get('query');
    if (query !== undefined && query.kind === JsonKind.OBJECT) {
      const members: JsonNode | undefined = query.objVal.get('categorymembers');
      if (members !== undefined && members.kind === JsonKind.ARRAY) {
        for (let i: number = 0; i < members.arrVal.length; i++) {
          const item: JsonNode = members.arrVal[i];
          if (item.kind !== JsonKind.OBJECT) {
            continue;
          }
          const titleNode: JsonNode | undefined = item.objVal.get('title');
          if (titleNode === undefined || titleNode.kind !== JsonKind.STRING) {
            continue;
          }
          const nsNode: JsonNode | undefined = item.objVal.get('ns');
          let ns: number | null = null;
          if (nsNode !== undefined && nsNode.kind === JsonKind.NUMBER) {
            ns = nsNode.numVal;
          }
          if (ns === null || ns === 0) {
            const t: string = titleNode.strVal.trim();
            if (t.length > 0) {
              titles.push(t);
            }
          }
        }
      }
    }
    let next: string | null = null;
    const cont: JsonNode | undefined = root.objVal.get('continue');
    if (cont !== undefined && cont.kind === JsonKind.OBJECT) {
      const cm: JsonNode | undefined = cont.objVal.get('cmcontinue');
      if (cm !== undefined && cm.kind === JsonKind.STRING && cm.strVal.length > 0) {
        next = cm.strVal;
      }
    }
    return new CategoryMembersPage(titles, next);
  }

  /** 解析 JSON 字符串数组（供 WebView JS 桥回传标题列表）；非数组返回空 */
  static parseStringArray(json: string): Array<string> {
    const root: JsonNode = new SimpleJsonParser(json).parse();
    const out: Array<string> = [];
    if (root.kind !== JsonKind.ARRAY) {
      return out;
    }
    for (let i: number = 0; i < root.arrVal.length; i++) {
      const item: JsonNode = root.arrVal[i];
      if (item.kind === JsonKind.STRING) {
        const t: string = item.strVal.trim();
        if (t.length > 0) {
          out.push(t);
        }
      }
    }
    return out;
  }

  private static htmlUnescape(text: string): string {
    if (text.indexOf('&') < 0) {
      return text;
    }
    return text.replace(/&(#x[0-9a-fA-F]+|#\d+|[a-zA-Z]+);/g, (full: string, token: string): string => {
      if (token.length >= 2 && token.charAt(0) === '#' &&
        (token.charAt(1) === 'x' || token.charAt(1) === 'X')) {
        const hexPart: string = token.substring(2);
        if (/^[0-9a-fA-F]+$/.test(hexPart)) {
          const cp: number = parseInt(hexPart, 16);
          const s: string | null = WikiCategoryJson.codePointToStr(cp);
          if (s !== null) {
            return s;
          }
        }
        return full;
      }
      if (token.charAt(0) === '#') {
        const decPart: string = token.substring(1);
        if (/^\d+$/.test(decPart)) {
          const cp: number = parseInt(decPart, 10);
          const s: string | null = WikiCategoryJson.codePointToStr(cp);
          if (s !== null) {
            return s;
          }
        }
        return full;
      }
      const lower: string = token.toLowerCase();
      if (lower === 'amp') {
        return '&';
      }
      if (lower === 'lt') {
        return '<';
      }
      if (lower === 'gt') {
        return '>';
      }
      if (lower === 'quot') {
        return '"';
      }
      if (lower === 'apos') {
        return '\'';
      }
      if (lower === 'nbsp') {
        return ' ';
      }
      if (lower === 'middot') {
        return '·';
      }
      if (lower === 'hellip') {
        return '…';
      }
      if (lower === 'mdash') {
        return '—';
      }
      if (lower === 'ndash') {
        return '–';
      }
      if (lower === 'laquo') {
        return '«';
      }
      if (lower === 'raquo') {
        return '»';
      }
      if (lower === 'ldquo') {
        return '“';
      }
      if (lower === 'rdquo') {
        return '”';
      }
      if (lower === 'lsquo') {
        return '‘';
      }
      if (lower === 'rsquo') {
        return '’';
      }
      if (lower === 'times') {
        return '×';
      }
      return full;
    });
  }

  private static codePointToStr(cp: number): string | null {
    if (cp < 0 || cp > 0x10FFFF || (cp >= 0xD800 && cp <= 0xDFFF)) {
      return null;
    }
    if (cp <= 0xFFFF) {
      return String.fromCharCode(cp);
    }
    const v: number = cp - 0x10000;
    return String.fromCharCode(0xD800 + (v >> 10), 0xDC00 + (v & 0x3FF));
  }
}

function firstRegex(re: RegExp, text: string): RegExpExecArray | null {
  re.lastIndex = 0;
  return re.exec(text);
}

function attrValue(m: RegExpExecArray): string {
  if (m[1] !== undefined) {
    return m[1];
  }
  if (m[2] !== undefined) {
    return m[2];
  }
  return '';
}
