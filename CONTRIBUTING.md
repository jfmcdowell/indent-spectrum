# Contributing to Indent Spectrum

## Issues must be human-written

Write the title and description yourself, in your own words. Do not use AI to draft, rewrite or submit an issue. Short reports are welcome. You can attach screenshots, logs or a small code sample to show what you saw. Remove private code, paths and credentials before posting.

For a bug, include the IDE build, plugin version, steps to reproduce, and what you expected and observed. For a visual problem, include the indentation settings and whether you use soft wraps or split editors. For a feature request, describe a task that is difficult today and how the change would help.

[Open an issue](https://github.com/jfmcdowell/indent-spectrum/issues/new/choose)

## Disclose AI assistance in pull requests

AI-assisted contributions are welcome. **Disclose any AI assistance in the pull request description.** Include the tool, what it helped with, and how much of the contribution it produced. This includes research, suggestions, code, tests, documentation and review. If you used no AI, write “None” in the disclosure section.

For example, “Copilot suggested two test cases for wrapped lines. I wrote the renderer change and ran both tests in WebStorm.”

Review the entire change yourself. You are responsible for the submitted work and should be able to explain it. Report what you tested and any checks you skipped. Maintainers may ask for a human-written issue or a missing disclosure before reviewing a contribution.

## Checking a change

Use JDK 25 and the included Gradle wrapper. Run `./gradlew test buildPlugin` and `./gradlew verifyPlugin` for plugin changes. For rendering changes, include a screenshot or a small example that shows the difference. See the [development instructions](README.md#development) for WebStorm and JetBrains Client checks.
