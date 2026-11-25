/**
 * 五容器 HUD 的一颗条目模型（纯数据，零平台 import；`test/pure` 可直接构造）。
 *
 * 页面每次 `sync` 重新产出整表；区域组件用 `ForEach` 渲染并以 [key] 为键——
 * **键含内容**：ArkUI ForEach 同键不重渲染，值变了必须换键条目才会重建，
 * 这是「点按后数值不即刻更新」的结构性防线之一（2026-11-25）。
 */
export class HudChipModel {
  /** 条目 id：`HudEntry.id`（`P<n>` / `H<n>`）或页面自定的锚点 id；外层 Row 的 `.id()` 用它 */
  readonly id: string;
  /** 主文案（值或控件名） */
  readonly main: string;
  /** 副标签（读数的名 / 码率的「码率」）；空 = 不渲染 */
  readonly secondary: string;
  /** 选中/激活态（强调蓝实底 + 白字） */
  readonly selected: boolean;
  /** 能力不足/录制只读：false = 整体 alpha 0.38，仍可点出解释 */
  readonly enabled: boolean;
  /** Standard 档（左右 12dp）；false = Dock 档（左右 8dp） */
  readonly standard: boolean;
  /**
   * '' = 文字胶囊；'refline' / 'flashOff' / 'flashOn' / 'flashAuto' / 'flashTorch' = 图标钮；
   * 'level' / 'volume' / 'bt' = 页面 specialBuilder 渲染的特殊件。
   */
  readonly icon: string;

  constructor(id: string, main: string, secondary: string, selected: boolean, enabled: boolean,
    standard: boolean = false, icon: string = '') {
    this.id = id;
    this.main = main;
    this.secondary = secondary;
    this.selected = selected;
    this.enabled = enabled;
    this.standard = standard;
    this.icon = icon;
  }

  /** ForEach 内容键：任一字段变化即换键 ⇒ 条目重建（同键不重渲染是 ForEach 的既定语义） */
  key(): string {
    return `${this.id}|${this.main}|${this.secondary}|${this.selected ? 1 : 0}|${this.enabled ? 1 : 0}` +
      `|${this.standard ? 1 : 0}|${this.icon}`;
  }
}
