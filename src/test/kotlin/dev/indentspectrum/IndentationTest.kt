package dev.indentspectrum

import kotlin.test.Test

class IndentationTest {
    private fun ranges(text: String, start: Int = 0, end: Int = text.length) = buildList {
        visitIndent(text, start, end, bands = IndentBands(emptyList(), 2), tabSize = 4) { from, to, level ->
            add(Triple(from, to, level))
        }
    }

    @Test
    fun stopsAtContent() {
        check(ranges("").isEmpty())
        check(ranges("a  b").isEmpty())
        check(ranges("     x  ") == listOf(Triple(0, 2, 0), Triple(2, 4, 1), Triple(4, 5, 2)))
    }

    @Test
    fun usesTabStops() {
        check(ranges(" \t  x") == listOf(Triple(0, 2, 0), Triple(2, 4, 2)))
        check(ranges("\t\t") == listOf(Triple(0, 1, 0), Triple(1, 2, 2)))
    }

    @Test
    fun respectsDocumentOffsetsAndBounds() {
        check(ranges("x\n    ", 2, 5) == listOf(Triple(2, 4, 0), Triple(4, 5, 1)))
    }
    private fun levels(vararg rows: String): List<Int> {
        val widths = rows.map { leadingColumns(it, 0, it.length, 4) }
        val bands = bandsFor(rows.lastIndex, widths.last(), 2, widths::get)
        return buildList {
            visitIndent(rows.last(), 0, rows.last().length, bands, 4) { start, end, level ->
                repeat(end - start) { add(level) }
            }
        }
    }

    @Test
    fun mixedBlocksKeepTheirOuterColors() {
        val outer = listOf(0, 0, 1, 1, 1, 1)
        check(levels("<script>", "  if (a) {", "", "      f()") == outer)
        check(levels("root", "  a", "      b", "        c") == outer + listOf(2, 2))
        check(levels("root", "    a", "      b") == listOf(0, 0, 0, 0, 1, 1))
        check(levels("root", "  a", "      b", "  c", "    d") == listOf(0, 0, 1, 1))
    }

    @Test
    fun dartAndTsxContinuationsUseOrdinaryBands() {
        check(levels("return Widget(", "  child: Row(", "      children: [") == listOf(0, 0, 1, 1, 1, 1))
        check(levels("return (", "  <div>", "     <span />") == listOf(0, 0, 1, 1, 1))
        check(levels("  <div>", "   text") == listOf(0, 0, 1))
    }

    @Test
    fun limitsLookbackAndSkipsBlanks() {
        var calls = 0
        val bands = bandsFor(1_000_000, 6, 2) {
            calls++
            -1
        }
        check(calls == 96 && bands.level(5) == 2)
        check(leadingColumns(" \t ", 0, 3, 4) == -1)
        check(leadingColumns(" \t x", 0, 4, 4) == 5)
    }
}
