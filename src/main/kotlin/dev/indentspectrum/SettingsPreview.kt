package dev.indentspectrum

import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.EditorFontType
import com.intellij.util.ui.JBUI
import java.awt.Dimension
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import javax.swing.JComponent

/** A static sample keeps unapplied settings local to the dialog, without creating an editor. */
internal class SettingsPreview(private val options: () -> SpectrumOptions) : JComponent() {
    private val sample = listOf(
        "function visit(items) {",
        "    for (const item of items) {",
        "        if (item.ready) {",
        "            save(item)",
        "        }",
        "    \tcheck(item) // mixed tabs and spaces",
        "    }",
        "}",
    )

    override fun getPreferredSize(): Dimension {
        val font = EditorColorsManager.getInstance().globalScheme.getFont(EditorFontType.PLAIN)
        return Dimension(JBUI.scale(350), getFontMetrics(font).height * sample.size + JBUI.scale(16))
    }

    override fun paintComponent(g: Graphics) {
        val scheme = EditorColorsManager.getInstance().globalScheme
        val state = options()
        val colors = state.colors(scheme)
        val frame = state.paintFrame(0, emptyMap(), colors).copy(
            active = if (state.highlightActiveIndent) ActiveIndent(1, 2..5) else null,
        )
        val canvas = g.create() as Graphics2D
        try {
            canvas.color = scheme.defaultBackground
            canvas.fillRect(0, 0, width, height)
            canvas.font = scheme.getFont(EditorFontType.PLAIN)
            canvas.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            val metrics = canvas.fontMetrics
            val space = metrics.charWidth(' ')
            val left = JBUI.scale(12)
            for ((row, line) in sample.withIndex()) {
                val text = line.trimStart()
                val prefix = line.take(line.length - text.length)
                val width = columns(prefix, 4)
                val y = JBUI.scale(8) + row * metrics.height
                val end = left + width * space
                if (state.enabled) {
                    if (state.highlightMixed && mixedIndent(prefix, 0, prefix.length)) {
                        frame.fill(canvas, -1, left, end, y, metrics.height)
                    } else {
                        for (column in 0 until width step 4) {
                            val x = left + column * space
                            frame.fill(canvas, column / 4, x, minOf(x + 4 * space, end), y, metrics.height, row)
                        }
                    }
                }
                canvas.color = scheme.defaultForeground
                canvas.drawString(text, end, y + metrics.ascent)
            }
        } finally {
            canvas.dispose()
        }
    }
}
