package dev.indentspectrum

import com.intellij.application.options.CodeStyle
import com.intellij.openapi.editor.Document
import com.intellij.openapi.progress.ProgressManager
import com.intellij.openapi.project.Project

internal fun SpectrumOptions.allows(lineCount: Int, readOnly: Boolean, vararg names: String): Boolean =
    enabled && (indicatorStyle != IndicatorStyle.NONE || highlightMixed) &&
        (maxLines <= 0 || lineCount <= maxLines) &&
        (!readOnly || highlightReadOnly) && acceptsFileType(*names)

// One cancellable read per visible snapshot. Remote editors use their local tab width.
internal fun visibleLines(
    project: Project,
    document: Document,
    lines: Set<Int>,
    tab: Int,
    options: SpectrumOptions,
    remote: Boolean,
): Map<Int, PaintLine> {
    val style = if (remote) null else CodeStyle.getIndentOptions(project, document)
    val useTabs = style?.USE_TAB_CHARACTER == true
    val indent = if (style == null || useTabs) tab else style.INDENT_SIZE.coerceAtLeast(1)
    val layout = LineLayout(document, indent, tab, options, useTabs)
    val blank = PaintLine(emptyList(), IndentBands(emptyList(), indent), blank = true)
    return lines.associateWith { line ->
        ProgressManager.checkCanceled()
        layout.line(line) ?: blank
    }
}

internal class LineLayout(
    private val document: Document,
    private val indent: Int,
    private val tab: Int,
    private val options: SpectrumOptions,
    private val useTabs: Boolean = false,
) {
    private val text = document.charsSequence
    private val indents = DocumentIndents(document, indent, tab)
    private val fixed = IndentBands(emptyList(), indent)

    fun line(line: Int): PaintLine? {
        val start = document.getLineStartOffset(line)
        val end = document.getLineEndOffset(line)
        val limit = minOf(start + MAX_PREFIX, end)
        var content = start
        while (content < limit && (text[content] == ' ' || text[content] == '\t')) content++
        val blank = content == end
        if (blank && !options.highlightEmptyLines) return null
        val bands = if (options.adaptiveIndent && !useTabs) indents.bands(line) else fixed
        if (start == end) {
            val width = indents.emptyWidth(line)
            if (width == 0) return null
            return PaintLine(emptyList(), bands, width, bands.level(width - 1) + 1, blank = true)
        }
        if (options.highlightMixed && mixedIndent(text, start, content)) {
            val depth = bands.level(columns(text.subSequence(start, content), tab) - 1) + 1
            return PaintLine(listOf(PaintBand(start, content, -1)), bands, depth = depth, blank = blank)
        }
        val ranges = buildList {
            visitIndent(text, start, content, bands, tab) { from, to, level ->
                add(PaintBand(from, to, level))
            }
        }
        return PaintLine(ranges, bands, blank = blank)
    }
}
