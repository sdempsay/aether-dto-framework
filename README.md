# Aether Persistence Framework

Aether is a minimal, annotation-driven, compile-time-generated persistence DTO layer for Java 21+. It generates validated builders for flat record DTOs with zero runtime reflection.

**Design goal:** code against API ports so applications stay **unit-testable without a running database** — swap in fakes or lightweight providers (and test-friendly AAA) instead of requiring MongoDB, PostgreSQL, and the like just to run tests. See `PRD.md` core principles and `PRD-updated.md`.

**Agents integrating Aether:** start with **[AGENT-USAGE.md](AGENT-USAGE.md)** (Maven + OSGi consumer guide).

## Modules

| Module | Purpose | OSGi |
|--------|---------|------|
| `aether-api` | Annotations, builders, store ports (contracts only) | Bundle; exports `org.dempsay.aether.api.*` |
| `aether-builder-gen` | JSR-269 annotation processor (compile-time only) | Bundle metadata only; **not** for OSGi runtime install |
| `aether-runtime` | Maven dependency aggregator (`aether-api` + exceptional) | Empty jar / no exports — use `aether-api` in OSGi |
| `aether-store-memory` | In-memory store provider (tests / light use) | Bundle; exports `org.dempsay.aether.store.memory` |
| `aether-store-fs` | Filesystem JSON store provider (Gson) | Bundle; exports `org.dempsay.aether.store.fs` |
| `aether-store-gen` | `@AetherStoreProviders` + provider adapter processor | Compile-time / server only; no public runtime exports |

**Which artifact to depend on**

| Need | Depend on |
|------|-----------|
| DTO annotations + builders only | `aether-runtime` (pulls `aether-api` + exceptional) **or** `aether-api` + `exceptional` |
| Persist / unit-test stores | Add **`aether-store-memory`** (tests) and/or **`aether-store-fs`** (JSON files under a root directory) |
| OSGi | `aether-api` + the provider bundle(s); do **not** install `aether-runtime` (empty exports) |

`aether-runtime` does **not** embed a store. JDBC and other backends are future `aether-store-*` modules.

Optional AAA: wrap a store with `CheckingAetherResourceStore` / `CheckingAetherSingletonStore` (`AetherAccessControl.allowAll()` for tests). See [AGENT-USAGE.md](AGENT-USAGE.md).

## Quick Start

Add `aether-runtime` and register the annotation processor:

```xml
<dependency>
  <groupId>org.dempsay.aether</groupId>
  <artifactId>aether-runtime</artifactId>
  <version>1.1.0-SNAPSHOT</version>
</dependency>

<plugin>
  <groupId>org.apache.maven.plugins</groupId>
  <artifactId>maven-compiler-plugin</artifactId>
  <configuration>
    <annotationProcessorPaths>
      <path>
        <groupId>org.dempsay.aether</groupId>
        <artifactId>aether-builder-gen</artifactId>
        <version>1.1.0-SNAPSHOT</version>
      </path>
    </annotationProcessorPaths>
  </configuration>
</plugin>
```

## Define a DTO

```java
import org.dempsay.aether.api.annotations.AetherRecord;
import org.dempsay.aether.api.annotations.MaxLength;
import org.dempsay.aether.api.annotations.MinLength;
import org.dempsay.aether.api.annotations.Nullable;

@AetherRecord
public record UserDto(
    @MinLength(3) @MaxLength(50) String username,
    @Nullable String nickname
) {}
```

Records without `@AetherRecord` do not receive a generated builder.

## Use the Generated Builder

Aether uses [exceptional-java](https://github.com/sdempsay/exceptional-java) for validation failures. See [WhyBeExceptional.md](https://github.com/sdempsay/exceptional-java/blob/master/WhyBeExceptional.md) for the design rationale.

```java
import org.dempsay.utils.exceptional.api.ExceptionalResponse;

ExceptionalResponse<UserDto> response = new UserDtoBuilder()
    .username("alice")
    .nickname(null)
    .build(err -> logger.error("Validation failed", err));

if (response.wasNoError()) {
    UserDto user = response.response();
    // use user
}
```

## Gson Serialization

DTO records serialize with Gson without extra adapters:

```java
String json = new Gson().toJson(user); // {"username":"alice","nickname":null}
```

## MVP Limitations

- Flat DTOs only: `String`, primitives, and wrappers
- No nested records, collections, or arrays
- `@AetherRecord` required for builder generation
- Validation annotations apply to `String` components only

## OSGi

Parent: `org.dempsay.maven:dempsay-felix-parent` (bnd + provided OSGi APIs). See that repo’s `AGENT-USAGE.md`.

| Bundle | Symbolic name | Exports |
|--------|---------------|---------|
| `aether-api` | `org.dempsay.aether.aether-api` | `org.dempsay.aether.api.*` |
| `aether-store-memory` | `org.dempsay.aether.aether-store-memory` | `org.dempsay.aether.store.memory` |
| `aether-store-fs` | `org.dempsay.aether.aether-store-fs` | `org.dempsay.aether.store.fs` |
| `aether-runtime` | `org.dempsay.aether.aether-runtime` | none (Maven-only aggregator) |
| `aether-builder-gen` | `org.dempsay.aether.aether-builder-gen` | none (compile-time processor) |

**OSGi consumer checklist**

1. Install **`aether-api`** and **`exceptional`** (Import-Package from api).
2. In-memory provider: install **`aether-store-memory`**.
3. Optional FS provider: install **`aether-store-fs`** and a **Gson** OSGi bundle (Import-Package `com.google.gson`).
4. Do **not** install `aether-builder-gen` into the framework — use it only on the Maven compiler `annotationProcessorPaths`.
5. Prefer **`aether-api`** over `aether-runtime` as the OSGi dependency; runtime is for non-OSGi Maven convenience.
5. Generated `*Store` interfaces (T5a) are for app SCR wiring; framework provider SCR adapters are T5b–T5d.

Verify headers after package:

```bash
unzip -p aether-api/target/aether-api-*.jar META-INF/MANIFEST.MF
```

## Build

```bash
mvn -f pom.xml verify
```

Requires `dempsay-felix-parent:1.1.0-SNAPSHOT` (→ `dempsay-parent:1.0.4`), `jsr269-utilities:1.0.1`, and `exceptional:1.0.9` in your Maven repository.

Tests are enabled by `aether-builder-gen/src/test/resources/tests.md`, which activates JUnit Jupiter via `dempsay-parent`.

## License

See [PRD.md](PRD.md) for full product requirements.