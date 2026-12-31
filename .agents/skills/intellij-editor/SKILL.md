---
name: intellij-editor
description: Implement editor decorations, inlays, ranges, wraps and highlighting without changing document text.
---
# Editor geometry

Draw the conversion chain from document offsets through logical positions to visual rows and pixels. Document whether a tab spanning several levels receives its starting color or separate visual bands. Distinguish physical indentation from soft-wrap padding, folds, inlays and virtual space. Use editor conversions for actual pixel geometry.

Choose the lightest representation. Use per-editor range markup for text-backed decoration, a bounded renderer for virtual space and inlays for inserted UI. Keep handles per editor. Reuse unchanged ranges and release stale ones, including ranges collapsed together by deletion.

Test two panes sharing a document with different widths. Wrap a long line and scroll its first row out of view. Check folds, mixed tabs, horizontal scroll, selection, scaled fonts and blank final lines. Compare document text and undo history before and after decoration.

[Editors](https://plugins.jetbrains.com/docs/intellij/editors.html) · [Editor components](https://plugins.jetbrains.com/docs/intellij/editor-components.html)
