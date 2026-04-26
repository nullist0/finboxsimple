# Finbox Implementation Skill

Use this guide when planning or implementing work in the Finbox project. It encodes the rules from `finbox-simple-spec-final.md` and `finbox-domain-decisions.md`.

**Three non-negotiables:**
1. TDD always — no production code without a failing test
2. Simplicity first — early return, flat control flow, no speculative abstraction
3. 1 PR = 1 concern — split branches, don't mix refactoring and features

---

## 1. Layer Order

Build bottom-up. Each layer depends only on lower layers.

1. Value objects (`FileHash`, `FilePath`, `DirectoryPath`, `FileIdentity`, `ImageFormat`)
2. `ImageFile` entity
3. `WatchedDirectory` aggregate (one behavior at a time, TDD each)
4. Ports (`FileSystemGateway`, `WatchedDirectoryRepository` interfaces)
5. Use cases (Fake gateway + in-memory repo)
6. Adapters (Room, Android FS)

If an upper layer appears in a lower layer's imports, stop and fix.

---

## 2. TDD Cycle

- **Red**: failing test (compile failure counts)
- **Green**: minimum code to pass — no anticipated fields, branches, or generalizations
- **Refactor**: rename and dedupe only, no new behavior

If a test forces many mocks, the layer boundary is wrong — fix the design, not the test.

Never switch branches while Red. Reach Green, commit, then branch.

---

## 3. Simplicity

### Early return

```kotlin
val image = findImage(id) ?: return Failure(ImageNotFound(id))
if (image.state == CONFLICT) return Failure(ConflictStateBlocked(id))
// happy path
```

### Indentation ≤ 2 levels

Third level → extract a method.

### Rule of Three

Leave duplication until the third occurrence. Don't abstract on the second.

### ~20 line functions

If longer, extract — but in Refactor, not while writing.

---

## 4. Aggregates (`WatchedDirectory`, `ImageFile`)

### Immutable

- `data class`, all `val` fields
- `List<T>` only, never `MutableList`
- Mutate via `copy()` returning a new instance

### Behavior returns `CommandResult`

```kotlin
fun changeState(imageId: Long, target: ImageFileState): CommandResult {
    // 1. validate (early return Failure)
    // 2. compute new aggregate via copy()
    // 3. collect events with buildList
    // 4. return Success(newAggregate, events)
}
```

### No FS or DB inside aggregates

- Don't inject `FileSystemGateway` or repository
- I/O-dependent decisions use the `BitComparisonNeeded` round-trip or pre-computed snapshot parameters
- If an aggregate test needs mocks, the design is wrong

### Events collected locally

`buildList { ... }` inside the method. No event field on the aggregate.

### Aggregate owns domain decisions

"Does this transition require a file move?" is aggregate logic. Use cases only execute returned events.

---

## 5. Use Cases

### Standard flow — do not deviate

```
1. repository.findXxx() → load aggregate
2. aggregate.behavior(...) → CommandResult
3. Failure → return immediately (no save)
4. Handle BitComparisonNeeded events FIRST:
   gateway.readBytes() → aggregate.applyBitComparisonResult(...)
   → new CommandResult → loop back to step 3
5. Iterate remaining events with exhaustive `when`, execute FS side effects
6. Any FS failure → return Failure, no save (next Sync reconciles)
7. All succeeded → repository.save(newAggregate)
```

### Exhaustive `when` required

Never write `else -> {}`. Adding a new `DomainEvent` must cause a compile error at every handler.

```kotlin
when (event) {
    is ImageMovedToFinbox -> gateway.moveToFinbox(...)
    is ImageRestoredFromFinbox -> gateway.restoreFromFinbox(...)
    is ImageDeleted -> gateway.deleteFile(...)
    is ConflictDetected -> { /* UI notify, no FS */ }
    is ConflictResolved -> { /* UI notify, no FS */ }
    is FinboxFolderEmpty -> gateway.deleteFinboxFolderIfEmpty(...)
    is BitComparisonNeeded -> error("should have been handled first")
}
```

### Hash optimization lives in the use case

In `Sync`: compare `lastModified` against existing aggregate's `images`, call `gateway.computeHash()` only for changed/new files, pass a fully-hashed `FileSnapshot` list to `aggregate.sync()`.

### `MoveNameCollision` is an FS error, not an event

Gateway throws → use case returns `Failure(MoveNameCollision)`, no save. UI gets user choice and re-invokes with `onConflict: MoveConflictStrategy`.

---

## 6. Testing

### Aggregate tests: no mocks

- Construct `WatchedDirectory` directly for Given
- Call the behavior method
- Assert on returned aggregate + event list
- Verify original instance is unchanged (immutability)

### Use case tests: Fakes over Mockito

```kotlin
class FakeFileSystemGateway : FileSystemGateway {
    var failOnMoveOf: String? = null
    override fun moveToFinbox(dir: DirectoryPath, fileName: String) {
        if (fileName == failOnMoveOf) throw IOException("simulated")
        // ...
    }
}
```

Configure failure scenarios via Fake fields, not mock chains.

### Naming: `methodName_condition_expectedResult`

- `changeState_whenCurrentIsConflict_returnsFailure`
- `sync_whenHashMatchesBetweenHiddenAndVisible_emitsBitComparisonNeeded`

### One behavior per test.

---

## 7. Kotlin Idioms

- `sealed class` for `DomainEvent`, `DomainError`, `CommandResult`. Exhaustive `when` is the contract.
- `require`/`check` only for programmer contract violations. Domain failures → `CommandResult.Failure(DomainError.*)`.
- VO derived properties (e.g. `FilePath.parent`, `DirectoryPath.finboxPath`) as internal `val`/`fun`. No external extensions leaking domain logic.
- No `!!`. Use `?.let { ... } ?: return ...`.

---

## 8. Branch Strategy

1 PR = 1 concern. Externalize unrelated changes to branches or TODOs — don't carry them in your head.

### Scenarios

**A. Prerequisite refactor** (current work can't land without it)
- WIP commit or `git stash`
- Branch from base → refactor → separate PR → merge
- Rebase original branch, resume

**B. Orthogonal fix** (unrelated bug found mid-work)
- Resist fixing in place. TODO comment + issue
- Separate small PR on its own branch

**C. Minor overlap** (1-2 lines, same file, same context)
- Include, but commit separately so reviewers can distinguish

**D. Mid-work refactor need**
- WIP commit → branch from that commit → refactor → merge to base → rebase original

### Split immediately when

- Precondition is broken (tests can't pass without the other change)
- Two concerns would touch the same file
- Diff starts spreading to 3-4+ unrelated files

### Defer (TODO) when

- Improvement doesn't affect current behavior
- Context will be clearer after current work lands

### TDD interaction

Don't switch branches while Red. Reach Green, commit, then branch.

### When proposing scope changes

If a needed change falls outside the current PR, state it explicitly and pick one:
- **"Switch branches and handle separately"** — WIP commit → branch → work → return → rebase
- **"Note only, don't do it now"** — add TODO comment or issue entry

Declining scope drift the first time prevents cumulative bloat.

---

## 9. Forbidden

- ❌ `FileSystemGateway` calls inside an aggregate
- ❌ Event bus / publisher-subscriber infrastructure
- ❌ `throw` for domain errors
- ❌ `var` fields or `MutableList` in aggregate/entity
- ❌ Domain events without FS side effects (use `SyncLog` if needed)
- ❌ Compensating transactions / rollback stacks (Sync reconciles)
- ❌ `else -> {}` in event/error `when`
- ❌ Production code before a failing test
- ❌ Fields/parameters/interfaces "for later"

---

## 10. Pre-Work Checklist

1. Which layer? (VO / entity / aggregate / use case / adapter)
2. **Does this match the current PR's concern?** If not, see §8.
3. Test written first?
4. If the test needs mocks, is the layer boundary right?
5. Any nested conditions that could be early returns?
6. New event → handled in every use case's `when`?
7. New `DomainError` → UI message considered?
8. Returning `CommandResult` with immutable pattern?
