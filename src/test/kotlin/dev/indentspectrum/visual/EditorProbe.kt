package dev.indentspectrum.visual

import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.colors.EditorColors
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.colors.EditorColorsScheme
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.fileEditor.FileEditorManager
import com.intellij.openapi.project.ProjectManager
import com.intellij.openapi.vfs.LocalFileSystem
import dev.indentspectrum.IndicatorStyle
import dev.indentspectrum.Palette
import dev.indentspectrum.SpectrumOptions
import dev.indentspectrum.SpectrumSettings
import dev.indentspectrum.WrapPainter
import dev.indentspectrum.colors
import java.awt.Color
import java.awt.Rectangle
import java.awt.image.BufferedImage

/** Runs on the IDE's EDT. Only the test fixture plugin contains this class. */
class EditorProbe {
    private val project = ProjectManager.getInstance().openProjects.single()
    private val manager = FileEditorManager.getInstance(project)
    private val settings = SpectrumSettings.get()
    private val original = settings.state
    private val file = checkNotNull(LocalFileSystem.getInstance().findFileByPath("${project.basePath}/nested.txt"))
    private lateinit var editor: Editor

    fun open() {
        editor = checkNotNull(manager.selectedTextEditor)
        check(editor.virtualFile == file)
        val scheme = checkNotNull(EditorColorsManager.getInstance().getScheme("Darcula"))
        val isolated = scheme.clone() as EditorColorsScheme
        // Native indent guides can remain visible while the IDE recomputes highlighting.
        isolated.setColor(EditorColors.INDENT_GUIDE_COLOR, Color(0, true))
        isolated.setColor(EditorColors.SELECTED_INDENT_GUIDE_COLOR, Color(0, true))
        isolated.setColor(EditorColors.MATCHED_BRACES_INDENT_GUIDE_COLOR, Color(0, true))
        (editor as EditorEx).setColorsScheme(isolated)
        editor.settings.isIndentGuidesShown = false
        editor.settings.isWhitespacesShown = false
    }

    fun configure(mode: String) {
        // Only the active scenario should engage the IDE's enclosing-scope highlighting.
        editor.caretModel.moveToOffset(if (mode == "active") editor.document.getLineEndOffset(2) else 0)
        settings.setOptions(
            SpectrumOptions(
                enabled = mode != "disabled",
                indicatorStyle = when (mode) {
                    "bands" -> IndicatorStyle.BANDS
                    "guides" -> IndicatorStyle.LINES
                    else -> IndicatorStyle.BOTH
                },
                palette = Palette.CUSTOM,
                customPalette = "FFCC3344,FF28465C,FF235645,FF674C39",
                fixedGuideColor = true,
                guideColor = "FFAACCEE",
                highlightActiveIndent = mode == "active",
                activeLineWidth = 3,
            ),
        )
    }

    fun close() {
        settings.setOptions(original)
        manager.closeFile(file)
    }

    private fun bounds(): Rectangle {
        val start = editor.document.getLineStartOffset(3)
        val origin = editor.offsetToXY(start)
        return Rectangle(origin.x, origin.y, editor.offsetToXY(start + 12).x - origin.x, editor.lineHeight * 3)
    }

    // Wait for the installed plugin's asynchronous refresh, including disable/removal.
    fun geometry(): String {
        val bounds = bounds()
        val component = editor.contentComponent
        if (!component.isShowing || !editor.scrollingModel.visibleArea.contains(bounds)) return ""
        val markers = editor.markupModel.allHighlighters.filter { it.customRenderer is WrapPainter }
        val options = settings.state
        if (options.enabled) {
            val painter = markers.singleOrNull()?.customRenderer as? WrapPainter ?: return ""
            val frame = painter.frame ?: return ""
            if (frame.stamp != editor.document.modificationStamp || frame.indicatorStyle != options.indicatorStyle ||
                frame.colors != options.colors(editor.colorsScheme) ||
                (frame.active != null) != options.highlightActiveIndent || !(3..5).all { it in frame.lines }
            ) {
                return ""
            }
        } else if (markers.isNotEmpty()) {
            return ""
        }
        val start = editor.document.getLineStartOffset(3)
        val edges = (0..3).map { editor.offsetToXY(start + 4 * it).x - bounds.x }
        val screen = component.locationOnScreen
        return (listOf(screen.x + bounds.x, screen.y + bounds.y, bounds.height) + edges).joinToString(",")
    }

    fun render(): IntArray {
        val marker = editor.markupModel.allHighlighters.single { it.customRenderer is WrapPainter }
        val bounds = bounds()
        val image = BufferedImage(bounds.width, bounds.height, BufferedImage.TYPE_INT_ARGB)
        val graphics = image.createGraphics()
        try {
            graphics.translate(-bounds.x, -bounds.y)
            graphics.clip = bounds
            checkNotNull(marker.customRenderer).paint(editor, marker, graphics)
        } finally {
            graphics.dispose()
        }
        return image.getRGB(0, 0, bounds.width, bounds.height, null, 0, bounds.width)
    }
}
