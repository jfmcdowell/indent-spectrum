package dev.indentspectrum

import com.intellij.openapi.editor.Caret
import com.intellij.openapi.editor.CaretModel
import com.intellij.openapi.editor.Document
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.FoldingModel
import com.intellij.openapi.editor.ScrollingModel
import com.intellij.openapi.editor.SelectionModel
import com.intellij.openapi.editor.SoftWrap
import com.intellij.openapi.editor.SoftWrapModel
import com.intellij.openapi.editor.VisualPosition
import com.intellij.openapi.editor.markup.RangeHighlighter
import java.awt.Color
import java.awt.Point
import java.awt.Rectangle
import java.awt.image.BufferedImage
import kotlin.test.Test

class WrapPainterTest {
    private val normal = PaintLine(
        listOf(PaintBand(0, 2, 0), PaintBand(2, 4, 1), PaintBand(4, 6, 2), PaintBand(6, 7, -1)),
        IndentBands(emptyList(), 2),
    )
    private val frame = PaintFrame(1L, mapOf(0 to normal), SpectrumColors(listOf(Color.BLUE, Color.GREEN), Color.RED))

    @Test
    fun bracketsAndEnclosedRowsIdentifyOnlyTheirOwnBlock() {
        val rows = listOf(0, 1, 2, 2, 1, 2, 1, 0).mapIndexed { line, depth ->
            line to normal.copy(depth = depth, blank = line == 2)
        }.toMap()
        val expected = ActiveIndent(1, 2..3)
        check(activeIndent(rows, 1, '{') == expected)
        check(activeIndent(rows, 3, null) == expected)
        check(activeIndent(rows, 4, '}') == expected)
        check(activeIndent(rows, 4, '{') == ActiveIndent(1, 5..5))
        check(activeIndent(rows, 0, null) == null)
        check(activeIndent(rows, 100, null) == null)
    }

    @Test
    fun currentGuideDoublesOpacityWithoutChangingOtherLevelsOrMixedTint() {
        val blue = Color(0, 0, 255, 45)
        val red = Color(255, 0, 0, 77)
        val active = PaintFrame(1, frame.lines, SpectrumColors(listOf(blue), red), active = ActiveIndent(1, 0..0))
        for (style in IndicatorStyle.entries.filter { it != IndicatorStyle.NONE }) {
            val image = paint(active.copy(indicatorStyle = style))
            check(image.getRGB(0, 0) == blue.rgb)
            check(image.getRGB(16, 0) == Color(0, 0, 255, 90).rgb)
            check(image.getRGB(32, 0) == blue.rgb)
            check(image.getRGB(48, 0) == red.rgb)
        }
    }

    @Test
    fun paintsOnlyVirtualIndentWhenFirstRowIsOffscreen() {
        val image = paint(frame, visibleRow = 1)
        for (y in 0 until 30) {
            for (x in 0 until 100) {
                val expected = when {
                    y !in 10..19 || x >= 32 -> 0
                    x < 16 -> Color.BLUE.rgb
                    else -> Color.GREEN.rgb
                }
                check(image.getRGB(x, y) == expected)
            }
        }
    }

    @Test
    fun cyclesPalettePreservesAlphaAndLeavesSelectionUntouched() {
        val blue = Color(0, 0, 255, 110)
        val image = paint(frame.copy(colors = SpectrumColors(listOf(blue, Color.GREEN), Color.RED)), selected = true)
        check(image.getRGB(0, 0) == blue.rgb)
        check(image.getRGB(8, 0) == 0)
        check(image.getRGB(23, 9) == 0)
        check(image.getRGB(24, 0) == Color.GREEN.rgb)
        check(image.getRGB(32, 0) == blue.rgb)
        check(image.getRGB(48, 0) == Color.RED.rgb)
        check(image.getRGB(56, 0) == 0)
    }

    @Test
    fun bandsMeetAtStraightEdgesAcrossWrappedRows() {
        val first = paint(frame)
        val continuation = paint(frame, visibleRow = 1)
        for (x in 0 until 32) {
            val expected = if (x < 16) Color.BLUE.rgb else Color.GREEN.rgb
            check(first.getRGB(x, 9) == expected)
            check(continuation.getRGB(x, 10) == expected)
        }
    }

    @Test
    fun thinGuidesAlignOnPhysicalWrappedAndEmptyRows() {
        val lines = frame.copy(indicatorStyle = IndicatorStyle.LINES, lineWidth = 3)
        val first = paint(lines)
        val continuation = paint(lines, visibleRow = 1)
        val empty = paint(lines.copy(lines = mapOf(0 to normal.copy(ranges = emptyList(), emptyColumns = 4))))
        for (x in 0 until 32) {
            val expected = when (x) {
                in 0..2 -> Color.BLUE.rgb
                in 16..18 -> Color.GREEN.rgb
                else -> 0
            }
            check(first.getRGB(x, 9) == expected)
            check(continuation.getRGB(x, 10) == expected)
            check(empty.getRGB(x, 0) == expected)
        }
        check(continuation.getRGB(32, 10) == 0)
        check(first.getRGB(32, 9) == Color.BLUE.rgb)
        check(paint(lines, selected = true).getRGB(16, 0) == 0)
    }

    @Test
    fun mixedTintSpansTheLeadingWhitespaceInBothStyles() {
        val mixed = normal.copy(ranges = listOf(PaintBand(0, 6, -1)))
        for (style in IndicatorStyle.entries) {
            val snapshot = frame.copy(
                lines = mapOf(0 to mixed),
                colors = frame.colors.copy(mixed = Color.ORANGE),
                indicatorStyle = style,
            )
            val image = paint(snapshot)
            check(image.getRGB(0, 0) == Color.ORANGE.rgb)
            check(image.getRGB(23, 9) == Color.ORANGE.rgb)
            check(image.getRGB(24, 0) == Color.ORANGE.rgb)
            check(image.getRGB(47, 9) == Color.ORANGE.rgb)
            check(image.getRGB(48, 0) == 0)
            check(paint(snapshot, selected = true).getRGB(9, 0) == 0)
        }
    }

    @Test
    fun combinedGuidesAndBandsNeverOverlapEvenOnWrappedAndEmptyRows() {
        val guide = Color(255, 0, 0, 64)
        val options = SpectrumOptions(
            indicatorStyle = IndicatorStyle.BOTH,
            lineWidth = 2,
            activeLineWidth = 4,
            highlightActiveIndent = true,
            activeOpacity = 1.5,
        )
        val colors = frame.colors.copy(guides = listOf(guide))
        val snapshot = options.paintFrame(1, frame.lines, colors).copy(active = ActiveIndent(1, 0..0))
        val first = paint(snapshot)
        val wrap = paint(snapshot, visibleRow = 1)
        val empty = paint(snapshot.copy(lines = mapOf(0 to normal.copy(ranges = emptyList(), emptyColumns = 4))))
        for (x in 0 until 32) {
            val expected = when (x) {
                in 0..1 -> guide.rgb
                in 2..15 -> Color.BLUE.rgb
                in 16..19 -> Color(255, 0, 0, 96).rgb
                else -> Color.GREEN.rgb
            }
            check(first.getRGB(x, 9) == expected)
            check(wrap.getRGB(x, 10) == expected)
            check(empty.getRGB(x, 0) == expected)
        }
        check(paint(snapshot, selected = true).getRGB(16, 0) == 0)
    }

    @Test
    fun oversizedGuideIsClippedAndTransparentActiveColorsStayInvisible() {
        val image = BufferedImage(12, 2, BufferedImage.TYPE_INT_ARGB)
        val g = image.createGraphics()
        try {
            val lines = frame.copy(indicatorStyle = IndicatorStyle.LINES, lineWidth = 99)
            lines.fill(g, 0, 0, 4, 0, 1)
            check(image.getRGB(3, 0) == Color.BLUE.rgb && image.getRGB(4, 0) == 0)
            lines.fill(g, 0, 0, 12, 1, 1)
            check(image.getRGB(7, 1) == Color.BLUE.rgb && image.getRGB(8, 1) == 0)
        } finally {
            g.dispose()
        }
        val transparent = SpectrumColors(listOf(Color(0, true)), Color.RED)
        val snapshot = PaintFrame(1, frame.lines, transparent, IndicatorStyle.BOTH, active = ActiveIndent(0, 0..0))
        check(paint(snapshot).getRGB(0, 0) == 0 && paint(snapshot).getRGB(4, 0) == 0)
    }

    @Test
    fun paintsInferredEmptyRowsAndRejectsStaleFrames() {
        val empty = normal.copy(ranges = emptyList(), emptyColumns = 3)
        val image = paint(frame.copy(lines = mapOf(0 to empty)))
        check(image.getRGB(15, 0) == Color.BLUE.rgb)
        check(image.getRGB(23, 0) == Color.GREEN.rgb)
        check(image.getRGB(24, 0) == 0)
        check(paint(frame.copy(stamp = 0L)).getRGB(0, 0) == 0)
    }

    // One logical line wraps after seven characters. Each cell is 8 by 10 pixels.
    private fun paint(snapshot: PaintFrame, visibleRow: Int = 0, selected: Boolean = false): BufferedImage {
        val document = stub<Document> { name, _ ->
            when (name) {
                "getModificationStamp" -> 1L
                "getLineNumber" -> 0
                else -> error(name)
            }
        }
        val scroll = stub<ScrollingModel> { _, _ -> Rectangle(0, visibleRow * 10, 100, 10) }
        val wrap = stub<SoftWrap> { name, _ -> if (name == "getIndentInColumns") 5 else error(name) }
        val model = stub<SoftWrapModel> { name, offset ->
            when (name) {
                "isSoftWrappingEnabled", "isVisible" -> true
                "getSoftWrap" -> if (offset == 7) wrap else null
                else -> error(name)
            }
        }
        val selection = stub<SelectionModel> { _, _ -> selected }
        val caret = stub<Caret> { name, _ ->
            when (name) {
                "hasSelection" -> selected
                "getSelectionStartPosition" -> VisualPosition(0, 1)
                "getSelectionEndPosition" -> VisualPosition(0, 3)
                else -> error(name)
            }
        }
        val carets = stub<CaretModel> { _, _ -> listOf(caret) }
        val folds = stub<FoldingModel> { _, _ -> false }
        val editor = stub<Editor> { name, arg ->
            when (name) {
                "getDocument" -> document
                "getSoftWrapModel" -> model
                "getScrollingModel" -> scroll
                "getSelectionModel" -> selection
                "getCaretModel" -> carets
                "getFoldingModel" -> folds
                "yToVisualLine" -> (arg as Int) / 10
                "visualPositionToOffset" -> (arg as VisualPosition).line * 7
                "offsetToVisualPosition" -> if (arg == 7) VisualPosition(1, 5) else VisualPosition(0, arg as Int)
                "visualPositionToXY" -> Point((arg as VisualPosition).column * 8, arg.line * 10)
                "offsetToXY" -> Point((arg as Int) * 8, 0)
                "getLineHeight" -> 10
                else -> error(name)
            }
        }
        val image = BufferedImage(100, 30, BufferedImage.TYPE_INT_ARGB)
        val painter = WrapPainter().apply { frame = snapshot }
        val graphics = image.createGraphics()
        try {
            painter.paint(editor, stub<RangeHighlighter> { name, _ -> error(name) }, graphics)
        } finally {
            graphics.dispose()
        }
        return image
    }
}
