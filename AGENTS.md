# AGENTS.md — geoserver-publisher

> Global code style, Javadoc rules, environment config policy, Git conventions,
> and prohibited operations are defined in the [Global CLAUDE.md](../CLAUDE.md).
> This file covers only what is specific to this service.

---

## Build & Test Commands

```shell
# Full build: compile + tests + SBOM generation
mvn verify

# Build without tests
mvn package -DskipTests

# Unit tests only
mvn test

# Run a single test class
mvn test -Dtest=GeoserverPublisherApplicationTest
mvn test -Dtest=WorkspaceServiceTest
mvn test -Dtest=StoreServiceTest
mvn test -Dtest=LayersServiceTest

# Run a single test method
mvn test -Dtest=GeoserverPublisherApplicationTest#expectSettingsAreProcessedByApp

# Build with CycloneDX SBOM generation
mvn clean compile cyclonedx:makeBom
```

**Test Structure:**
- **Unit tests** (`src/test/java/`) — named `*Test.java`, use JUnit 5 + AssertJ + Mockito
- No integration tests directory (`src/it/java/`)
- Tests mock external dependencies (PostgreSQL database, GeoServer REST API)

---

## Architecture

This is a **console application** built with Spring Boot that automates the creation of GeoServer objects
(workspaces, data stores, and layers) based on a PostgreSQL database schema.

**Main Components:**

| Component | Purpose |
|---|---|
| `GeoserverPublisherApplication` | Main application entry point and orchestrator |
| `WorkspaceService` | Creates and manages GeoServer workspaces |
| `StoreService` | Creates and manages GeoServer data stores (connections to PostgreSQL) |
| `LayersService` | Creates and publishes feature layers from database tables |
| `GeoMetadataService` | Processes and applies metadata to published layers |
| `GeoMetadataRepository` | Handles metadata persistence and retrieval |
| `GeoserverFeignClient` | Feign HTTP client for GeoServer REST API communication |
| `CommandLineArg` | Enum for command-line argument handling |

**Key Technologies:**
- **Spring Boot:** 4.1.x with Spring Cloud 2025.1.x
- **HTTP Client:** Spring Cloud OpenFeign for GeoServer REST API
- **Database Introspection:** SchemaCrawler 17.1.7 for analyzing PostgreSQL schema
- **YAML Processing:** Jackson YAML dataformat for settings file parsing
- **Database Access:** Spring Boot JDBC for PostgreSQL connectivity
- **SBOM:** CycloneDX Maven plugin for bill-of-materials generation

**Environment Dependencies:**
- **PostgreSQL Database** — contains the registry schema to be published as GeoServer layers
- **GeoServer Instance** — REST API target for creating workspaces, stores, and layers

---

## Configuration & Environment Variables

### Required Environment Variables

```
DB_HOST              - PostgreSQL registry database host
DB_NAME              - PostgreSQL database name
DB_PORT              - PostgreSQL port (typically 5432)
DB_SCHEMA            - PostgreSQL schema containing business data
GEOSERVER_LOGIN      - GeoServer admin username for REST API
GEOSERVER_PASSWORD   - GeoServer admin password for REST API
GEOSERVER_URL        - GeoServer base URL (e.g., http://localhost:8600, without path suffixes)
GEOSERVER_PUBLISHER_DB_USER      - PostgreSQL user for schema introspection
GEOSERVER_PUBLISHER_DB_PASSWORD  - Password for schema introspection user
STORE_DB_USER        - PostgreSQL user for GeoServer store configuration
STORE_DB_PASSWORD    - Password for GeoServer store user
```

### Settings File

The application requires a `--settings-file` command-line argument pointing to a YAML configuration file
(see `SettingsYaml` model) that defines:
- General registry settings
- Workspace configuration
- Store connection parameters
- Layer publication rules

### Configuration Classes

- `GeoserverConfig` — GeoServer client configuration and base URL setup
- `SchemaCrawlerConfig` — Database introspection configuration
- `FeignConfig` — Feign client setup for GeoServer REST API
- `GeneralConfig` — General beans (YAML mapper, etc.)

---

## Security Configuration

This application communicates with GeoServer via its REST API using **HTTP Basic Authentication**
(`GEOSERVER_LOGIN` + `GEOSERVER_PASSWORD` environment variables). It connects to PostgreSQL using
configured database credentials. No Spring Security framework is included — authentication is handled
via environment variable configuration passed to HTTP clients.

---

## Testing Conventions

- **Location:** `src/test/java/`
- **Unit test naming:** `*Test.java` (JUnit 5 + AssertJ + Mockito)
- **No integration tests directory** (`src/it/java/`) — all tests are unit tests
- **Frameworks:** JUnit 5 + AssertJ + Mockito for mocking external dependencies
- **Test Strategy:** Mock external services (PostgreSQL database, GeoServer REST API) using Mockito
- **Sonar coverage exclusion:** `**/cli/**/*`, `**/config/**/*`, `**/model/**/*` packages are excluded from coverage checks.

---

## Code Style

### Formatting
- Java 25, 2-space indentation, max line length 120 characters.
- `var` and `final var` are used for local variable type inference throughout.
- Follow Google Java Style Guide.

### Imports
- **Never** use fully-qualified class names inline (e.g., write `List`, not `java.util.List`).
- Static imports at the top (e.g., WireMock DSL: `import static com.github.tomakehurst.wiremock.client.WireMock.*`).
- No wildcard imports.
- Import order: static → `java.*` → third-party → Spring → internal DDM packages.

### Lombok
Use the standard quartet on DTOs:
```java
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
```
For DTOs that extend another DTO, use:
```java
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
```
For DTOs requiring Jackson deserialization with a builder (no public no-arg constructor):
```java
@Data
@Builder
@Jacksonized
```
For immutable value objects, use selective `@Getter` per field + `@Builder` (see `ByteArrayMultipartFile`).
Use `@Builder.Default` to specify default field values.

### Naming
- Classes: `PascalCase`
- Methods / variables: `camelCase`
- Constants: `UPPER_SNAKE_CASE`
- Test methods: `should*` pattern (e.g., `shouldSendDeleteRequest`, `shouldHandleValidationException`)
- Feign bean names: kebab-case strings (e.g., `"digital-document-internal-api-v2-client"`)

### Javadoc
- **Always** use `/** */` for class-level and public method documentation.
- Use `//` only for short clarifications *inside* method bodies.
- Feign interface methods with non-trivial parameters must have `@param`, `@return`, `@throws`.
- DTO fields with domain meaning (non-obvious semantics) should have field-level Javadoc.
- Validation annotations must carry human-readable `message` attributes:
  `@NotBlank(message = "System ID is required")`.

### Error Handling
- Throw `IllegalStateException` (with cause) when an unrecoverable internal error occurs
  (e.g., failing to decode an error response body): `throw new IllegalStateException("...", e)`.
- Do **not** swallow exceptions silently.
- Feign error decoding: check status code explicitly, deserialize with `JsonMapper`, and
  wrap checked `IOException` in `IllegalStateException`.

### Dependency Injection
- **No field injection** (`@Autowired` on fields) in production code.
- Use constructor injection (Lombok `@RequiredArgsConstructor` where applicable).
- `@Autowired` is acceptable in `@SpringBootTest` test classes only.

### Environment Configuration
- **Never** hardcode URLs or environment-specific values in Java or `application.yaml`.
- Use `${PROPERTY_NAME}` with **no default** (e.g., `url = "${digital-document-service.url}"`).
- Hardcoded localhost values are acceptable **only** in `src/test/resources/application.yml`.

### Feign Client Patterns
- Register clients explicitly with `@EnableFeignClients(clients = {MyClient.class})` — no classpath scan.
- One `@Configuration` class per logical group of clients.
- `@Bean` return types should be interface types (e.g., `ErrorDecoder`), not implementation types.
- Pass headers explicitly via `@RequestHeader HttpHeaders headers` parameters.
