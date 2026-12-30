/**
 * 选择技平台适配层（OHOS）：
 * - PrefsSkillStorage：@kit.ArkData preferences 同步读写，独立 store 名 `wota_skills_v1`
 *   （键 wiki_fetched / wiki_entries / my_entries / selected_refs，对齐上游 Android SharedPreferences）；
 * - SkillStore：全局单例仓库入口；
 * - WikiFetchOutcome / WikiCategoryFetcher：仅手动触发拉取 `wotagei.huijiwiki.com` 公开分类 HTML 页
 *   并沿 `pagefrom=` 翻页（最多 25 页）；遇到 Cloudflare 挑战 / 灰机封锁 / 403/429/503/102 一律如实返回
 *   NEEDS_VERIFY，绝不绕过人机验证。
 */
import { common } from '@kit.AbilityKit';
import { preferences } from '@kit.ArkData';
import { http } from '@kit.NetworkKit';
import {
  SkillRepository, SkillStorage, decodeMyEntries, decodeSelectedRefs, decodeWikiEntries,
  encodeMyEntries, encodeSelectedRefs, encodeWikiEntries
} from './SkillRepository';
import { SkillStoreState } from './SkillModels';
import { CategoryHtmlPage, WikiCategoryJson } from './WikiCategoryJson';
import { Diag } from '../diag/Diag';

const TAG: string = 'WotaSkillStore';
const PREFS_NAME: string = 'wota_skills_v1';
const KEY_FETCHED: string = 'wiki_fetched';
const KEY_WIKI: string = 'wiki_entries';
const KEY_MY: string = 'my_entries';
const KEY_SELECTED: string = 'selected_refs';

/** SharedPreferences 等价持久化实现（独立文件 wota_skills_v1，不改其他 store） */
export class PrefsSkillStorage implements SkillStorage {
  private store: preferences.Preferences;

  constructor(ctx: common.Context) {
    this.store = preferences.getPreferencesSync(ctx, { name: PREFS_NAME } as preferences.Options);
  }

  load(): SkillStoreState {
    try {
      const fetchedRaw: preferences.ValueType = this.store.getSync(KEY_FETCHED, false);
      const fetched: boolean = typeof fetchedRaw === 'boolean' ? fetchedRaw as boolean : false;
      const wikiRaw: preferences.ValueType = this.store.getSync(KEY_WIKI, '');
      const myRaw: preferences.ValueType = this.store.getSync(KEY_MY, '');
      const selRaw: preferences.ValueType = this.store.getSync(KEY_SELECTED, '');
      return new SkillStoreState(
        fetched,
        decodeWikiEntries(typeof wikiRaw === 'string' ? wikiRaw as string : ''),
        decodeMyEntries(typeof myRaw === 'string' ? myRaw as string : ''),
        decodeSelectedRefs(typeof selRaw === 'string' ? selRaw as string : '')
      );
    } catch (e) {
      Diag.w(TAG, `read skill store failed, use empty: ${e}`);
      return new SkillStoreState();
    }
  }

  save(state: SkillStoreState): void {
    try {
      this.store.putSync(KEY_FETCHED, state.wikiFetched);
      this.store.putSync(KEY_WIKI, encodeWikiEntries(state.wikiEntries));
      this.store.putSync(KEY_MY, encodeMyEntries(state.myEntries));
      this.store.putSync(KEY_SELECTED, encodeSelectedRefs(state.selectedRefs));
      this.store.flushSync();
    } catch (e) {
      Diag.w(TAG, `write skill store failed: ${e}`);
    }
  }
}

/** 选择技仓库全局单例 */
export class SkillStore {
  private static instance: SkillRepository | undefined = undefined;

  static get(ctx: common.Context): SkillRepository {
    if (SkillStore.instance === undefined) {
      SkillStore.instance = new SkillRepository(new PrefsSkillStorage(ctx));
    }
    return SkillStore.instance;
  }
}

/** 拉取 Wiki 技分类的结果类别 */
export enum WikiFetchKind {
  SUCCESS = 'SUCCESS',
  NEEDS_VERIFY = 'NEEDS_VERIFY',
  FAILED = 'FAILED'
}

export class WikiFetchOutcome {
  kind: WikiFetchKind;
  rawTitles: Array<string>;
  pageUrl: string;
  message: string;

  constructor(kind: WikiFetchKind, rawTitles: Array<string> = [], pageUrl: string = '', message: string = '') {
    this.kind = kind;
    this.rawTitles = rawTitles;
    this.pageUrl = pageUrl;
    this.message = message;
  }

  static success(rawTitles: Array<string>): WikiFetchOutcome {
    return new WikiFetchOutcome(WikiFetchKind.SUCCESS, rawTitles, '', '');
  }

  static needsBrowserVerify(pageUrl: string): WikiFetchOutcome {
    return new WikiFetchOutcome(WikiFetchKind.NEEDS_VERIFY, [], pageUrl, '');
  }

  static failed(message: string): WikiFetchOutcome {
    return new WikiFetchOutcome(WikiFetchKind.FAILED, [], '', message);
  }
}

/**
 * Wiki 技分类拉取器：
 * - 仅允许用户手动点击并二次确认后触发，不挂任何生命周期观察者/自动拉取；
 * - 仅访问 `wotagei.huijiwiki.com`；
 * - 不绕过人机验证（遇到 Cloudflare 挑战返回 NEEDS_VERIFY）。
 */
export class WikiCategoryFetcher {
  static readonly CATEGORY_TITLE: string = '分类:技';
  static readonly CATEGORY_PAGE_URL: string =
    'https://wotagei.huijiwiki.com/wiki/%E5%88%86%E7%B1%BB:%E6%8A%80';
  static readonly CATEGORY_INDEX_URL: string =
    'https://wotagei.huijiwiki.com/index.php?title=%E5%88%86%E7%B1%BB:%E6%8A%80';
  static readonly SITE_ORIGIN: string = 'https://wotagei.huijiwiki.com';
  static readonly MAX_PAGES: number = 25;
  static readonly MAX_READ_CHARS: number = 2 * 1024 * 1024;
  static readonly USER_AGENT: string = 'WotaGeiCam/OHOS (SkillCategoryFetcher)';

  static resolveNextUrl(nextPagePath: string): string | null {
    const clean: string = nextPagePath.trim();
    if (clean.length === 0) {
      return null;
    }
    if (clean.startsWith('/') && !clean.startsWith('//')) {
      return WikiCategoryFetcher.SITE_ORIGIN + clean;
    }
    if (clean.toLowerCase().startsWith(WikiCategoryFetcher.SITE_ORIGIN + '/')) {
      return clean;
    }
    return null;
  }

  /** 异步拉取全部技分类标题（抓分类 HTML 页并沿 pagefrom= 翻页，最多 MAX_PAGES 页） */
  static async fetchAll(
    connectTimeoutMs: number = 8000,
    readTimeoutMs: number = 12000
  ): Promise<WikiFetchOutcome> {
    const allTitles: Array<string> = [];
    const seenTitles: Set<string> = new Set<string>();
    const visitedUrls: Set<string> = new Set<string>();
    let nextUrl: string | null = WikiCategoryFetcher.CATEGORY_INDEX_URL;
    let pageIndex: number = 0;
    let triedFallbackOnFirst: boolean = false;

    try {
      while (nextUrl !== null && pageIndex < WikiCategoryFetcher.MAX_PAGES) {
        const cleanUrl: string = nextUrl;
        if (visitedUrls.has(cleanUrl)) {
          break;
        }
        visitedUrls.add(cleanUrl);
        const req: http.HttpRequest = http.createHttp();
        let outcomeKind: number = 0; // 0=HTML, 1=NeedsVerify, 2=Fail
        let body: string = '';
        let failMessage: string = '';
        try {
          const res: http.HttpResponse = await req.request(cleanUrl, {
            method: http.RequestMethod.GET,
            connectTimeout: connectTimeoutMs,
            readTimeout: readTimeoutMs,
            maxLimit: WikiCategoryFetcher.MAX_READ_CHARS,
            expectDataType: http.HttpDataType.STRING,
            header: {
              'User-Agent': WikiCategoryFetcher.USER_AGENT,
              'Accept': 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
              'Accept-Language': 'zh-CN,zh;q=0.9,ja;q=0.8'
            }
          });
          const code: number = res.responseCode;
          let cfMitigated: string = '';
          if (res.header !== undefined && res.header !== null) {
            const headerObj: Record<string, string> = res.header as Record<string, string>;
            const a: string | undefined = headerObj['cf-mitigated'];
            const b: string | undefined = headerObj['Cf-Mitigated'];
            cfMitigated = a !== undefined ? a : (b !== undefined ? b : '');
          }
          if (cfMitigated.toLowerCase().indexOf('challenge') >= 0) {
            outcomeKind = 1;
          } else if (code === 403 || code === 429 || code === 503 || code === 102) {
            outcomeKind = 1;
          } else if (code !== 200) {
            outcomeKind = 2;
            failMessage = `HTTP ${code}`;
          } else {
            body = typeof res.result === 'string' ? res.result as string : '';
            if (body.trim().length === 0) {
              outcomeKind = 2;
              failMessage = '空响应';
            } else if (WikiCategoryJson.isCloudflareChallenge(body) ||
              WikiCategoryJson.isHuijiGateDenied(body)) {
              outcomeKind = 1;
            } else {
              outcomeKind = 0;
            }
          }
        } finally {
          req.destroy();
        }

        if (outcomeKind === 1) {
          return WikiFetchOutcome.needsBrowserVerify(WikiCategoryFetcher.CATEGORY_PAGE_URL);
        }
        if (outcomeKind === 2) {
          if (pageIndex === 0 && !triedFallbackOnFirst &&
            cleanUrl === WikiCategoryFetcher.CATEGORY_INDEX_URL) {
            triedFallbackOnFirst = true;
            nextUrl = WikiCategoryFetcher.CATEGORY_PAGE_URL;
            continue;
          }
          return WikiFetchOutcome.failed(failMessage);
        }
        const parsed: CategoryHtmlPage = WikiCategoryJson.parseCategoryHtmlPage(body);
        const firstPageEmpty: boolean =
          pageIndex === 0 && parsed.titles.length === 0 && parsed.nextPagePath === null;
        if (pageIndex === 0 && parsed.titles.length === 0 && !triedFallbackOnFirst) {
          triedFallbackOnFirst = true;
          if (cleanUrl === WikiCategoryFetcher.CATEGORY_INDEX_URL) {
            nextUrl = WikiCategoryFetcher.CATEGORY_PAGE_URL;
            continue;
          }
        }
        if (firstPageEmpty) {
          return WikiFetchOutcome.needsBrowserVerify(WikiCategoryFetcher.CATEGORY_PAGE_URL);
        }
        for (let i: number = 0; i < parsed.titles.length; i++) {
          const t: string = parsed.titles[i];
          if (!seenTitles.has(t)) {
            seenTitles.add(t);
            allTitles.push(t);
          }
        }
        pageIndex++;
        nextUrl = parsed.nextPagePath !== null ? WikiCategoryFetcher.resolveNextUrl(parsed.nextPagePath) : null;
      }
      if (allTitles.length === 0) {
        return WikiFetchOutcome.needsBrowserVerify(WikiCategoryFetcher.CATEGORY_PAGE_URL);
      }
      return WikiFetchOutcome.success(allTitles);
    } catch (e) {
      const msg: string = e instanceof Error ? e.message : String(e);
      return WikiFetchOutcome.failed(msg.length > 0 ? msg : 'network-error');
    }
  }
}
