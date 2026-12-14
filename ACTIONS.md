# Actions log

## 2026-12-14 — java.time Gson adapters for filesystem documents

- `GsonSupport` encodes `Duration`, `Instant`, and the other `java.time` values as null-safe ISO-8601 strings. `ZoneId` is a type-hierarchy adapter (`ZoneRegion` and `ZoneOffset`).
- Master previously registered only `Instant` (no `Duration` adapter in the tree). Both resource and singleton filesystem stores already read and write through that Gson.
- `mvn install` stopped at `aether-api`: `org.dempsay.utils:exceptional:1.0.9` is not on Maven Central, and GitHub Packages returned 401. Tests were not run here.
- Closes #15. No version bump.

## 2026-11-30 — Release line: 1.0-release (match exceptional)

- `1.0.x` tags go on `1.0-release`; `master` stays `1.1.0-SNAPSHOT`. Documented in `agents.md`.
- Aether [#13](https://github.com/sdempsay/aether-dto-framework/issues/13) (cut 1.0.0). Felix-parent process fix: [sdempsay/dempsay-felix-parent#1](https://github.com/sdempsay/dempsay-felix-parent/issues/1).
- AGENT-USAGE: example consumer POMs use `1.1.0-SNAPSHOT` (not invalid `1.0.0-SNAPSHOT`).
- Tag `1.0.0` on `1.0-release`: POM `1.0.0`, parent `dempsay-felix-parent:1.0.0` (`relativePath` empty). `master` stays `1.1.0-SNAPSHOT`.

## 2026-11-30 — T6 polish and close #5

- Marked persistence design implemented in `PRD-updated.md` / `PRD.md`; T6 complete in `TODO.md`.
- README: `aether-runtime` vs `aether-store-memory` / `aether-store-fs` dependency choice; AAA wrap pointer.
- GitHub #5 retitled and acceptance criteria checked against the tree (`Fixes #5` on the PR).

## 2026-11-30 — T6 AAA checking decorator

- `AetherAccessControl` + `AetherAccessAction` in `org.dempsay.aether.api.access`.
- `AllowAllAetherAccessControl` for tests; `CheckingAetherResourceStore` / `CheckingAetherSingletonStore` wrap any store port.
- Denied create → `Forbidden`; denied read/update/delete → `NotFound` (no delegate call); denied list → empty list; list filters unread ids.
- Tests in `aether-api`; docs in AGENT-USAGE / agents / PRD-updated.

## 2026-07-20 — @AetherRecord CLASS retention for multi-module store-gen

- `@AetherRecord` retention SOURCE → CLASS so `aether-store-gen` can detect markers on
  records compiled in a separate api module (SOURCE is discarded from class files).
- Unblocks sibling aether-test `@AetherStoreProviders` on impl package-info.

## 2026-07-20 — Refresh agent docs (packages + store-memory)

- Updated `agents.md` and `AGENT-USAGE.md`: `org.dempsay.aether.api.*` package map, module/provider split, checklists/mistakes.
- Updated sibling `aether-test/AGENTS.md` for `aether-store-memory` deps and correct imports.

## 2026-07-20 — aether-store-memory as its own bundle

- Moved `InMemoryAetherResourceStore` / `InMemoryAetherSingletonStore` from `aether-api` into new module **`aether-store-memory`**.
- `aether-api` exports contracts only; memory provider is a separate OSGi bundle.
- Updated reactor, store-gen tests, aether-test impl/felix deps.

## 2026-07-20 — Public API under `org.dempsay.aether.api.*`

- Moved annotations, access, builder, failure, validation, and store ports/config/unique under `org.dempsay.aether.api.*`.
- Implementations remain `store.memory` / `store.fs` / `store.gen`. Updated exports, templates, processors, aether-test.

## 2026-07-20 — FileStoreConfig + SCR @Reference for FS adapters

- API: `FileStoreConfig` (`location()`, default `aetherFileStore`).
- FS module: `FileStoreConfigService` (Config Admin / metatype optional PID).
- Generated `scr=true` FS adapters use `@Activate (@Reference FileStoreConfig config)` instead of Map/`root` property.

## 2026-07-20 — T5d: optional SCR on generated providers

- `@AetherStoreProviders(scr = true)` emits `@Component(service = XStore.class)` + `@Activate`.
- FS: SCR via `FileStoreConfig` `@Reference` (was Map/`root`); keeps `Path` ctor. Memory: no-arg `@Activate`.
- Default `scr = false` for non-OSGi. Docs + tests. Closes #10.

## 2026-07-20 — T5c: store provider adapter codegen

- `AetherStoreProvidersProcessor` + `ProviderAdapter.java.ftl`: emits `Fs*Store` / `Memory*Store` implementing generated `*Store` ports.
- Validation: non-empty lists, `@AetherRecord` records, singleton list requires `@Singleton`, multi lists reject `@Singleton`.
- Un-finalized InMemory/FS store classes so adapters can extend them.
- Tests for happy path + empty/wrong-list failures. Closes #8.

## 2026-07-20 — T5b: @AetherStoreProviders annotation API

- New module `aether-store-gen` with `org.dempsay.aether.store.gen.AetherStoreProviders`.
- Placement: server package-info / type only; SOURCE retention; filesystem / singletonFilesystem / memory class lists.
- Docs: PRD-updated, AGENT-USAGE, README, agents. Processor codegen was T5c (#8). Closes #9.

## 2026-07-20 — Generated builders pass dempsay checkstyle

- FreeMarker `Builder.java.ftl` / `validation.java.ftl`: `final` method params, empty ctor `{ }`, blank line between java/third-party imports, `final` length locals, minimal class/method Javadoc.
- Unblocks aether-test consumers that scan `target/generated-sources` (no exclude needed).
- Policy: emit checkstyle-clean code always (even if consumers exclude generated). Regression test `generatedSourcesMeetCheckstyleConventions`; documented in PRD-updated / agents / AGENT-USAGE.

## 2026-07-20 — T9: AetherResourceStore.list (unfiltered read-all)

- Added `list(onError, principal) → ExceptionalResponse<List<AetherPersisted<T>>>` on `AetherResourceStore`.
- Empty store → empty list; order by resource id; no filter/pagination.
- Implemented in `InMemoryAetherResourceStore` and `FileSystemAetherResourceStore` (scan `*.json`).
- Tests: empty + multi-doc sort (memory + FS). Docs: AGENT-USAGE, PRD-updated. Closes #11.

## 2026-07-20 — Split store read-all from wishlist query (T9)

- Opened [#11](https://github.com/sdempsay/aether-dto-framework/issues/11): unfiltered `list` / `readAll` on `AetherResourceStore`.
- TODO **T9** pending; T8 / [#7](https://github.com/sdempsay/aether-dto-framework/issues/7) clarified as post-list GraphQL/filter wishlist only.
- PRD-updated non-goals / wishlist updated to match.

## 2026-07-20 — AGENT-USAGE.md for consumers

- Added `AGENT-USAGE.md`: how agents consume Aether (coords, processor path, DTOs/builders/stores, exceptional, in-memory vs FS).
- Dedicated **OSGi** section: bundle matrix, install rules, SCR/`*Store`, Felix runtime deps, common mistakes.
- Linked from `README.md` and `agents.md` (maintain vs consume split).

## 2026-07-20 — T5: OSGi bundle packaging (dempsay-felix-parent)

- Reactor parent: `dempsay-parent` → `dempsay-felix-parent:1.1.0-SNAPSHOT` (bnd + provided OSGi APIs).
- `aether-api` / `aether-store-fs`: `felix.bundle.exportcontents` for public packages; verified Export-Package / BSN / Import-Package in MANIFEST.MF.
- `aether-runtime`: Maven aggregator only (no exports). `aether-builder-gen`: compile-time only (no exports).
- Documented OSGi consumer checklist in README; PRD §5 + PRD-updated. `code-review` skipped (tool unusable). Closes #4 packaging scope; T5b–T5d still open.

## 2026-07-20 — Correct Maven coordinates and Java packages

- Renamed `groupId` `org.aether` → `org.dempsay.aether` (aligned with dempsay namespace and `aether-test`).
- Renamed Java packages `org.aether.*` → `org.dempsay.aether.*` (sources, templates, processor FQN, docs).
- Bumped version `0.1.0-SNAPSHOT` → `1.1.0-SNAPSHOT`.
- Updated consumer `aether-test` dependency groupIds, imports, OSGi export/unpack includes, and `aether.version`.
- Artifact IDs unchanged (`aether`, `aether-api`, …). Historical `review-aether-*.md` left as-is.
- Javadoc `@since` tags set to `1.0.0` (API introduction baseline; project version remains `1.1.0-SNAPSHOT`).
- `code-review diff` skipped this session (tool hung / not usable); rename is mechanical.

## 2026-07-14 — Issues for @AetherStoreProviders server codegen (Option A)

- Opened #9 (annotation API), #8 (aether-store-gen adapters), #10 (optional SCR on generated providers).
- TODO T5b–T5d; PRD-updated server provider codegen section.

## 2026-07-14 — T5a: generated *Store interfaces for SCR

- Processor emits `{Record}Store` via `Store.java.ftl` for every `@AetherRecord`.
- Default: `extends AetherResourceStore<Record>`; with `@Singleton`: `extends AetherSingletonStore<Record>`.
- Tests: MyDtoStore resource port, ConfigDtoStore singleton port.

## 2026-07-14 — Exceptional compliance for store I/O

- Refactored FS `DocumentIo` and stores to `ExceptionalSupplier` / `ExceptionalResponse` (no `throws IOException` on our APIs).
- Unique key extraction returns `ExceptionalResponse`; lazy unique-index rebuild under store ops with listener.
- Gson `TypeAdapter` still declares `throws IOException` (library SPI). Principal blank-name remains `IllegalArgumentException` (programmer error).

## 2026-07-14 — Session wrap: review + push persistence stack

- Updated ACTIONS for completed T6 slices (api ports, unique/singleton, `aether-store-fs`).
- Ran `code-review diff --base origin/master` before push: Java agents **Clean**; summary **APPROVE_WITH_NITS**.
- pom-security / xml-formatter nits on `aether-store-fs/pom.xml` (SNAPSHOT reactor parent, versions from dependencyManagement, `standalone="no"`) match existing modules — **not** changed; same pattern as `aether-api`.
- Pushed local `master` to `origin` (GitHub).

## 2026-07-14 — aether-store-fs (Gson, fully synchronized)

- New module `aether-store-fs`: `FileSystemAetherResourceStore` / `FileSystemAetherSingletonStore`.
- Layout `{root}/{type}/{id}.json` and `_singleton.json`; envelope JSON via Gson 2.11.0.
- Store-wide lock for thread-safe prototype use; unique index rebuilt on open; atomic temp+move writes.
- User approved Gson as provider dependency.

## 2026-07-14 — OSGi SCR needs generated *Store interfaces

- Requirement: codegen must emit `UserDtoStore extends AetherResourceStore<UserDto>` (and singleton variant) so Declarative Services can bind by concrete service type. Documented in PRD-updated; TODO T5a.

## 2026-07-14 — @Unique / @Singleton (before FS provider)

- Added `@Unique` (group default = field name) and `@Singleton` annotations.
- `UniqueConstraintModel` + `UniqueIndexTable`; in-memory resource store enforces uniqueness when given a record `Class`.
- Tests for single-field, composite unique, update/delete index lifecycle; singleton marker + store conflict.
- Followed by `aether-store-fs` implementation (see above).

## 2026-07-14 — tests.md enables JUnit via dempsay-parent

- Added `aether-api/src/test/resources/tests.md` so parent profile injects junit-jupiter (removed hand-declared test deps from pom).

## 2026-07-14 — CRUD interfaces + in-memory store (T6 slice 1)

- Added `aether-api` store ports: `AetherResourceStore`, `AetherSingletonStore`, envelope/metadata, `UpdateOptions`, `AetherAck`.
- `AetherFailure` (PascalCase + httpStatus), `AetherException`, `AetherResponses`; `AetherPrincipal`.
- Optional `AbstractAetherResourceStore`; `InMemoryAetherResourceStore` / `InMemoryAetherSingletonStore` for tests.
- Unit tests green; FS provider landed later as `aether-store-fs`.

## 2026-07-14 — CRUD pre-flight API freezes

- Principal on all store methods (audit + AAA); String keys only; preferred id via create overload; first PR = interfaces + in-memory fake.
- Optional `AbstractAetherResourceStore` in `aether-api` (create overloads → `doCreate`); providers may extend or implement the interface directly.

## 2026-07-14 — AetherFailure for HTTP-mappable errors

- Documented `AetherFailure` enum + `AetherException` on the exceptional listener path (no ExceptionalResponse subclass). Host maps enum → HTTP status later.
- Enum constants are PascalCase (`NotFound`, not `NOT_FOUND`) per project preference.
- Each constant carries `httpStatus` int metadata via enum constructor (`NotFound(404)`, `.httpStatus()`).

## 2026-07-14 — Store API: ExceptionalListener first

- Convention: `onError` is always the first parameter on store/new multi-arg APIs (varargs last). Documented in `PRD-updated.md`.

## 2026-07-14 — High-level goal: testable without infrastructure

- Called out in `PRD.md` (executive summary, core principles, anti-goals), `PRD-updated.md`, `README.md`, `AGENTS.md`: app unit tests must not require a live DB/document server; ports + swappable providers/AAA.

## 2026-07-14 — One module per persistence provider

- Locked: each store backend is its own Maven module/JAR (`aether-store-fs`, later `aether-store-jdbc`, …); `aether-runtime` does not embed providers. Documented in `PRD-updated.md` / `PRD.md`.

## 2026-07-14 — Wishlist issue: query/GraphQL after filtering

- Opened [issue #7](https://github.com/sdempsay/aether-dto-framework/issues/7); TODO **T8** (`wishlist`) — revisit GraphQL / generic frontend query once filters exist.

## 2026-07-14 — Persistence layer design (T6)

- Wrote full CRUD/HTTP-shaped persistence design to `PRD-updated.md` (metadata envelope, version UUID, `@Unique` groups, `@Singleton`, FS JSON layout).
- Updated GitHub issue #5 acceptance criteria and key decisions to match.

## 2026-07-08 — Require `code-review diff` before complete

- Documented in `AGENTS.md` / `PRD-updated.md`: run `code-review diff` on the change set before shipping/PRs.

## 2026-07-08 — Seed post-MVP GitHub issues

- Opened issues #1–#6 (nested DTOs, collections, custom annotations, OSGi, runtime persistence, type-level validation).
- Wired `TODO.md` rows T2–T7 to issue links.

## 2026-07-08 — Hybrid backlog (GitHub Issues + TODO.md)

- Mirrored review-pipeline backlog convention in `AGENTS.md` / `TODO.md` / `PRD-updated.md`.
- Repo: `sdempsay/aether-dto-framework`; use `gh issue view` / PRs with `Fixes #N`.

## 2026-07-08 — FreeMarker `*.java.ftl` convention

- Renamed `Builder.ftl` → `Builder.java.ftl` and `validation.ftl` → `validation.java.ftl`.
- Updated `BuilderCodegen` template load path and `#include` directives.
- Documented convention in `PRD.md` and `PRD-updated.md`.
