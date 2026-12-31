package dev.indentspectrum

import com.intellij.openapi.editor.Document
import kotlin.test.Test

class DocumentIndentsTest {
    @Test
    fun cachesWithinOnePassAndRecalculatesAfterAnEdit() {
        var content = "  a\n      b"
        var parentReads = 0
        val document = stub<Document> { name, line ->
            when (name) {
                "getCharsSequence" -> content

                "getLineStartOffset" -> if (line == 0) {
                    parentReads++
                    0
                } else {
                    4
                }

                "getLineEndOffset" -> if (line == 0) 3 else content.length

                else -> error(name)
            }
        }

        val firstPass = DocumentIndents(document, indent = 2, tab = 4)
        val bands = firstPass.bands(1)
        check(bands.level(5) == 1)
        check(firstPass.bands(1) === bands)
        firstPass.bands(0)
        check(parentReads == 1)

        content = "  a\n    b"
        val nextPass = DocumentIndents(document, indent = 2, tab = 4)
        check(nextPass.bands(1).level(5) == 2)
    }
}
