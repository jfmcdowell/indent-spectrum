# Indent Spectrum

This file is the repository contract. Keep optional agent definitions, skills and MCP settings under `.agents/`. A normal build needs only the Gradle wrapper and JDK 25.

Build a free Kotlin editor plugin for the latest stable WebStorm and matching JetBrains Client. All features stay free without accounts, trials or license keys. Compare behavior with [Indent Rainbow](https://github.com/dima74/intellij-indent-rainbow) and use [Biome](https://github.com/biomejs/biome-intellij) for plugin development examples.

## Working on the plugin

- Follow [CONTRIBUTING.md](CONTRIBUTING.md). Leave issue drafting, rewriting and submission to humans. When preparing a pull request, disclose AI assistance, its extent and the checks actually performed.
- Start unfamiliar searches with `jbcontext search`. Follow relevant hits to the source and tests.
- Keep indentation math independent of IDE APIs. Distinguish document offsets, tab stops and visual columns. Never change the user's text.
- Use public IntelliJ Platform APIs and the IDE's bundled Kotlin runtime. Keep editor callbacks bounded, avoid blocking the UI thread, and dispose listeners and highlights when the editor closes.
- For rendering or threading work, consult the optional `intellij-editor` and `intellij-threading` skills. WebStorm and Kotlin documentation MCP servers are optional. Keep private code out of external queries.

## Checks

Run `./gradlew test buildPlugin`. For visual changes, use `./gradlew runIde` and check mixed indentation, wraps, scrolling, undo, split editors and disposal. For remote changes use `./gradlew runIdeRemote`. Run `./gradlew verifyPlugin` for compatibility. Report what was actually tested. Publish only on explicit request.
