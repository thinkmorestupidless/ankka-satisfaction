# Tasks: A dial-a-ride model

**Input**: Design documents from `/specs/002-dial-a-ride/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Required. Every scenario in `features/dial-a-ride/` has a test named by its title
(research R10), written before the code that makes it pass and seen to fail first.

**Organization**: by user story, in the spec's priority order. `M` below is
`modules/models/dial-a-ride/src/main/java/satisfactory/models/dialaride` and `T` is
`modules/models/dial-a-ride/src/test/scala/satisfactory/models/dialaride`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: can run in parallel (different files, no dependency on an unfinished task)
- **[Story]**: the user story the task belongs to

---

## Phase 1: Setup

**Purpose**: the module exists and builds.

- [X] T001 Add the `dialARide` project to `build.sbt` at `modules/models/dial-a-ride` (settings as `vehicleRouting`: `javaModule`, `dependsOn(modelSpi)`, name `satisfactory-model-dial-a-ride`, `publish / skip := true`), aggregate it in `root`, and create the source, resource and test directories of plan.md
- [X] T002 [P] Add `dialARide/test` to the libraries job's test step in `.github/workflows/release.yml`, beside the other two models

---

## Phase 2: Foundational (blocks every story)

**Purpose**: the domain, the derived route and the proof that Timefold accepts the shape (research R1, R2).

- [X] T003 [P] Create `M/domain/Location.java` and `M/domain/TravelTimes.java`: the lookup of data-model.md (given pair, else the great-circle estimate at 50 km/h, zero to itself), with the estimate only for now
- [X] T004 [P] Create `M/domain/Ride.java` (a problem fact: id, people, pickup, drop-off, ride limit, committed, pinned, previous vehicle, pinned vehicle) and `M/domain/Stop.java` (`@PlanningEntity` with the inverse relation shadow variable; its ride, kind, location, window, service duration, preferred time)
- [X] T005 Create `M/domain/Vehicle.java` (`@PlanningEntity`, `@PlanningListVariable(allowsUnassignedValues = true)` of `Stop`, seats, depot, shift, the `route()` memoised in a field the solution cloner resets) and `M/domain/RidePlan.java` (`@PlanningSolution` with `ConstraintWeightOverrides`, the score, vehicles, stops, rides, travel times)
- [X] T006 Create `M/domain/Route.java`, an immutable value of ids and figures with no `Stop` reference: the five derivation rules of research R1 and the one walk of data-model.md, giving every figure listed there
- [X] T007 Write `T/RouteSuite.scala`: unit tests of `Route.of` on hand-built lists: a stranded drop-off is ignored, a drop-off before its pickup is placed after it, a pickup alone gets its drop-off next, waiting, late, over-limit and shift-overrun minutes each rounded up, load per leg, ride time, excess, deviation, empty driving, shift overrun, an empty route is not used
- [X] T008 Create a minimal `M/DialARide.java` (key `dial-a-ride`/`v1`/`ride-plans`, `baseConfig()` with no termination, the score codec), `M/DialARideCodecs.java` (decode a problem, decode a solution, encode a solution), a first pair of `input.schema.json` and `output.schema.json` under `modules/models/dial-a-ride/src/main/resources/satisfactory/models/dialaride/` (vehicles, rides and their stops, enough for the spike), a first `M/DialARideMetrics.java` (`assignedRides`, `unassignedRides`, `vehiclesUsed`, `totalDrivingTimeSeconds`), a first `M/DialARideValidation.java` (`EmptyPlan`, `NoVehicles`) and `M/solver/DialARideConstraintProvider.java` with `unassignedRide`, `minimizeTravelTime`, `vehicleSeats` and `stopEndsAfterTimeWindow`
- [X] T009 Create `T/RouteCheck.scala` (research R11: reads only input and output JSON and recomputes order, one vehicle per ride, loads, windows, ride limits and shifts with its own arithmetic) and `T/Fixtures.scala` (dataset builders; `solveSteps(input, weights, steps, seed)` and `continueSteps(output, weights, steps, seed)`, the second decoding through `runtime.solution`, each on its own `SolverFactory` under `FULL_ASSERT`, research R9), then the spike in `T/SpikeSuite.scala`: three rides and two vehicles with one tight window and one seat limit, solved for a fixed step count, every best solution passed through `RouteCheck` and its encoded routes compared with a `Route` computed from scratch. If Timefold refuses the shape, apply the fallback of research R1 and record it there

**Checkpoint**: a ride plan solves and no solution splits a ride.

---

## Phase 3: User Story 1 - Routes for rides (P1) 🎯 MVP

**Goal**: vehicles and rides in, valid routes out, with a demo dataset.

**Independent Test**: `sbt 'dialARide/testOnly *RoutesSuite'`.

### Tests first

- [X] T010 [US1] Write `T/RoutesSuite.scala`: one test per scenario of `features/dial-a-ride/routes.feature`, named by its title, each solving a fixture built for it and asserting through `RouteCheck` and the KPIs; see them fail

### Implementation

- [X] T011 [P] [US1] Complete `input.schema.json` and `output.schema.json` under `modules/models/dial-a-ride/src/main/resources/satisfactory/models/dialaride/` from `contracts/dial-a-ride-v1.md` (without `travelTimes`, `committed`, `pinned` and `pinnedVehicle` yet; `people` has `minimum: 0`, so the model and not the schema reports a ride of no people)
- [X] T012 [US1] Add the hard constraints `rideLongerThanLimit` and `routeEndsAfterShift` and the soft constraint `minimizeVehiclesUsed` to `M/solver/DialARideConstraintProvider.java`, and the full `CONSTRAINTS` list of `contracts/constraints.md` so far to `M/DialARide.java`, names equal to the provider's; then a rough probe, not kept as a test: 200 generated rides and 8 vehicles solved for 10 seconds, the result noted in `research.md` under R2, and the search configuration looked at now if it is far from feasible
- [X] T013 [US1] Complete `M/DialARideCodecs.java`: routes in the input as the starting point, `vehicle` and `arrivalTime` in the output, an output decoding to the same plan
- [X] T014 [US1] Create `M/DemoData.java`: `LANCHESTER` as research R8 (without travel times and preferred times until their stories), `spentLimit` `PT5S`, and return it from `demoData()`
- [X] T015 [US1] Make `RoutesSuite` pass; write `T/ModelSuite.scala` with "demo data is deterministic, valid against its schema, and valid for the model", "an input decodes and encodes back to itself" and "the base configuration sets no termination"

**Checkpoint**: story 1 stands alone.

---

## Phase 4: User Story 2 - Planning again without breaking what was promised (P2)

**Goal**: a solution continued with more rides keeps every committed ride assigned and every pinned ride on its vehicle.

**Independent Test**: `sbt 'dialARide/testOnly *CommitmentsSuite'`.

- [X] T016 [US2] Write `T/CommitmentsSuite.scala`: one test per scenario of `features/dial-a-ride/commitments.feature`, added rides appended to the output JSON (patching itself is the service's, tested in `api`); see them fail
- [X] T017 [US2] Add `committed`, `pinned` and `pinnedVehicle` to both schemas and to `M/DialARideCodecs.java`: both decoders resolve the vehicle a pinned ride is pinned to (research R4), `decodeSolution` alone remembers each ride's previous vehicle, and `encode` writes `pinnedVehicle` for every pinned ride
- [X] T018 [US2] Add the hard constraints `committedRideUnassigned` and `pinnedRideMoved` to the provider and the list; `unassignedRide` now skips committed rides
- [X] T019 [US2] Add `PinnedRideWithoutVehicle` to `M/DialARideValidation.java` (the catalog entry and the check), `patchPaths()` (`/vehicles` and `/rides` by `id`) to `M/DialARide.java`, and `disruptionPercentage` (research R7) to `M/DialARideMetrics.java`
- [X] T020 [US2] Make `CommitmentsSuite` pass; add to `T/ModelSuite.scala` that an output with a pinned ride left unassigned is a valid input

**Checkpoint**: stories 1 and 2.

---

## Phase 5: User Story 3 - Passengers' time against the cost of carrying them (P3)

**Goal**: four weighable soft constraints whose weights mean what they say.

**Independent Test**: `sbt 'dialARide/testOnly *WeightsSuite'`.

- [X] T021 [US3] Write `T/WeightsSuite.scala`: one test per scenario and per example of `features/dial-a-ride/weights.feature`, on the `LANCHESTER` demo as the background's dataset of 4 vehicles and 30 rides; the monotonicity ones raise the weight tenfold and compare two step-count runs on each of ten seeds (research R9, SC-005); "a ride with no preferred time is not penalised" solves a dataset in which no ride has a preferred time and reads `totalDeviationSeconds` as 0; see them fail
- [X] T022 [US3] Add `preferredTime` to the schemas and codecs, and the soft constraints `minimizeRideTimeOverDirect` and `minimizeDeviationFromPreferredTime` to the provider and the list with the defaults of `contracts/constraints.md`, and the KPIs `totalExcessRideTimeSeconds` and `totalDeviationSeconds`, each equal to its constraint's unweighted penalty, to `M/DialARideMetrics.java`
- [X] T023 [US3] Give half of `LANCHESTER`'s rides a preferred time in `M/DemoData.java`; make `WeightsSuite` pass, including the ablation sum (SC-006) for every weight setting the suite uses

**Checkpoint**: stories 1 to 3.

---

## Phase 6: User Story 4 - Travel times the dataset brings (P4)

**Goal**: a sparse, directed table of travel times over the estimate.

**Independent Test**: `sbt 'dialARide/testOnly *TravelTimesSuite'`.

- [X] T024 [US4] Write `T/TravelTimesSuite.scala`: one test per scenario and per example of `features/dial-a-ride/travel-times.feature`; give `RouteCheck` its own copy of the lookup rule; see them fail
- [X] T025 [US4] Add `travelTimes` to the input schema and codecs and the given-pair lookup to `M/domain/TravelTimes.java`; a ride's direct travel time uses it
- [X] T026 [US4] Add `TravelTimeNegative`, `TravelTimeUnknownLocation` and `TravelTimeDuplicate` to `M/DialARideValidation.java`; add a sparse set of travel times to `LANCHESTER`; make `TravelTimesSuite` pass

**Checkpoint**: stories 1 to 4.

---

## Phase 7: User Story 5 - Issues and measures (P5)

**Goal**: every issue, KPI and input metric of `contracts/issues-and-metrics.md`, the model in both services, and its pages.

**Independent Test**: `sbt 'dialARide/testOnly *ValidationSuite'`, then `just docs`.

- [X] T027 [US5] Write `T/ValidationSuite.scala`: one test per scenario and per example of `features/dial-a-ride/validation.feature`; add to `T/ModelSuite.scala` that the KPI node holds no ride or route body; see them fail
- [X] T028 [P] [US5] Complete `M/DialARideValidation.java`: the remaining errors and the two warnings, each with its catalog entry
- [X] T029 [P] [US5] Complete `M/DialARideMetrics.java`: `emptyDrivingTimeSeconds`, so that all eight KPIs and the four input metrics are there with their descriptors
- [X] T030 [US5] Make `ValidationSuite` pass; write `T/ScenarioCoverageSuite.scala` (research R10) and make it pass for all five feature files
- [X] T031 [US5] Register `DialARide.V1` in `ModelCatalog.of(...)` in `modules/api/src/main/scala/satisfactory/api/Main.scala` and `modules/solver/src/main/scala/satisfactory/solver/SolverRuntime.scala`, add `dialARide` to both projects' `dependsOn` in `build.sbt`, and extend `modules/api/src/test/scala/satisfactory/api/SubmitHttpSuite.scala`: the catalog lists three models and the `LANCHESTER` demo submitted over HTTP completes feasibly
- [X] T032 [US5] Write `docs/reference/dial-a-ride.md` in the form of `docs/reference/vehicle-routing.md` (input, output, constraints and weight fields, KPIs, issues, patch paths, demo data), with its sample included from a tested marker in `T/RoutesSuite.scala` or `M/DemoData.java`; add it to `mkdocs.yml` (`nav` and `extra.docs` `models`)
- [X] T033 [P] [US5] Update `docs/reference/limitations.md` (three models; one window per stop, one kind of capacity, travel times fixed through the day, no reason per unassigned ride, empty driving not weighable), `docs/index.md`, `docs/concepts/models-and-datasets.md`, `docs/reference/model-api.md` and `docs/build/models.md` where they count or list the models
- [X] T034 [US5] Add `reference/dial-a-ride.md` to the `pages:` lists of the four skills under `tools/docs/skill/`, name the model in `tools/docs/skill/satisfactory/SKILL.md`'s "Which model?" line, run `just docs-sync` and `just docs`, and commit the rendered `marketplace/plugins/satisfactory/`

**Checkpoint**: the model is a member of the catalog.

---

## Phase 8: Polish and the measures

- [X] T035 [P] Write `T/ScaleSuite.scala`: SC-001 (the demo as delivered, ten runs of its recommended time, each feasible with every ride assigned), SC-002 (200 rides, 8 vehicles, feasible in 10 seconds on one thread) and SC-003 (20 rides added, every earlier ride committed, feasible with every committed ride assigned in 5 seconds), on generated datasets with a fixed seed; if a measure is missed, tune the model, not the measure, and record what was done in `research.md`
- [X] T040 [P] Write `T/EdgeCasesSuite.scala`: the spec's edge cases no scenario names: a ride whose pickup and drop-off are one location; two rides at one location with overlapping windows; a pinned, uncommitted ride left unassigned when its vehicle is full; a drop-off window that closes before the pickup can reach it, left unassigned with no issue; a ride limit under the direct time, left unassigned; a ride of more people than any vehicle seats, left unassigned; a route holding one stop twice is `RideSplitAcrossRoutes`; vehicles and no rides is `EmptyPlan`; a pinned ride naming an unknown vehicle is `PinnedRideWithoutVehicle` even on a route
- [X] T036 [P] Add the module and the third model to `README.md`, `CLAUDE.md` (the module list, the commands) and `DESIGN.md` (the catalog)
- [X] T037 Remove `T/SpikeSuite.scala` if `RoutesSuite` covers what it proved; run `sbt scalafmtAll scalafmtSbt` (kept: only the spike compares every best solution's memoised route with one derived from scratch; formatting kept to the new module, since scalafmt also rewrites files this feature must not touch)
- [X] T038 Run `sbt employeeScheduling/test vehicleRouting/test` and confirm nothing under their modules, schemas or pages' paths changed (SC-008, FR-021: `git diff --stat main -- modules/models/employee-scheduling modules/models/vehicle-routing` is empty)
- [X] T039 Run `just check`, `just docs` and `sbt test`, and walk `quickstart.md` end to end, correcting it where it is wrong

---

## Dependencies & Execution Order

- Phase 1 → Phase 2 → Phase 3. Phase 2's spike (T009) gates everything after it.
- Stories 2, 3 and 4 each need story 1 and are independent of one another; they touch the same
  schemas, codecs and provider, so they are done in order, not in parallel.
- Story 5 needs stories 1 to 4 for its complete lists; T031 to T034 need T030.
- Phase 8 needs every story.

Within a story: the suite first and seen to fail, then schema, codecs, constraints, then green.

## Parallel opportunities

- T002 beside T001; T003 and T004 beside each other once T001 is in; T007 after T006.
- T011 beside T010; T028 and T029 beside each other; T033 beside T032.
- T035, T036 and T040 beside one another.

## Implementation strategy

MVP is Phases 1 to 3: a model that plans rides, with a demo. Each later story is an increment that
leaves the suites before it green. The model is registered in the services only in story 5, so
nothing reaches a running service half-built.

## Requirement coverage

| Requirement | Tasks |
|---|---|
| FR-001 | T008, T031 |
| FR-002 | T011, T013 |
| FR-003 | T006, T007, T009 |
| FR-004 | T012, T018 |
| FR-005 | T006, T010 |
| FR-006 | T012 |
| FR-007 | T008, T018 |
| FR-008 | T012, T022 |
| FR-009 | T017, T018 |
| FR-010 | T018, T019 |
| FR-011 | T013, T017, T019, T020 |
| FR-012 | T019 |
| FR-013 | T025 |
| FR-014 | T019, T026, T028 |
| FR-015 | T028 |
| FR-016 | T029 |
| FR-017 | T029 |
| FR-018 | T014 |
| FR-019 | T008, T015 |
| FR-020 | T032, T033, T034 |
| FR-021 | T038 |
| SC-001 | T035 |
| SC-002, SC-003 | T035 |
| SC-004 | T009, every suite |
| SC-005, SC-006 | T021, T023 |
| SC-007 | T032 |
| SC-008 | T038 |
