package dev.indentspectrum

import kotlin.test.Test

class FiltersTest {
    @Test
    fun inclusionMatchesLanguageAliasesAndExclusionsWin() {
        val filters = SpectrumOptions(
            includedLanguages = " Kotlin; Java* , TypeScript* ",
            excludedHighlightLanguages = "javascript; TSX",
        )
        check(filters.allowsLanguage("JAVA"))
        check(filters.allowsLanguage("kotlin"))
        check(!filters.allowsLanguage("JavaScript"))
        check(!filters.allowsLanguage("TSX", "TypeScript JSX"))
        check(filters.allowsLanguage("TS", "TypeScript"))
        check(!filters.allowsLanguage("SQL"))
        check(!filters.allowsLanguage())
        check(filters.copy(includedLanguages = "").allowsLanguage("SQL"))
        check(SpectrumOptions().allowsLanguage())
        check(!SpectrumOptions(excludedHighlightLanguages = "*").allowsLanguage("Java"))
    }
}
