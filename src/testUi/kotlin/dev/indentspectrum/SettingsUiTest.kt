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
import java.nio.file.Path
import kotlin.time.Duration.Companion.minutes

class SettingsUiTest {
    @Test
    fun appearanceSettingsReset(@TempDir project: Path) {
        val version = checkNotNull(System.getProperty("ide.test.version"))
        val plugin = Path.of(checkNotNull(System.getProperty("path.to.build.plugin")))
        Starter.newContext(
            testName = "appearanceSettingsReset",
            TestCase(IdeInfo.WebStorm, LocalProjectInfo(project)).withVersion(version),
        ).apply {
            PluginConfigurator(this).installPluginFromPath(plugin)
        }.runIdeWithDriver(pauseOnIndicators = 2.minutes).useDriverAndCloseIde {
            checkAppearanceControls()
        }
    }
}
