package dev.indentspectrum

internal const val MAX_PREFIX = 1024
private const val CONTEXT_LINES = 96

private fun nextColumn(column: Int, char: Char, tabSize: Int): Int = when (char) {
    ' ' -> column + 1
    '\t' -> column + tabSize - column % tabSize
    else -> column
}

internal fun columns(prefix: CharSequence, tabSize: Int): Int = prefix.fold(0) { column, char ->
    nextColumn(column, char, tabSize)
}

// The caller supplies only leading spaces and tabs. Either ordering is a visual mix.
internal fun mixedIndent(text: CharSequence, start: Int, end: Int): Boolean {
    for (offset in start + 1 until end) if (text[offset] != text[start]) return true
    return false
}

// A negative width represents an empty or whitespace-only row, which cannot establish a parent.
internal fun leadingColumns(text: CharSequence, start: Int, end: Int, tabSize: Int): Int {
    var column = 0
    for (offset in start until minOf(end, start + MAX_PREFIX)) {
        val next = nextColumn(column, text[offset], tabSize)
        if (next == column) return column
        column = next
    }
    return -1
}

// Preserve the outer bands when a nested block switches from e.g. two spaces to four.
// Look back from the document line, not the viewport, so scrolling doesn't change the colors.
internal class IndentBands(private val ends: List<Int>, private val step: Int) {
    fun level(column: Int): Int {
        val last = ends.lastOrNull() ?: 0
        if (column >= last) return ends.size + (column - last) / step
        return ends.binarySearch(column).let { if (it < 0) -it - 1 else it + 1 }
    }
}

internal fun bandsFor(line: Int, width: Int, fallback: Int, widthAt: (Int) -> Int): IndentBands {
    var current = width
    val parents = mutableListOf<Int>()
    for (index in line - 1 downTo maxOf(0, line - CONTEXT_LINES)) {
        if (current <= 0) break
        val previous = widthAt(index)
        if (previous < 0 || previous >= current) continue
        parents.add(previous)
        current = previous
    }
    val ends = mutableListOf<Int>()
    var base = 0
    var step = fallback
    for (boundary in parents.asReversed() + width) {
        val delta = boundary - base
        if (delta <= 0) continue
        // Treat large jumps as alignment or missing context, not a new indent size.
        if (delta in 2..4 && (base > 0 || parents.lastOrNull() == 0)) step = delta
        while (base + step < boundary) {
            base += step
            ends.add(base)
        }
        ends.add(boundary)
        base = boundary
    }
    return IndentBands(ends, step)
}

// A tab is one document character. Color it by its starting column even if it spans levels.
internal inline fun visitIndent(
    text: CharSequence,
    start: Int,
    end: Int,
    bands: IndentBands,
    tabSize: Int,
    emit: (start: Int, end: Int, level: Int) -> Unit,
) {
    var column = 0
    var offset = start
    var runStart = start
    while (offset < end) {
        val level = bands.level(column)
        val next = nextColumn(column, text[offset], tabSize)
        if (next == column) break
        column = next
        offset++
        if (bands.level(column) != level) {
            emit(runStart, offset, level)
            runStart = offset
        }
    }
    if (runStart < offset) emit(runStart, offset, bands.level(column))
}
