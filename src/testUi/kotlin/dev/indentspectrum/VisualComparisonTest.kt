package dev.indentspectrum

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO

class VisualComparisonTest {
    @Test
    fun oneMissingCornerPixelFailsAndProducesEvidence(@TempDir output: Path) {
        val expected = BufferedImage(32, 40, BufferedImage.TYPE_INT_RGB)
        val actual = BufferedImage(32, 40, BufferedImage.TYPE_INT_RGB)
        check(compareImages(expected, actual, output))
        actual.setRGB(31, 19, 0xFFFFFF)
        check(!compareImages(expected, actual, output))
        fun read(name: String) = ImageIO.read(output.resolve("$name.png").toFile())
        check(samePixels(read("expected"), expected))
        check(samePixels(read("actual"), actual))
        val diff = read("diff")
        check(diff.getRGB(31, 19) == 0xFFFF0055.toInt())
        check(diff.getRGB(31, 20) == 0)
    }

    @Test
    fun missingAndResizedBaselinesFail(@TempDir output: Path) {
        val image = BufferedImage(3, 4, BufferedImage.TYPE_INT_RGB)
        check(!compareImages(null, image, output))
        check(Files.exists(output.resolve("actual.png")))
        check(!Files.exists(output.resolve("expected.png")))
        check(!compareImages(image, BufferedImage(4, 3, BufferedImage.TYPE_INT_RGB), output))
    }
}
