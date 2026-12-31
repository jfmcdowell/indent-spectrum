package dev.indentspectrum

import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.SerializablePersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.colors.EditorColorsListener
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.fileTypes.WildcardFileNameMatcher
import com.intellij.openapi.util.Disposer
import com.intellij.util.xmlb.annotations.OptionTag
import java.util.concurrent.CopyOnWriteArrayList

// XML serialization uses toString(). Keep the previous labels so existing preview settings still load.
internal enum class Palette(val title: String, private val storageName: String = title) {
    THEME("Follow IDE Theme"),
    PASTEL("Lagoon", "Pastel"),
    CLASSIC("Ember", "Classic"),
    CUSTOM("Custom"),
    SCHEME("Editor color scheme"),
    ;

    override fun toString() = storageName
}

// Keep BANDS and LINES as serialized values for existing installations.
internal enum class IndicatorStyle(val bands: Boolean, val lines: Boolean) {
    BANDS(true, false),
    LINES(false, true),
    BOTH(true, true),
    NONE(false, false),
}

internal data class SpectrumOptions(
    @field:OptionTag val enabled: Boolean = true,
    @field:OptionTag val highlightReadOnly: Boolean = false,
    @field:OptionTag val highlightActiveIndent: Boolean = false,
    @field:OptionTag val highlightEmptyLines: Boolean = true,
    @field:OptionTag val adaptiveIndent: Boolean = true,
    @field:OptionTag val highlightMixed: Boolean = false,
    @field:OptionTag val indicatorStyle: IndicatorStyle = IndicatorStyle.BANDS,
    @field:OptionTag val lineWidth: Int = 1,
    @field:OptionTag val activeLineWidth: Int = 2,
    @field:OptionTag val activeOpacity: Double = 2.0,
    @field:OptionTag val fixedGuideColor: Boolean = false,
    @field:OptionTag val guideColor: String = "80919DB0",
    @field:OptionTag val maxLines: Int = 0,
    @field:OptionTag val includedFileTypes: String = "*",
    @field:OptionTag val includedLanguages: String = "",
    @field:OptionTag val excludedHighlightLanguages: String = "",
    @field:OptionTag val palette: Palette = Palette.THEME,
    @field:OptionTag val opacity: Int = 0,
    @field:OptionTag val customPalette: String = DEFAULT_CUSTOM,
) {
    private val files by lazy { masks(includedFileTypes) }
    private val included by lazy { masks(includedLanguages) }
    private val excluded by lazy { masks(excludedHighlightLanguages) }

    fun acceptsFileType(vararg names: String) = files.matchesAny(names)

    fun allowsLanguage(vararg names: String): Boolean =
        (included.isEmpty() || included.matchesAny(names)) && !excluded.matchesAny(names)
}

private fun masks(source: String) = source.split(',', ';')
    .map { it.trim().lowercase() }
    .filter { it.isNotEmpty() }
    .map(::WildcardFileNameMatcher)

private fun List<WildcardFileNameMatcher>.matchesAny(names: Array<out String>): Boolean = any { pattern ->
    pattern.pattern ==
        "*" ||
        names.any { pattern.acceptsCharSequence(it.lowercase()) }
}

@Service(Service.Level.APP)
@State(name = "IndentSpectrum", storages = [Storage("indent-spectrum.xml")])
internal class SpectrumSettings : SerializablePersistentStateComponent<SpectrumOptions>(SpectrumOptions()) {
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    fun setOptions(options: SpectrumOptions) {
        if (options == state) return
        updateState { options }
        listeners.forEach { it() }
    }

    fun onChange(parent: Disposable, action: () -> Unit) {
        listeners.add(action)
        Disposer.register(parent) { listeners.remove(action) }
        ApplicationManager.getApplication().messageBus.connect(parent).subscribe(
            EditorColorsManager.TOPIC,
            object : EditorColorsListener {
                override fun globalSchemeChange(scheme: EditorColorsScheme?) = action()
            },
        )
    }

    companion object {
        fun get(): SpectrumSettings = service()
    }
}
