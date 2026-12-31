package dev.indentspectrum

import com.intellij.openapi.options.ConfigurationException
import com.intellij.openapi.options.SearchableConfigurable
import com.intellij.openapi.ui.ComboBox
import com.intellij.ui.components.JBCheckBox
import com.intellij.ui.components.JBTabbedPane
import com.intellij.ui.components.JBTextField
import com.intellij.ui.dsl.builder.AlignX
import com.intellij.ui.dsl.builder.panel
import java.text.ParseException
import javax.swing.JComponent
import javax.swing.JSlider
import javax.swing.JSpinner
import javax.swing.SpinnerNumberModel
import javax.swing.event.DocumentEvent
import javax.swing.event.DocumentListener

internal class SpectrumConfigurable : SearchableConfigurable {
    private var form: SettingsForm? = null

    override fun getId() = "dev.indentspectrum.settings"
    override fun getDisplayName() = "Indent Spectrum"

    override fun createComponent(): JComponent = SettingsForm().also { form = it }.component

    override fun reset() {
        form?.load(SpectrumSettings.get().state)
    }

    override fun isModified() = form?.let { it.read() != SpectrumSettings.get().state } ?: false

    override fun apply() {
        val options = form?.validatedOptions() ?: return
        SpectrumSettings.get().setOptions(options)
    }

    override fun disposeUIResources() {
        form = null
    }
}

private class SettingsForm {
    private val enabled = JBCheckBox("Enable Indent Spectrum")
    private val readOnly = JBCheckBox("Highlight read-only files")
    private val active = JBCheckBox("Emphasize current block")
    private val empty = JBCheckBox("Continue colors across empty lines")
    private val adaptive = JBCheckBox("Detect mixed indentation widths")
    private val lines = JSpinner(SpinnerNumberModel(0, 0, Int.MAX_VALUE, 100))
    private val fileTypes = JBTextField()
    private val palette = ComboBox(Palette.entries.map { it.title }.toTypedArray())
    private val opacity = JSlider(-100, 100, 0)
    private val custom = JBTextField()

    private val bands = JBCheckBox("Filled bands")
    private val guides = JBCheckBox("Vertical guides")
    private val fixed = JBCheckBox("Fixed guide color")
    private val guideColor = JBTextField(10)
    private val activeWidth = JSpinner(SpinnerNumberModel(2, 1, 8, 1))
    private val multiplier = JSpinner(SpinnerNumberModel(2.0, 1.0, 4.0, 0.25))
    private val lineWidth = JSpinner(SpinnerNumberModel(1, 1, 8, 1))
    private val mixed = JBCheckBox("Tint mixed tabs and spaces")
    private val includeLanguages = JBTextField()
    private val excludeLanguages = JBTextField()
    private val preview = SettingsPreview { read() }

    val component = panel {
        row {
            cell(this@SettingsForm.enabled)
            link("Restore defaults") { load(SpectrumOptions()) }
        }
        row { cell(preview).align(AlignX.FILL) }
        row {
            cell(
                JBTabbedPane().apply {
                    accessibleContext.accessibleName = "Indent Spectrum settings"
                    addTab("Appearance", appearance())
                    addTab("Files and languages", filters())
                },
            ).align(AlignX.FILL)
        }
    }

    private fun appearance() = panel {
        row {
            cell(bands)
            cell(guides)
        }
        row("Guide width") {
            cell(lineWidth)
            label("px")
            label("Active width")
            cell(activeWidth)
            label("px")
        }
        row {
            cell(fixed)
            cell(guideColor)
            label("AARRGGBB")
        }
        row("Color palette") {
            cell(palette)
            comment("Follow IDE Theme uses colors from the active editor scheme.")
        }
        row("Custom colors") {
            cell(custom).align(AlignX.FILL)
                .comment(
                    "Comma-separated AARRGGBB values. Enter the mixed whitespace color first, then at least two indent colors.",
                )
        }
        row("Opacity") {
            label("Transparent")
            cell(opacity).align(AlignX.FILL)
            label("Opaque")
            link("Reset") { opacity.value = 0 }
        }
        row {
            cell(active)
            label("Opacity")
            cell(multiplier)
            label("×")
        }
        row { cell(empty) }
        row { cell(adaptive) }
        row { cell(mixed) }
    }

    private fun filters() = panel {
        row("File masks") {
            cell(fileTypes).align(AlignX.FILL).comment("Use * for all files or patterns such as *.js; *.ts.")
        }
        row("Include languages") {
            cell(includeLanguages).align(AlignX.FILL)
                .comment("Leave blank for all languages. Separate names or patterns with semicolons.")
        }
        row("Exclude languages") {
            cell(excludeLanguages).align(AlignX.FILL).comment("Exclusions take priority over inclusions.")
        }
        row("Maximum lines") {
            cell(lines)
            label("0 for no limit")
        }
        row { cell(readOnly) }
    }

    init {
        for (box in listOf(enabled, active, mixed, bands, guides, fixed)) {
            box.addItemListener { updateControls() }
        }
        palette.addActionListener { updateControls() }
        opacity.addChangeListener { preview.repaint() }
        for (spinner in listOf(lineWidth, activeWidth, multiplier)) {
            spinner.addChangeListener { preview.repaint() }
        }
        val repaint = object : DocumentListener {
            override fun insertUpdate(e: DocumentEvent) = preview.repaint()
            override fun removeUpdate(e: DocumentEvent) = preview.repaint()
            override fun changedUpdate(e: DocumentEvent) = preview.repaint()
        }
        custom.document.addDocumentListener(repaint)
        guideColor.document.addDocumentListener(repaint)
        load(SpectrumSettings.get().state)
    }

    private fun updateControls() {
        custom.isEnabled = palette.selectedIndex == Palette.CUSTOM.ordinal
        lineWidth.isEnabled = guides.isSelected
        activeWidth.isEnabled = guides.isSelected && active.isSelected
        fixed.isEnabled = guides.isSelected
        guideColor.isEnabled = guides.isSelected && fixed.isSelected
        active.isEnabled = bands.isSelected || guides.isSelected
        multiplier.isEnabled = active.isEnabled && active.isSelected
        preview.repaint()
    }

    fun load(options: SpectrumOptions) {
        enabled.isSelected = options.enabled
        readOnly.isSelected = options.highlightReadOnly
        active.isSelected = options.highlightActiveIndent
        empty.isSelected = options.highlightEmptyLines
        adaptive.isSelected = options.adaptiveIndent
        bands.isSelected = options.indicatorStyle.bands
        guides.isSelected = options.indicatorStyle.lines
        activeWidth.value = options.activeLineWidth
        multiplier.value = options.activeOpacity
        fixed.isSelected = options.fixedGuideColor
        guideColor.text = options.guideColor
        lineWidth.value = options.lineWidth
        mixed.isSelected = options.highlightMixed
        includeLanguages.text = options.includedLanguages
        excludeLanguages.text = options.excludedHighlightLanguages
        lines.value = options.maxLines
        fileTypes.text = options.includedFileTypes
        palette.selectedIndex = options.palette.ordinal
        opacity.value = options.opacity
        custom.text = options.customPalette
        updateControls()
    }

    fun read() = SpectrumOptions(
        enabled = enabled.isSelected,
        highlightActiveIndent = active.isSelected,
        highlightReadOnly = readOnly.isSelected,
        highlightEmptyLines = empty.isSelected,
        adaptiveIndent = adaptive.isSelected,
        indicatorStyle = IndicatorStyle.entries.first { it.bands == bands.isSelected && it.lines == guides.isSelected },
        activeLineWidth = activeWidth.value as Int,
        activeOpacity = (multiplier.value as Number).toDouble(),
        fixedGuideColor = fixed.isSelected,
        guideColor = guideColor.text,
        lineWidth = lineWidth.value as Int,
        highlightMixed = mixed.isSelected,
        includedLanguages = includeLanguages.text,
        excludedHighlightLanguages = excludeLanguages.text,
        maxLines = lines.value as Int,
        includedFileTypes = fileTypes.text,
        palette = Palette.entries[palette.selectedIndex],
        opacity = opacity.value,
        customPalette = custom.text,
    )

    fun validatedOptions(): SpectrumOptions {
        try {
            lines.commitEdit()
            lineWidth.commitEdit()
            activeWidth.commitEdit()
            multiplier.commitEdit()
        } catch (_: ParseException) {
            throw ConfigurationException("Check the guide widths (1–8 px), opacity multiplier (1–4) and line limit.")
        }
        val options = read()
        if (options.indicatorStyle.lines && options.fixedGuideColor && parseArgb(options.guideColor) == null) {
            throw ConfigurationException("Enter a fixed guide color in AARRGGBB format.")
        }
        if (options.palette == Palette.CUSTOM && parsePalette(options.customPalette) == null) {
            throw ConfigurationException(
                "Enter the mixed whitespace color and at least two indent colors in AARRGGBB format.",
            )
        }
        return options
    }
}
