package dev.indentspectrum

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.VisualPosition
import com.intellij.openapi.editor.markup.CustomHighlighterRenderer
import com.intellij.openapi.editor.markup.RangeHighlighter
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.Rectangle
import java.awt.geom.Area
import java.awt.geom.Path2D

/** Absolute document offsets. Level -1 marks a mixed whitespace tint. */
internal data class PaintBand(val start: Int, val end: Int, val level: Int)

internal data class PaintLine(
    val ranges: List<PaintBand>,
    val bands: IndentBands,
    val emptyColumns: Int = 0,
    val depth: Int = (ranges.lastOrNull()?.level ?: -1) + 1,
    val blank: Boolean = false,
)

internal data class PaintFrame(
    val stamp: Long,
    val lines: Map<Int, PaintLine>,
    val colors: SpectrumColors,
    val indicatorStyle: IndicatorStyle = IndicatorStyle.BANDS,
    val lineWidth: Int = 1,
    val activeLineWidth: Int = 2,
    val activeColors: SpectrumColors = colors.emphasized(2.0),
    val active: ActiveIndent? = null,
)

internal fun SpectrumOptions.paintFrame(stamp: Long, lines: Map<Int, PaintLine>, colors: SpectrumColors) = PaintFrame(
    stamp,
    lines,
    colors,
    indicatorStyle,
    lineWidth,
    activeLineWidth,
    if (highlightActiveIndent) colors.emphasized(activeOpacity) else colors,
)

internal fun PaintFrame.fill(g: Graphics2D, level: Int, left: Int, right: Int, top: Int, height: Int, line: Int = -1) {
    if (right <= left) return
    if (level < 0) {
        g.color = colors.mixed
        g.fillRect(left, top, right - left, height)
        return
    }

    val current = level == active?.level && line in active.lines
    val palette = if (current) activeColors else colors
    var bandLeft = left
    if (indicatorStyle.lines && palette.guides.isNotEmpty()) {
        val width = if (current) activeLineWidth else lineWidth
        val stroke = minOf(right - left, width.coerceIn(1, 8))
        g.color = palette.guides[level % palette.guides.size]
        g.fillRect(left, top, stroke, height)
        bandLeft += stroke
    }
    // The stroke owns its pixels, even when translucent. Never blend it over a band.
    if (indicatorStyle.bands && bandLeft < right && palette.levels.isNotEmpty()) {
        g.color = palette.levels[level % palette.levels.size]
        g.fillRect(bandLeft, top, right - bandLeft, height)
    }
}

/** One renderer per editor, shared by physical indentation and virtual whitespace. */
internal class WrapPainter : CustomHighlighterRenderer {
    var frame: PaintFrame? = null

    override fun paint(editor: Editor, highlighter: RangeHighlighter, g: Graphics) {
        val snapshot = frame ?: return
        val document = editor.document
        // Refresh is queued after document changes. Never project old offsets onto a new version.
        if (snapshot.stamp != document.modificationStamp || snapshot.lines.isEmpty()) return
        val area = editor.scrollingModel.visibleArea
        val clip = g.clipBounds?.intersection(area) ?: area
        if (clip.isEmpty) return
        val graphics = g.create() as Graphics2D
        try {
            graphics.clip(clip)
            if (editor.selectionModel.hasSelection(true)) excludeSelections(editor, graphics, clip)
            val first = editor.yToVisualLine(clip.y)
            val last = editor.yToVisualLine(clip.y + clip.height - 1)
            for (row in first..last) {
                val origin = VisualPosition(row, 0)
                val offset = editor.visualPositionToOffset(origin)
                val number = document.getLineNumber(offset)
                val line = snapshot.lines[number] ?: continue
                if (editor.offsetToVisualPosition(offset, true, false).line != row) continue
                val top = editor.visualPositionToXY(origin).y
                val model = editor.softWrapModel
                val wrap = if (model.isSoftWrappingEnabled) model.getSoftWrap(offset) else null
                // The final virtual column belongs to the IDE's wrap arrow.
                val columns = when {
                    wrap != null && model.isVisible(wrap) -> wrap.indentInColumns - 1
                    else -> line.emptyColumns
                }
                if (columns > 0) {
                    paintVirtual(editor, graphics, snapshot, line.bands, row, top, columns, number)
                }
                if (line.ranges.isEmpty() || offset >= line.ranges.last().end) continue
                val nextRow = editor.visualPositionToOffset(VisualPosition(row + 1, 0))
                for (band in line.ranges) {
                    val start = maxOf(band.start, offset)
                    val end = minOf(band.end, nextRow)
                    if (end <= start || editor.foldingModel.isOffsetCollapsed(start)) continue
                    val left = editor.offsetToXY(start, true, false)
                    val right = editor.offsetToXY(end, false, true)
                    if (left.y == top && right.y == top) {
                        snapshot.fill(graphics, band.level, left.x, right.x, top, editor.lineHeight, number)
                    }
                }
            }
        } finally {
            graphics.dispose()
        }
    }

    private fun paintVirtual(
        editor: Editor,
        graphics: Graphics2D,
        snapshot: PaintFrame,
        bands: IndentBands,
        row: Int,
        top: Int,
        columns: Int,
        number: Int,
    ) {
        val limit = minOf(columns, MAX_PREFIX)
        var left = editor.visualPositionToXY(VisualPosition(row, 0)).x
        var level = bands.level(0)
        for (column in 1..limit) {
            val next = bands.level(column)
            if (next == level && column < limit) continue
            val right = editor.visualPositionToXY(VisualPosition(row, column)).x
            snapshot.fill(graphics, level, left, right, top, editor.lineHeight, number)
            left = right
            level = next
        }
    }

    // The platform paints selections before custom renderers. Preserve them even at full opacity.
    private fun excludeSelections(editor: Editor, graphics: Graphics2D, clip: Rectangle) {
        val selected = Path2D.Double()
        val height = editor.lineHeight
        val first = editor.yToVisualLine(clip.y)
        val last = editor.yToVisualLine(clip.y + clip.height - 1)
        for (caret in editor.caretModel.allCarets) {
            if (!caret.hasSelection()) continue
            val from = caret.selectionStartPosition
            val to = caret.selectionEndPosition
            if (from.line > last || to.line < first) continue
            val start = editor.visualPositionToXY(from)
            val end = editor.visualPositionToXY(to)
            if (start.y == end.y) {
                selected.append(
                    Rectangle(minOf(start.x, end.x), start.y, kotlin.math.abs(end.x - start.x), height),
                    false,
                )
            } else {
                selected.append(Rectangle(start.x, start.y, clip.x + clip.width - start.x, height), false)
                selected.append(Rectangle(clip.x, start.y + height, clip.width, end.y - start.y - height), false)
                selected.append(Rectangle(clip.x, end.y, end.x - clip.x, height), false)
            }
        }
        // Subtract once, including when column selections span many rows.
        graphics.clip(Area(clip).apply { subtract(Area(selected)) })
    }
}
