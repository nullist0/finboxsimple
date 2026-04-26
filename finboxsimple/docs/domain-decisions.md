# Finbox 도메인 설계 의사결정 정리

> 이 문서는 스펙(`finbox-simple-spec-final.md`)을 토대로 도메인 설계 과정에서 내린 의사결정들을 정리한다. 코드 구현 시 이 문서를 기반으로 한다.

---

## 1. 전체 아키텍처 방향

- **DDD(Domain-Driven Design)** 기반 설계
- 플랫폼: **Android** (Kotlin)
- 영속화: **Room** 전제
- 이벤트 버스 없음. 이벤트는 **어그리게이트 행위의 반환값**으로 수집되며, **유스케이스가 명시적으로 순회 처리**한다.

---

## 2. 값 객체 (Value Objects)

| 값 객체 | 역할 |
|---------|------|
| **FileHash** | 파일 내용 해시값을 감싸는 불변 객체 |
| **FilePath** | 파일 절대 경로. parent, fileName, extension 도출 가능 |
| **DirectoryPath** | 관심 디렉토리 경로. finboxPath(자기 경로 + `/.finbox`) 도출 |
| **FileIdentity** | fileName + FileHash 조합. 파일 식별의 핵심 단위 |
| **ImageFormat** | JPG, PNG, WEBP enum. 미지원 포맷은 null 반환 |

---

## 3. 엔티티

### ImageFile

| 필드 | 타입 | 설명 |
|------|------|------|
| id | Long 또는 UUID | 내부 식별자 |
| fileName | String | 파일 이름 |
| hash | FileHash | 내용 해시 |
| lastModified | Long (epoch ms) | 마지막 수정 시각 |
| state | ImageFileState | 현재 상태 |
| previousState | ImageFileState? | 충돌 전 원래 상태 (해소 시 복원용) |
| hidden | Boolean | .finbox/ 내 물리 위치 여부 |

### ImageFileState (enum)

`UNPROCESSED` / `HIDDEN` / `KEPT` / `CONFLICT`

---

## 4. 어그리게이트

### WatchedDirectory (어그리게이트 루트)

| 필드 | 타입 |
|------|------|
| id | 내부 식별자 |
| path | DirectoryPath |
| images | List\<ImageFile\> |

#### 이 경계를 선택한 이유

- 충돌 검사는 **같은 디렉토리 내** 숨김/비숨김 파일 사이에서만 발생
- 동기화도 **디렉토리 단위**로 수행
- 따라서 디렉토리가 불변식의 자연스러운 경계

#### 어그리게이트가 보장하는 불변식

1. 같은 디렉토리 내 숨김 파일과 비숨김 파일의 이름·해시·비트 내용이 동일하면 반드시 둘 다 충돌 상태
2. 충돌 상태 파일은 유저 전이 불가
3. `.finbox` 폴더가 비면 삭제 필요 (이벤트로 알림)

#### 주요 행위 (모두 새 인스턴스 + 이벤트를 반환)

- `registerImage(...)` → 초기 상태 결정
- `changeState(imageId, targetState)` → 유저 전이, 충돌이면 거부
- `sync(snapshot)` → 5단계 동기화
- `resolveConflict(keepImageId)` → 선택 파일 복원, 미선택 삭제
- `checkConflicts()` → 숨김 vs 비숨김 간 충돌 탐색, BitComparisonNeeded 이벤트 발행
- `applyBitComparisonResult(imageA, imageB, isIdentical)` → 비트 비교 결과 반영
- `unregister(restoreFiles)` → 해제

---

## 5. 핵심 의사결정: Immutable 어그리게이트

### 결정

어그리게이트를 **immutable**로 설계한다. 모든 행위 메서드는 내부 상태를 변경하지 않고, **새 어그리게이트 인스턴스 + 도메인 이벤트 리스트**를 반환한다.

### 근거

- 어그리게이트가 "상태 객체 + 이벤트 수집기" 두 역할을 하는 것을 방지
- 어그리게이트는 순수하게 상태만 표현, 이벤트는 행위의 반환값
- Kotlin data class의 `copy()`로 자연스럽게 구현 가능
- 추론 용이성: 어떤 메서드를 호출해도 원본이 안 바뀜
- 테스트에서 원본 보존이 자동
- 스레드 안전성 (백그라운드 동기화 중 UI 읽기 안전)

### 반환 구조

```
sealed class CommandResult {
    data class Success(
        val directory: WatchedDirectory,
        val events: List<DomainEvent>
    ) : CommandResult()

    data class Failure(
        val error: DomainError
    ) : CommandResult()
}
```

Sync 같은 다단계 연쇄 호출은 `then` 체이닝으로 처리:

```
fun then(action: WatchedDirectory.() -> CommandResult): CommandResult
```

---

## 6. 핵심 의사결정: 도메인 이벤트는 부수효과가 있는 것만

### 결정

유스케이스가 부수효과를 직접 판단하지 않는다. **어그리게이트가 모든 판단을 해서 이벤트로 선언**하고, 유스케이스는 이벤트를 보고 실행만 한다.

단, **도메인 이벤트는 FS 부수효과를 유발하는 것만** 포함한다. 부수효과가 없는 변경(이름 변경 감지, 새 파일 발견 등)은 이벤트로 만들지 않는다. 디버깅/로깅이 필요하면 별도의 `SyncLog`로 분리한다.

### 근거

- 도메인 지식이 어그리게이트에 응집됨
- 유스케이스는 오케스트레이션 역할에 집중
- 부수효과 없는 이벤트는 sealed when에서 빈 분기만 만들어 노이즈가 됨
- 이벤트 수를 줄여 핸들링 코드 간결화

### 유스케이스에서의 이벤트 처리 방식

이벤트 버스 없이 **명시적 순회 핸들링**:

```
val result = directory.changeState(imageId, targetState)
// result.events를 순회하며 FileSystemGateway 호출
// 처리 완료 후 result.directory를 repository에 save
```

### 주의사항

- 새 이벤트 타입 추가 시 유스케이스 핸들링 누락 위험 → Kotlin sealed class + when exhaustive 체크로 방어

---

## 7. 핵심 의사결정: 비트 수준 비교는 어그리게이트가 요청한다

### 문제

충돌 검사에서 해시가 같으면 비트 수준 비교가 필요하다. 그런데 이건 I/O 작업이라 immutable 어그리게이트가 직접 수행하면 순수성이 깨진다.

### 결정

**어그리게이트가 "비트 비교 필요" 이벤트를 발행 → 유스케이스가 FS로 비교 수행 → 결과를 어그리게이트에 재주입하는 왕복 구조**를 채택한다.

### 근거

- 비트 비교가 **필요한지 여부를 판단**하는 건 도메인 로직 (해시가 같은 쌍이 있는가?)
- 이 판단이 어그리게이트에 있어야 테스트에서 "해시가 같은 파일 두 개를 넣으면 비트 비교 요청이 나오는가?"를 FS 목킹 없이 검증 가능
- 왕복이 생기지만 흐름이 명시적이고, 어그리게이트의 I/O 무관성이 유지됨

### 흐름

```
1. 어그리게이트.checkConflicts()
   → CommandResult에 BitComparisonNeeded(imageA, imageB) 이벤트 포함
2. 유스케이스가 이벤트를 보고 FS.readBytes()로 비트 비교 수행
3. 어그리게이트.applyBitComparisonResult(imageA, imageB, isIdentical)
   → isIdentical이면 ConflictDetected 이벤트, 아니면 이벤트 없음
```

---

## 8. 핵심 의사결정: MoveNameCollision은 에러로 처리한다

### 문제

파일 이동(숨김/복원) 시 대상에 동일 이름 파일이 존재하면 유저에게 덮어쓰기/이름 변경을 물어봐야 한다. 이벤트 순회 도중에 유저 인터랙션이 끼어드는 구조는 복잡하다.

### 결정

**MoveNameCollision을 도메인 이벤트가 아닌 FS 에러로 취급한다.** 유스케이스는 FS 에러를 받으면 save하지 않고 실패를 반환한다. UI가 유저 선택(덮어쓰기/이름 변경)을 받은 뒤 해당 전략을 파라미터로 포함하여 유스케이스를 재호출한다.

### 근거

- 이벤트 처리 중단 → 유저 응답 대기 → 재개 패턴은 안드로이드에서 구현이 까다로움
- save 전이라 상태 손실 없음, 재시도가 안전
- 유스케이스 시그니처에 `onConflict: MoveConflictStrategy` 파라미터를 추가하면 호출 의도가 명확해짐

### MoveConflictStrategy

```
enum class MoveConflictStrategy {
    OVERWRITE,
    RENAME    // 파일명(1).확장자 → (n) 증가
}
```

---

## 9. 핵심 의사결정: 에러는 Kotlin Result 스타일로 반환한다

### 결정

도메인 에러(충돌 상태에서 전이 시도, 중복 등록, FS 실패 등)를 **예외가 아닌 Result 타입으로 반환**한다.

### 근거

- Immutable 반환 패턴과 일관됨. 메서드가 "새 상태 + 이벤트" 또는 "에러"를 반환하는 구조가 자연스러움
- 예외와 Result가 혼용되면 "이 메서드는 던지나? 반환하나?" 혼란이 생김
- sealed class로 에러 타입을 명시하면 when exhaustive로 핸들링 누락 방지

### DomainError

```
sealed class DomainError {
    data class ConflictStateBlocked(val imageId: Long) : DomainError()
    data class DuplicateDirectory(val path: DirectoryPath) : DomainError()
    data class InvalidPath(val path: DirectoryPath, val reason: String) : DomainError()
    data class MoveNameCollision(val fileName: String, val destination: String) : DomainError()
    // ...
}
```

---

## 10. 핵심 의사결정: FS 실패 시 save 안 함 + Sync가 복구한다

### 문제

이벤트를 순회하며 FS 조작을 실행하다 중간에 실패하면, 이미 실행된 조작과 아직 save되지 않은 어그리게이트 상태가 어긋난다.

### 결정

**FS 조작 실패 시 save하지 않고 Failure를 반환한다.** 이미 실행된 FS 조작으로 인해 FS와 DB가 일시적으로 어긋날 수 있지만, **다음 Sync가 5단계(이름 변경·삭제·내용 변경·신규·충돌)를 통해 정합성을 자동 복구**한다.

### 근거 (보상 스택 방식을 폐기한 이유)

- 안드로이드에서 FS 실패는 극히 드묾 (권한은 등록 시 검증 완료, 디스크 부족 정도)
- 보상 스택을 push/pop하고 역순 롤백하는 인프라의 실행 빈도 대비 복잡도가 과함
- 보상 조작 자체도 실패할 수 있어, 결국 최종 안전망이 Sync였음
- Sync가 이미 모든 불일치를 감지하고 수렴시키는 설계이므로, 별도 보상 메커니즘이 불필요

### 실행 흐름

```
1. 이벤트 순회하며 FS 조작 실행
2. 중간 실패 시 → save 안 함 → Failure 반환
3. FS와 DB가 어긋난 상태는 다음 Sync에서 자동 복구
4. 전부 성공 → Repository.save()
```

---

## 11. 핵심 의사결정: 해시 계산 최적화는 유스케이스 책임이다

### 문제

디렉토리에 파일이 많을 때 모든 파일의 해시를 미리 계산하면 비용이 크다. 스펙에도 "같은 이름 파일은 lastModified 변경 시에만 재계산"이라고 되어 있다.

### 결정

**유스케이스가 기존 어그리게이트의 images에서 lastModified를 비교하여, 변경된 파일만 `computeHash()`를 호출한다.** 어그리게이트에는 hash가 항상 채워진 완전한 스냅샷만 넘긴다.

### 근거 (왕복 방식을 폐기한 이유)

- "lastModified가 바뀌었는가?"는 도메인 불변식이 아니라 **성능 최적화 전략**
- 왕복으로 만들면 Sync에서 어그리게이트를 3번 왕복하게 되어 흐름이 과도하게 복잡해짐
- 유스케이스가 어그리게이트의 images(public 읽기)를 참조하는 건 도메인 지식 유출이 아님

### 흐름

```
1. 유스케이스가 FS.listImageFiles(directory) → List<FileSnapshot> (hash 없는 경량)
2. 유스케이스가 기존 어그리게이트.images에서 같은 이름 파일의 lastModified 비교
3. 변경된 파일 + 새 파일만 FS.computeHash() 호출
4. 변경 없는 파일은 기존 해시 재사용
5. hash가 모두 채워진 완전한 스냅샷을 어그리게이트.sync()에 전달
```

### FileSnapshot

```
data class FileSnapshot(
    val fileName: String,
    val lastModified: Long,
    val hash: FileHash,        // non-null — UC가 항상 채워서 넘김
    val isInFinbox: Boolean
)
```

---

## 12. 도메인 이벤트 목록 (최종)

부수효과가 있는 이벤트만 DomainEvent sealed class에 포함한다.

| 이벤트 | 발생 시점 | 유스케이스가 수행할 부수효과 |
|--------|-----------|---------------------------|
| **ImageMovedToFinbox** | 숨김 전이 시 물리 이동 필요 | createFinboxFolder() + moveToFinbox() |
| **ImageRestoredFromFinbox** | 숨김 해제 시 물리 이동 필요 | restoreFromFinbox() |
| **ImageDeleted** | 충돌 해소 시 미선택 파일 물리 삭제 | deleteFile() |
| **ConflictDetected** | 충돌 발견 (비트 비교 완료 후) | — (UI 알림) |
| **ConflictResolved** | 충돌 해소 | — (UI 알림, 삭제는 ImageDeleted가 담당) |
| **FinboxFolderEmpty** | .finbox 내 파일 0 | deleteFinboxFolderIfEmpty() |
| **BitComparisonNeeded** | 충돌 검사 중 해시 동일 쌍 발견 | readBytes()로 비트 비교 → 결과 재주입 |

> **제거된 것들:**
> - MoveNameCollision → FS 에러로 처리 (8번 의사결정)
> - DirectoryRegistered, DirectoryUnregistered, ImageDiscovered, ImageRenamed, ImageContentChanged, ImageStateChanged → 부수효과 없음. 필요 시 `SyncLog`로 분리.
> - HashComputationNeeded → 유스케이스가 직접 판단 (11번 의사결정)

### SyncLog (정보성, 선택적)

디버깅/로깅이 필요할 때 CommandResult.Success에 `logs: List<SyncLog>`를 추가할 수 있다. DomainEvent와 별개이며, 유스케이스가 FS 조작을 위해 순회하지 않는다.

```
data class SyncLog(val type: SyncLogType, val fileName: String, val detail: String?)

enum class SyncLogType {
    FILE_DISCOVERED, FILE_REMOVED, FILE_RENAMED,
    CONTENT_CHANGED, STATE_CHANGED, DIRECTORY_REGISTERED, DIRECTORY_UNREGISTERED
}
```

---

## 13. 리포지토리

### WatchedDirectoryRepository (도메인 인터페이스)

```
findById(id): WatchedDirectory?
findByPath(path: DirectoryPath): WatchedDirectory?
findAll(): List<WatchedDirectory>
save(directory: WatchedDirectory)      // insert or update (images 포함)
delete(id)
existsByPath(path: DirectoryPath): Boolean
```

- Room 기반 구현: `watched_directory` + `image_file` 테이블
- `save()` 시 images를 diff하여 insert/update/delete
- 로드 시 JOIN으로 한 번에 재조립

---

## 14. FileSystemGateway (도메인 서비스 인터페이스)

파일시스템 조작은 도메인이 아니므로 포트로 분리. 유스케이스가 이벤트 핸들링 시 호출한다.

```
listImageFiles(directory): List<FileSnapshot>
moveToFinbox(directory, fileName)
restoreFromFinbox(directory, fileName)
deleteFile(path)
hasNomedia(directory): Boolean
createFinboxFolder(directory)
deleteFinboxFolderIfEmpty(directory)
readBytes(path): ByteArray          // 비트 수준 비교용
computeHash(path): FileHash
```

**FileSnapshot** (게이트웨이 반환 DTO): fileName, lastModified, hash (non-null), isInFinbox

---

## 15. 유스케이스 목록

| 유스케이스 | 핵심 흐름 |
|-----------|-----------|
| **RegisterDirectoryUseCase** | 유효성 검사 → 어그리게이트 생성 → 파일 스캔/해시 계산/등록 → 충돌 검사(비트 비교 왕복) → 이벤트 처리 → 저장 |
| **UnregisterDirectoryUseCase** | 로드 → unregister 호출 → 이벤트 처리 (복원) → DB 삭제 |
| **SyncDirectoryUseCase** | 전체 디렉토리 순회 → 해시 최적화(UC 판단) → sync(완전한 스냅샷) → 비트 비교 왕복 → 이벤트 처리 → 저장 |
| **ChangeImageStateUseCase** | 로드 → changeState → 이벤트 처리 (FS 이동) → 후속 충돌 검사(비트 비교 왕복) → 저장 |
| **ResolveConflictUseCase** | 로드 → resolveConflict → 이벤트 처리 (물리 삭제) → 저장 |
| **QueryImagesByStateUseCase** | 로드 → 필터 → 반환 (이벤트 없음, 읽기 전용) |

### 유스케이스 공통 패턴

```
1. Repository.findById()로 어그리게이트 로드
2. 어그리게이트 행위 메서드 호출 → CommandResult.Success 또는 Failure 반환
3. Success인 경우:
   a. 이벤트 중 BitComparisonNeeded가 있으면 → FS.readBytes()로 비교 → 결과 재주입
   b. 나머지 이벤트 순회 → FS 부수효과 실행
   c. 중간 FS 실패 시 → save 안 함 → Failure 반환 (다음 Sync가 복구)
   d. 전부 성공 → Repository.save(새 어그리게이트)
4. Failure인 경우: 에러를 UI에 전달
```

---

## 16. 패키지 구조

```
domain/
  model/
    WatchedDirectory          ← 어그리게이트 루트 (immutable)
    ImageFile                 ← 엔티티 (immutable, data class)
    ImageFileState            ← enum
    CommandResult             ← sealed class (Success/Failure)
    DomainError               ← sealed class
    SyncLog                   ← 정보성 로그 (선택적)
  vo/
    FileHash, FilePath, DirectoryPath, FileIdentity, ImageFormat
  event/
    DomainEvent               ← sealed class
    (하위 7개 이벤트 data class)
  repository/
    WatchedDirectoryRepository
  gateway/
    FileSystemGateway
    FileSnapshot

usecase/
  RegisterDirectoryUseCase
  UnregisterDirectoryUseCase
  SyncDirectoryUseCase
  ChangeImageStateUseCase
  ResolveConflictUseCase
  QueryImagesByStateUseCase
```

---

## 17. 시퀀스 다이어그램

별도 파일 참조: `finbox-sequence-diagrams.md` / `finbox-sequence-diagrams.html`

7개 다이어그램:
1. RegisterDirectoryUseCase
2. UnregisterDirectoryUseCase
3. SyncDirectoryUseCase
4. ChangeImageStateUseCase
5. ResolveConflictUseCase
6. QueryImagesByStateUseCase
7. 공통 이벤트 처리 패턴
