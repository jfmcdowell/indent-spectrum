package dev.indentspectrum

import com.intellij.openapi.editor.Document
import com.intellij.openapi.project.Project
import kotlin.test.Test

class HighlightingTest {
    private fun layout(
        text: String,
        options: SpectrumOptions = SpectrumOptions(),
        useTabs: Boolean = false,
        indent: Int = if (!useTabs) 2 else 4,
    ) = LineLayout(document(text), indent, 4, options, useTabs)

    private fun document(text: String): Document {
        val starts = listOf(0) + text.indices.filter { text[it] == '\n' }.map { it + 1 }
        return stub<Document> { name, arg ->
            when (name) {
                "getCharsSequence" -> text
                "getLineCount" -> starts.size
                "getLineStartOffset" -> starts[arg as Int]
                "getLineEndOffset" -> starts.getOrNull((arg as Int) + 1)?.minus(1) ?: text.length
                else -> error(name)
            }
        }
    }

    @Test
    fun defaultBandsNeverFlagUnevenDepthTabsOrAlignment() {
        val rows = layout("      uneven\n\tpure\n \tmixed\n\t  aligned\n               argument", indent = 4)
        for (line in 0..4) {
            val ranges = rows.line(line)!!.ranges
            check(ranges.isNotEmpty() && ranges.all { it.level >= 0 })
        }
    }

    @Test
    fun mixedTintIsOptInAndLimitedToLeadingWhitespace() {
        val rows = layout("  a\tb\n\tb\n \tc\n\t  d\n  \t", SpectrumOptions(highlightMixed = true))
        check(rows.line(0)!!.ranges.single().level == 0)
        check(rows.line(1)!!.ranges.single().level == 0)
        check(rows.line(2)!!.ranges.single() == PaintBand(9, 11, -1))
        check(rows.line(3)!!.ranges.single().level == -1)
        check(rows.line(4)!!.blank && rows.line(4)!!.ranges.single().level == -1)
    }

    @Test
    fun tabModeKeepsOneBandPerTab() {
        val rows = layout("  a\n\t\tb", useTabs = true)
        check(rows.line(1)!!.ranges.map { it.level } == listOf(0, 1))
    }

    @Test
    fun remoteBandsReadOnlyViewportAndBoundedContextInLargeFiles() {
        val source = "   bad\n".repeat(100_000)
        val rows = (80_000..80_040).toSet()
        val visited = mutableSetOf<Int>()
        val document = stub<Document> { name, arg ->
            when (name) {
                "getCharsSequence" -> source
                "getLineStartOffset" -> (arg as Int).also { visited += it } * 7
                "getLineEndOffset" -> (arg as Int) * 7 + 6
                else -> error(name)
            }
        }
        val result = visibleLines(
            stub<Project> { name, _ -> error(name) },
            document,
            rows,
            4,
            SpectrumOptions(),
            remote = true,
        )
        check(result.keys == rows && result.values.all { it.ranges.single().level == 0 })
        check(visited.all { it in 79_904..80_040 })
    }

    @Test
    fun vueTemplateScriptAndStyleCanUseDifferentSteps() {
        val source = "<template>\n    <div/>\n</template>\n" +
            "<script>\n  if (ok) {\n    run()\n  }\n</script>\n" +
            "<style>\n    a {}\n</style>"
        val rows = LineLayout(document(source), 4, 4, SpectrumOptions())
        check(rows.line(1)!!.ranges.single().level == 0)
        check(rows.line(4)!!.ranges.single().level == 0)
        check(rows.line(5)!!.ranges.map { it.level } == listOf(0, 1))
        check(rows.line(9)!!.ranges.single().level == 0)
    }

    @Test
    fun largeFilesShowNestedBandsByDefault() {
        val options = SpectrumOptions()
        val source = "  outer\n    inner\n" + "tail\n".repeat(2013)
        check(options.allows(source.lines().size, false, "large.test.ts"))
        check(layout(source, options).line(1)!!.ranges.map { it.level } == listOf(0, 1))
    }

    @Test
    fun filtersFileSizeReadOnlyAndMasks() {
        val options = SpectrumOptions(maxLines = 1000, includedFileTypes = "*.ts;*.jsx")
        check(options.allows(999, false, "example.ts"))
        check(options.allows(1000, false, "example.ts"))
        check(!options.allows(1001, false, "example.ts"))
        check(!options.allows(1, true, "example.jsx"))
        check(!options.allows(1, false, "example.java"))
        check(!options.copy(enabled = false).allows(1, false, "example.ts"))
        check(options.copy(maxLines = 0, highlightReadOnly = true).allows(5000, true, "example.jsx"))
    }

    @Test
    fun emptyLinePreservesMixedWidthBands() {
        val rows = layout("root\n  outer\n\n      inner")
        val blank = rows.line(2)!!
        check(blank.emptyColumns == 6)
        check((0 until 6).map(blank.bands::level) == listOf(0, 0, 1, 1, 1, 1))
    }

    @Test
    fun virtualIndentationCanBeDisabled() {
        val source = "  start\n\n    body\n  \nend"
        check(layout(source).line(1)!!.emptyColumns == 4)
        val hidden = layout(source, SpectrumOptions(highlightEmptyLines = false))
        check(hidden.line(1) == null && hidden.line(3) == null)
        check(layout(source).line(3)!!.ranges.single().level == 0)
    }

    @Test
    fun fixedAndMixedIndentationAreSelectable() {
        val source = "root\n  outer\n      inner"
        check(layout(source).line(2)!!.ranges.map { it.level } == listOf(0, 1))
        check(
            layout(source, SpectrumOptions(adaptiveIndent = false)).line(2)!!.ranges.map {
                it.level
            } == listOf(0, 1, 2),
        )
    }
}
