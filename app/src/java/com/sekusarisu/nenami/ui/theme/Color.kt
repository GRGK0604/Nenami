package com.sekusarisu.nenami.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * 主题颜色方案枚举
 *
 * 每种预设颜色包含亮色和暗色两套 MD3 ColorScheme。 DYNAMIC 表示使用系统壁纸动态取色（仅 Android 12+）。
 */
enum class ThemeColor(
        val key: String,
        val seedColor: Color,
        val lightScheme: ColorScheme?,
        val darkScheme: ColorScheme?
) {
    /** 动态壁纸取色（Android 12+） */
    DYNAMIC(key = "dynamic", seedColor = Color(0xFF006B5E), lightScheme = null, darkScheme = null),

    /** 青绿 — 默认 */
    TEAL(
            key = "teal",
            seedColor = Color(0xFF006B5E),
            lightScheme = tealLightScheme,
            darkScheme = tealDarkScheme
    ),

    /** 蓝色 */
    BLUE(
            key = "blue",
            seedColor = Color(0xFF1565C0),
            lightScheme = blueLightScheme,
            darkScheme = blueDarkScheme
    ),

    /** 紫色 */
    PURPLE(
            key = "purple",
            seedColor = Color(0xFF7B1FA2),
            lightScheme = purpleLightScheme,
            darkScheme = purpleDarkScheme
    ),

    /** 粉色 */
    PINK(
            key = "pink",
            seedColor = Color(0xFFC2185B),
            lightScheme = pinkLightScheme,
            darkScheme = pinkDarkScheme
    ),

    /** 橙色 */
    ORANGE(
            key = "orange",
            seedColor = Color(0xFFE65100),
            lightScheme = orangeLightScheme,
            darkScheme = orangeDarkScheme
    ),

    /** 绿色 */
    GREEN(
            key = "green",
            seedColor = Color(0xFF2E7D32),
            lightScheme = greenLightScheme,
            darkScheme = greenDarkScheme
    ),

    /** 红色 (Material Theme Builder) */
    RED(
            key = "red",
            seedColor = Color(0xFF8F4C38),
            lightScheme = redLightScheme,
            darkScheme = redDarkScheme
    ),

    /** 橄榄绿 (Material Theme Builder) */
    GREEN_MTB(
            key = "green_mtb",
            seedColor = Color(0xFF4C662B),
            lightScheme = greenMtbLightScheme,
            darkScheme = greenMtbDarkScheme
    ),

    /** 靛蓝 (Material Theme Builder) */
    BLUE_MTB(
            key = "blue_mtb",
            seedColor = Color(0xFF415F91),
            lightScheme = blueMtbLightScheme,
            darkScheme = blueMtbDarkScheme
    ),

    /** 金黄 (Material Theme Builder) */
    YELLOW(
            key = "yellow",
            seedColor = Color(0xFF6D5E0F),
            lightScheme = yellowLightScheme,
            darkScheme = yellowDarkScheme
    );

    companion object {
        /** 根据 key 字符串获取对应枚举，找不到则返回 DYNAMIC */
        fun fromKey(key: String): ThemeColor = entries.find { it.key == key } ?: DYNAMIC
    }
}
