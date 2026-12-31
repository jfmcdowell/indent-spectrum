package dev.indentspectrum

import com.intellij.openapi.editor.DefaultLanguageHighlighterColors
import com.intellij.openapi.editor.colors.ColorKey
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.fileTypes.PlainSyntaxHighlighter
import com.intellij.openapi.options.colors.AttributesDescriptor
import com.intellij.openapi.options.colors.ColorDescriptor
import com.intellij.openapi.options.colors.ColorSettingsPage
import java.awt.Color
import kotlin.math.pow
import kotlin.math.roundToInt

internal const val DEFAULT_CUSTOM = "58FF465D, 305CB4FF, 3038DAC4, 30AFD96A, 30FFC35C, 30FF8299, 30BC91FF"

internal data class SpectrumColors(
    val levels: List<Color>,
    val mixed: Color,
    val guides: List<Color> = levels,
) {
    fun emphasized(multiplier: Double): SpectrumColors {
        val factor = multiplier.coerceIn(1.0, 4.0)
        return copy(levels = levels.map { it.scaled(factor) }, guides = guides.map { it.scaled(factor) })
    }
}

internal fun parseArgb(source: String): Color? {
    val argb = source.trim()
    if (argb.length != 8 || argb.startsWith('+')) return null
    return Color(argb.toUIntOrNull(16)?.toInt() ?: return null, true)
}

internal fun parsePalette(source: String): SpectrumColors? {
    val colors = source.split(',').map { parseArgb(it) ?: return null }
    if (colors.size < 3) return null
    return SpectrumColors(colors.drop(1), colors.first())
}

private val lagoon = checkNotNull(parsePalette(DEFAULT_CUSTOM))
private val ember = checkNotNull(parsePalette("58FF465D, 32FF9966, 32E870A4, 32A283FF, 325DB8DE"))

private object SchemeColors {
    val levels = lagoon.levels.mapIndexed { index, color ->
        ColorKey.createColorKey("INDENT_SPECTRUM_LEVEL_${index + 1}", color)
    }
    val mixed = ColorKey.createColorKey("INDENT_SPECTRUM_MIXED", lagoon.mixed)
}

private object ThemeColors {
    // Catppuccin and other schemes can supply dedicated rainbow indent attributes.
    private val guides = (0..15).map { TextAttributesKey.find("INDENT_GUIDES_RAINBOW_COLOR$it") }
    private val syntax = listOf(
        DefaultLanguageHighlighterColors.NUMBER,
        DefaultLanguageHighlighterColors.CLASS_NAME,
        DefaultLanguageHighlighterColors.STRING,
        DefaultLanguageHighlighterColors.OPERATION_SIGN,
        DefaultLanguageHighlighterColors.FUNCTION_DECLARATION,
        DefaultLanguageHighlighterColors.KEYWORD,
    )

    fun resolve(scheme: EditorColorsScheme): SpectrumColors {
        fun accents(keys: List<TextAttributesKey>) = keys.mapNotNull { scheme.getAttributes(it)?.foregroundColor }
            .filter { it.alpha > 0 && it.rgb != scheme.defaultBackground.rgb }
            .distinctBy { it.rgb }
        val levels = accents(guides).takeIf { it.size >= 2 }
            ?: accents(syntax).takeIf { it.size >= 2 }
            ?: return lagoon
        return SpectrumColors(levels.map { it.tint(38) }, lagoon.mixed)
    }

    private fun Color.tint(alpha: Int) = Color(red, green, blue, alpha)
}

internal fun SpectrumOptions.colors(scheme: EditorColorsScheme): SpectrumColors {
    val base = when (palette) {
        Palette.THEME -> ThemeColors.resolve(scheme)
        Palette.PASTEL -> lagoon
        Palette.CLASSIC -> ember
        Palette.CUSTOM -> parsePalette(customPalette) ?: lagoon
        Palette.SCHEME -> SpectrumColors(
            SchemeColors.levels.mapIndexed { index, key -> scheme.getColor(key) ?: lagoon.levels[index] },
            scheme.getColor(SchemeColors.mixed) ?: lagoon.mixed,
        )
    }
    val background = scheme.defaultBackground
    val light = background.red + background.green + background.blue >= 3 * 128
    val fixed = if (indicatorStyle.lines && fixedGuideColor) parseArgb(guideColor) else null
    val boost = indicatorStyle.lines && (base === lagoon || palette == Palette.CLASSIC || palette == Palette.THEME)
    return base.withOpacity(opacity, light, boost, fixed)
}

private fun Color.scaled(factor: Double): Color {
    val strength = (alpha * factor).roundToInt().coerceIn(0, 255)
    return Color((rgb and 0xFFFFFF) or (strength shl 24), true)
}

internal fun SpectrumColors.withOpacity(
    slider: Int,
    light: Boolean,
    boostLines: Boolean = false,
    fixed: Color? = null,
): SpectrumColors {
    val gain = 2.0.pow(slider.coerceIn(-100, 100) / 50.0)
    val bandGain = gain * (if (light) 1.25 else 1.0)
    val backgrounds = levels.map { it.scaled(bandGain) }
    // Boost built-in thin guides independently. Honor explicit custom and scheme alpha.
    val strokes = when {
        fixed != null -> listOf(fixed.scaled(gain))
        boostLines -> levels.map { it.scaled(bandGain * 3) }
        else -> backgrounds
    }
    return SpectrumColors(backgrounds, mixed.scaled(gain), strokes)
}

internal class SpectrumColorSettingsPage : ColorSettingsPage {
    override fun getDisplayName() = "Indent Spectrum"
    override fun getIcon() = null
    override fun getHighlighter() = PlainSyntaxHighlighter()
    override fun getAttributeDescriptors() = emptyArray<AttributesDescriptor>()
    override fun getAdditionalHighlightingTagToDescriptorMap() = null

    private val entries = SchemeColors.levels.mapIndexed { index, key -> "Level ${index + 1}" to key } +
        ("Mixed tabs and spaces" to SchemeColors.mixed)

    override fun getColorDescriptors() = entries.map { (label, key) ->
        ColorDescriptor(label, key, ColorDescriptor.Kind.BACKGROUND_WITH_TRANSPARENCY)
    }.toTypedArray()

    override fun getAdditionalHighlightingTagToColorKeyMap() =
        entries.mapIndexed { i, (_, key) -> "band$i" to key }.toMap()

    override fun getDemoText() = entries.mapIndexed { i, (label, _) ->
        "<band$i>    </band$i> $label"
    }.joinToString("\n")
}
