package dev.indentspectrum

import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.editor.colors.TextAttributesKey
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.util.xmlb.XmlSerializer
import java.awt.Color
import kotlin.test.Test

class SettingsTest {
    @Test
    fun settingsSurviveXmlRoundTrip() {
        val options = SpectrumOptions(
            enabled = false, palette = Palette.CUSTOM, opacity = -37, highlightActiveIndent = true,
            includedFileTypes = "*.js;*.ts", highlightMixed = true,
            indicatorStyle = IndicatorStyle.BOTH, lineWidth = 3, activeLineWidth = 5, activeOpacity = 1.75,
            fixedGuideColor = true, guideColor = "804422FF",
            includedLanguages = "TypeScript;JavaScript", excludedHighlightLanguages = "TSX",
        )
        val decoded = XmlSerializer.deserialize(XmlSerializer.serialize(options), SpectrumOptions::class.java)
        check(decoded == options)
        check(decoded.acceptsFileType("index.JS") && !decoded.acceptsFileType("index.txt"))
    }

    @Test
    fun previousPaletteLabelsLoadWithStraightEdges() {
        for ((label, title) in mapOf("Pastel" to "Lagoon", "Classic" to "Ember")) {
            val xml = org.jdom.Element("SpectrumOptions")
            fun option(name: String, value: String) {
                xml.addContent(org.jdom.Element("option").setAttribute("name", name).setAttribute("value", value))
            }
            option("palette", label)
            option("cornerRadius", "5")
            option("indicatorStyle", "LINES")
            option("formatterAware", "true")
            option("errorsOnly", "true")
            option("checkMixed", "true")
            val loaded = XmlSerializer.deserialize(xml, SpectrumOptions::class.java)
            check(loaded.indicatorStyle == IndicatorStyle.LINES && loaded.activeOpacity == 2.0)
            check(loaded.palette.title == title && !loaded.highlightMixed)
            check(
                XmlSerializer.serialize(loaded).getChildren("option").none {
                    it.getAttributeValue("name") ==
                        "cornerRadius"
                },
            )
        }
    }

    @Test
    fun filtersAndDefaults() {
        val options = SpectrumOptions()
        check(options.enabled && options.highlightEmptyLines && !options.highlightReadOnly)
        check(!options.highlightActiveIndent)
        check(supportsEditor(EditorKind.MAIN_EDITOR) && !supportsEditor(EditorKind.DIFF))
        check(!options.copy(excludedHighlightLanguages = "DjangoTemplate").allowsLanguage("DjangoTemplate", "HTML"))
        check(options.maxLines == 0 && !options.highlightMixed)
        check(options.acceptsFileType("README"))
    }

    @Test
    fun colorFormatsAndOpacity() {
        val dark = stub<EditorColorsScheme> { name, _ ->
            if (name == "getDefaultBackground") Color.BLACK else error(name)
        }
        val options = SpectrumOptions(palette = Palette.PASTEL)
        val colors = options.colors(dark)
        check(colors.levels.size == 6 && colors.levels.first().alpha == 48)
        check(options.copy(palette = Palette.CLASSIC).colors(dark).levels.size == 4)
        check(colors.withOpacity(0, true).levels.first().alpha == 60)
        check(colors.withOpacity(0, true).mixed.alpha == 88)
        check(colors.withOpacity(-100, false).levels.first().alpha == 12)
        check(colors.withOpacity(100, false).levels.first().alpha == 192)
        val custom = checkNotNull(parsePalette("58FF465D, FF00FF00, 00000000"))
        check(custom.withOpacity(100, true).levels.last().alpha == 0)
        check(custom.mixed.rgb == 0x58FF465D && custom.levels == listOf(Color.GREEN, Color(0, true)))
        check(parsePalette("58FF465D, FFFFFFFF") == null)
        check(parsePalette("58FF465D, FFFFFFFF, invalid!") == null)
        check(options.copy(palette = Palette.CUSTOM, customPalette = "bad").colors(dark) == colors)
    }

    @Test
    fun followsActiveThemeAndPreservesManualChoices() {
        var attributes = mapOf(
            "INDENT_GUIDES_RAINBOW_COLOR0" to Color(0xf38ba8),
            "INDENT_GUIDES_RAINBOW_COLOR1" to Color(0xfab387),
        )
        val scheme = stub<EditorColorsScheme> { name, key ->
            when (name) {
                "getDefaultBackground" -> Color(0x1e1e2e)

                "getAttributes" -> {
                    val id = (key as TextAttributesKey).externalName
                    attributes[id]?.let { TextAttributes().apply { foregroundColor = it } }
                }

                else -> error(name)
            }
        }
        val options = SpectrumOptions()
        check(options.palette == Palette.THEME)
        val mocha = options.colors(scheme)
        check(mocha.levels.map { it.rgb } == listOf(0x26f38ba8, 0x26fab387))
        attributes = mapOf("DEFAULT_STRING" to Color.GREEN, "DEFAULT_KEYWORD" to Color.BLUE)
        check(options.colors(scheme).levels.map { it.rgb } == listOf(0x2600ff00, 0x260000ff))
        attributes = emptyMap()
        check(options.colors(scheme).levels == options.copy(palette = Palette.PASTEL).colors(scheme).levels)
        for (palette in Palette.entries) {
            val saved = options.copy(palette = palette)
            check(XmlSerializer.deserialize(XmlSerializer.serialize(saved), SpectrumOptions::class.java) == saved)
        }
    }
}
