package dev.indentspectrum

import com.intellij.openapi.editor.colors.EditorColorsScheme
import java.awt.Color
import kotlin.test.Test

class IndicatorColorsTest {
    private val dark = stub<EditorColorsScheme> { name, _ ->
        if (name == "getDefaultBackground") Color.BLACK else error(name)
    }

    @Test
    fun narrowGuidesBoostBuiltInColorsWithoutChangingMixedOpacity() {
        val options = SpectrumOptions(palette = Palette.PASTEL)
        val bands = options.colors(dark)
        val lines = options.copy(indicatorStyle = IndicatorStyle.LINES).colors(dark)
        check(lines.levels == bands.levels)
        check(lines.guides.first().alpha == 3 * bands.levels.first().alpha)
        check(lines.mixed == bands.mixed)
        check(options.copy(opacity = 50).colors(dark).mixed.alpha == 2 * bands.mixed.alpha)
    }

    @Test
    fun fixedGuidesRespectOpacityWithoutChangingBands() {
        val options = SpectrumOptions(
            palette = Palette.PASTEL,
            indicatorStyle = IndicatorStyle.BOTH,
            fixedGuideColor = true,
            guideColor = "400000FF",
            opacity = 50,
            highlightActiveIndent = true,
            activeOpacity = 2.5,
        )
        val colors = options.colors(dark)
        check(colors.guides.single() == Color(0, 0, 255, 128))
        check(colors.levels == options.copy(fixedGuideColor = false).colors(dark).levels)
        val active = options.paintFrame(1, emptyMap(), colors).activeColors
        check(active.guides.single().alpha == 255)
        check(active.levels.first().alpha == 240)
        check(options.copy(guideColor = "00000000").colors(dark).guides.single().alpha == 0)
    }

    @Test
    fun customLinePaletteRetainsExplicitAlpha() {
        val options = SpectrumOptions(
            palette = Palette.CUSTOM,
            indicatorStyle = IndicatorStyle.LINES,
            customPalette = "50FF0000, 2000FF00, 00000000",
        )
        val colors = options.colors(dark)
        check(colors.levels.map { it.alpha } == listOf(32, 0))
        check(colors.guides == colors.levels)
        check(parseArgb("+0000000") == null)
        check(parseArgb("100000000") == null)
    }
}
