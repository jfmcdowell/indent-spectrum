package dev.indentspectrum

import com.intellij.ide.starter.driver.engine.runIdeWithDriver
import com.intellij.ide.starter.models.IdeInfo
import com.intellij.ide.starter.models.TestCase
import com.intellij.ide.starter.plugins.PluginConfigurator
import com.intellij.ide.starter.project.LocalProjectInfo
import com.intellij.ide.starter.runner.Starter
import com.intellij.tools.ide.starter.product.webstorm.WebStorm
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.time.Duration.Companion.minutes

class SettingsUiTest {
    @Test
    fun settingsAndEditorRendering(@TempDir project: Path) {
        val version = checkNotNull(System.getProperty("ide.test.version"))
        val plugin = Path.of(checkNotNull(System.getProperty("path.to.build.plugin")))
        // Rows 3–5 share three levels, with no physical whitespace on row 4.
        Files.writeString(
            project.resolve("nested.txt"),
            "root\n    outer\n        inner {\n            first\n\n            final\n        }\n    end\nend\n",
        )
        Starter.newContext(
            testName = "settingsAndEditorRendering",
            TestCase(IdeInfo.WebStorm, LocalProjectInfo(project)).withVersion(version),
        ).apply {
            PluginConfigurator(this).installPluginFromPath(plugin)
            PluginConfigurator(this).installPluginFromPath(Path.of(System.getProperty("visual.probe")))
        }.runIdeWithDriver(pauseOnIndicators = 2.minutes).useDriverAndCloseIde {
            checkAppearanceControls()
            checkEditorRendering()
        }
    }
}
