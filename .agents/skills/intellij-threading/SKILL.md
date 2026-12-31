---
name: intellij-threading
description: Review or repair IDE freezes, EDT callbacks, model locks, coroutine cancellation and stale background results.
---
# IntelliJ threading audit

Start with a trace from the actual entry point to the final state change. For each segment record its caller, thread, held locks, index needs, work bound, lifetime and cancellation signal. Check the callback contract in the selected IDE build. A dispatcher alone does not establish model access.

## Choose the execution boundary

- **EDT** handles Swing and editor UI. Keep painting, scrolling and typing callbacks bounded by visible work. Move network calls, blocking filesystem operations, process waits, locks with long waits and expensive computation out of these callbacks. Never wait synchronously for work that needs the EDT.
- **Model reads** belong in short read actions. Prefer suspending `readAction` for cancellable background work. Its body can restart when a write intervenes, so keep it side-effect free. Copy immutable inputs and compute outside the lock. Avoid I/O or UI calls under a read lock.
- **Indexes** require a separate decision. Use `smartReadAction` for index-dependent reads or provide a genuinely index-free fallback during dumb mode. Do not block the EDT waiting for indexing. A `DumbAware` marker alone cannot make an index query safe.
- **Model writes** need the platform write contract for the target version. Schedule appropriately on the EDT with the correct modality, revalidate the target, and keep the mutation short. Use a write command for undoable edits. Pure decorations should leave documents unchanged.

## Preserve lifetime and ordering

Launch from an owner whose cancellation matches the operation. Use a project service's injected coroutine scope for project work. Cancel or invalidate editor-specific work on release. Coalesce bursts and use a generation counter or document modification stamp to reject stale results. Check cancellation within long loops and let cancellation exceptions propagate. Expose progress for long user-initiated operations.

Before publishing on the EDT, check disposal, document identity, version and editor ownership. Re-resolve pointers under the appropriate lock and check PSI validity after suspension. A queued callback may still run after cancellation.

## Verify the failure path

1. Delay computation for edit A, apply edit B, then release A. Assert only B is visible.
2. Close the editor or project while the result is queued. Verify no UI access or retained listener after disposal.
3. Trigger a write during a read and verify retries have no duplicate side effects. Exercise indexing with the same inputs.
4. For freezes, capture multiple thread dumps during the stall. Trace the EDT's wait to the lock holder or blocking operation. Repeat the same workload after the fix and report any unmeasured paths.

[Threading model](https://plugins.jetbrains.com/docs/intellij/threading-model.html) · [Coroutine read actions](https://plugins.jetbrains.com/docs/intellij/coroutine-read-actions.html) · [Service scopes](https://plugins.jetbrains.com/docs/intellij/coroutine-scopes.html) · [Disposal](https://plugins.jetbrains.com/docs/intellij/disposers.html)
