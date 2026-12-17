# Quickstart: dial-a-ride v1

How to see the feature work. Shapes are in `contracts/`; meanings in `data-model.md`.

## The model alone (about two minutes, nothing running)

```bash
sbt dialARide/test
```

Expected: every suite passes: the five named for the feature files, `ScenarioCoverageSuite`,
`ModelSuite`, `RouteSuite`, `SpikeSuite`, `EdgeCasesSuite` and `ScaleSuite`. `ScaleSuite` is most of
the time: it solves for the times SC-001 to SC-003 name. `RoutesSuite` solves the demo dataset and passes every solution through
`RouteCheck`; `ScenarioCoverageSuite` reports every scenario in `features/dial-a-ride/` as having a
test.

One story at a time:

```bash
sbt 'dialARide/testOnly *RoutesSuite'        # story 1
sbt 'dialARide/testOnly *CommitmentsSuite'   # story 2
sbt 'dialARide/testOnly *WeightsSuite'       # story 3
sbt 'dialARide/testOnly *TravelTimesSuite'   # story 4
sbt 'dialARide/testOnly *ValidationSuite'    # story 5
sbt 'dialARide/testOnly *ScaleSuite'         # SC-001, SC-002, SC-003
```

## In the service

```bash
just db && just run-api
```

With a tenant's API key, as `docs/get-started/run-locally.md` sets one up, read
`GET /api/models/dial-a-ride/v1/demo-data/LANCHESTER` and submit what it returns to
`POST /api/models/dial-a-ride/v1/ride-plans`. Expected: the dataset reaches `SOLVING_COMPLETED`
with a feasible score and an `unassignedRides` KPI of 0. `SubmitHttpSuite` does the same in one JVM:

```bash
sbt 'api/testOnly *SubmitHttpSuite'
```

## The existing models

```bash
sbt employeeScheduling/test vehicleRouting/test    # unchanged and green (SC-008)
```

## The pages

```bash
just docs-sync && just docs
```

Expected: `docs check` reports no problems with one page more than before, and
`marketplace/plugins/satisfactory/` holds `reference/dial-a-ride.md` under each of the four skills.
