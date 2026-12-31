package dev.indentspectrum

import com.intellij.driver.client.Driver
import com.intellij.driver.client.Remote
import com.intellij.driver.model.OnDispatcher

@Remote("dev.indentspectrum.SpectrumConfigurable", plugin = "dev.indentspectrum")
internal interface SettingsPage {
    fun createComponent(): ContainerRef
    fun reset()
    fun isModified(): Boolean
    fun disposeUIResources()
}

@Remote("javax.swing.JDialog")
internal interface SettingsDialog {
    fun setContentPane(panel: ContainerRef)
    fun pack()
    fun setVisible(visible: Boolean)
    fun dispose()
}

@Remote("java.awt.Container")
internal interface ContainerRef {
    fun getComponentCount(): Int
    fun getComponent(index: Int): ContainerRef
    fun getAccessibleContext(): AccessibleRef?
}

@Remote("javax.accessibility.AccessibleContext")
internal interface AccessibleRef {
    fun getAccessibleName(): String?
}

@Remote("javax.swing.JCheckBox")
internal interface CheckBoxRef {
    fun isShowing(): Boolean
    fun isEnabled(): Boolean
    fun isSelected(): Boolean
    fun doClick()
}

private fun ContainerRef.descendants(): Sequence<ContainerRef> = sequence {
    for (index in 0 until getComponentCount()) {
        val child = getComponent(index)
        yield(child)
        yieldAll(child.descendants())
    }
}

internal fun Driver.checkAppearanceControls() = withContext(OnDispatcher.EDT) {
    val page = new(SettingsPage::class)
    val dialog = new(SettingsDialog::class)
    try {
        val panel = page.createComponent()
        page.reset()
        dialog.setContentPane(panel)
        dialog.pack()
        dialog.setVisible(true)
        check(!page.isModified())
        fun checkbox(label: String): CheckBoxRef {
            val control = panel.descendants().first {
                it.getAccessibleContext()?.getAccessibleName() == label
            }
            return cast(control, CheckBoxRef::class)
        }
        val bands = checkbox("Filled bands")
        val guides = checkbox("Vertical guides")
        val fixed = checkbox("Fixed guide color")
        val mixed = checkbox("Tint mixed tabs and spaces")
        check(bands.isSelected() && !guides.isSelected() && !fixed.isEnabled())
        guides.doClick()
        check(bands.isSelected() && guides.isSelected() && fixed.isEnabled())
        fixed.doClick()
        bands.doClick()
        check(!bands.isSelected() && guides.isSelected() && fixed.isSelected())
        check(mixed.isShowing() && mixed.isEnabled() && !mixed.isSelected())
        mixed.doClick()
        check(mixed.isSelected() && page.isModified())
        page.reset()
        check(!mixed.isSelected() && !page.isModified())
        check(bands.isSelected() && !guides.isSelected() && !fixed.isEnabled())
    } finally {
        dialog.dispose()
        page.disposeUIResources()
    }
}
