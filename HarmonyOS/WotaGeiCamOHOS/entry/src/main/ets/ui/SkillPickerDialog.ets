/**
 * 选择技玻璃弹窗（对应上游 Android 选择技弹窗的 OHOS 移植）：
 * - 三页签「已选(N) / Wiki / 我的」+ 录制文件名前缀实时预览；
 * - Wiki 页签：搜索、手动二次确认后拉取（不自动联网、不绕过 Cloudflare/灰机人机验证）、勾选、重命名、存到我的；
 * - 我的页签：搜索、新建、勾选、删除、排序；
 * - 已选页签：全局顺序、上移/下移、移除、清空；
 * - 录制结束后已选不清空，方便多次 NG 重录沿用前缀。
 */
import { common } from '@kit.AbilityKit';
import { NoticeTone } from '../core/NoticeModel';
import {
  MySkillEntry, SelectedSkillRef, SkillSource, SkillStoreState, WikiSkillEntry,
  WikiSkillNameParser, skillRefKey
} from '../skill/SkillModels';
import { SkillRepository } from '../skill/SkillRepository';
import {
  SkillStore, WikiCategoryFetcher, WikiFetchKind, WikiFetchOutcome
} from '../skill/SkillStore';
import { WotaColor, WotaType } from './WotaTokens';
import { WotaGlassDialog } from './WotaGlass';
import { WotaInlineNote } from './WotaNotice';

/** 已选行渲染模型 */
class SelectedRow {
  index: number;
  ref: SelectedSkillRef;
  name: string;
  sourceLabel: string;

  constructor(index: number, ref: SelectedSkillRef, name: string, sourceLabel: string) {
    this.index = index;
    this.ref = ref;
    this.name = name;
    this.sourceLabel = sourceLabel;
  }
}

@Component
struct SkillMiniButton {
  @Prop label: string = '';
  @Prop active: boolean = false;
  @Prop danger: boolean = false;
  onTap: () => void = (): void => {};

  build() {
    Text(this.label)
      .fontSize(11)
      .fontWeight('500')
      .fontColor(this.active ? '#FFFFFFFF' : (this.danger ? WotaColor.ALERT : '#CCFFFFFF'))
      .padding({ left: 9, right: 9, top: 5, bottom: 5 })
      .borderRadius(8)
      .backgroundColor(this.active ? '#2E1F71FF' : '#14FFFFFF')
      .border({ width: 1, color: this.active ? '#8C1F71FF' : '#26FFFFFF' })
      .maxLines(1)
      .onClick((): void => {
        this.onTap();
      })
  }
}

@Component
export struct SkillPickerDialog {
  onDismiss: () => void = (): void => {};
  @State private state: SkillStoreState = new SkillStoreState();
  @State private tab: number = 0;
  @State private wikiQuery: string = '';
  @State private myQuery: string = '';
  @State private newMyName: string = '';
  @State private renameRaw: string = '';
  @State private renameValue: string = '';
  @State private confirmFetch: boolean = false;
  @State private fetching: boolean = false;
  @State private notice: string = '';

  private repo: SkillRepository | undefined = undefined;
  private listener: (s: SkillStoreState) => void = (s: SkillStoreState): void => {
    this.state = s;
  };

  aboutToAppear(): void {
    const ctx: common.Context | undefined = this.getUIContext().getHostContext() as common.Context | undefined;
    if (ctx !== undefined) {
      this.repo = SkillStore.get(ctx);
      this.state = this.repo.getState();
      this.repo.subscribe(this.listener);
    }
  }

  aboutToDisappear(): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo !== undefined) {
      repo.unsubscribe(this.listener);
    }
  }

  private prefixPreview(): string {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return '';
    }
    return WikiSkillNameParser.buildSkillFileNamePrefix(repo.selectedDisplayNames(this.state));
  }

  private resolveName(ref: SelectedSkillRef): string {
    const st: SkillStoreState = this.state;
    if (ref.source === SkillSource.WIKI) {
      for (let i: number = 0; i < st.wikiEntries.length; i++) {
        if (st.wikiEntries[i].rawTitle === ref.key) {
          return st.wikiEntries[i].displayName;
        }
      }
      return ref.key;
    }
    for (let i: number = 0; i < st.myEntries.length; i++) {
      if (st.myEntries[i].id === ref.key) {
        return st.myEntries[i].name;
      }
    }
    return ref.key;
  }

  private selectedRows(): Array<SelectedRow> {
    const out: Array<SelectedRow> = [];
    const refs: Array<SelectedSkillRef> = this.state.selectedRefs;
    for (let i: number = 0; i < refs.length; i++) {
      const ref: SelectedSkillRef = refs[i];
      const label: string = ref.source === SkillSource.WIKI ? 'WIKI' : '我的';
      out.push(new SelectedRow(i + 1, ref, this.resolveName(ref), label));
    }
    return out;
  }

  private filteredWiki(): Array<WikiSkillEntry> {
    return SkillRepository.filterWiki(this.state, this.wikiQuery).slice(0, 150);
  }

  private filteredWikiTotal(): number {
    return SkillRepository.filterWiki(this.state, this.wikiQuery).length;
  }

  private filteredMy(): Array<MySkillEntry> {
    return SkillRepository.filterMy(this.state, this.myQuery);
  }

  private isRefSelected(ref: SelectedSkillRef): boolean {
    const k: string = skillRefKey(ref);
    const list: Array<SelectedSkillRef> = this.state.selectedRefs;
    for (let i: number = 0; i < list.length; i++) {
      if (skillRefKey(list[i]) === k) {
        return true;
      }
    }
    return false;
  }

  private toggle(ref: SelectedSkillRef): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    repo.toggleSelect(ref);
    this.state = repo.getState();
  }

  private removeSelected(ref: SelectedSkillRef): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    repo.removeFromSelected([ref]);
    this.state = repo.getState();
  }

  private clearSelected(): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    repo.removeFromSelected(this.state.selectedRefs.slice());
    this.state = repo.getState();
  }

  private moveSelected(index: number, delta: number): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    const list: Array<SelectedSkillRef> = this.state.selectedRefs.slice();
    const target: number = index + delta;
    if (index < 0 || target < 0 || index >= list.length || target >= list.length) {
      return;
    }
    const tmp: SelectedSkillRef = list[index];
    list[index] = list[target];
    list[target] = tmp;
    repo.reorderGlobalSelected(list);
    this.state = repo.getState();
  }

  private startRename(entry: WikiSkillEntry): void {
    this.renameRaw = entry.rawTitle;
    this.renameValue = entry.displayName;
    this.notice = '';
  }

  private commitRename(): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    const ok: boolean = repo.renameWikiEntry(this.renameRaw, this.renameValue);
    if (ok) {
      this.renameRaw = '';
      this.notice = '已重命名（仅更改显示名，不影响已选顺序）';
    } else {
      this.notice = '重命名失败：名称不能为空、不能超过 60 字或与原显示名相同';
    }
    this.state = repo.getState();
  }

  private saveToMy(rawTitle: string): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    const added: number = repo.saveWikiToMy([rawTitle]);
    this.notice = added > 0 ? '已保存到「我的」' : '该名称已存在于「我的」或条目无效';
    this.state = repo.getState();
  }

  private createMy(): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    const created: MySkillEntry | null = repo.createMyEntry(this.newMyName);
    if (created !== null) {
      this.newMyName = '';
      this.notice = `已新建「${created.name}」`;
    } else {
      this.notice = '新建失败：名称不能为空、不能超过 40 字或已重名';
    }
    this.state = repo.getState();
  }

  private deleteMy(id: string): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    repo.deleteMyEntries(new Set<string>([id]));
    this.state = repo.getState();
  }

  private moveMy(id: string, delta: number): void {
    const repo: SkillRepository | undefined = this.repo;
    if (repo === undefined) {
      return;
    }
    const entries: Array<MySkillEntry> = this.state.myEntries;
    let idx: number = -1;
    for (let i: number = 0; i < entries.length; i++) {
      if (entries[i].id === id) {
        idx = i;
        break;
      }
    }
    const target: number = idx + delta;
    if (idx < 0 || target < 0 || target >= entries.length) {
      return;
    }
    const ids: Array<string> = [];
    for (let i: number = 0; i < entries.length; i++) {
      ids.push(entries[i].id);
    }
    const tmp: string = ids[idx];
    ids[idx] = ids[target];
    ids[target] = tmp;
    repo.reorderMyEntries(ids);
    this.state = repo.getState();
  }

  private async doFetch(): Promise<void> {
    if (this.fetching) {
      return;
    }
    this.confirmFetch = false;
    this.fetching = true;
    this.notice = '正在拉取分类:技…';
    try {
      const outcome: WikiFetchOutcome = await WikiCategoryFetcher.fetchAll();
      this.fetching = false;
      if (outcome.kind === WikiFetchKind.SUCCESS) {
        const repo: SkillRepository | undefined = this.repo;
        let added: number = 0;
        if (repo !== undefined) {
          added = repo.mergeFetchedWikiTitles(outcome.rawTitles);
          this.state = repo.getState();
        }
        this.notice = `拉取成功：共 ${outcome.rawTitles.length} 个条目，新增 ${added} 个。`;
      } else if (outcome.kind === WikiFetchKind.NEEDS_VERIFY) {
        this.notice =
          `遇到 Cloudflare / 灰机 Wiki 人机验证，已停止自动抓取（不绕过验证）。请稍后手动重试，或在浏览器完成验证后重试：${outcome.pageUrl}`;
      } else {
        this.notice = `拉取失败：${outcome.message}`;
      }
    } catch (e) {
      this.fetching = false;
      const msg: string = e instanceof Error ? e.message : String(e);
      this.notice = `拉取失败：${msg}`;
    }
  }

  @Builder
  private selectedTab() {
    Column({ space: 8 }) {
      if (this.state.selectedRefs.length === 0) {
        WotaInlineNote({
          text: '尚未选择任何技。前往 Wiki 或「我的」页签勾选，录制文件名将自动以所选技名作为前缀；录制结束后不会清空已选。',
          tone: NoticeTone.NEUTRAL
        })
      } else {
        Scroll() {
          Column({ space: 6 }) {
            ForEach(this.selectedRows(), (row: SelectedRow): void => {
              Row({ space: 6 }) {
                Text(`${row.index}`)
                  .fontSize(11)
                  .fontColor('#FFA6A6A6')
                  .width(18)
                Text(row.sourceLabel)
                  .fontSize(9)
                  .fontColor(row.ref.source === SkillSource.WIKI ? '#FF1F71FF' : '#FF64BB5C')
                  .padding({ left: 5, right: 5, top: 2, bottom: 2 })
                  .borderRadius(5)
                  .backgroundColor('#14FFFFFF')
                Text(row.name)
                  .fontSize(12)
                  .fontColor('#FFFFFFFF')
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
                  .layoutWeight(1)
                SkillMiniButton({
                  label: '▲',
                  onTap: (): void => {
                    this.moveSelected(row.index - 1, -1);
                  }
                })
                SkillMiniButton({
                  label: '▼',
                  onTap: (): void => {
                    this.moveSelected(row.index - 1, 1);
                  }
                })
                SkillMiniButton({
                  label: '✕',
                  danger: true,
                  onTap: (): void => {
                    this.removeSelected(row.ref);
                  }
                })
              }
              .width('100%')
              .alignItems(VerticalAlign.Center)
            }, (row: SelectedRow): string => `${row.index}_${skillRefKey(row.ref)}`)
          }
          .width('100%')
        }
        .width('100%')
        .constraintSize({ maxHeight: 320 })
        .scrollBar(BarState.Auto)
        Row() {
          Blank()
          SkillMiniButton({
            label: '清空已选',
            danger: true,
            onTap: (): void => {
              this.clearSelected();
            }
          })
        }
        .width('100%')
      }
    }
    .width('100%')
  }

  @Builder
  private wikiTab() {
    Column({ space: 8 }) {
      Row({ space: 6 }) {
        TextInput({ text: this.wikiQuery, placeholder: '搜索 Wiki 技名' })
          .layoutWeight(1)
          .height(36)
          .fontSize(12)
          .fontColor('#FFFFFFFF')
          .placeholderColor('#66FFFFFF')
          .backgroundColor('#14FFFFFF')
          .borderRadius(10)
          .caretColor('#FF1F71FF')
          .onChange((v: string): void => {
            this.wikiQuery = v;
          })
        SkillMiniButton({
          label: this.fetching ? '拉取中…' : '拉取 Wiki',
          active: true,
          onTap: (): void => {
            if (!this.fetching) {
              this.confirmFetch = true;
              this.notice = '';
            }
          }
        })
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)

      if (this.confirmFetch) {
        Column({ space: 6 }) {
          Text('将访问 wotagei.huijiwiki.com 拉取「分类:技」公开页面（最多 25 页）。若遇到 Cloudflare 或灰机人机验证会立即停止并提示，绝不绕过验证。是否继续？')
            .fontSize(11)
            .fontColor('#CCFFFFFF')
            .maxLines(4)
          Row({ space: 8 }) {
            SkillMiniButton({
              label: '同意并拉取',
              active: true,
              onTap: (): void => {
                this.doFetch();
              }
            })
            SkillMiniButton({
              label: '取消',
              onTap: (): void => {
                this.confirmFetch = false;
              }
            })
          }
        }
        .width('100%')
        .padding(10)
        .borderRadius(10)
        .backgroundColor('#14FFFFFF')
        .alignItems(HorizontalAlign.Start)
      }

      if (this.fetching) {
        Row({ space: 8 }) {
          LoadingProgress()
            .width(18)
            .height(18)
            .color('#FF1F71FF')
          Text('正在拉取…')
            .fontSize(11)
            .fontColor('#CCFFFFFF')
        }
        .width('100%')
      }

      if (this.notice !== '') {
        WotaInlineNote({ text: this.notice, tone: NoticeTone.INFO })
      }

      if (this.renameRaw !== '') {
        Column({ space: 6 }) {
          Text('重命名显示名（不影响已选顺序与原名）')
            .fontSize(10)
            .fontColor('#FFA6A6A6')
          Row({ space: 6 }) {
            TextInput({ text: this.renameValue, placeholder: '输入新显示名（≤60 字）' })
              .layoutWeight(1)
              .height(34)
              .fontSize(12)
              .fontColor('#FFFFFFFF')
              .placeholderColor('#66FFFFFF')
              .backgroundColor('#14FFFFFF')
              .borderRadius(8)
              .onChange((v: string): void => {
                this.renameValue = v;
              })
            SkillMiniButton({
              label: '保存',
              active: true,
              onTap: (): void => {
                this.commitRename();
              }
            })
            SkillMiniButton({
              label: '取消',
              onTap: (): void => {
                this.renameRaw = '';
              }
            })
          }
          .width('100%')
          .alignItems(VerticalAlign.Center)
        }
        .width('100%')
      }

      if (!this.state.wikiFetched) {
        WotaInlineNote({
          text: '尚未拉取 Wiki。为避免展示过期/未授权数据，拉取前不展示任何远端搜索结果；请手动点击「拉取 Wiki」并在二次确认后联网。',
          tone: NoticeTone.NEUTRAL
        })
      } else {
        Scroll() {
          Column({ space: 6 }) {
            ForEach(this.filteredWiki(), (entry: WikiSkillEntry): void => {
              Row({ space: 8 }) {
                Stack({ alignContent: Alignment.Center }) {
                  if (this.isRefSelected(new SelectedSkillRef(SkillSource.WIKI, entry.rawTitle))) {
                    Text('✓')
                      .fontSize(11)
                      .fontColor('#FFFFFFFF')
                  }
                }
                .width(20)
                .height(20)
                .borderRadius(6)
                .backgroundColor(this.isRefSelected(new SelectedSkillRef(SkillSource.WIKI, entry.rawTitle))
                  ? '#FF1F71FF' : '#14FFFFFF')
                .border({
                  width: 1,
                  color: this.isRefSelected(new SelectedSkillRef(SkillSource.WIKI, entry.rawTitle))
                    ? '#FF1F71FF' : '#40FFFFFF'
                })
                .onClick((): void => {
                  this.toggle(new SelectedSkillRef(SkillSource.WIKI, entry.rawTitle));
                })
                Column({ space: 1 }) {
                  Text(entry.displayName)
                    .fontSize(12)
                    .fontColor('#FFFFFFFF')
                    .maxLines(1)
                    .textOverflow({ overflow: TextOverflow.Ellipsis })
                  if (entry.customName !== null && entry.customName.length > 0) {
                    Text(entry.rawTitle)
                      .fontSize(9)
                      .fontColor('#80FFFFFF')
                      .maxLines(1)
                      .textOverflow({ overflow: TextOverflow.Ellipsis })
                  }
                }
                .layoutWeight(1)
                .alignItems(HorizontalAlign.Start)
                SkillMiniButton({
                  label: '重命名',
                  onTap: (): void => {
                    this.startRename(entry);
                  }
                })
                SkillMiniButton({
                  label: '存我的',
                  onTap: (): void => {
                    this.saveToMy(entry.rawTitle);
                  }
                })
              }
              .width('100%')
              .alignItems(VerticalAlign.Center)
            }, (entry: WikiSkillEntry): string => entry.rawTitle)
            if (this.filteredWikiTotal() > 150) {
              Text(`仅显示前 150 项（共 ${this.filteredWikiTotal()} 项），请输入关键字缩小范围`)
                .fontSize(10)
                .fontColor('#80FFFFFF')
            }
          }
          .width('100%')
        }
        .width('100%')
        .constraintSize({ maxHeight: 320 })
        .scrollBar(BarState.Auto)
      }
    }
    .width('100%')
  }

  @Builder
  private myTab() {
    Column({ space: 8 }) {
      Row({ space: 6 }) {
        TextInput({ text: this.newMyName, placeholder: '新建我的技名（≤40 字）' })
          .layoutWeight(1)
          .height(36)
          .fontSize(12)
          .fontColor('#FFFFFFFF')
          .placeholderColor('#66FFFFFF')
          .backgroundColor('#14FFFFFF')
          .borderRadius(10)
          .caretColor('#FF1F71FF')
          .onChange((v: string): void => {
            this.newMyName = v;
          })
        SkillMiniButton({
          label: '新建',
          active: true,
          onTap: (): void => {
            this.createMy();
          }
        })
      }
      .width('100%')
      .alignItems(VerticalAlign.Center)
      Row({ space: 6 }) {
        TextInput({ text: this.myQuery, placeholder: '搜索我的技名' })
          .layoutWeight(1)
          .height(34)
          .fontSize(12)
          .fontColor('#FFFFFFFF')
          .placeholderColor('#66FFFFFF')
          .backgroundColor('#14FFFFFF')
          .borderRadius(10)
          .caretColor('#FF1F71FF')
          .onChange((v: string): void => {
            this.myQuery = v;
          })
      }
      .width('100%')

      if (this.notice !== '') {
        WotaInlineNote({ text: this.notice, tone: NoticeTone.INFO })
      }

      if (this.state.myEntries.length === 0) {
        WotaInlineNote({
          text: '「我的」列表为空：可在上方新建，或到 Wiki 页签点击「存我的」。',
          tone: NoticeTone.NEUTRAL
        })
      } else if (this.filteredMy().length === 0) {
        WotaInlineNote({ text: '没有匹配该关键字的「我的」技。', tone: NoticeTone.NEUTRAL })
      } else {
        Scroll() {
          Column({ space: 6 }) {
            ForEach(this.filteredMy(), (entry: MySkillEntry): void => {
              Row({ space: 6 }) {
                Stack({ alignContent: Alignment.Center }) {
                  if (this.isRefSelected(new SelectedSkillRef(SkillSource.MY, entry.id))) {
                    Text('✓')
                      .fontSize(11)
                      .fontColor('#FFFFFFFF')
                  }
                }
                .width(20)
                .height(20)
                .borderRadius(6)
                .backgroundColor(this.isRefSelected(new SelectedSkillRef(SkillSource.MY, entry.id))
                  ? '#FF1F71FF' : '#14FFFFFF')
                .border({
                  width: 1,
                  color: this.isRefSelected(new SelectedSkillRef(SkillSource.MY, entry.id))
                    ? '#FF1F71FF' : '#40FFFFFF'
                })
                .onClick((): void => {
                  this.toggle(new SelectedSkillRef(SkillSource.MY, entry.id));
                })
                Text(entry.name)
                  .fontSize(12)
                  .fontColor('#FFFFFFFF')
                  .maxLines(1)
                  .textOverflow({ overflow: TextOverflow.Ellipsis })
                  .layoutWeight(1)
                SkillMiniButton({
                  label: '▲',
                  onTap: (): void => {
                    this.moveMy(entry.id, -1);
                  }
                })
                SkillMiniButton({
                  label: '▼',
                  onTap: (): void => {
                    this.moveMy(entry.id, 1);
                  }
                })
                SkillMiniButton({
                  label: '删除',
                  danger: true,
                  onTap: (): void => {
                    this.deleteMy(entry.id);
                  }
                })
              }
              .width('100%')
              .alignItems(VerticalAlign.Center)
            }, (entry: MySkillEntry): string => entry.id)
          }
          .width('100%')
        }
        .width('100%')
        .constraintSize({ maxHeight: 320 })
        .scrollBar(BarState.Auto)
      }
    }
    .width('100%')
  }

  build() {
    WotaGlassDialog({
      onDismiss: this.onDismiss,
      minWidth: 260,
      maxWidth: 400
    }) {
      Column({ space: 10 }) {
        Row() {
          Text('选择技')
            .fontSize(WotaType.TITLE_FP)
            .fontWeight('600')
            .fontColor(WotaColor.TEXT_HI)
          Blank()
          SkillMiniButton({
            label: '完成',
            active: true,
            onTap: (): void => {
              this.onDismiss();
            }
          })
        }
        .width('100%')
        .alignItems(VerticalAlign.Center)

        Column({ space: 2 }) {
          Text('录制文件名前缀预览')
            .fontSize(10)
            .fontColor(WotaColor.TEXT_TERTIARY)
          Text(this.prefixPreview() !== '' ? this.prefixPreview() : '（未选择技）')
            .fontSize(WotaType.LABEL_FP)
            .fontFamily(WotaType.MONO_FAMILY)
            .fontColor(this.prefixPreview() !== '' ? WotaColor.TEXT_HI : WotaColor.TEXT_TERTIARY)
            .maxLines(2)
            .textOverflow({ overflow: TextOverflow.Ellipsis })
        }
        .width('100%')
        .padding(8)
        .borderRadius(10)
        .backgroundColor('#14FFFFFF')
        .alignItems(HorizontalAlign.Start)

        Row({ space: 6 }) {
          SkillMiniButton({
            label: `已选(${this.state.selectedRefs.length})`,
            active: this.tab === 0,
            onTap: (): void => {
              this.tab = 0;
              this.notice = '';
            }
          })
          SkillMiniButton({
            label: 'Wiki',
            active: this.tab === 1,
            onTap: (): void => {
              this.tab = 1;
              this.notice = '';
            }
          })
          SkillMiniButton({
            label: '我的',
            active: this.tab === 2,
            onTap: (): void => {
              this.tab = 2;
              this.notice = '';
            }
          })
        }
        .width('100%')

        if (this.tab === 0) {
          this.selectedTab()
        } else if (this.tab === 1) {
          this.wikiTab()
        } else {
          this.myTab()
        }
      }
      .width('100%')
      .alignItems(HorizontalAlign.Start)
    }
  }
}
