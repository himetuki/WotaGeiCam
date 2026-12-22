# 附录：动效三模式 v2.3 源码同步 —— 已完成记录

> **状态：已完成并提交（2026-12-21，commit `fc4423b5`「feat(android/motion): 交互动效三模式 v2.3 源码同步」）。**
> 新会话的任务是**整界面按 Pixso 改造** → 看主手册 **[`2026-12-21-1415-pixso-ui-redesign.md`](./2026-12-21-1415-pixso-ui-redesign.md)**。
> 本文件仅保留动效 v2.3 的结论与完成记录；**不要重做、不要回退**。

## 1. 结论（v2.3，仍为当前真值）

- 唯一真源：`HARMONYOS_SPEC.md` §9（v2.3）；设计画布 `95–108`。
- 三档 token：

| 槽位 | 液态 Q 弹 LIQUID | 流畅 FLUENT（默认） | 无动画 PLAIN | reduced（系统） |
|---|---|---|---|---|
| float | spring 0.32s / 0.65 | tween **415ms** · WotaEasing | tween 120ms · Linear | 0ms |
| offset | spring 0.42s / 0.80 | tween **415ms** · WotaEasing | tween 120ms · Linear | 0ms |
| press | spring 0.20s / 0.90 | tween 240ms · WotaEasing | tween 240ms · WotaEasing | 0ms |
| pressScale | 0.97 | 0.97 | 0.98 | 1.0 |
| durationMs | 260 | **415** | 120 | 0 |
| enter / interact / exit | 750 / 240 / 180ms · WotaEasing（三档一致） | 同左 | 同左 | 0ms |
| intSize（例外 #2） | 240ms · WotaEasing（三档一致） | 同左 | 同左 | 0ms |

- 流畅 `durationMs` 历史：750 → 450（v2.1）→ **415**（v2.2 起）；450 是废弃中间值。
- 设置页三选项顺序：**液态 Q 弹 → 流畅（默认） → 无动画**；`motion_mode` 值仍 `"PLAIN" / "FLUENT" / "LIQUID"`；默认 `FLUENT`，坏值回 `FLUENT`。
- 文案：`set_motion_fluent` = 「流畅（默认）」；`set_motion_note` = 「只作用于位移、缩放与淡入淡出」。
- `WotaEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)`；`ENTER_MS = 750`、`INTERACT_MS = 240`、`EXIT_MS = 180` 不动。
- 使用场景/例外、逐控件三档效果（98 v2 23 行）、形态差异、边界等见 `§9` 与画布 `95–108`。

## 2. `fc4423b5` 改了什么（已落地，勿重做）

| 文件 | 改动 |
|---|---|
| `Android/.../ui/design/Tokens.kt` | `COMMIT_MS` 750 → **415**（`ENTER_MS` 750 / `INTERACT_MS` 240 / `EXIT_MS` 180 / `WotaEasing` 不变） |
| `Android/.../ui/anim/Motion.kt` | `MotionSpec.offset` 的 FLUENT 分支改走 `COMMIT_MS`（`float`、`durationMs` 已走 `COMMIT_MS` 自动跟随 415）；私有 `ENTER_MS` 移除；注释 415ms |
| `Android/.../ui/SettingsScreen.kt` | `BlockMotion`：`modes = listOf(MotionMode.LIQUID, MotionMode.FLUENT, MotionMode.PLAIN)`；TierPicker 的 key 改用**展示索引**（`selected = modes.indexOf(motionMode)`、`items = modes.mapIndexed { i,m -> TierItem(i, nameOf(m)) }`），避免 key/ordinal 错位；**`MotionMode` 枚举声明顺序与持久串未动** |
| `Android/.../res/values/strings_settings.xml` | `set_motion_fluent` → 「流畅（默认）」；`set_motion_note` → 「只作用于位移、缩放与淡入淡出」 |
| `Android/.../ui/anim/LiquidMerge.kt`、`MergeDebugHook.kt`、`ui/design/Widgets.kt`、`ui/widget/AttitudeMeter.kt` | 仅注释里 750→415 同步（逻辑未改；`LiquidMerge` 的 FLUENT 预算随 `COMMIT_MS` 自动 415） |
| `Android/.../src/test/.../LiquidMergeTest.kt` | 注释/断言消息改 415；`LiquidMergeTest` 可见窗口门槛按 415 预算等比重标定 **350 → 200**（仅测试门槛，逻辑未改） |
| `Android/.../src/test/.../MotionSpecScaleTest.kt` | 注释/消息改 415（×20 → 8.3s）；断言表达式用常量，未改逻辑 |

- 证据：`git show --stat fc4423b5`（10 files changed, 35 insertions, 29 deletions）。
- 该提交的测试/编译结果以当时会话报告为准；本轮未重跑。

## 3. 仍适用的易错点（与整界面改造相关）

- **`TierPicker` 的 key 语义**：`selected: Int` / `TierItem.value` / `onPick` / `format` 都以 `TierItem.value` 为 key。`BlockMotion` 现用展示索引作 key（顺序 ≠ 枚举 ordinal）；以后若改三选项显示，别把 key 改回 ordinal。
- **`ENTER_MS` 是 750，不能当流畅时长改**：流畅 `offset` 用的是 `COMMIT_MS`（415）；`enter/interact/exit` 三档一致 750/240/180。
- `COMMIT_MS` 的连带消费：`MotionSpec.float/durationMs`、`LiquidMerge` FLUENT 预算、多处测试常量。
- 动效验收：画布 `103`（液态手势开关 64×32/ζ≈0.87/拉伸≤0.4/Material3 对照）、`104`（三档静态对照板）、`105`（状态/可及性/适配）、`106`（打断/循环/验收基准/降级）。
- 未拍板/不做：D4 低端、省电自动降级；golden frames；换档自动预览（D6 评估=不做）。

## 4. 与主手册的关系

- 主手册（全界面改造）：[`2026-12-21-1415-pixso-ui-redesign.md`](./2026-12-21-1415-pixso-ui-redesign.md)。
- 主手册 §0/§4.4/§7 已包含「动效 v2.3 已完成、不要重做」的说明；本附录仅提供细节与证据。
- 本文件此前版本（《交互动效三模式 v2.3 —— 设计意图 + 源码改造执行手册》）中的「Android 6 处必改 + 2 处核对」**已全部完成**（见上表），旧版本已被本附录取代。
