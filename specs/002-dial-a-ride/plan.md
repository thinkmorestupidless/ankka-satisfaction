# Implementation Plan: A dial-a-ride model

**Branch**: `002-dial-a-ride` | **Date**: 2026-12-02 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `/specs/002-dial-a-ride/spec.md`

## Summary

A third model in the catalog, `dial-a-ride` `v1`, for rides that are each a pickup and a drop-off on
one vehicle. It is a new Java module beside the two existing models, written against the model SPI
and nothing else, registered explicitly in both services, with a reference page and its place in
the skills.

The technical approach (research R1): one Timefold list variable of stops on each vehicle, and a
route that is *derived* from that list by a total function, so that a ride's two stops are on one
vehicle with the pickup first in every state the solver can reach. Every time-based constraint is
computed from the derived route, per vehicle. Promises are a `committed` flag and narrowed windows
(a hard constraint when a committed ride is unassigned); travel times are a sparse table over the
estimate from coordinates.

## Technical Context

**Language/Version**: Java 21 for the model (`--release 21`); Scala 3.9.0 for its munit suites and the two registration lines

**Primary Dependencies**: Timefold Solver Community 2.7.0 (`timefold-solver-core`), `satisfactory-model-spi` (Jackson 2 through the SPI's `Json`, draft 2020-12 schemas through `JsonSchema`)

**Storage**: N/A. A model holds nothing; datasets are the service's

**Testing**: munit, through `ModelRuntime.of(model)` with nothing running (`sbt dialARide/test`); one catalog check in `api` (`SubmitHttpSuite`'s tier)

**Target Platform**: the two satisfactory services (JVM 21), unchanged

**Project Type**: a library module in an sbt multi-project build, plus documentation pages

**Performance Goals**: SC-001 to SC-003: the demo feasible in its recommended time on one thread; 200 rides and 8 vehicles feasible in 10 seconds; a continuation with 20 rides added in 5 seconds

**Constraints**: the model sees the SPI only (no ankka, no Scala, no HTTP); one thread per solve; no termination in `baseConfig()`; `kpis` body-free; `SolutionManager.analyze` is not used (ablation in `ModelRuntime.analyze`)

**Scale/Scope**: about 1,300 lines of Java in one module, one suite per feature file, one reference page, edits to five existing pages and four skills, two registration lines, one line in the release workflow

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

`.specify/memory/constitution.md` is unfilled in this repository; the gates are the seam rules of
`CLAUDE.md` and the family's principles.

| Gate | Holds | How |
|---|---|---|
| The SPI is the only thing a model sees | yes | `dialARide` depends on `modelSpi` only, as the other two models do |
| Explicit registration, never scanning | yes | one more argument to `ModelCatalog.of(...)` in `api`'s `Main` and `solver`'s `SolverRuntime` |
| A breaking change is a new version, never a change to `v1` | yes | the existing models, schemas and paths are untouched (FR-021); `dial-a-ride/v1` is new |
| The output is accepted unchanged as input | yes | one codec for both, round-trip tested (FR-011) |
| No termination in `baseConfig()` | yes | FR-019 |
| Tests serialised; no test depends on how far a solve got in wall-clock time | yes | solving tests end on a step count, not a time, except the routes scenario that solves the demo for its recommended time and the three that measure SC-001 to SC-003 |
| A page stands alone and tells no history; a new page is in `nav` and a skill | yes | `reference/dial-a-ride.md` in `mkdocs.yml` and four `pages:` lists; `docs check` enforces it |
| The honest list | yes | `reference/limitations.md` says three models and what this one does not do |
| No BSL on the path; no new dependency | yes | nothing is added to `project/Dependencies.scala` |

Re-checked after Phase 1: no violation; Complexity Tracking is empty.

## Project Structure

### Documentation (this feature)

```text
specs/002-dial-a-ride/
├── plan.md              # this file
├── research.md          # decisions R1 to R12
├── data-model.md        # the input and output, the domain classes, the derived route
├── quickstart.md        # how to see it work
├── contracts/
│   ├── dial-a-ride-v1.md        # input, output, patch paths, the catalog entry
│   ├── constraints.md           # the constraint list: names, levels, units, default weights
│   └── issues-and-metrics.md    # issue codes, KPIs, input metrics
└── tasks.md             # /speckit-tasks
```

### Source Code (repository root)

```text
modules/models/dial-a-ride/
├── src/main/java/satisfactory/models/dialaride/
│   ├── DialARide.java                    # the SolverModel: key, info, constraints list, schemas, codecs
│   ├── DialARideCodecs.java              # decode (problem and solution), encode
│   ├── DialARideValidation.java          # the issue catalog and validate
│   ├── DialARideMetrics.java             # KPI and input metric descriptors and values
│   ├── DemoData.java                     # one deterministic demo dataset
│   ├── domain/
│   │   ├── RidePlan.java                 # @PlanningSolution
│   │   ├── Vehicle.java                  # @PlanningEntity, the list variable of stops
│   │   ├── Stop.java                     # @PlanningEntity (shadow: vehicle), the list's value
│   │   ├── Ride.java                     # a problem fact: its two stops, people, limit, flags
│   │   ├── Location.java                 # latitude and longitude
│   │   ├── TravelTimes.java              # the given table over the estimate
│   │   └── Route.java                    # the derived route of one vehicle and what it measures
│   └── solver/DialARideConstraintProvider.java
├── src/main/resources/satisfactory/models/dialaride/
│   ├── input.schema.json
│   └── output.schema.json
└── src/test/scala/satisfactory/models/dialaride/
    ├── Fixtures.scala                    # small datasets by builder; the solve helpers
    ├── RouteCheck.scala                  # SC-004: the rules, written apart from the constraints
    ├── RoutesSuite.scala                 # features/dial-a-ride/routes.feature
    ├── CommitmentsSuite.scala            # features/dial-a-ride/commitments.feature
    ├── WeightsSuite.scala                # features/dial-a-ride/weights.feature
    ├── TravelTimesSuite.scala            # features/dial-a-ride/travel-times.feature
    ├── ValidationSuite.scala             # features/dial-a-ride/validation.feature
    ├── ScenarioCoverageSuite.scala       # every scenario title in the five files has a test of that name
    ├── ModelSuite.scala                  # round trips, the demo's validity: tests that are not scenarios
    ├── RouteSuite.scala                  # the derived route and its units
    ├── EdgeCasesSuite.scala              # the spec's edge cases that no scenario names
    └── ScaleSuite.scala                  # SC-001, SC-002, SC-003

build.sbt                                 # the dialARide project; api and solver depend on it; root aggregates it
modules/api/src/main/scala/satisfactory/api/Main.scala            # ModelCatalog.of(..., DialARide.V1)
modules/solver/src/main/scala/satisfactory/solver/SolverRuntime.scala
modules/api/src/test/scala/satisfactory/api/SubmitHttpSuite.scala # the catalog lists three models
.github/workflows/release.yml             # dialARide/test beside the other models' tests
docs/reference/dial-a-ride.md             # new
docs/reference/limitations.md, docs/index.md, docs/concepts/models-and-datasets.md,
docs/reference/model-api.md, docs/build/models.md                 # two models become three
mkdocs.yml                                # nav, and extra.docs models
tools/docs/skill/{satisfactory,satisfactory-models,satisfactory-client,satisfactory-ankka}/SKILL.md
marketplace/plugins/satisfactory/         # rendered by `just docs-sync`, committed
README.md, CLAUDE.md, DESIGN.md           # the module list and the catalog gain the third model
```

**Structure Decision**: a new sbt project `dialARide` at `modules/models/dial-a-ride`, package
`satisfactory.models.dialaride`, laid out as `vehicle-routing` is, with `publish / skip := true`
because models are compiled into the services and not published. One test suite per feature file,
each test named by its scenario's title, so a scenario and its proof are found by the same words.

## Complexity Tracking

No violation to justify.
