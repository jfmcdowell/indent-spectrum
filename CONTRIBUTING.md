# Contributing to Indent Spectrum

For security concerns, follow the [private reporting instructions](SECURITY.md).

## Issues must be human-written

Write the title and description yourself, in your own words. Do not use AI to draft, rewrite or submit an issue. Short reports are welcome. You can attach screenshots, logs or a small code sample to show what you saw. Remove private code, paths and credentials before posting.

For a bug, include the IDE build, plugin version, steps to reproduce, and what you expected and observed. For a visual problem, include the indentation settings and whether you use soft wraps or split editors. For a feature request, describe a task that is difficult today and how the change would help.

[Open an issue](https://github.com/jfmcdowell/indent-spectrum/issues/new/choose)

## Disclose AI assistance in pull requests

AI-assisted contributions are welcome. **Disclose any AI assistance in the pull request description.** Include the tool, what it helped with, and how much of the contribution it produced. This includes research, suggestions, code, tests, documentation and review. If you used no AI, write “None” in the disclosure section.

For example, “Copilot suggested two test cases for wrapped lines. I wrote the renderer change and ran both tests in WebStorm.”

Review the entire change yourself. You are responsible for the submitted work and should be able to explain it. Report what you tested and any checks you skipped. Maintainers may ask for a human-written issue or a missing disclosure before reviewing a contribution.

## Commit messages and pull request titles

Use `type(scope): short description`, for example `fix(rendering): keep guides aligned across soft wraps`. Start the description in lowercase and omit the final period. Limit the header and each body line to 100 characters. Leave a blank line before the body and footer.

For `fix` and `feat` commits, link the related GitHub issue when one exists. A missing reference produces a warning and still allows the commit. Other commit types and PR titles skip this warning. The automatic squash suffix `(#123)` identifies the PR and does not count as an issue reference.

```text
fix(rendering): keep guides aligned across soft wraps

Refs: #123
```

In the PR description, use `Refs: #123` to link a related issue or `Fixes #123` to close it on merge. You can use the same wording in a commit footer.

Choose a type from `chore`, `ci`, `docs`, `feat`, `fix`, `refactor`, `revert`, `style` or `test`. Use the scope of the area being changed, including for tests and documentation.

| Scope | Use for |
| --- | --- |
| `editor` | Editor events, lifecycle and caret handling |
| `indentation` | Indent levels, tab stops and adaptive widths |
| `rendering` | Bands, guides, folds and soft wraps |
| `colors` | Palettes, themes and opacity |
| `filters` | File and language selection |
| `settings` | Preferences, persistence and preview |
| `client` | Remote development and JetBrains Client |
| `plugin` | Plugin metadata, actions and IDE compatibility |
| `build` | Gradle, dependencies and packaging |
| `release` | Releases and update feeds |
| `tooling` | Developer tools, Git hooks and CI |
| `agents` | Agent instructions and configuration |
| `repo` | Repository-wide documentation and policies |

GitHub Actions checks new commits on main and pull requests. It also checks the PR title with the appended PR number, so leave room for the suffix. The rules live in [commitlint.config.ts](commitlint.config.ts).

For optional local checks, use Node.js 24 or newer and the pnpm version pinned in `package.json`. Run `pnpm install --frozen-lockfile --ignore-scripts`, then `lefthook install` with Lefthook installed. The commit-msg hook checks each message before Git creates the commit. Gradle builds do not require these tools.

## Checking a change

Use JDK 25 and the included Gradle wrapper. Run `./gradlew ktlintCheck test buildPlugin` and `./gradlew verifyPlugin` for plugin changes. Use `./gradlew ktlintFormat` to apply automatic Kotlin formatting and review the diff. For rendering changes, include a screenshot or a small example that shows the difference. See the [development instructions](README.md#development) for WebStorm and JetBrains Client checks.
