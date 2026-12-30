/**
 * 选择技全链路纯逻辑测试（对齐上游 skill 包行为）+ 接线守卫。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import {
  MySkillEntry, SelectedSkillRef, SkillSource, SkillStoreState, WikiSkillEntry,
  WikiSkillNameParser, reorderSubsetInGlobal, skillRefKey
} from '../../entry/src/main/ets/skill/SkillModels';
import { WikiCategoryJson } from '../../entry/src/main/ets/skill/WikiCategoryJson';
import {
  InMemorySkillStorage, SkillRepository, decodeRecords, encodeRecords
} from '../../entry/src/main/ets/skill/SkillRepository';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/skill/SkillModels.ets'))) {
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

test('WikiSkillNameParser 译名与消歧后缀解析', () => {
  assertEq('雷蛇', WikiSkillNameParser.parseCanonicalName('サンダースネイク〈雷蛇〉'));
  assertEq('雷蛇改', WikiSkillNameParser.parseCanonicalName('サンダースネイク〈雷蛇〉改'));
  assertEq('甲/乙', WikiSkillNameParser.parseCanonicalName('A〈甲〉/B〈乙〉'));
  assertEq('甲&乙', WikiSkillNameParser.parseCanonicalName('A〈甲〉&B〈乙〉'));
  assertEq('甲/乙', WikiSkillNameParser.parseCanonicalName('A〈甲〉B〈乙〉'));
  assertEq('千手観音', WikiSkillNameParser.parseCanonicalName('千手観音(技)'));
  assertEq('雷蛇', WikiSkillNameParser.parseCanonicalName('サンダースネイク〈雷蛇〉（wota艺）'));
  assertEq('雷蛇', WikiSkillNameParser.parseCanonicalName('サンダースネイク〈雷蛇〉(WOTAGEI)'));
  assertEq('千手観音', WikiSkillNameParser.parseCanonicalName('千手観音（ヲタ芸）'));
  assertEq('OAD', WikiSkillNameParser.parseCanonicalName('OAD'));
  assertEq('', WikiSkillNameParser.parseCanonicalName('   '));
  assertEq('ロマンス', WikiSkillNameParser.parseCanonicalName('  ロマンス  '));
});

test('WikiSkillNameParser 归一化与模糊搜索', () => {
  assertEq('abc', WikiSkillNameParser.normalizeForSearch('  Ａb　Ｃ '));
  assertEq('雷蛇', WikiSkillNameParser.normalizeForSearch(' 雷 蛇 '));
  assertTrue(WikiSkillNameParser.matchesSkillQuery('', '任意'), '空查询恒真');
  assertTrue(WikiSkillNameParser.matchesSkillQuery('雷蛇', '雷蛇改'));
  assertTrue(WikiSkillNameParser.matchesSkillQuery('wta', 'Wota Gei'), '有序子序列模糊匹配');
  assertTrue(WikiSkillNameParser.matchesSkillQuery('xyz', '雷蛇', 'XYZ〈雷蛇〉'), 'rawTitle 参与匹配');
  assertFalse(WikiSkillNameParser.matchesSkillQuery('qqq', '雷蛇', '雷蛇'));
});

test('WikiSkillNameParser 文件名清洗与 UTF-8 前缀截断', () => {
  assertEq('a·b·c·d·e·f·g·h·i·j.mp4', WikiSkillNameParser.sanitizeFileNameSegment('a/b\\c:d*e?f"g<h>i|j.mp4.'));
  assertEq(3, WikiSkillNameParser.utf8ByteCount('abc'));
  assertEq(6, WikiSkillNameParser.utf8ByteCount('雷蛇'));
  assertEq(4, WikiSkillNameParser.utf8ByteCount('😀'));
  assertEq(2, WikiSkillNameParser.utf8ByteCount('é'));

  assertEq('雷蛇→千手観音_', WikiSkillNameParser.buildSkillFileNamePrefix(['雷蛇', '千手観音']));
  assertEq('···_', WikiSkillNameParser.buildSkillFileNamePrefix(['', '///']), '非法字符替换为·而非删除');
  assertEq('', WikiSkillNameParser.buildSkillFileNamePrefix(['', '   ', '...']), '全空/纯尾点清洗为空');

  // 大量名称触发 `…等N技_` 截断，总字节 <= 160 且保留首项
  const many: Array<string> = [];
  for (let i = 0; i < 60; i++) {
    many.push(`技${i}号`);
  }
  const pref: string = WikiSkillNameParser.buildSkillFileNamePrefix(many, 160);
  assertTrue(WikiSkillNameParser.utf8ByteCount(pref) <= 160, '前缀字节 <= 160');
  assertTrue(pref.indexOf('…等60技_') >= 0, '超长以 …等N技_ 收尾');
  assertTrue(pref.startsWith('技0号'), '保留首项');

  // 单个超长名称按码点截断，以 `…_` 收尾
  let longName: string = '';
  for (let i = 0; i < 80; i++) {
    longName += '雷';
  }
  const single: string = WikiSkillNameParser.buildSkillFileNamePrefix([longName], 40);
  assertTrue(WikiSkillNameParser.utf8ByteCount(single) <= 40, '单名截断后字节 <= 40');
  assertTrue(single.endsWith('…_'), '单名超长以 …_ 收尾');
  assertTrue(single.indexOf('雷') === 0, '保留开头码点');
});

test('WikiCategoryJson HTML 解析与翻页链接', () => {
  const html: string =
    '<div id="mw-pages"><div class="mw-category-group"><h3>A</h3><ul>' +
    '<li><a href="/wiki/A" title="サンダースネイク〈雷蛇〉">サンダースネイク〈雷蛇〉</a></li>' +
    '<li><a href="/wiki/B">千手観音 &amp; 改</a></li>' +
    '<li><a href="/wiki/Category:Test" title="分类:其他">分类:其他</a></li>' +
    '<li><a href="/index.php?title=分类:技&pagefrom=Z#end" title="下一页">下一页</a></li>' +
    '</ul></div></div><div id="catlinks"><li><a href="/wiki/D" title="不读取">不读取</a></li></div>';
  const page = WikiCategoryJson.parseCategoryHtmlPage(html);
  assertEq(2, page.titles.length);
  assertEq('サンダースネイク〈雷蛇〉', page.titles[0]);
  assertEq('千手観音 & 改', page.titles[1]);
  assertEq('/index.php?title=分类:技&pagefrom=Z', page.nextPagePath, 'pagefrom 去掉 #anchor');

  const absent = WikiCategoryJson.parseCategoryHtmlPage('<html><body>none</body></html>');
  assertEq(0, absent.titles.length);
  assertNull(absent.nextPagePath);

  const external = WikiCategoryJson.parseCategoryHtmlPage(
    '<div id="mw-pages"><ul><li><a href="/wiki/X">X</a></li>' +
    '<li><a href="https://evil.com/?pagefrom=1">外部</a></li></ul></div>');
  assertNull(external.nextPagePath, '外部 pagefrom 链接必须拒绝');
  assertEq(1, external.titles.length);
});

test('WikiCategoryJson CF/灰机封锁与主机白名单', () => {
  assertTrue(WikiCategoryJson.isCloudflareChallenge('<title>Just a moment...</title>'));
  assertTrue(WikiCategoryJson.isCloudflareChallenge('<div id="cf-chl-opt"></div>'));
  assertTrue(WikiCategoryJson.isCloudflareChallenge('正在进行安全验证，请稍候'));
  assertFalse(WikiCategoryJson.isCloudflareChallenge('<html>ok</html>'));
  assertTrue(WikiCategoryJson.isHuijiGateDenied('{"error":"huiji-gate-denied"}'));
  assertTrue(WikiCategoryJson.isHuijiGateDenied('本接口不对匿名程序化访问开放'));
  assertFalse(WikiCategoryJson.isHuijiGateDenied('normal'));

  assertTrue(WikiCategoryJson.isAllowedVerifyHost('huijiwiki.com'));
  assertTrue(WikiCategoryJson.isAllowedVerifyHost('wotagei.huijiwiki.com'));
  assertTrue(WikiCategoryJson.isAllowedVerifyHost('challenges.cloudflare.com'));
  assertTrue(WikiCategoryJson.isAllowedVerifyHost('cloudflare-cn.com'));
  assertFalse(WikiCategoryJson.isAllowedVerifyHost('.huijiwiki.com'));
  assertFalse(WikiCategoryJson.isAllowedVerifyHost('evilhuijiwiki.com'));
  assertFalse(WikiCategoryJson.isAllowedVerifyHost('evil.com'));
  assertFalse(WikiCategoryJson.isAllowedVerifyHost(''));
  assertFalse(WikiCategoryJson.isAllowedVerifyHost(null));
});

test('WikiCategoryJson JSON 解析', () => {
  const json: string =
    '{"query":{"categorymembers":[' +
    '{"title":"雷蛇","ns":0},' +
    '{"title":"Category:X","ns":14},' +
    '{"title":" 千手観音 ","ns":0},' +
    '{"title":"OAD"}' +
    ']},"continue":{"cmcontinue":"abc"}}';
  const page = WikiCategoryJson.parseCategoryMembersPage(json);
  assertEq(3, page.titles.length);
  assertEq('雷蛇', page.titles[0]);
  assertEq('千手観音', page.titles[1]);
  assertEq('OAD', page.titles[2]);
  assertEq('abc', page.nextContinue);

  const arr: Array<string> = WikiCategoryJson.parseStringArray('[" a ", "b", 1, "", "c"]');
  assertEq(3, arr.length);
  assertEq('a', arr[0]);
  assertEq('c', arr[2]);
  let threw: boolean = false;
  try {
    WikiCategoryJson.parseCategoryMembersPage('[]');
  } catch (e) {
    threw = true;
  }
  assertTrue(threw, '根节点非对象抛错');
  threw = false;
  try {
    WikiCategoryJson.parseCategoryMembersPage('{bad');
  } catch (e) {
    threw = true;
  }
  assertTrue(threw, '非法 JSON 抛错');
});

test('记录编解码往返（特殊字符/中文/ASCII 控制符）', () => {
  const recs: Array<Array<string>> = [
    ['サンダースネイク〈雷蛇〉', '雷蛇', '100%自定义\u001E分隔'],
    ['a/b\\c', 'x\u001Fy', '']
  ];
  const encoded: string = encodeRecords(recs);
  assertTrue(encoded.indexOf('\u001E') >= 0, '记录分隔符存在');
  const decoded: Array<Array<string>> = decodeRecords(encoded);
  assertEq(2, decoded.length);
  assertEq('サンダースネイク〈雷蛇〉', decoded[0][0]);
  assertEq('雷蛇', decoded[0][1]);
  assertEq('100%自定义\u001E分隔', decoded[0][2]);
  assertEq('x\u001Fy', decoded[1][1]);
  assertEq(0, decodeRecords('').length);
  assertEq(0, decodeRecords(null).length);
});

test('SkillRepository 合并/重命名/存到我的/创建/删除/排序', () => {
  const storage = new InMemorySkillStorage();
  const repo = new SkillRepository(storage);
  assertEq(0, repo.getState().wikiEntries.length);

  const added: number = repo.mergeFetchedWikiTitles(['サンダースネイク〈雷蛇〉(技)', '千手観音', 'サンダースネイク〈雷蛇〉(技)', ' ']);
  assertEq(2, added);
  assertTrue(repo.getState().wikiFetched);
  assertEq('雷蛇', repo.getState().wikiEntries[0].displayName);
  assertEq('千手観音', repo.getState().wikiEntries[1].displayName);

  // 重命名后再次合并：保留 customName，不重复添加
  assertTrue(repo.renameWikiEntry('サンダースネイク〈雷蛇〉(技)', '雷蛇·自定义'));
  assertEq('雷蛇·自定义', repo.getState().wikiEntries[0].displayName);
  assertEq(0, repo.mergeFetchedWikiTitles(['サンダースネイク〈雷蛇〉(技)']));
  assertEq('雷蛇·自定义', repo.getState().wikiEntries[0].displayName);
  assertFalse(repo.renameWikiEntry('サンダースネイク〈雷蛇〉(技)', '   '));
  assertFalse(repo.renameWikiEntry('不存在', '新名'));
  assertTrue(repo.renameWikiEntry('サンダースネイク〈雷蛇〉(技)', '雷蛇'), '改回 canonical 清空 custom');
  assertNull(repo.getState().wikiEntries[0].customName);

  // 存到我的：同名跳过
  assertEq(2, repo.saveWikiToMy(['サンダースネイク〈雷蛇〉(技)', '千手観音']));
  assertEq(0, repo.saveWikiToMy(['サンダースネイク〈雷蛇〉(技)']));
  assertEq('my_1', repo.getState().myEntries[0].id);
  assertEq('雷蛇', repo.getState().myEntries[0].name);
  assertEq('my_2', repo.getState().myEntries[1].id);

  // 创建「我的」：重名（忽略大小写）返回 null；超 40 返回 null
  const created: MySkillEntry | null = repo.createMyEntry('MySkill');
  assertTrue(created !== null);
  if (created !== null) {
    assertEq('my_3', created.id);
  }
  assertNull(repo.createMyEntry('myskill'), '大小写重名拒绝');
  assertNull(repo.createMyEntry('   '));
  assertNull(repo.createMyEntry('x'.repeat(41)));

  // 已选与删除清理
  const rWiki: SelectedSkillRef = new SelectedSkillRef(SkillSource.WIKI, 'サンダースネイク〈雷蛇〉(技)');
  const rMy: SelectedSkillRef = new SelectedSkillRef(SkillSource.MY, 'my_1');
  repo.toggleSelect(rWiki);
  repo.toggleSelect(rMy);
  assertTrue(repo.isSelected(rWiki));
  assertEq('雷蛇→雷蛇_', repo.currentFileNamePrefix());
  repo.deleteMyEntries(new Set<string>(['my_1']));
  assertFalse(repo.isSelected(rMy), '删除我的条目同步清理已选');
  assertTrue(repo.isSelected(rWiki), 'Wiki 已选不动');
  assertEq('雷蛇_', repo.currentFileNamePrefix());

  // 重排「我的」
  repo.reorderMyEntries(['my_3', 'my_2', 'my_3', '不存在']);
  assertEq(2, repo.getState().myEntries.length);
  assertEq('my_3', repo.getState().myEntries[0].id);
  assertEq('my_2', repo.getState().myEntries[1].id);

  // 持久化：同一 storage 新仓库恢复状态
  const repo2 = new SkillRepository(storage);
  assertTrue(repo2.getState().wikiFetched);
  assertEq(2, repo2.getState().wikiEntries.length);
  assertTrue(repo2.isSelected(rWiki));

  // filterWiki：未拉取不返回结果
  const freshState = new SkillStoreState(false, [new WikiSkillEntry('X', 'X')], [], []);
  assertEq(0, SkillRepository.filterWiki(freshState, '').length);
  assertEq(1, SkillRepository.filterWiki(repo.getState(), '雷').length);
  assertEq(2, SkillRepository.filterMy(repo.getState(), '').length);
});

test('全局已选重排与来源保槽重排', () => {
  const w1 = new SelectedSkillRef(SkillSource.WIKI, 'W1');
  const w2 = new SelectedSkillRef(SkillSource.WIKI, 'W2');
  const m1 = new SelectedSkillRef(SkillSource.MY, 'my_1');
  const m2 = new SelectedSkillRef(SkillSource.MY, 'my_2');
  const global: Array<SelectedSkillRef> = [w1, m1, w2, m2];

  const reW: Array<SelectedSkillRef> = reorderSubsetInGlobal(global, SkillSource.WIKI, [w2, w1]);
  assertEq('W2', reW[0].key);
  assertEq('my_1', reW[1].key);
  assertEq('W1', reW[2].key);
  assertEq('my_2', reW[3].key);

  const reM: Array<SelectedSkillRef> = reorderSubsetInGlobal(global, SkillSource.MY, [m2, m1]);
  assertEq('W1', reM[0].key);
  assertEq('my_2', reM[1].key);
  assertEq('W2', reM[2].key);
  assertEq('my_1', reM[3].key);

  const storage = new InMemorySkillStorage(new SkillStoreState(true, [], [
    new MySkillEntry('my_1', '甲'), new MySkillEntry('my_2', '乙')
  ], [w1, m1, w2, m2]));
  const repo = new SkillRepository(storage);
  repo.reorderGlobalSelected([m2, w2, m2, new SelectedSkillRef(SkillSource.MY, 'invalid')]);
  const st = repo.getState();
  assertEq(4, st.selectedRefs.length);
  assertEq(skillRefKey(m2), skillRefKey(st.selectedRefs[0]));
  assertEq(skillRefKey(w2), skillRefKey(st.selectedRefs[1]));
  assertEq(skillRefKey(w1), skillRefKey(st.selectedRefs[2]));
  assertEq(skillRefKey(m1), skillRefKey(st.selectedRefs[3]));
  assertEq(1, repo.globalIndexOf(m2, st));
  assertEq(2, repo.globalIndexOf(w2, st));
  assertEq(0, repo.globalIndexOf(new SelectedSkillRef(SkillSource.MY, 'none'), st));
  assertEq(3, repo.globalIndices(st).get(skillRefKey(w1)));

  // 订阅通知
  let notified: number = 0;
  const listener = (_s: SkillStoreState): void => {
    notified++;
  };
  repo.subscribe(listener);
  repo.toggleSelect(new SelectedSkillRef(SkillSource.MY, 'new'));
  assertEq(1, notified);
  repo.unsubscribe(listener);
  repo.toggleSelect(new SelectedSkillRef(SkillSource.MY, 'new'));
  assertEq(1, notified, '取消订阅后不再通知');
});

test('接线_纯层零平台依赖与 SkillStore 平台适配', () => {
  const models: string = sourceText('entry/src/main/ets/skill/SkillModels.ets');
  const json: string = sourceText('entry/src/main/ets/skill/WikiCategoryJson.ets');
  const repo: string = sourceText('entry/src/main/ets/skill/SkillRepository.ets');
  assertTrue(models.indexOf('@kit.') < 0 && models.indexOf('@ohos.') < 0, 'SkillModels 零平台依赖');
  assertTrue(json.indexOf('@kit.') < 0 && json.indexOf('@ohos.') < 0, 'WikiCategoryJson 零平台依赖');
  assertTrue(repo.indexOf('@kit.') < 0 && repo.indexOf('@ohos.') < 0, 'SkillRepository 零平台依赖');

  const store: string = sourceText('entry/src/main/ets/skill/SkillStore.ets');
  assertTrue(store.indexOf("'wota_skills_v1'") >= 0, '独立 prefs store 名');
  assertTrue(store.indexOf("'wiki_fetched'") >= 0 && store.indexOf("'wiki_entries'") >= 0 &&
    store.indexOf("'my_entries'") >= 0 && store.indexOf("'selected_refs'") >= 0, '四个持久化键');
  assertTrue(store.indexOf('wotagei.huijiwiki.com') >= 0, '仅访问灰机 Wiki 站点');
  assertTrue(store.indexOf('NEEDS_VERIFY') >= 0 && store.indexOf('MAX_PAGES: number = 25') >= 0,
    '遇到验证返回 NEEDS_VERIFY 且翻页上限 25');
});
