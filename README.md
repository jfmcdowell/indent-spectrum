# Indent Spectrum

Follow nested blocks in WebStorm with colored bands, vertical guides or both. Trace a closing brace back to its opening line across blank lines and soft wraps. Indent Spectrum never edits your files. All features are free.

![WebStorm showing the Lagoon palette in a nested TypeScript function](docs/screenshots/lagoon.png)

<details>
<summary>See vertical lines, more palettes and the live settings preview</summary>

![Lagoon vertical lines in a TypeScript function](docs/screenshots/lines.png)

![The green guide marks the block inside the selected brace](docs/screenshots/active-block.png)

![Lagoon bands and guides with a wider active guide](docs/screenshots/combined.png)

![A fixed blue guide color alongside alternating backgrounds](docs/screenshots/fixed-guides.png)

![Follow IDE Theme in WebStorm](docs/screenshots/theme.png)

![Ember indentation bands](docs/screenshots/ember.png)

![Preview of the Lagoon palette and appearance settings](docs/screenshots/settings.png)

</details>

## Use the plugin

Download the [latest stable ZIP](https://github.com/jfmcdowell/indent-spectrum/releases/latest) and install it from **Settings → Plugins → ⚙ → Install Plugin from Disk**. Toggle the plugin from **View → Appearance → Indent Spectrum**. Open **Settings → Editor → Indent Spectrum** to change the defaults.

### Appearance

Turn **Filled bands** and **Vertical guides** on independently. Bands are on by default. With both enabled, the guide occupies the left edge of each indentation level and the band fills the remaining space. Turning both off leaves only the optional mixed whitespace tint.

Guides follow the palette by default. Enable **Fixed guide color** to use one color at every depth while keeping the background palette. Enter an `AARRGGBB` value such as `80919DB0`, where the first two digits set opacity.

Enable **Emphasize current block** to increase opacity at the caret by 1× to 4× (default 2×), capped at full opacity. Transparent colors stay transparent. Set normal and active guide widths separately from 1 to 8 px (defaults 1 and 2 px). To change only the width, use 1× opacity.

On an opening or closing bracket, the plugin uses the indentation inside the bracket. It estimates the block from visible lines, so folded code and unusual alignment can affect the result. Adaptive indentation infers nesting from nearby lines. Disable it for a fixed step.

**Follow IDE Theme** uses indentation colors from the active scheme, then syntax colors, with Lagoon as a fallback. You can also choose Lagoon, Ember, Custom or Editor color scheme. For Custom, enter comma-separated `AARRGGBB` values starting with the mixed whitespace tint followed by at least two level colors. Edit scheme colors under **Editor → Color Scheme → Indent Spectrum**.

**Tint mixed tabs and spaces** gives leading whitespace a separate color when it contains both characters in either order. This option is off by default. Indent Spectrum visualizes indentation and leaves correctness checks to your IDE, linter or formatter.

### Files and languages

Use file masks such as `*.ts; *.js` and language names or wildcards such as `TypeScript; Java*`. An empty language inclusion list allows all languages. Exclusions win. To skip Django templates, exclude `DjangoTemplate` when the IDE recognizes that language. Diff editors are always skipped. Read-only files are skipped by default. Set a positive line limit to skip larger files. Zero means unlimited.

## Contributing

[Report security vulnerabilities privately](SECURITY.md).

Write issues yourself in your own words. Disclose any AI assistance and its extent in your pull request description. See the [contribution guidelines](CONTRIBUTING.md) before [opening an issue](https://github.com/jfmcdowell/indent-spectrum/issues/new/choose) or submitting a change.

## Development

The target is WebStorm 2026.3.2 with JDK 25. On macOS, if only the system Java stub is available, the wrapper uses the runtime bundled with `/Applications/WebStorm.app`. An explicit `JAVA_HOME` takes precedence.

```sh
./gradlew ktlintCheck test buildPlugin
./gradlew runIde
```

The ZIP goes in `build/distributions/`. Pass `-PwebstormPath=/path/to/IDE` for another installation. Use `./gradlew verifyPlugin` for compatibility and `./gradlew runIdeRemote` for JetBrains Client.

## Scheduled compatibility checks

The **WebStorm compatibility** workflow runs Mondays at 06:23 UTC and on manual dispatch. It builds against the pinned SDK and verifies that ZIP against the latest stable WebStorm and the newest EAP when its build number is higher. The run summary lists the targets and the artifact contains Plugin Verifier reports. This check never publishes a release or changes the SDK.

To reproduce a run, copy its comma-separated targets into `./gradlew verifyPlugin -PverificationTargets=2026.3.2`. Without the property, verification uses the build IDE.

## WebStorm UI and rendering tests

Run `./gradlew testUi` on a graphical desktop. [JetBrains Starter and Driver](https://plugins.jetbrains.com/docs/intellij/integration-tests-intro.html) launch WebStorm with a temporary project, the built plugin ZIP and a separate test probe. The probe is excluded from the distribution. The first run may download the IDE. See `build/reports/tests/testUi/index.html` for results.

The suite checks the settings form and reset behavior, then opens a nested text file. It uses real editor coordinates to check every rendered indentation pixel across two code lines and the blank line between them. It covers filled bands, one-pixel guides, both together, a three-pixel active guide and removal of the renderer when disabled.

CI also compares the visible indentation area against reviewed PNGs in [baselines](src/testUi/resources/baselines). The test uses Darcula, a fixed palette and a 96 DPI virtual display on Ubuntu 24.04. It waits for the editor markup and requires two consecutive captures matching the reference exactly. Only this Linux check needs screen capture. To reproduce it on a matching Linux desktop, run this command.

```sh
SPECTRUM_VISUAL_TEST=true xvfb-run -a -s "-screen 0 1920x1080x24 -dpi 96 -nolisten tcp" ./gradlew testUi
```

Pull requests, pushes to main, tags and manual verification runs use these checks. Failures block release publication. The **visual-differences** artifact contains the actual crop and, when a reference exists, the expected image and a diff with changed pixels marked pink. Local failures write to `build/reports/visual/`.

For an intentional visual change, run **Verify and release plugin** manually on the branch. Review each changed crop against the intended geometry and colors. Copy only approved `<mode>/actual.png` screenshots to `src/testUi/resources/baselines/<mode>.png` and rerun verification. CI never rewrites the references. A mismatch in the `renderer/` subdirectory concerns the geometry and color assertions and cannot be fixed by replacing a screenshot.

## Behavior and limits

Mixed-width inference looks back up to 96 lines and can mistake alignment for nesting. A tab takes the color of its starting column. Highlighting stops at 1,024 leading characters per line.

JetBrains Client uses the editor tab width as the fallback indentation step.

For a manual check, open a split editor, change colors and toggle the plugin. Edit and undo whitespace, fold a block, scroll through a wrapped line, and switch themes. Check a custom palette after restarting.

## License

Indent Spectrum is distributed under the [MIT License](LICENSE).

## Acknowledgments

Two projects inspired Indent Spectrum’s approach to coloring indentation by depth.

- [Indent Rainbow for VS Code](https://github.com/oderwat/vscode-indent-rainbow) by Hans Raaf (oderwat) and contributors
- [Indent Rainbow for JetBrains](https://github.com/dima74/intellij-indent-rainbow) by dima74 and contributors

[Zed’s indent guides](https://zed.dev/docs/reference/all-settings#indent-guides) inspired the independent controls for vertical guides and background bands, along with the emphasis on the active block.

These credits are also included in the plugin’s [NOTICE](NOTICE).

## Updates from GitHub Releases

Open **Settings → Plugins → ⚙ → Manage Plugin Repositories** in WebStorm and add this URL.

```text
https://github.com/jfmcdowell/indent-spectrum/releases/latest/download/updatePlugins.xml
```

If you installed the ZIP from disk, select **Installed → Indent Spectrum → Additional Info → Updates from** and choose the GitHub repository. If you have an older preview with a different plugin ID, disable it and install Indent Spectrum once.

The stable feed excludes GitHub prereleases. To try a preview, install its ZIP from the release page.

### Verify a download

For releases that include `SHA256SUMS`, download it alongside the ZIP and `updatePlugins.xml` from the same release. In that directory, run `shasum -a 256 -c SHA256SUMS` on macOS or `sha256sum --check SHA256SUMS` on Linux. Both files should report `OK`. These checks detect corrupted downloads. They do not authenticate the publisher.

### Preparing a release

The **Verify and release plugin** workflow scans Git history with Gitleaks before running tests, building the ZIP and checking WebStorm compatibility. A finding blocks the build and release. To run the same check locally, use `gitleaks git --log-opts="--all HEAD" --redact --no-banner .` with Gitleaks 8.30.1.

Run the workflow manually from **Actions → Verify and release plugin → Run workflow** to download the `release-assets` artifact without publishing. Extract the artifact to get the installable ZIP, `updatePlugins.xml` and `SHA256SUMS`.

1. Set the version in `build.gradle.kts` and update the change notes in `src/main/resources/META-INF/plugin.xml`. Commit the changes and push the release commit.
2. Tag that commit with `v` followed by the exact packaged version. For example, `v1.0.0` creates a stable release. Both `v0.2.3-preview` and `v0.2.3-preview.1` create prereleases.
3. Push the tag to publish. For example, for a committed version of `1.0.0` run the following commands.

```sh
git tag -a v1.0.0 -m "Indent Spectrum 1.0.0"
git push origin refs/tags/v1.0.0
```

The workflow rejects mismatched tags. It reads the plugin ID, version and supported IDE builds from the packaged descriptor. Each feed points to the ZIP for that specific tag. The publishing job uses GitHub's built-in token with permission to write repository contents. Releases inherit the repository's visibility. This workflow does not submit to JetBrains Marketplace.
