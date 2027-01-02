package com.pdfmaster.docs.data

import kotlinx.serialization.Serializable

/** Light or dark. Independent of the color theme: every theme has both. */
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** The color themes to choose from. The names are stored, so they must not change. */
enum class ColorTheme(val title: String) {
    CLASSIC("Classic Blue"), AURORA("Aurora Violet"), OCEAN("Ocean Blue"), SUNSET("Sunset Rose"), EMERALD("Emerald Dream"),
    ARCTIC("Arctic Ice"), COSMIC("Cosmic Indigo"), GRAPHITE("Graphite Luxe"), CUSTOM("Custom"),
}

/**
 * What a user picks for the custom theme. Only the hue and strength of a color are taken from here; how light or dark it
 * becomes is decided by the theme, so that text stays readable with every choice.
 */
@Serializable
data class CustomColors(
    val primary: Int = 0xFF6D4DF2.toInt(),
    val secondary: Int = 0xFF2F8CF0.toInt(),
    val background: Int = 0xFFB9A6F5.toInt(),
    val tint: Int = 0xFFC9BEFA.toInt(),
    /** The two lights of the background. */
    val glowA: Int = 0xFFA78BFA.toInt(),
    val glowB: Int = 0xFF7FB2FF.toInt(),
    /** From 0, dense, to 1, clear. */
    val clear: Float = 0.5f,
)

/** Everything that decides how the app looks. */
@Serializable
data class Look(val mode: ThemeMode = ThemeMode.SYSTEM, val theme: ColorTheme = ColorTheme.CLASSIC, val custom: CustomColors = CustomColors(), val solid: Boolean = false)
