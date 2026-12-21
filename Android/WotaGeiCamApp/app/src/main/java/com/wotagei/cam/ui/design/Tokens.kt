package com.wotagei.cam.ui.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 设计令牌（唯一真源）。规范见 docs/plan/11，取代 docs/plan/09 的 Fluent 体系。
 * 观感基准是用户 2026-09-27 提供的取景器参考图：暖黑底 + 深色半透明圆角卡 + 胶囊 chip + 圆形图标钮，
 * 层级靠「卡片透明度」与「极淡高光边」拉开，不靠投影。
 *
 * ⚠ #84 之后这条口径补一半：**透明度这一档在霜开着时不再是唯一的分层手段**——底板透出来的是
 * 「被离屏糊过的底层内容」（docs/plan/14 §二 A2 混合：GL 只出板、描边/高亮/内容仍归 Compose）。
 * 旧文档那四条「预览层之上禁模糊」的红线已被 14 号计划 §五作废，这里不再重复旧禁令；
 * 投影口径以代码实况为准：**仅 PillPopup 的菜单浮层按 HDS md 档投影**（`HDS_SHADOW_MD_ELEVATION`，
 * component-map Top 8 #6），其余各处仍然不投影；描边仍然只用 1dp 高光边（[WotaStroke.hairline]）那一档。
 *
 * 字段名沿用上一轮（surface/layer/outline/…），只换值：这样整套色板一次切换，
 * 不必把三屏所有引用点改一遍，也不会出现半新半旧的中间态。
 */
object WotaColor {
    // ---- 2026-12-21 全界面改造：规范 §2.0 色板（深色） ----
    // brand 选中/开关/滑块/焦点；warning 录制/危险；alert 次级警示/星环；
    // confirm 已授予/已回正；bg 深色底；surface 三级明度阶梯；divider 分隔线；
    // 文本白 100% / 66% / 40%。深色层级用明度差，不用投影；彩色只用于语义。
    val brand = Color(0xFF1F71FF)
    val warning = Color(0xFFE84026)
    val alert = Color(0xFFED6F21)
    val confirm = Color(0xFF64BB5C)
    val surfaceHigh = Color(0xFF262626)
    val surfaceHigher = Color(0xFF2E2E2E)
    val divider = Color(0xFF3A3A3A)
    val textPrimary = Color(0xFFFFFFFF)
    val textSecondary = Color(0xA8FFFFFF)
    val textTertiary = Color(0x66FFFFFF)

    /** 页面底（规范 §2.0 bg #000000） */
    val bg = Color(0xFF000000)
    /** 卡片明度阶梯：surface #1A1A1A / layer #262626（另有 [surfaceHigher] #2E2E2E） */
    val surface = Color(0xFF1A1A1A)
    val layer = Color(0xFF262626)
    val outline = Color(0xFF3A3A3A)

    /** 品牌主色 brand #1F71FF（规范 §2.0）：选中、开关、滑块、焦点。 */
    val accent = Color(0xFF1F71FF)

    /**
     * 承载小字的强调**面**：旧强调蓝 #0A59F7 的保留档（对比度闸门的取舍，design-spec §2.5 有记）。
     * chip/迷你胶囊「选中实底 + 白字」的 13sp 级小字走这枚——白字对它 5.55:1 过 AA 正文，
     * 对 [accent] 只有 3.91:1。等哪天这些面只承载 ≥18sp/14sp 粗的大字，才允许换 [accent]。
     */
    val accentSurface = Color(0xFF0A59F7)

    /**
     * 控件激活/按压态：HDS 深色控件激活 `ohos_id_color_component_activated_dark` = **#317AF7**
     * （design-spec §2.3，color_dark.json L48）。白字对它 3.99:1，同 [accent] 只准图形/大字。
     */
    /**
     * 控件激活/按压态：规范 §2.0 brand（深色主题强调色统一 #1F71FF）。
     * 字段名保留供既有调用点（WotaSwitch/SettingsScreen）零改动引用。
     */
    val accentActive = Color(0xFF1F71FF)

    /**
     * 「这颗能点」的**提示描边**色：accent 压到 45% 不透明度。
     *
     * 只给常驻 HUD 上"看着像读数、其实可点"的胶囊用（首用：录制页「音频」chip，2026-10-18
     * 用户反馈大部分用户不知道它可以点）。它与激活态那枚不透明的 [accent] 是两个语义层：
     * 这枚说"能点"，后者说"正亮着"——所以激活时让位给 [accent]，不叠两道。
     */
    val accentHint: Color = accent.copy(alpha = 0.45f)

    /** accent 的暗档（原 0xFF3E6E52 绿）：深色主题下作压暗态。
     *  2026-10-01 审查修正：0xFF0B3EA0 压 bg 只有 2.00:1（编辑页吸附预览描边近不可见），
     *  提到 0xFF3D7BFF（对 bg 非文字 3:1 档 ≈4.97 过）——深色主题的压暗态也不该暗过 3:1。
     *  2026-10-02 再贴 HDS：换 `emphasize_dark` **#006CDE**（design-spec §2.3，color_dark.json L24），
     *  压 bg ≈3.80:1 仍过非文字 3:1 档（scripts/contrast-audit.py 复核）；它只用于吸附预览描边这类图形。 */
    val accentDim = Color(0xFF1F71FF)

    /**
     * Chip/操作块**常态底**：HDS `ohos_id_color_button_normal` = **#0C182431**（design-spec §2.2，
     * color.json L528；`chip_background_color` 就是它的引用，color_sys.json L844）。
     * **ARGB 原样照用**——0x0C（≈4.7%）不透明的 #182431 前景叠加，压在霜板或实底上都只是一层薄罩，
     * 这正是 HDS Chip 常态的做法（component-map Top 8 #3）。
     */
    val chipBg = Color(0x0C182431)

    /** 选中态文字色（原深绿 0xFF0C2417）：规格「蓝底白字」，压在 [accentSurface] 上 AA=5.55:1 过 4.5 */
    val onAccent = Color(0xFFFFFFFF)
    /** 录制键 / 录制中 / 危险：规范 §2.0 warning #E84026 */
    val rec = Color(0xFFE84026)
    /** 次级警示 / 星环：规范 §2.0 alert #ED6F21 */
    val warn = Color(0xFFED6F21)

    /** 播放进度条：来源=用户 2026-10-01 视觉规格「已播放 #FFFFFF、未播放 #333333」 */
    val sliderFill = Color(0xFFFFFFFF)
    val sliderRest = Color(0xFF333333)

    /**
     * 播放页「拉出」钮的绿（29 §6.4，2026-10-28）：整页**唯一**绿色元素——用户看到
     * 「没见过的颜色」会主动点一下，从而学会用拉出钮召回顶栏（可发现性设计）。
     * #4CD07D 压 [bg] ≈9.7:1 过非文字 3:1 档；控件用绿实底 + 深色图形（[bg]），
     * 白图形压它只有约 2:1 不可用，所以图形必须走深色。
     */
    val pullOut = Color(0xFF4CD07D)

    /** 对焦框与「AF-C · 已锁定曝光」状态点的琥珀 */
    val focus = Color(0xFFE8A33D)

    /**
     * 深色文字三档（规范 §2.0）：白 100% / 66% / 40%（[textPrimary] / [textSecondary] / [textTertiary]）。
     * 字段名不动，既有调用点零改动；旧注释里的 0xDB/0x99 已随 v2.3 色板统一。
     */
    val textHi = Color(0xFFFFFFFF)
    val textMid = Color(0xA8FFFFFF)
    val textLo = Color(0x66FFFFFF)

    /** 参考线：非红线一律半透明白，红线固定红 */
    val refLine = Color(0xCCFFFFFF)
    val refLineRed = Color(0xFFE53935)

    /** 弹窗/抽屉底：比常驻卡更实，保证长列表可读 */
    val scrim = Color(0xB3000000)
    val acrylicBorder = Color(0x26FFFFFF)

    /**
     * 取景器上的常驻控件卡：**74.9% 不透明**（alpha 0xBF = 191/255 ⇒ 透光只有 25.1%）暖黑。
     *
     * 这里原本写成「25% 透明」——那是把 alpha 当透明度读的反向口径（docs/plan/14 §二 顺手记下的数值
     * 事实：不动这一档，做完模糊也几乎看不出来，75% 的板把下面的霜全盖死了）。
     * 毛玻璃接上之后它只剩两个身份：
     * ① 霜**没在屏幕上**时（开关关 / DIRECT / 离屏链停用）的兜底底衬——关掉开关要能完整回到旧观感；
     * ② 霜底板的**颜色**来源（[hudFrostTintRgb] 只取它的 RGB）；透光档位另走 [frostScrimAlphaFor]
     *    那条桥，绝不允许"颜色里带一档 alpha、片元里再乘一档"这种两处相乘。
     */
    val hudScrim = Color(0xBF14120F)

    /**
     * 霜底板用的颜色：只取 [hudScrim] 的 R/G/B（0..1，顺序就是 GL `vec3 uTint` 的顺序），
     * alpha 在这里没有用处——透光由 [frostScrimAlphaFor] 单独决定。
     */
    fun hudFrostTintRgb(out: FloatArray) {
        require(out.size >= 3) { "底板色要 3 个 float，实际 ${out.size}" }
        out[0] = hudScrim.red
        out[1] = hudScrim.green
        out[2] = hudScrim.blue
    }

    /** 白描边控件（缩略图角标）上的字色：压在任何画面上都读得清 */
    val outlineInk = Color(0xFF14120F)
}

/**
 * 字阶：参考图的规律是「dim 小标签在上、粗数值在下」，三档就够
 * label 11 / value 16 / chip 13。lineHeight 一律显式写，「文本高度」设置要能缩放它。
 */
object WotaType {
    val label = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
    val value = TextStyle(fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
    val chip = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
    val caption = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Normal)
    val title = TextStyle(fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold)

    /** 快门/ISO/时长/角度等数值一律等宽，避免跳字 */
    val mono = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium)
}

/** 4pt 栅格（参考图的卡片内边距比 8pt 更紧，留 4 的档位） */
object WotaSpace {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val s: Dp = 8.dp
    val m: Dp = 12.dp
    val l: Dp = 16.dp
    val xl: Dp = 24.dp
    val xxl: Dp = 32.dp

    /** 48vp：弹窗/页面大间距档（画布 04 D 节 4vp 栅格：xxs..xxxl = 2/4/8/12/16/24/32/48） */
    val xxxl: Dp = 48.dp
}

object WotaShape {
    /**
     * 官方 corner_radius Token 子集（规范 §0.1 / 画布 04 B 节）：
     * 2 / 4 / 6 / 8 / 12 / 16 / 24 / 32。所有界面圆角都落在这一套上，不另立命名。
     * 弹窗与半模态用 [sheet]（32vp 超大圆角）。
     */
    val level1: Dp = 2.dp
    val level2: Dp = 4.dp
    val level3: Dp = 6.dp
    val level4: Dp = 8.dp
    val level5: Dp = 12.dp
    val level6: Dp = 16.dp
    val level7: Dp = 24.dp
    val sheet: Dp = 32.dp

    /**
     * 圆角**半径值**（dp）——同一件事的唯一真源。
     *
     * ⚠ 声明顺序有讲究：object 的属性按声明顺序初始化，所以半径必须排在下面那几枚 Shape 之前
     * （反过来写的话 `RoundedCornerShape(radiusCard)` 会在 radiusCard 还没赋值时取到 0.dp，
     * 整套卡片一次变成直角，且编译器一声不响）。
     *
     * 存在的唯一理由：毛玻璃画板走的是 GL 片元里的 rounded-rect SDF（`camera/Shaders.frostPlateFragment`），
     * 它要的是一个**像素半径**，而 `Shape` 是 Compose 侧的抽象、GL 读不到（`RoundedCornerShape` 也反解不出
     * 半径来）。所以「这张卡的圆角是多少」必须有一份能被两边同时引用的数：卡片侧用它建 Shape，
     * 画板侧用它换算 px 半径送进矩形表。
     * [WotaShape.pill] 与 `CircleShape` 没有这一档：它们的半径恒等于**短边一半**，
     * 由注册点在量到实测尺寸之后现场算（送进表的是负数哨兵，见 camera 侧的 `frostResolveRadiusPx`）。
     */
    /** HUD 常驻小卡半径：统一到 token level6 = 16dp（原 14dp 不在官方 2/4/6/8/12/16/24/32 阶梯上）。 */
    val radiusCard: Dp = level6
    /** 浮层/次级卡半径：统一到 token level6 = 16dp（原 18dp）。 */
    val radiusLarge: Dp = level6
    val radiusSmall: Dp = level4
    val radiusMedium: Dp = level5

    /**
     * **件位圆角**（design-spec §4.2「按件定值」，float.json L328–L432；Top 8 #2 的四方共同契约，
     * 名字与值必须逐字一致）：HDS 是每类控件一个定值，不是档位制。
     *
     * ⚠ 圆角阶梯本身是 **2→32vp**（level1=2vp、每级 +2vp 至 24、level16=32vp，摘录里没有
     * level13/14/15——`tokens.json` 该组即权威，别写成「4→32vp」）。
     * 既有 radius* 档位一枚不删；HUD 常驻小卡按 §4.4 建议 2 仍走 14–16，不接这批件位档。
     *
     * ⚠ 原 `WotaShape.card: RoundedCornerShape(14)` 因与本枚撞名已按契约改为 Dp 24：
     * 要 Shape 就地写 `RoundedCornerShape(card)`（[com.wotagei.cam.ui.design.wotaCard] 的默认形参已是它）。
     */
    // 2026-12-21 全界面改造：件位圆角全部落回官方 token（§0.1 / 画布 04）：
    // 卡片/菜单 24（level7）、弹窗/半模态 32（sheet）、按钮 16（level6）、
    // chip/图标底板 8（level4）、勾选框 4（level2）。字段名保留，调用点零改动。
    val card = level7      // 大卡：相册卡/设置页卡片/弹层底板
    val dialog = sheet     // 弹窗/半模态：32vp 超大圆角
    val menu = level7      // 菜单/气泡：24vp
    val button = level6    // 按钮：16vp
    val chip = level4      // Chip/分段/轻提示：8vp
    val icon = level4      // 图标底板：8vp
    val check = level2     // 勾选框：4vp

    /** 胶囊：参考图顶栏读数、状态点、模式选中态全是全圆角 */
    val pill = RoundedCornerShape(percent = 50)

    /** 弹层/浮层与次级卡（16dp = radiusLarge；大卡/菜单/Chip 有各自的件位档，见上面那批 Dp） */
    val large = RoundedCornerShape(radiusLarge)

    /** 兼容上一轮命名，值收敛到新体系 */
    val small = RoundedCornerShape(radiusSmall)
    val medium = RoundedCornerShape(radiusMedium)
}

/**
 * 霜底板的**透光档位**（#84 步骤 2 · docs/plan/14 §二 那张定量表的落点）。
 *
 * 一张卡片能透多少光，不由观感说了算，由它承载的**最弱那级文字**说了算：
 * 合成色 = α·底板色 + (1−α)·底层内容，worst case 取最亮的背景（天空/白墙），门槛是 WCAG AA。
 * 那一节的表算出来只有两档可用（2026-10-02 按白基色+alpha 文字重测，worst case = 最亮背景）：
 *
 * | alpha | 透光 | textHi | textMid | textLo |
 * |---|---|---|---|---|
 * | 0xB3 | 29.8% | 5.71 ✅ | 3.72 ⚠ | 2.52 ❌ |
 * | 0xA6 | 34.9% | 4.80 ✅ | 3.24 ❌ | 2.30 ❌ |
 *
 * 所以**档位区间是死的**（0xA6 ~ 0xB3），比 0xA6 更透就连主文字都掉出 AA（0x99 档 textHi 只有 4.09）；
 * 而 `textLo`（次级标签）在半透底板上根本没有达标的一档 —— 历史欠账，14 号计划 §二 明令**不要**
 * 混进 #82/#84 顺手修。它的落点就是这里：承载 `textLo` 的那几颗（右下读数块的胶囊、AE 锁那颗）**本轮
 * 不接霜**，继续用 [WotaColor.hudScrim] 的实底，而不是给它们一档不合格的透光。
 */
enum class HudInkLevel {
    /** 只有 [WotaColor.textHi]（粗数值/主标签）与自带实底的选中态（accent 自己是不透明的） */
    PRIMARY,

    /** 出现 [WotaColor.textMid]、或 `rec`/`warn` 这类没进审计表的着色 */
    SECONDARY
}

/** [HudInkLevel] 对应的底板色不透明度（0..1，透光 = 1 − 它） */
private const val FROST_ALPHA_GUARDED = 0xB3 / 255f

/** 见 [FROST_ALPHA_GUARDED]：只容得下主文字的那一档，比它更透就出 AA */
private const val FROST_ALPHA_CLEAR = 0xA6 / 255f

/**
 * 「这张板承载什么文字」→「该用哪档透光」的**桥函数**（AGENTS.md 要的那种桥：配置进、行为出）。
 *
 * 它必须真的被调用：底板注册点只许把 [HudInkLevel] 送进矩形表这条路的最后一环（见
 * `ui.design.wotaHudCard`），不许在任何地方手写一个 alpha 字面量。
 * 测试侧钉的是这条桥本身——把 PRIMARY 那一条分支删掉（两档并成一档），
 * `theClearTierIsMoreTranslucentThanTheGuardedOne` 立刻红；把两档值挪出 0xA6~0xB3 区间，
 * `bothTiersStayInsideTheApprovedTranslucencyBand` 立刻红。
 */
fun frostScrimAlphaFor(ink: HudInkLevel): Float = when (ink) {
    HudInkLevel.PRIMARY -> FROST_ALPHA_CLEAR
    HudInkLevel.SECONDARY -> FROST_ALPHA_GUARDED
}

/**
 * 描边宽度：`wotaCard` 的高光边与融合连通体的描边共用一档。
 * 提到令牌前这个 1dp 在 Widgets.kt 与 LiquidMerge.kt 各写一遍（审查 S4-2 的可选项），
 * 两处一旦分叉，卡片边与腰边就不同粗。
 */
object WotaStroke {
    val hairline: Dp = 1.dp
}

/** 动效时长：FLUENT 档收尾 415ms（设计 v2.3，float/offset/durationMs 共用）；enter/interact/exit 为三档一致项 */
object WotaMotion {
    /**
     * 按压反馈不跟着放长：v2.3 起 press 槽位固定 [INTERACT_MS]（240ms），液态档走 press spring
     * （0.20/0.90，由 MotionSpec 消费）；此常量保留为兼容引用，值不再使用旧 120ms。
     */
    const val PRESS_MS = 240

    /** FLUENT 档收尾时长：设计 v2.3（2026-12-21）定稿 415ms，float / offset / durationMs 共用 */
    const val COMMIT_MS = 415
    const val ENTER_MS = 750

    /**
     * #81 第 5 条分级令牌（docs/plan/14 §一 定版数）：进场慢（[ENTER_MS]）／**项交互中**／**退出快**。
     * 目前只有 [com.wotagei.cam.ui.anim.MotionSpec] 的 `enter/interact/exit` 三档词汇表在读它们；
     * 各调用点按方向换用是 #81 第 6 条的编排批，还没做——在这之前除 enter 档外，既有动画时长不变。
     */
    const val INTERACT_MS = 240
    const val EXIT_MS = 180
}

/**
 * #81 第 3 条：全工程**唯一**的缓动曲线（S 型，一处定义，docs/plan/14 §一 定版数）。
 * 调用方一律引用这枚，不许自写 Easing（守卫见 MotionHygieneTest）。
 */
val WotaEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/** 触控命中区下限与录制键三态尺寸（80% 缩放后的值沿用上一轮结论） */
object WotaHit {
    val min: Dp = 48.dp
    val iconButton: Dp = 38.dp
    val iconGlyph: Dp = 19.dp
    val recordTouch: Dp = 50.dp
    val recordRing: Dp = 46.dp
    val recordDot: Dp = 34.dp
    val recordStop: Dp = 18.dp
}
