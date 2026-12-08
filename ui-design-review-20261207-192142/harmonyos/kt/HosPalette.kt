package com.wotagei.cam.ui.design.hos

import androidx.compose.ui.graphics.Color

/**
 * 全局色板 · 官方语义色（design-guides/color + dark-mode）。
 *
 * 落地规则：
 * - 选中/开关/滑块等“强调”一律 brand；录制与危险用 warning；次警示用 alert。
 * - 深色层级靠明度差，不靠投影；同色相只调明度。
 * - 文本三级：primary / secondary(66%) / tertiary(40%)。
 */
object HosPalette {
    // 语义色（浅色 / 深色）
    val brandLight = Color(0xFF0A59F7)
    val brandDark = Color(0xFF1F71FF)
    val warning = Color(0xFFE84026)
    val alert = Color(0xFFED6F21)
    val confirm = Color(0xFF64BB5C)

    // 深色底与卡片（明度阶梯）
    val bg = Color(0xFF000000)
    val surface = Color(0xFF1A1A1A)
    val surfaceHigh = Color(0xFF262626)
    val surfaceHigher = Color(0xFF2E2E2E)
    val divider = Color(0xFF3A3A3A)

    // 文本三级
    val textPrimary = Color(0xFFFFFFFF)
    val textSecondary = Color(0xFFFFFFFF).copy(alpha = 0.66f)
    val textTertiary = Color(0xFFFFFFFF).copy(alpha = 0.40f)

    /** 当前产品使用的强调色（深色主题） */
    val accent = brandDark

    /** 录制中/危险 */
    val record = warning

    /** 选中态的浅底（brand 18%） */
    val accentWash = brandDark.copy(alpha = 0.18f)
}
