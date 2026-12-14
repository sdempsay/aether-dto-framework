# Agent Notes

Guidance for AI agents working in this repository. Global rules in `~/.grok/AGENTS.md` also apply; where they conflict on VCS, **this repo uses GitHub**.

**Consuming Aether from another project** (Maven deps, processors, OSGi): see **[AGENT-USAGE.md](AGENT-USAGE.md)** — not this file.

## VCS

- Remote: [sdempsay/aether-dto-framework](https://github.com/sdempsay/aether-dto-framework)
- Use `gh` (not `glab`) for issues and PRs
- Prefer PRs over direct-only workflows when shipping backlog items linked to issues

## Releases (match exceptional)

`1.0.x` tags live on **`1.0-release`**, not on `master`. Same layout as [exceptional-java](https://github.com/sdempsay/exceptional-java) (`origin/1.0-release`).

| Branch | POM | Tags |
|--------|-----|------|
| `master` | `1.1.0-SNAPSHOT` (tracks `1.0.x`) | none for `1.0.x` |
| `1.0-release` | last `1.0.N` **release** version | `1.0.0`, `1.0.1`, … |

Cut a `1.0.N` patch:

1. Merge `master` into `1.0-release`
2. Pin reactor parent to a **released** `dempsay-felix-parent` (not a SNAPSHOT); empty `relativePath` so the sibling SNAPSHOT checkout is not used
3. Set every module version to `1.0.N` (release version, not SNAPSHOT)
4. `mvn -DskipDocker install`; commit; tag `1.0.N` on that commit; push branch + tag
5. Leave `1.0-release` at `1.0.N`. Leave `master` at `1.1.0-SNAPSHOT`. Do **not** SNAPSHOT-bump `1.0-release` after the tag.

### Parent pinning (issue #19)

The two branches reference `dempsay-felix-parent` differently, by design:

| Branch | Parent coordinate | `relativePath` |
|--------|-------------------|----------------|
| `master` | `1.1.0-SNAPSHOT` | `../dempsay-felix-parent/pom.xml` (sibling checkout; SNAPSHOT is intentional here) |
| `1.0-release` | `1.0.0` (released; tag `1.0.0` exists in `sdempsay/dempsay-felix-parent`) | empty — never resolve the sibling SNAPSHOT |

The released parent for the `1.0.x` line is **`org.dempsay.maven:dempsay-felix-parent:1.0.0`**. It is published to GitHub Packages (`maven.pkg.github.com/sdempsay/*`) and present in the local repository. A future `1.0.N+1` cut pins the then-current released parent; if no released parent exists at cut time, release `dempsay-felix-parent` first — do not invent a version or let the sibling SNAPSHOT leak into the release build.

Verify a cut before tagging: `mvn -B verify` from the `1.0-release` root must resolve the parent from the repository (empty `relativePath`), and `grep -rn SNAPSHOT --include=pom.xml .` must return nothing.

Javadoc `@since` stays on the `1.0.x` line (first API = `1.0.0`). Never use the POM SNAPSHOT string as `@since`.

## Backlog (TODO.md + GitHub Issues)

Hybrid tracker (same pattern as review-pipeline):

- **`TODO.md`** — thin index: task ID, status, issue link (offline-friendly)
- **GitHub Issues** — acceptance criteria, design, discussion ([open issues](https://github.com/sdempsay/aether-dto-framework/issues))
- **`ACTIONS.md`** — work log when tasks ship

**When starting work:** read TODO row → `gh issue view N` for full context (when network available).

**When shipping:** run code review (below) → PR with `Fixes #N` → issue closes → mark TODO `complete` → one line in `ACTIONS.md`.

**When adding work:** open a GitHub issue (body = acceptance criteria) → add a TODO row with status `pending` and the issue link. Do not put long design notes only in `TODO.md`.

## Code review (`code-review diff`)

Before a change set is considered complete (and before opening/updating a PR), run the local review pipeline on the diff:

```bash
code-review diff
```

Useful variants:

| Goal | Command |
|------|---------|
| Uncommitted / working-tree changes (default) | `code-review diff` |
| Against a base branch/commit | `code-review diff --base origin/master` |
| Staged only | `code-review diff --staged` |
| Save full report | `code-review diff --output review-output.md` |
| Classify only (no LLM) | `code-review diff --dry-run` |

Expectations:

- Prefer addressing **must-fix** / high-severity findings before ship; note intentional deferrals in `ACTIONS.md` or the PR.
- Use `--no-chat` in non-interactive agent sessions (default is already no chat unless `--chat`).
- Tool is on PATH as `code-review` (install from review-pipeline / `~/tools/code-review`). If missing, say so and fall back to a careful manual review rather than inventing results.

## Session start

- Read `TODO.md` for task status
- For pending tasks with issue links, read the issue (`gh issue view N`) for acceptance criteria
- Read `PRD.md` and `PRD-updated.md` for requirements
- Skim **[AGENT-USAGE.md](AGENT-USAGE.md)** for current coordinates, packages, and consumer wiring
- Read `~/.grok/rules/maven.md` (this project has `pom.xml`)

## Exceptional error handling

Aether uses [exceptional-java](https://github.com/sdempsay/exceptional-java) for explicit failure paths. See [WhyBeExceptional.md](https://github.com/sdempsay/exceptional-java/blob/master/WhyBeExceptional.md) and `PRD.md` Section 4 for rationale.

**Production and main-source code** (`aether-api`, `aether-builder-gen/src/main`, `aether-store-memory`, `aether-store-fs`, `aether-store-gen` processor/templates, generated builder templates):

- I/O and other failure-prone work returns `ExceptionalResponse<T>` or is executed through `ExceptionalSupplier`, `ExceptionalResource`, or `ExceptionalResourceAction`.
- Do not add `throws` to method signatures for failure paths that should be exceptional — **including private/package-private helpers** (`DocumentIo`, `readPersisted`, `writePersisted`, etc.). No adapter boundary: public `ExceptionalResponse` ports do not excuse `throws` or hand-written `try/catch` on filesystem helpers in the same module.
- Checked exceptions may appear only inside lambdas passed to exceptional utilities (the library owns the catch).
- When `code-review` flags exceptional violations on store modules, fix them with exceptional utilities end-to-end; do not document carve-outs for internal I/O.

**Tests are an intentional exception.** `throws` on JUnit test methods and test helpers is fine and expected. Tests often use reflection, `javax.tools` compilation, temp directories, and other APIs that declare checked exceptions. Do not refactor test code to be fully exceptional unless there is a concrete benefit. Prefer `ExceptionalResource` / `ExceptionalSupplier` in test utilities only when it improves clarity, not as a blanket rule.

When reviewing or fixing exceptional compliance, scope checks to `src/main` and generated templates — not `src/test`.

## Module layout

| Module | Role | Package root |
|--------|------|----------------|
| `aether-api` | **Contracts only** — annotations, builder SPI, store ports, failures, config SPI | `org.dempsay.aether.api.*` |
| `aether-builder-gen` | JSR-269: `*Builder` + `*Store` interfaces (compile-time only; not Felix install) | `org.dempsay.aether.processor` |
| `aether-runtime` | Maven aggregator (`aether-api` + exceptional); empty jar | — |
| `aether-store-memory` | In-memory provider (tests / light use) | `org.dempsay.aether.store.memory` |
| `aether-store-fs` | Filesystem JSON provider (Gson) + `FileStoreConfigService` | `org.dempsay.aether.store.fs` |
| `aether-store-gen` | `@AetherStoreProviders` + processor → Fs/Memory adapters (server/impl) | `org.dempsay.aether.store.gen` |

Reactor parent: `dempsay-felix-parent`. Public packages via `felix.bundle.exportcontents`. See [AGENT-USAGE.md](AGENT-USAGE.md) and `../dempsay-felix-parent/AGENT-USAGE.md`.

### Package space (do not invent flat packages)

**Public API (only under `org.dempsay.aether.api`):**

| Package | Contents |
|---------|----------|
| `…api.annotations` | `@AetherRecord`, `@Unique`, `@Singleton`, length/regex/`@Nullable` |
| `…api.access` | `AetherPrincipal`, `AetherAccessControl`, checking store decorators |
| `…api.builder` | `AetherBuilder` |
| `…api.failure` | `AetherFailure`, `AetherException`, `AetherResponses` |
| `…api.validation` | `ValidationException` |
| `…api.store` | `AetherResourceStore`, `AetherSingletonStore`, envelope types, `UpdateOptions`, abstract base |
| `…api.store.config` | `FileStoreConfig` SPI |
| `…api.store.unique` | Provider helpers: `UniqueConstraintModel`, `UniqueIndexTable`, `UniqueKey` (not app-facing CRUD) |

**Implementations (never under `api`):**

| Package | Module |
|---------|--------|
| `org.dempsay.aether.store.memory` | `aether-store-memory` |
| `org.dempsay.aether.store.fs` | `aether-store-fs` |
| `org.dempsay.aether.store.gen` | `aether-store-gen` |

**Do not** put store implementations in `aether-api`. **Do not** use legacy packages (`org.dempsay.aether.annotations`, `…store.AetherResourceStore` without `api`, `…store.config` without `api.store`).

## Other conventions

- Java 21+, flat record DTOs only for MVP (no collections or nested records).
- Generated builders implement `AetherBuilder<T>` and record view interfaces when compatible.
- **Generated code must pass dempsay checkstyle** (templates in `aether-builder-gen` / `aether-store-gen`). Consumer projects may ignore generated sources; aether still emits clean Java. See PRD-updated “Generated code must pass checkstyle”.
- Run `mvn test` from the repo root to verify changes.
- **Testability goal:** depend on **API ports** + optional `aether-store-memory` so unit tests never need a live DB.
- **JUnit:** dempsay-parent enables `junit-jupiter` when `src/test/resources/tests.md` exists — do not hand-add junit deps to module POMs; add that file instead.
