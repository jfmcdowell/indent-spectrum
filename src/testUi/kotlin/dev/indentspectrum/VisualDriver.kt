package dev.indentspectrum

import com.intellij.driver.client.Driver
import com.intellij.driver.client.Remote
import com.intellij.driver.model.OnDispatcher
import com.intellij.driver.sdk.openFile
import com.intellij.driver.sdk.singleProject
import java.awt.Rectangle
import java.awt.Robot
import java.awt.image.BufferedImage
import java.nio.file.Path
import javax.imageio.ImageIO
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

@Remote("dev.indentspectrum.visual.EditorProbe", plugin = "dev.indentspectrum.visual")
internal interface Probe {
    fun open()
    fun configure(mode: String)
    fun geometry(): String
    fun render(): IntArray
    fun close()
}

internal fun Driver.checkEditorRendering() {
    openFile("nested.txt", singleProject())
    val probe = withContext(OnDispatcher.EDT) { new(Probe::class) }
    val robot = if (System.getenv("SPECTRUM_VISUAL_TEST") == "true") Robot() else null
    val failures = mutableListOf<String>()
    try {
        withContext(OnDispatcher.EDT) { probe.open() }
        for (mode in listOf("bands", "guides", "combined", "active", "disabled")) {
            withContext(OnDispatcher.EDT) { probe.configure(mode) }
            val deadline = TimeSource.Monotonic.markNow() + 20.seconds
            val baseline = if (robot == null) null else Probe::class.java.getResource("/baselines/$mode.png")
            val expectedScreen = baseline?.let { ImageIO.read(it) }
            var previous: BufferedImage? = null
            var previousArea: Rectangle? = null
            while (true) {
                Thread.sleep(150)
                val geometry = withContext(OnDispatcher.EDT) { probe.geometry() }
                if (geometry.isEmpty()) {
                    check(!deadline.hasPassedNow()) { "Editor markup did not settle for $mode" }
                    previous = null
                    continue
                }
                val values = geometry.split(",").map(String::toInt)
                val edges = values.drop(3)
                val area = Rectangle(values[0], values[1], edges.last(), values[2])
                val output = Path.of("build/reports/visual", mode)
                if (robot != null) {
                    val screen = robot.createScreenCapture(area)
                    // A delayed repaint can leave two identical frames of the *previous* mode on screen.
                    // Require two consecutive exact matches, bounded even for a permanent regression.
                    val stable = previousArea == area && previous?.let { samePixels(it, screen) } == true
                    val matches = expectedScreen != null && samePixels(expectedScreen, screen)
                    if (!stable || !matches) {
                        previousArea = area
                        previous = screen
                        if (!deadline.hasPassedNow() && (expectedScreen != null || !stable)) continue
                        compareImages(expectedScreen, screen, output)
                        failures.add("$mode screenshot")
                    }
                }
                if (mode != "disabled") {
                    val pixels = withContext(OnDispatcher.EDT) { probe.render() }
                    val actual = BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_ARGB)
                    actual.setRGB(0, 0, area.width, area.height, pixels, 0, area.width)
                    val expected = expectedRenderer(mode, edges, area.height)
                    if (!compareImages(expected, actual, output.resolve("renderer"))) failures.add("$mode renderer")
                }
                break
            }
        }
        check(failures.isEmpty()) { "Visual mismatches: $failures. See build/reports/visual" }
    } finally {
        withContext(OnDispatcher.EDT) { probe.close() }
    }
}

// The oracle uses document offsets from the real editor, independently of the plugin's paint calculations.
private fun expectedRenderer(mode: String, edges: List<Int>, height: Int): BufferedImage {
    val colors = intArrayOf(0xFF28465C.toInt(), 0xFF235645.toInt(), 0xFF674C39.toInt())
    val image = BufferedImage(edges.last(), height, BufferedImage.TYPE_INT_ARGB)
    for (level in colors.indices) {
        val left = edges[level]
        val width = if (mode == "active" && level == 2) 3 else 1
        for (x in left until edges[level + 1]) {
            val color = when {
                mode != "bands" && x - left < width -> 0xFFAACCEE.toInt()
                mode != "guides" -> colors[level]
                else -> 0
            }
            for (y in 0 until height) image.setRGB(x, y, color)
        }
    }
    return image
}
