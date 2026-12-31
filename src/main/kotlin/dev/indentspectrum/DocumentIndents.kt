package dev.indentspectrum

import com.intellij.openapi.editor.Document

// A refresh or paint pass owns this cache. Never retain offsets across document changes.
internal class DocumentIndents(private val document: Document, private val indent: Int, private val tab: Int) {
    private val text = document.charsSequence
    private val widths = mutableMapOf<Int, Int>()
    private val layouts = mutableMapOf<Int, IndentBands>()

    fun width(line: Int) = widths.getOrPut(line) {
        leadingColumns(text, document.getLineStartOffset(line), document.getLineEndOffset(line), tab)
    }

    // Blank rows have no offsets to highlight. Continue indentation between nearby code rows.
    fun emptyWidth(line: Int): Int {
        val before = (line - 1 downTo maxOf(0, line - 96)).firstOrNull { width(it) >= 0 }
        val after = (line + 1 until minOf(document.lineCount, line + 97)).firstOrNull { width(it) >= 0 }
        return maxOf(before?.let(::width) ?: 0, after?.let(::width) ?: 0)
    }

    fun bands(line: Int) = layouts.getOrPut(line) {
        bandsFor(line, width(line).takeIf { it >= 0 } ?: emptyWidth(line), indent, ::width)
    }
}
