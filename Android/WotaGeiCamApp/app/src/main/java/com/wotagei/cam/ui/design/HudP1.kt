package com.wotagei.cam.ui.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 录制页 HUD 专用 token（2026-12-21 全界面改造 P1-A）。
 *
 * 口径优先级（handoff §8.2）：§9 动效 > §0 全局视觉 > Pixso 画布（具体） > 规范其它章节 > xplat > 旧资料。
 * 本文件**只新增**，不改 [WotaColor]/[WotaShape]/[WotaDock]/[WotaStarRing] 的既有值；
 * 需要复用几何时直接读 P0 的 [WotaDock.metrics] 与 [WotaStarRing.spec]。
 *
 * 登记的画布 / token 偏差（详见 P1-A 交付报告）：
 * 1. 顶栏 4 钮在画布 05 是 `r10`，官方圆角 8 档（2/4/6/8/12/16/24/32）里没有 10：
 *    默认取最近档 [WotaShape.level5]=12vp，画布原值登记在 [HudTopButtonSpec.canvasCorner]（10）。
 * 2. 工具胶囊 87 是 `r20`，同样不在官方 8 档内：按画布原值保留 20vp（[WotaToolCapsuleSpec.corner]），登记待确认。
 * 3. 行星直径沿用 P0 [WotaStarRing.spec] = 56（画布 05/22 实际绘制 52 的差异已由 P0 登记，可配置）。
 * 4. 40×40 圆钮与 48vp 最小命中区冲突：组件用外层命中盒包住可视件（见 HudP1Widgets.kt），
 *    几何常量仍按画布 40/18/9/24/63 保留。
 * 5. 轨道圆钮的实底 `#0A0A0A` / 裸文字读数不上玻璃（画布 05 与 §0.2 的例外，已登记）。
 */
object HudP1Colors {
    /** 左右轨道圆钮实底（画布 05：`#0a0a0a`） */
    val railCircle: Color = Color(0xFF0A0A0A)

    /** 轨道标签 / 顶栏图标 / 读数标签（画布 05：`#a6a6a6`，约等于 [WotaColor.textMid]） */
    val textMid: Color = Color(0xFFA6A6A6)

    /** 读数主值 / 标签高亮用的纯白 */
    val white: Color = Color.White
}

/**
 * 左右工具列单件规格（画布 05 §1.2）：
 * 圆钮 40×40 + 18 图标 + 圆下 3dp + 9sp 名称小字；6 件步长 63（40 + 3 + 12 行高 + 8 间隙）。
 *
 * [pitch] 是画布直接给出的整元素节距；[labelLineHeight] 取 12（9sp 标签行高），
 * 因此 Standard 满足 `pitch = button + dotGap + labelLineHeight + itemGap` = 63。
 * 小字/圆钮颜色：实底 #0A0A0A、白 18% 1vp 描边、图标白 92%、标签 #A6A6A6。
 */
@Immutable
data class HudRailSpec(
    val button: Dp = 40.dp,
    val icon: Dp = 18.dp,
    val label: TextUnit = 9.sp,
    val dotGap: Dp = 3.dp,
    val itemGap: Dp = 8.dp,
    val edgeInset: Dp = 24.dp,
    val pitch: Dp = 63.dp,
    val circleFill: Color = HudP1Colors.railCircle,
    val borderAlpha: Float = 0.18f,
    val iconTint: Color = Color.White.copy(alpha = 0.92f),
    val labelColor: Color = HudP1Colors.textMid,
    val labelLineHeight: TextUnit = 12.sp,
    /** 选中态（画布未画；按 §5 P1-A 默认：brand 18% 底 + brand 55% 边） */
    val selectedFillAlpha: Float = 0.18f,
    val selectedBorderAlpha: Float = 0.55f,
) {
    companion object {
        val Standard = HudRailSpec()

        /**
         * 紧凑档（短屏横屏用，可配置）：画布给定的 36dp / 8sp / 50 节距；
         * 其余为满足 50 = 36 + 2 + 10 + 2 的派生默认值（icon 16、edgeInset 20），登记待确认。
         */
        val Compact = HudRailSpec(
            button = 36.dp,
            icon = 16.dp,
            label = 8.sp,
            dotGap = 2.dp,
            itemGap = 2.dp,
            edgeInset = 20.dp,
            pitch = 50.dp,
            labelLineHeight = 10.sp,
        )

        /**
         * 紧凑手机横屏（可用带高约 300dp）：30dp 圆钮 / 14dp 图标 / 7sp 标签 / 43dp 节距，
         * 6 项总高 6×(30+1+9)+5×4=260dp，在带内上下留出呼吸区而非塞满。
         */
        val Mini = HudRailSpec(
            button = 30.dp,
            icon = 14.dp,
            label = 7.sp,
            dotGap = 1.dp,
            itemGap = 4.dp,
            edgeInset = 16.dp,
            pitch = 43.dp,
            labelLineHeight = 9.sp,
        )

        /**
         * 录制页与编辑页共享的精密对称轨规格（唯一真源）：
         * - 平板大屏（[tallScreen] = true）：[Standard]（40dp 圆钮，步距 63dp = 3 × 21dp）；
         * - 手机横屏（[tallScreen] = false）：29dp 圆钮 + 1.5dp 间隙 + 9.5sp 标签 + 2dp 项间距 = 精确 42dp 步距（3 × 14dp），
         *   确保俯仰仪下方 6 颗圆钮全部完整可见不裁切，且与 GCD 细网格主格（3×3）零误差对齐。
         */
        fun unifiedFor(tallScreen: Boolean): HudRailSpec = if (tallScreen) {
            Standard
        } else {
            HudRailSpec(
                button = 29.dp,
                icon = 14.dp,
                label = 8.sp,
                dotGap = 1.5.dp,
                itemGap = 2.dp,
                edgeInset = 14.dp,
                pitch = 42.dp,
                labelLineHeight = 9.5.sp,
            )
        }
    }
}

/**
 * 按实际可用宽高动态计算 Dock 视觉比例（相对画布 05 的 334×88dp）：
 * - 高度基准：屏高/900，下限 0.62（保证 56dp 左右的操作高度与星环可辨），上限 1；
 * - 宽度基准：横屏不超过可用宽 42%，竖屏不超过 76%（334 基准），避免长屏/窄屏撑满；
 * - 两者取小后钳在 0.58..1：手机横屏 800×360 → 0.62（约 207×55dp），设计基准 1600×900 → 1（334×88dp）。
 * 不改变 WotaDock.metrics 常量，只影响短屏渲染期的等比几何；字体/命中区在组件内补偿保持可读可点。
 */
fun dockScaleFor(widthDp: Float, heightDp: Float): Float {
    if (widthDp <= 0f || heightDp <= 0f) return 1f
    val landscape = widthDp >= heightDp
    val byHeight = (heightDp / 900f).coerceIn(0.62f, 1f)
    val maxWidth = widthDp * if (landscape) 0.42f else 0.76f
    val byWidth = maxWidth / 334f
    return minOf(byHeight, byWidth).coerceIn(0.58f, 1f)
}

/**
 * 按可用带高和条目数动态选轨道规格：优先 Standard，其次 Compact，最后 Mini；
 * 只有内容总高 ≤ 带高 86% 才采用该档，保证轨道上下留出自然空隙，不靠滚动或贴边塞满。
 */
fun railSpecFor(bandHeightDp: Int, itemCount: Int): HudRailSpec {
    if (itemCount <= 0) return HudRailSpec.Standard
    fun fits(spec: HudRailSpec): Boolean {
        val itemH = spec.button.value + spec.dotGap.value + spec.labelLineHeight.value
        val total = itemCount * itemH + (itemCount - 1) * spec.itemGap.value
        return total <= bandHeightDp * 0.86f
    }
    return when {
        fits(HudRailSpec.Standard) -> HudRailSpec.Standard
        fits(HudRailSpec.Compact) -> HudRailSpec.Compact
        else -> HudRailSpec.Mini
    }
}

/** 当前容器选用的轨道规格（短屏 Compact / 高屏 Standard）；未提供时回退 Standard。 */
val LocalHudRailSpec = androidx.compose.runtime.compositionLocalOf { HudRailSpec.Standard }

/** 当前屏幕的读数规格（短屏紧凑 8/12sp / 高屏画布 9/15sp）；未提供时回退画布默认。 */
val LocalHudReadoutSpec = androidx.compose.runtime.compositionLocalOf { HudReadoutSpec() }

/**
 * 顶栏 4 钮（画布 05 §1.1）：32×32，图标 14，圆角画布 r10（token 取 [WotaShape.level5]=12），
 * 常态白 8% 底 + 白 18% 1vp 边，图标 #A6A6A6；按钮视觉间距 16（命中盒 48 时正好由 48−32=16 得到）。
 * 选中态：brand 18% 底 + brand 55% 边（画布未画，可选参数）。
 */
@Immutable
data class HudTopButtonSpec(
    val size: Dp = 32.dp,
    /** 实际用于绘制圆角的 token：官方 8 档里最接近 r10 的是 level5 = 12vp */
    val corner: Dp = WotaShape.level5,
    /** 画布原值 r10 的登记位（不参与绘制；若主上拍板保留 10，改这里并同步 [corner]） */
    val canvasCorner: Dp = 10.dp,
    val fillAlpha: Float = 0.08f,
    val borderAlpha: Float = 0.18f,
    val icon: Dp = 14.dp,
    val iconTint: Color = HudP1Colors.textMid,
    val gap: Dp = 16.dp,
    val selectedFillAlpha: Float = 0.18f,
    val selectedBorderAlpha: Float = 0.55f,
) {
    companion object {
        val Default = HudTopButtonSpec()
    }
}

/**
 * 顶栏 4 钮的顺序（画布 05 底部注：提示（站位提示）/ 线（站位线）/ 分屏 / 设置）。
 * 只给 token 化的顺序 id，图标与业务回调由 P1-B 在渲染层绑定。
 */
object HudTopBar {
    const val buttonCount: Int = 4
    val button: HudTopButtonSpec = HudTopButtonSpec.Default
    val order: List<String> = listOf("stanceHint", "stanceLine", "split", "settings")
}

/**
 * 右下读数（画布 05 §1.4）：裸文字无底；标签 9sp #A6A6A6，值 15sp 白（等宽）。
 * 宽屏 3 列 × 2 行共 6 项（列距 139、行距 51、标签→值 4、行间 15），窄屏列数自适应可配。
 * `label 12 + labelToValueGap 4 + value 20 + rowGap 15 = rowPitch 51`。
 */
@Immutable
data class HudReadoutSpec(
    val label: TextUnit = 9.sp,
    val labelLineHeight: TextUnit = 12.sp,
    val value: TextUnit = 15.sp,
    val valueLineHeight: TextUnit = 20.sp,
    val labelToValueGap: Dp = 4.dp,
    val rowGap: Dp = 15.dp,
    val rowPitch: Dp = 51.dp,
    val columnPitch: Dp = 139.dp,
    val wideColumns: Int = 3,
    val wideRows: Int = 2,
    val narrowColumns: Int = 2,
    val itemCount: Int = 6,
    val labelColor: Color = HudP1Colors.textMid,
    val valueColor: Color = WotaColor.textHi,
) {
    companion object {
        /** 录制页与编辑页 GCD 细网格共享的读数字号规格（手机横屏总高 ≤ 28dp = 2×14dp；平板 ≤ 42dp = 2×21dp）。 */
        fun unifiedFor(tallScreen: Boolean): HudReadoutSpec = if (tallScreen) {
            HudReadoutSpec()
        } else {
            HudReadoutSpec(
                label = 8.5.sp,
                labelLineHeight = 10.5.sp,
                value = 12.5.sp,
                valueLineHeight = 15.sp,
                labelToValueGap = 1.5.dp,
                rowGap = 7.dp,
                rowPitch = 28.dp,
            )
        }
    }
}

/**
 * Dock 侧槽（画布 05 §1.5）：64×48 r24，白 10% 底 + 白 16% 1vp 边；槽内主标 10sp 白、副标 7sp #A6A6A6。
 * 相册缩略图栈：30×16 r4 #ED6F21@0.45 + 白 28% 边，上面叠 30×7 r4 #1F71FF@0.40。
 * 几何直接复用 [WotaDock.metrics]（不改值）。
 */
object HudDockSlotSpec {
    val width: Dp get() = WotaDock.metrics.sideSlotWidth
    val height: Dp get() = WotaDock.metrics.sideSlotHeight
    val corner: Dp get() = WotaDock.metrics.sideSlotCorner
    val cornerToken: Dp get() = WotaShape.level7

    const val FILL_ALPHA: Float = 0.10f
    const val BORDER_ALPHA: Float = 0.16f
    val fill: Color = Color.White.copy(alpha = FILL_ALPHA)
    val border: Color = Color.White.copy(alpha = BORDER_ALPHA)

    val label: TextUnit = 10.sp
    val labelColor: Color = WotaColor.textHi
    val subLabel: TextUnit = 7.sp
    val subLabelColor: Color = HudP1Colors.textMid

    val galleryCard: Color = WotaColor.alert.copy(alpha = 0.45f)
    val galleryTop: Color = WotaColor.brand.copy(alpha = 0.40f)
    val galleryBorder: Color = Color.White.copy(alpha = 0.28f)
    val galleryCardWidth: Dp = 30.dp
    val galleryCardHeight: Dp = 16.dp
    val galleryCardCorner: Dp = 4.dp
    val galleryTopHeight: Dp = 7.dp
}

/**
 * 星环动效常量（画布 22《录制键 · 行星环运转动画帧》参数表 + 05 静态几何）。
 *
 * 静态几何全部读 P0 [WotaStarRing.spec]（环 88 / 环宽 3 / 缺口 24° / 行星 56 可配置 /
 * 外轨道 112×30 / 光晕 90 / 最多 2 层 / 起录扩散 420ms）；画布 22 的动画参数叠在 05 的尺寸上：
 * - 待机 12s/圈、录制 4s/圈，顺时针；卫星直径 6.8；环倾角 24°；内轨道 88×20（22 的第二层，1vp @22%）；
 * - 行星呼吸 ±2%、周期 4s；起录扩散 1 次 420ms；停录后 160ms 环速归零（[stopSettleMs] 仅登记，
 *   P1-A 的旋转用 keyframes 连续插值，160ms 缓停待 P1-C 真机验收时接）；
 * - 减少动效：画布 22 写“仅保留呼吸，环静止”，而 §5 P1-A 口径为「PLAIN/reduced 静态门控」；
 *   本组件按 §5 在 PLAIN 与 reduced（durationMs==0）全静态，差异登记待确认。
 * - 画布 22 的轨道是 96×26，05 是 112×30；默认取 05 + P0 RingSpec 的 112×30，差异登记。
 */
object StarRingMotion {
    const val idlePeriodMs: Int = 12_000
    const val recordingPeriodMs: Int = 4_000
    const val satelliteDiameter: Float = 6.8f
    const val tiltDeg: Float = 24f
    const val breathScale: Float = 0.02f
    const val breathPeriodMs: Int = 4_000
    const val burstMs: Int = 420
    const val stopSettleMs: Int = 160

    /** 画布 22 第二层内轨道：88×20、1vp、橙 22% */
    const val innerOrbitAlpha: Float = 0.22f
    /** 进度未满时蓝环的底轨透明度（在 brand 90% 上再乘） */
    const val ringTrackAlpha: Float = 0.22f

    val orbitStroke: Dp = 2.dp
    val innerOrbitStroke: Dp = 1.dp
    val innerOrbitWidth: Dp = 88.dp
    val innerOrbitHeight: Dp = 20.dp
    val highlightDiameter: Dp = 14.dp

    /**
     * Canvas 边长：容纳 112×30 轨道按 24° 倾斜后的外接盒（约 114.5×73）、90 光晕、
     * 88 环与最大 420ms 扩散环（环半径 44 → 画布半径 60，直径 120）。
     * 该 Canvas 用 requiredSize 叠在 50dp 命中盒中央，不参与布局占位。
     */
    val canvasSize: Dp = 120.dp

    /** 蓝环：#1F71FF @ 90%（05 dock-ring 3vp；22 蓝环描边 35% 为未录制帧的淡态，默认用 05 的 90%） */
    val ringColor: Color = WotaColor.brand.copy(alpha = 0.90f)

    /** 外轨道：#ED6F21 @ 50% 2vp（05 dock-orbit） */
    val orbitColor: Color = WotaColor.alert.copy(alpha = 0.50f)
    val innerOrbitColor: Color = WotaColor.alert.copy(alpha = innerOrbitAlpha)

    /** 光晕：#1F71FF @ 14%（05 dock-halo 90×90） */
    val haloColor: Color = WotaColor.brand.copy(alpha = 0.14f)

    /** 行星：#E84026 实心圆；高光：白 25% 14×14 */
    val planetColor: Color = WotaColor.rec
    val planetHighlightColor: Color = Color.White.copy(alpha = 0.25f)

    /** 卫星：#ED6F21（直径 6.8，位于外轨道上） */
    val satelliteColor: Color = WotaColor.alert

    // ---- 以下几何/时长直接派生自 P0 WotaStarRing.spec（不复制数值） ----
    val planetDiameter: Dp get() = WotaStarRing.spec.planetDiameter
    val ringDiameter: Dp get() = WotaStarRing.spec.ringDiameter
    val ringStroke: Dp get() = WotaStarRing.spec.ringStroke
    val gapDegrees: Float get() = WotaStarRing.spec.gapDegrees
    val orbitWidth: Dp get() = WotaStarRing.spec.orbitWidth
    val orbitHeight: Dp get() = WotaStarRing.spec.orbitHeight
    val haloDiameter: Dp get() = WotaStarRing.spec.haloDiameter
    val burstDurationMs: Int get() = WotaStarRing.spec.burstDurationMs
    val maxLayers: Int get() = WotaStarRing.spec.maxLayers
}

/**
 * 87《工具胶囊 · 三种主题》的效果栈枚举（只改效果，不改布局与结构；默认 [Quality]）。
 * 对应画布：无效果（不启用模糊与玻璃，省电档）/ 基础级（原生模糊 BACKGROUND_BLUR(4)）/
 * 质量级（液态玻璃 GLASS(8)）。**P1-A 只做视觉与参数，不接 GL / 原生模糊**；
 * 设置页「工具胶囊主题」项留设置页子块，录制页 05 的 40 圆钮不套本组件。
 */
enum class WotaToolCapsuleTheme {
    None,
    Base,
    Quality;

    companion object {
        val Default: WotaToolCapsuleTheme = Quality
    }
}

/**
 * 工具胶囊 87 规格：96×40 r20；常态白 7% + 白 12% 1vp 边；选中 brand 18% + brand 55% 1vp 边；
 * 文字 11sp 白。三主题的效果栈参数也登记在此（[BASE_BLUR_DP] 与 [QUALITY_*]），
 * 由设置页 / GL 侧后续消费，本块不接线。
 *
 * r20 不在官方圆角 8 档内（2/4/6/8/12/16/24/32），按画布原值保留并登记待确认。
 */
object WotaToolCapsuleSpec {
    val width: Dp = 96.dp
    val height: Dp = 40.dp
    val corner: Dp = 20.dp
    val textSize: TextUnit = 11.sp
    val textLineHeight: TextUnit = 15.sp

    const val REST_FILL_ALPHA: Float = 0.07f
    const val REST_BORDER_ALPHA: Float = 0.12f
    const val SELECTED_FILL_ALPHA: Float = 0.18f
    const val SELECTED_BORDER_ALPHA: Float = 0.55f

    val restFill: Color = Color.White.copy(alpha = REST_FILL_ALPHA)
    val restBorder: Color = Color.White.copy(alpha = REST_BORDER_ALPHA)
    val selectedFill: Color = WotaColor.brand.copy(alpha = SELECTED_FILL_ALPHA)
    val selectedBorder: Color = WotaColor.brand.copy(alpha = SELECTED_BORDER_ALPHA)

    // ---- 三主题效果栈（画布 87；仅参数登记，无 GL / 原生模糊接线） ----
    /** 基础级：原生模糊 BACKGROUND_BLUR(4) */
    const val BASE_BLUR_DP: Float = 4f

    /** 质量级：GLASS(8) lightIntensity .8 · refraction .8 · depth 20 · splay .2 · lightAngle −45° */
    const val QUALITY_LIGHT_INTENSITY: Float = 0.8f
    const val QUALITY_REFRACTION: Float = 0.8f
    const val QUALITY_DEPTH: Float = 20f
    const val QUALITY_SPLAY: Float = 0.2f
    const val QUALITY_LIGHT_ANGLE_DEG: Float = -45f

    /** 默认主题＝质量级（画布 87 / 03 设置项口径） */
    val defaultTheme: WotaToolCapsuleTheme = WotaToolCapsuleTheme.Default
}
