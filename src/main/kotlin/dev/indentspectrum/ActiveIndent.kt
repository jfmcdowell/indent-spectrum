package dev.indentspectrum

internal data class ActiveIndent(val level: Int, val lines: IntRange)

// Work only with this editor's visible snapshot. A bracket selects the block on its inner
// side. Otherwise emphasize the enclosing indent. Blank lines do not end a block.
internal fun activeIndent(rows: Map<Int, PaintLine>, caretLine: Int, bracket: Char?): ActiveIndent? {
    val current = rows[caretLine] ?: return null
    val direction = when (bracket) {
        '(', '[', '{' -> 1
        ')', ']', '}' -> -1
        else -> 0
    }
    val depth = current.depth
    val level = if (direction == 0) depth - 1 else depth
    if (level < 0) return null

    fun boundary(step: Int): Int {
        var line = caretLine
        while (true) {
            val next = rows[line + step] ?: break
            if (!next.blank && next.depth <= level) break
            line += step
        }
        return line
    }
    val start = if (direction > 0) caretLine + 1 else boundary(-1)
    val end = if (direction < 0) caretLine - 1 else boundary(1)
    return if (start <= end) ActiveIndent(level, start..end) else null
}
