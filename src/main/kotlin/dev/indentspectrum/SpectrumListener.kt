package dev.indentspectrum

import com.intellij.ide.plugins.DynamicPluginListener
import com.intellij.ide.plugins.IdeaPluginDescriptor
import com.intellij.lang.LanguageUtil
import com.intellij.openapi.Disposable
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.ToggleAction
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.application.EDT
import com.intellij.openapi.application.readAction
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.service
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.EditorKind
import com.intellij.openapi.editor.VisualPosition
import com.intellij.openapi.editor.event.CaretEvent
import com.intellij.openapi.editor.event.CaretListener
import com.intellij.openapi.editor.event.DocumentEvent
import com.intellij.openapi.editor.event.DocumentListener
import com.intellij.openapi.editor.event.EditorFactoryEvent
import com.intellij.openapi.editor.event.EditorFactoryListener
import com.intellij.openapi.editor.ex.FoldingListener
import com.intellij.openapi.editor.ex.FoldingModelEx
import com.intellij.openapi.editor.markup.HighlighterLayer
import com.intellij.openapi.editor.markup.HighlighterTargetArea
import com.intellij.openapi.editor.markup.RangeHighlighter
import com.intellij.openapi.editor.markup.TextAttributes
import com.intellij.openapi.fileTypes.LanguageFileType
import com.intellij.openapi.project.DumbAware
import com.intellij.openapi.util.Disposer
import com.intellij.openapi.vfs.VirtualFileManager
import com.intellij.openapi.vfs.newvfs.BulkFileListener
import com.intellij.openapi.vfs.newvfs.events.VFileEvent
import com.intellij.openapi.vfs.newvfs.events.VFilePropertyChangeEvent
import com.intellij.psi.codeStyle.CodeStyleSettingsManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.beans.PropertyChangeListener
import java.util.concurrent.atomic.AtomicBoolean

internal class ToggleSpectrum :
    ToggleAction(),
    DumbAware {
    override fun getActionUpdateThread() = ActionUpdateThread.BGT
    override fun isSelected(e: AnActionEvent) = SpectrumSettings.get().state.enabled
    override fun setSelected(e: AnActionEvent, state: Boolean) {
        val settings = SpectrumSettings.get()
        settings.setOptions(settings.state.copy(enabled = state))
    }
}

// Compare with Clipboard can create writable diff panes. Read-only status alone is insufficient.
internal fun supportsEditor(kind: EditorKind) = kind == EditorKind.MAIN_EDITOR

internal class SpectrumListener :
    EditorFactoryListener,
    DynamicPluginListener {
    override fun pluginLoaded(pluginDescriptor: IdeaPluginDescriptor) {
        if (pluginDescriptor.pluginId.idString == "dev.indentspectrum") {
            EditorFactory.getInstance().allEditors.forEach(::attach)
        }
    }

    override fun editorCreated(event: EditorFactoryEvent) = attach(event.editor)

    private fun attach(editor: Editor) {
        if (!editor.isDisposed && supportsEditor(editor.editorKind)) {
            editor.project?.takeUnless { it.isDisposed }?.service<SpectrumEditors>()?.attach(editor)
        }
    }

    override fun editorReleased(event: EditorFactoryEvent) {
        event.editor.project?.takeUnless { it.isDisposed }?.getServiceIfCreated(SpectrumEditors::class.java)
            ?.detach(event.editor)
    }
}

@Service(Service.Level.PROJECT)
internal class SpectrumEditors(private val scope: CoroutineScope) : Disposable {
    private val views = mutableMapOf<Editor, SpectrumView>()

    init {
        ApplicationManager.getApplication().messageBus.connect(this).subscribe(
            VirtualFileManager.VFS_CHANGES,
            object : BulkFileListener {
                override fun after(events: List<VFileEvent>) {
                    val changed = events.filterIsInstance<VFilePropertyChangeEvent>()
                        .filter { it.isRename }.mapTo(mutableSetOf()) { it.file }
                    if (changed.isEmpty()) return
                    for ((editor, view) in views) {
                        if (!editor.isDisposed && editor.virtualFile in changed) view.schedule()
                    }
                }
            },
        )
    }

    fun attach(editor: Editor) {
        if (editor in views) return
        val view = SpectrumView(editor, scope)
        Disposer.register(this, view)
        views[editor] = view
        view.listen()
    }

    fun detach(editor: Editor) {
        views.remove(editor)?.let { Disposer.dispose(it) }
    }

    override fun dispose() = views.clear()
}

private class SpectrumView(private val editor: Editor, private val scope: CoroutineScope) : Disposable {
    private val project = requireNotNull(editor.project)
    private val painter = WrapPainter()
    private val pending = AtomicBoolean()
    private val writableListener = PropertyChangeListener { schedule() }
    private var marker: RangeHighlighter? = null
    private var computation: Job? = null
    private var disposed = false
    private val remote = System.getProperty("idea.platform.prefix") == "JetBrainsClient"

    fun listen() {
        SpectrumSettings.get().onChange(this) { schedule() }
        editor.caretModel.addCaretListener(
            object : CaretListener {
                override fun caretPositionChanged(event: CaretEvent) {
                    val frame = painter.frame ?: return
                    if (!SpectrumSettings.get().state.highlightActiveIndent) return
                    if (frame.stamp != editor.document.modificationStamp || editor.isDisposed) return
                    val updated = withActiveIndent(frame)
                    if (updated !== frame) {
                        painter.frame = updated
                        editor.contentComponent.repaint(editor.scrollingModel.visibleArea)
                    }
                }
            },
            this,
        )
        editor.scrollingModel.addVisibleAreaListener({ schedule() }, this)
        editor.document.addPropertyChangeListener(writableListener)
        editor.document.addDocumentListener(
            object : DocumentListener {
                override fun documentChanged(event: DocumentEvent) = schedule()
            },
            this,
        )
        (editor.foldingModel as? FoldingModelEx)?.addListener(
            object : FoldingListener {
                override fun onFoldProcessingEnd() = schedule()
            },
            this,
        )
        if (!remote) {
            CodeStyleSettingsManager.getInstance(project).subscribe({ schedule() }, this)
        }
        schedule()
    }

    private fun withActiveIndent(frame: PaintFrame): PaintFrame {
        val offset = editor.caretModel.offset
        val text = editor.document.charsSequence
        fun bracketAt(index: Int) = text.getOrNull(index)?.takeIf { it in "()[]{}" }
        val bracket = bracketAt(offset) ?: bracketAt(offset - 1)
        val active = activeIndent(frame.lines, editor.document.getLineNumber(offset), bracket)
        return if (frame.active == active) frame else frame.copy(active = active)
    }

    fun schedule() {
        if (!pending.compareAndSet(false, true)) return
        scope.launch(Dispatchers.EDT) {
            pending.set(false)
            if (disposed || editor.isDisposed || project.isDisposed) return@launch
            computation?.cancel()
            computation = scope.launch(Dispatchers.EDT) { refresh() }
        }
    }

    private suspend fun refresh() {
        val options = SpectrumSettings.get().state
        val document = editor.document
        val area = editor.scrollingModel.visibleArea
        val file = editor.virtualFile
        val type = file?.fileType
        val names = listOfNotNull(type?.name, type?.displayName, file?.name, file?.extension).toTypedArray()
        // Keep filename patterns separate from language names. Plain file types may lack a Language.
        val language = if (!remote &&
            file != null &&
            options.enabled &&
            (options.includedLanguages.isNotBlank() || options.excludedHighlightLanguages.isNotBlank())
        ) {
            // Template files may be identified as HTML until project language substitution.
            readAction { if (file.isValid) LanguageUtil.getLanguageForPsi(project, file) else null }
        } else {
            (type as? LanguageFileType)?.language
        }
        val languages = listOfNotNull(language?.id, language?.displayName, type?.name, type?.displayName).toTypedArray()
        val readOnly = editor.isViewer || !document.isWritable || file?.isWritable == false
        if (!options.allows(document.lineCount, readOnly, *names) || !options.allowsLanguage(*languages)) {
            painter.frame = null
            marker?.dispose()
            marker = null
            return
        }
        if (area.isEmpty) return
        val stamp = document.modificationStamp
        val tab = editor.settings.getTabSize(project).coerceAtLeast(1)
        val first = editor.yToVisualLine(area.y)
        val last = editor.yToVisualLine(area.y + area.height - 1)
        val lines = linkedSetOf<Int>()
        for (row in first..last) {
            val line = editor.visualToLogicalPosition(VisualPosition(row, 0)).line
            if (line in 0 until document.lineCount) lines.add(line)
        }
        val result = readAction {
            if (document.modificationStamp != stamp) {
                null
            } else {
                visibleLines(project, document, lines, tab, options, remote)
            }
        } ?: return
        val colors = options.colors(editor.colorsScheme)
        if (disposed || editor.isDisposed || project.isDisposed || document.modificationStamp != stamp) return
        if (marker?.isValid != true) {
            marker?.dispose()
            marker = editor.markupModel.addRangeHighlighter(
                0,
                document.textLength,
                HighlighterLayer.FIRST,
                TextAttributes(),
                HighlighterTargetArea.EXACT_RANGE,
            ).apply {
                isGreedyToLeft = true
                isGreedyToRight = true
                customRenderer = painter
            }
        }
        val frame = options.paintFrame(stamp, result, colors)
        painter.frame = if (options.highlightActiveIndent) withActiveIndent(frame) else frame
        editor.contentComponent.repaint(area)
    }

    override fun dispose() {
        disposed = true
        computation?.cancel()
        editor.document.removePropertyChangeListener(writableListener)
        marker?.dispose()
        painter.frame = null
    }
}
