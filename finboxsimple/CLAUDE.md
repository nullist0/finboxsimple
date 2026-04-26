# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Android app (Kotlin + Jetpack Compose) that manages image files across user-registered "watched directories". Files are tagged with a state (Unprocessed / Hidden / Kept / Conflict) and physically moved in/out of a `.finbox/` subfolder to achieve system-level hiding via `.nomedia`.

Package: `org.nullist.finbox`. Single-module Gradle project targeting Android 7.0+ (minSdk 24, targetSdk 36).

## Commands

```bash
./gradlew assembleDebug          # Build debug APK
./gradlew test                   # Unit tests (JVM)
./gradlew connectedAndroidTest   # Instrumented tests (requires device/emulator)
./gradlew lint                   # Android Lint
```

## Architecture

DDD-based. No event bus — events are return values from aggregate methods, processed explicitly by use cases.

### Package Structure

```
domain/
  model/        # WatchedDirectory (aggregate root), ImageFile, ImageFileState,
                # CommandResult (sealed: Success/Failure), DomainError, SyncLog
  vo/           # FileHash, FilePath, DirectoryPath, FileIdentity, ImageFormat
  event/        # DomainEvent sealed class (7 subtypes, FS side-effects only)
  repository/   # WatchedDirectoryRepository interface
  gateway/      # FileSystemGateway interface + FileSnapshot DTO

usecase/        # One class per use case (see list below)
```

### Aggregate: `WatchedDirectory`

**Immutable** — every method returns `CommandResult(newDirectory, events)` rather than mutating in place. Use Kotlin `data class` + `copy()`. The aggregate enforces:
1. Hidden + non-hidden files with identical name+hash+bytes → both forced to CONFLICT state.
2. CONFLICT files block user-initiated state transitions.
3. `.finbox/` folder must be deleted when empty (emitted as `FinboxFolderEmpty` event).

### Domain Events (FS side-effects only)

| Event | Use case action |
|-------|-----------------|
| `ImageMovedToFinbox` | `createFinboxFolder()` + `moveToFinbox()` |
| `ImageRestoredFromFinbox` | `restoreFromFinbox()` |
| `ImageDeleted` | `deleteFile()` |
| `FinboxFolderEmpty` | `deleteFinboxFolderIfEmpty()` |
| `BitComparisonNeeded` | Read bytes, call `applyBitComparisonResult()`, re-enter event loop |
| `ConflictDetected` / `ConflictResolved` | UI notification only |

Events without FS side-effects (file discovered, renamed, state changed, etc.) are **not** domain events; use `SyncLog` for debugging only.

### Use Case Common Pattern

```
1. Repository.findById() → aggregate
2. aggregate.someAction() → CommandResult
3. On Success:
   a. Handle BitComparisonNeeded first (FS read → applyBitComparisonResult)
   b. Execute remaining events via FileSystemGateway
   c. FS failure → do NOT save, return Failure (next Sync auto-recovers)
   d. All success → Repository.save(newAggregate)
4. On Failure → propagate error to UI
```

**Use cases:** `RegisterDirectoryUseCase`, `UnregisterDirectoryUseCase`, `SyncDirectoryUseCase`, `ChangeImageStateUseCase`, `ResolveConflictUseCase`, `QueryImagesByStateUseCase`.

### Key Design Decisions

- **Immutable aggregate**: Prevents aggregate from acting as both state object and event collector; enables safe concurrent reads during background sync.
- **Error handling**: Always `Result`/`sealed class`, never exceptions. `when` exhaustiveness enforces handling coverage.
- **Hash optimization in UC, not aggregate**: `lastModified`-based hash skipping is a performance strategy, not a domain invariant — `SyncDirectoryUseCase` decides which files need `computeHash()`; the aggregate always receives a fully-populated `FileSnapshot`.
- **Bit comparison via round-trip**: Aggregate emits `BitComparisonNeeded`; use case performs `readBytes()` and reinjects result. This keeps the aggregate I/O-free and testable without FS mocks.
- **`MoveNameCollision` is a FS error, not a domain event**: Use case returns failure without saving; UI collects user choice (`OVERWRITE` or `RENAME`) and retries with `MoveConflictStrategy` parameter.
- **No compensating transactions**: FS failures are rare; the 5-step Sync (`rename → delete → content-change → new-file → conflict-check`) converges any inconsistency automatically.

### File Identity & Sync

Files are identified by `FileIdentity(fileName, FileHash)`. Sync runs in fixed order: ① rename detection → ② deletion → ③ content change → ④ new file registration → ⑤ conflict check. `.finbox/` external edits are handled by the same sync rules.

### Persistence

Room (`watched_directory` + `image_file` tables). `save()` diffs the images list (insert/update/delete). Loads via JOIN into aggregate.

### Dependencies

Managed via `gradle/libs.versions.toml`. Key versions: Kotlin 2.2.10, Compose BOM 2026.02.01, AGP 9.1.0, Java 11, Room (planned).

## Development Process

See **`docs/finbox-implementation-guide.md`** for the full implementation guide. It is authoritative for all development work in this project.

Key non-negotiables from that guide:
- **TDD always** — no production code before a failing test (Red → Green → Refactor)
- **Simplicity first** — early return, flat control flow, no speculative abstraction
- **1 PR = 1 concern** — split branches, don't mix refactoring and features