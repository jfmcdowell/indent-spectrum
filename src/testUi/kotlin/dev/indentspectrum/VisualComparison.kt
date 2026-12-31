package dev.indentspectrum

import java.awt.image.BufferedImage
import java.nio.file.Files
import java.nio.file.Path
import javax.imageio.ImageIO

private fun BufferedImage.pixels() = getRGB(0, 0, width, height, null, 0, width)

internal fun samePixels(left: BufferedImage, right: BufferedImage) =
    left.width == right.width && left.height == right.height && left.pixels().contentEquals(right.pixels())

internal fun compareImages(expected: BufferedImage?, actual: BufferedImage, output: Path): Boolean {
    if (expected != null && samePixels(expected, actual)) return true
    Files.createDirectories(output)
    ImageIO.write(actual, "png", output.resolve("actual.png").toFile())
    if (expected == null) return false
    ImageIO.write(expected, "png", output.resolve("expected.png").toFile())
    val width = maxOf(expected.width, actual.width)
    val height = maxOf(expected.height, actual.height)
    val diff = BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until height) {
        for (x in 0 until width) {
            if (x >= expected.width || y >= expected.height || x >= actual.width || y >= actual.height ||
                expected.getRGB(x, y) != actual.getRGB(x, y)
            ) {
                diff.setRGB(x, y, 0xFFFF0055.toInt())
            }
        }
    }
    ImageIO.write(diff, "png", output.resolve("diff.png").toFile())
    return false
}
