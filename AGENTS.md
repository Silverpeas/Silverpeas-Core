# AGENTS.md

This file provides guidance to AI coding agents (Claude Code, Codex, Cursor, Gemini CLI, Copilot…)
when working with code in this repository. Claude Code loads it through `CLAUDE.md`, which only
imports this file.

## What this is

Silverpeas Core is the foundation of the Silverpeas collaborative web portal: a multi-module
Maven project (`org.silverpeas:core`, currently `6.5-SNAPSHOT`) that produces both a business API
(a service bus for authentication/authorization, scheduling, notification, persistence, etc.), a
set of ready-to-use business services (search, comment, workflow, chat, PdC classification,
statistics…), and a web layer (a custom MVC framework, a JAX-RS REST framework, and JSP/JSTL +
JavaScript widgets). It is a Jakarta EE application deployed on a WildFly application server.

## Common rules

These rules are shared, word for word, by the `AGENTS.md` of Silverpeas-Core, Silverpeas-Components
and Silverpeas-Looks. Change them in the three repositories at once.

### Toolchain & build environment

- The build inherits almost everything (Java release, dependency versions, surefire/failsafe wiring,
  integration-test source dirs, profiles) from the external parent POM
  `org.silverpeas:silverpeas-project`, not from this repository. Read it (in `~/.m2`) when a build
  behaviour is not explained by the POMs in this repository, looking only at the relevant parts
  (`grep` the property, plugin or profile concerned) rather than the whole file.
- Java 21 (`maven.compiler.release` of the parent POM) and Maven 3.9.x. The platform is Jakarta EE 10
  (`jakarta.*` namespaces everywhere) deployed on WildFly.
- Build and test in the devcontainer (`.devcontainer/`, built on the `silverpeas/silverdev:latest`
  image) whenever possible. Otherwise, if a container of that image is available on the host, start
  it if needed and run the Maven commands inside it. The image provides Java, Maven, a WildFly under
  `/opt/wildfly-for-tests/` with a `wildfly start|stop|status` helper, and the native tools some
  tests need (ffmpeg, imagemagick, ghostscript, libreoffice, swftools, pdf2json). Don't expect the
  tests to run in a bare checkout.
- Profiles and switches from the parent POM: `-DskipTests`, `-PskipMinify` (skips the JS/CSS
  minification, much faster when iterating on web assets), `-Pcoverage` (JaCoCo), `-Pdeployment`
  (attaches sources and javadoc jars), `-Plicense` (rewrites the license header of every source file).
- The Maven output is very verbose: never read it whole. Run Maven with `-q` (or `-B` piped
  through `tail -n 80`), and on a test failure read the report of the failing test in
  `target/surefire-reports/` (or `target/failsafe-reports/`) rather than the build log.

### Tests come with any code change

Any code that is modified or added has to be covered by unit or integration tests, written
preferably **before** the code itself: either to guard the modified code against regressions, or to
validate the new code and to help to design it (its call must be simple; any new code follows the
clean code principles). This is true even for a module or a repository without any test yet: set up
its test resources instead of skipping the tests. Code that is hard to test is a design signal: fix
the design rather than giving up the test.

**Unit tests** (surefire, `src/test/`, `**/*Test.java`): JUnit 5 with
`@EnableSilverTestEnv(context = JEETestContext.class)`.
- A bean under test declared with `@TestedBean` gets its `@Inject` dependencies resolved from the
  test bean container, the missing ones being automatically mocked; declare with `@TestManagedMock`
  only the collaborators to stub.
- A module without tests yet needs `silverpeas-core-test` as a test dependency and the
  `src/test/resources/META-INF/services/org.silverpeas.kernel.BeanContainer` file (plus
  `org.silverpeas.kernel.util.SystemWrapper` when system properties are read, and
  `org/silverpeas/util/stringtemplate.properties` when templates are involved); otherwise the CDI
  bean container is loaded instead of the test one.
- To check the user notifications asked by a service without rendering any template, send them
  through `UserNotificationHelper.buildAndSend(...)`, capture the builders with
  `mockStatic(UserNotificationHelper.class)` and put the test in the package of the builders so
  that their protected properties are reachable.
- The parent POM forces the `fr`/`FR` locale and the `Europe/Paris` timezone: date and number
  assertions are locale-sensitive.

**Integration tests** (failsafe, `src/integration-test/`, `**/*IT.java`): JUnit **4** with Arquillian.
- They run only with the `integration-test` profile, activated by `-Dcontext=ci`, against an
  **already running** WildFly started with `standalone-full.xml` (Arquillian uses the
  `wildfly-remote` container). The full CI command is
  `mvn clean install -Pdeployment -Djava.awt.headless=true -Dcontext=ci`.
- Each test deploys a purpose-built WAR assembled by a `WarBuilder*` class that declares exactly
  which classes and resources go into the archive. Any type in the signature of a managed bean
  (fields, parameters, returned and thrown types) has to be embedded: otherwise Weld silently
  ignores the bean instead of failing the deployment.
- Inside an integration test, beans are looked up with `ServiceProvider.getService(...)`, not
  injected.

### Dependency injection

Silverpeas deliberately wraps the CDI/Jakarta-EE container behind its own annotations so the IoC
implementation could be swapped without touching business code. **Prefer these over raw CDI
annotations** when writing beans (they are defined in `org.silverpeas.core.annotation`):

- `@Service` — a transactional, `@ApplicationScoped` business service (a CDI stereotype).
- `@Repository` — a persistence/data-access bean.
- `@Provider`, `@Bean`, `@WebService` — other managed-bean stereotypes.

Managed beans get their collaborators via injection points. **Unmanaged objects** (e.g. entities
loaded from a datasource, JSP-side code) cannot inject, so they obtain services through
`org.silverpeas.core.util.ServiceProvider` (`ServiceProvider.getService(Type.class)` /
`getService("name")`), a thin delegator over the kernel's `ManagedBeanProvider`. For generic
(parameterized) service types, `ServiceProvider` won't resolve them — use
`jakarta.enterprise.inject.Instance` in a managed bean instead.

**In a managed bean, never get another managed bean through `ServiceProvider`**, neither directly
nor through a static accessor delegating to it (`PdcManager.get()`, `OrganizationController.get()`,
…): `ServiceProvider` is first intended for the objects that aren't managed by CDI, and a
programmatic lookup costs more than an injection. When a dependency has to be resolved lazily
(it is used only in some cases, or it isn't always deployed), inject it with
`jakarta.enterprise.inject.Instance<T>` and call `get()` where it is needed, as
`ICalendarEventSynchronization` does with its `Scheduler` in Silverpeas Core.

**Even in the unmanaged objects, call `ServiceProvider` sparingly**: each call is a programmatic
lookup in the bean container, which is costly. When a bean is needed frequently (in a loop, in a
method called many times, on each rendering of a page…), either:
- get it once through `ServiceProvider` at the construction of the object and keep it in an
  instance field, or
- annotate the class of the managed bean returned by `ServiceProvider` with
  `org.silverpeas.kernel.annotation.Cacheable` or `jakarta.inject.Singleton`: the
  `ManagedBeanProvider` then caches its instance and serves it without any lookup. As a single
  instance is cached, the bean has to be stateless, and only the `@ApplicationScoped` beans should
  be annotated with `@Cacheable`: caching a bean of a shorter scope would bypass its lifecycle.

Beans needing startup logic implement `org.silverpeas.core.initialization.Initialization`.

### REST resources & Swagger annotations

The documentation of the REST API is generated by Swagger from the code. **The Swagger annotations
(`io.swagger.v3.oas.annotations`) are therefore mandatory** on any JAX-RS resource that is added or
modified: the pipeline publishing the documentation of a release fails on a single operation without
summary, and as it works on the release tag, the omission can't be fixed before the next release.

- Each method answering an HTTP request (`@GET`, `@POST`, `@PUT`, `@DELETE`…) carries:
  - `@Operation(summary = "…")`: one sentence in English saying what the endpoint does; the details
    go into its `description`.
  - an `@ApiResponse` for each status code it can answer, with the type of the returned entity in
    `content` for a success, above all when the method returns a `Response`, as Swagger can't then
    guess that type.
- Don't declare the responses common to all the endpoints: `401` is brought by `@Authenticated` and
  `@Authorized`, `403` by `@Authorized`, and `503` is added at the generation.
- A new resource class carries `@Tag(name = "…", description = "…")` to gather its endpoints.
- A parameter that Swagger can't see in the signature of the method, like a header read from the
  HTTP request, is declared with `@Parameter(name = "…", in = ParameterIn.HEADER)`.
- The specification is in OpenAPI 3.1, for which the `type` of `@Schema` is ignored: use `types`, or
  no schema at all for a binary content (`@Content(mediaType = "image/png")`).

### Code conventions

- Follow the clean code principles. A constructor that would take more than four parameters is
  replaced by a builder.
- Prefer streams to classic loops, and the features of the Java release in use to the classic
  approaches: records rather than hand-written value classes, text blocks rather than concatenated
  multi-line strings, switch expressions and pattern matching rather than `if`/`else` chains with
  casts, and so on.
- Every source file carries the AGPL v3 + Silverpeas FLOSS-exception header (`license.txt` and
  `exceptions.txt` at the repository root); copy it into new files with the current year as upper
  bound, or run `mvn generate-sources -Plicense`.
- Logging goes through `SilverLogger.getLogger(this)`; each module declares its own logger
  namespace in `properties/org/silverpeas/util/logging/<name>Logging.properties`.
- Javadoc must satisfy the Java 21 doclint.
- LF line endings for all text and source files (enforced by `.gitattributes`).
- The code is indented with two spaces, never with tabs, in every language (Java, JSP, JavaScript,
  CSS, XML…). A file still indented otherwise is reindented as a whole as soon as its code is
  modified, in a dedicated commit containing only the reindentation, so that the actual changes
  aren't hidden by the reformatting in the diff. Reindent it with a tool or a script (`expand`,
  `sed`, a formatter…), never by rewriting the file through the editor.

### Web front-end conventions

- No inline script or style in JSP, HTML or other view files: the JavaScript code and the CSS
  declarations go into dedicated `.js` and `.css` files, included with `<script src="…">` and
  `<link rel="stylesheet" href="…">` (or the matching Silverpeas tags). This covers `<script>`
  and `<style>` blocks with a body, `style="…"` attributes and event-handler attributes
  (`onclick="…"`, `onchange="…"`, `href="javascript:…"`, …): bind the handlers from the
  JavaScript file instead. Values computed server-side are passed to the scripts through `data-*`
  attributes or as parameters. The rule applies to the code written or modified: the inline code
  of an existing view that isn't touched by the change stays as is.
- In JavaScript, declare variables with `const`, or with `let` when they are reassigned. Use
  `var` only for a variable that has to be explicitly global, and then explain why in a comment.

### Git, CI & versioning

- Commit messages reference the Redmine tracker: `Feature #<n> ...`, `Fix bug #<n> ...`,
  `Fix vulnerability #<n> ...`. PR titles must start with `Bug #<n>`, `Feature #<n>`, `Support #<n>`
  or `[<label>]`: the CI derives the snapshot version from it.
- CI is GitHub Actions (`.github/workflows/pr-build.yml`, with the scripts shared in the
  `.github/ci` folder of Silverpeas-Core) in the `silverpeas/silverbuild` image. It rewrites the
  project version (`versions:set`) of each PR from its title before building it against the
  artifacts of the PRs of the upstream projects about the same development (same title key), then
  runs a SonarCloud quality gate. Don't hand-edit versions to match the CI behaviour.

### SonarCloud quality rules

The code is analysed by SonarCloud in the `silverpeas` organization; the key of the project is the
`sonar.projectKey` of `.github/workflows/pr-build.yml` (written `<project>` below). The projects are
public, so the Web API of `https://sonarcloud.io` is read without any token (add `ps=500` and
`p=<page>` to page through the results). The raw JSON responses are large (more than 120 KB for the rules of a
profile): always reduce them with `jq` to the fields given below, never read them as is.

- **Before writing code**, get the rules activated in the quality profile of the language and
  follow them while coding. Java code is checked against our own profile, **Silverpeas way**:
  look up its key with `api/qualityprofiles/search?organization=silverpeas&project=<project>`,
  then list its rules with
  `api/rules/search?organization=silverpeas&qprofile=<key>&activation=true&f=name,severity`,
  reduced with `jq -r '.rules[] | "\(.key) \(.severity) \(.name)"'`. The profiles change seldom:
  keep the list in `~/.cache/silverpeas/sonar/<language>-rules.txt` (shared by all the Silverpeas
  repositories) and download it again only when that file is missing or older than 30 days.
- **When modifying an existing file**, list its open issues and fix them on the way:
  `api/issues/search?organization=silverpeas&componentKeys=<project>:<path/from/repo/root>&issueStatuses=OPEN,CONFIRMED`
  (the `files` parameter is silently ignored), reduced with
  `jq -r '.issues[] | "\(.line // "-") \(.severity) \(.rule) \(.message)"'`.
- **Once the CI has analysed a PR**, get the issues raised by that PR and fix them:
  `api/issues/search?organization=silverpeas&componentKeys=<project>&pullRequest=<PR number>&issueStatuses=OPEN,CONFIRMED`,
  reduced with
  `jq -r '.issues[] | "\(.component) \(.line // "-") \(.severity) \(.rule) \(.message)"'`,
  and check its quality gate with
  `api/qualitygates/project_status?projectKey=<project>&pullRequest=<PR number>`.

## Build & test

- **Full build + unit tests:** `mvn clean install`
- **Build a single module (with its intra-repo deps):** `mvn install -pl core-library -am`
- **Run one unit-test class/method:** `mvn test -pl core-library -Dtest=SomeClassTest#someMethod`
- **REST-API documentation (Swagger):** `-Prestapi` profile.

### Integration tests

All the integration tests of Silverpeas Core are gathered in the `core-integration-tests` module,
which comes last in the build. They are in its `src/test/` directory, compiled and run only with
the `integration-test` profile (`-Dcontext=ci`). They are **JUnit 5** tests, deployed **once** in
WildFly with the whole code of the WAR: the jars of all the modules and the classes of `core-war`,
published as a jar with the classifier `classes`. The rules above about JUnit 4 and the `WarBuilder*` classes
apply to the other Silverpeas projects only. The devcontainer ships WildFly 39.0.1 for them.

- Run the suite with `mvn verify -pl core-integration-tests -Dcontext=ci` against a running
  WildFly (about 9 minutes), or some of its tests with `-Dit.test="AnIT,AnotherIT"`. The modules
  under test have to be installed first.
- A test class is annotated with `@IntegrationTest` and gets its managed beans injected with
  `@Inject`. Its classes and methods have the package visibility.
- All the tests share a common read-only data set (`common-data/data-set/admin.sql`, described by
  `CommonDataSet`): users, groups, spaces and API tokens, without any component instance. A test
  that writes data is annotated with `@ModifiesData`, with an optional dedicated SQL data set
  loaded before each of its tests; the data are restored after each of them. The identifiers of
  the dedicated data start from 1000.
- No stub: the tests run against the production beans and settings. A bean is replaced only when
  required, by an `@Alternative @Priority` test bean deployed with the whole suite.
- The REST web services are tested through the `WebClient` extension and the
  `WebResourceGettingTest`, `WebResourceCreationTest`, `WebResourceUpdateTest` and
  `WebResourceDeletionTest` contracts, with the API tokens of the common users.
- On a failure, read the report in `core-integration-tests/target/failsafe-reports/` and the
  WildFly log (`standalone/log/server.log`).

The tooling of the suite is published for the suites of the other Silverpeas projects: the
generic part (`@IntegrationTest`, `@ModifiesData`, the test database, the common data set, the
suite deployment) in `core-test`, and the part depending on the implementation of Silverpeas
(caches and content repositories reset through `DataDependentState`, `NotificationRecorder`,
`WebClient` and the REST contracts) in `core-web-test`. A suite module declares the Arquillian
JUnit 5 artifacts (optional in `core-test`) and excludes the JUnit 4 ones, and provides its own
`arquillian.xml`, Arquillian extension declaration and `war/` resources. `core-test` and
`core-web-test` also keep the JUnit 4 integration test infrastructure (`WarBuilder`,
`DbSetupRule`, …) for the integration tests of Silverpeas Components not yet migrated.

A module depending on both `silverpeas-core` and `silverpeas-core-test` has to declare
`silverpeas-core-test` in its own POM (as `core-services/chat` does), otherwise the CDI bean
container is loaded instead of the test one.

## Module layout & build order

Modules build in the order declared in the root `pom.xml`; dependencies flow downward:

- `core-configuration` — configuration / settings infrastructure.
- `core-api` — the public API: interfaces, model types, and the DI/stereotype annotations. Depends
  on the **external** `org.silverpeas.kernel:silverpeas-kernel` library, which provides the IoC
  abstraction (`ManagedBeanProvider`).
- `core-test` — the test framework of the Silverpeas projects over JUnit: support of the unit
  tests, generic tooling of the integration tests suites, and the former JUnit 4 integration test
  infrastructure (`WarBuilder`s, rules).
- `core-jcr` — JCR (Jackrabbit Oak) repository integration for document storage.
- `core-library` (`artifactId: silverpeas-core`) — the bulk of the business-logic implementations.
- `core-services` — a POM aggregator of independent business services, each its own submodule:
  `chat`, `comment`, `contact`, `documentTemplate`, `importExport`, `mylinks`, `pdc`,
  `personalOrganizer`, `questioncontainer`, `search`, `sharing`, `silverstatistics`, `tagcloud`,
  `viewer`, `workflow`.
- `core-rs` (`silverpeas-core-rs`) — the JAX-RS REST-services framework.
- `core-web` (`silverpeas-core-web`) — the web/MVC layer (Java side).
- `core-web-test` — the part of the test framework depending on the implementation of Silverpeas
  (caches, content repositories, notifications, REST clients and contracts); built after
  `core-web`, which it requires.
- `core-war` (`silverpeas-core-war`) — the WAR: JSP/JSTL views (~500 JSPs) and JavaScript widgets
  (AngularJS for older components, VueJS for newer ones) under `core-war/src/main/webapp/`.
- `core-integration-tests` — all the integration tests of Silverpeas Core, deployed at once with
  the whole WAR; built last and never installed.

All Java code is under the `org.silverpeas.core` package (plus a vendored `org.monte.media`).
