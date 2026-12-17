# Research: A dial-a-ride model

Decisions taken while planning, each with its reason and what was set aside.

## R1. The domain: a list of stops whose route is derived

**Decision**: `Vehicle` is a planning entity with one `@PlanningListVariable(allowsUnassignedValues
= true)` of `Stop`. Every ride contributes two `Stop` values, its pickup and its drop-off. The
solver moves stops freely with Timefold's ordinary list moves. What a vehicle *does* is not its raw
list but its **derived route**, a pure function of that vehicle's own list:

1. Walk the list in order.
2. A pickup is kept where it stands.
3. A drop-off is kept where it stands if its ride's pickup is earlier in this same list.
4. Any other drop-off (its pickup is on another vehicle, later in this list, or unassigned) is
   ignored.
5. A pickup whose drop-off was not kept by rule 3 gets its drop-off immediately after it.

So a ride is assigned exactly when its pickup is in a list, its vehicle is the pickup's vehicle, and
its drop-off follows its pickup on that vehicle, in every state the solver can reach. FR-003 holds
by construction: there is no constraint for it and so no weight to relax. Every load, time and
driving figure is computed from the derived route (`Route.of(vehicle)`), never from the raw list.

**Rationale**: Timefold 2.7 Community has no pickup-and-delivery list variable, and its generic
moves relocate one element at a time, so any model that treats the pairing as a hard constraint
spends most moves in infeasible states and can return a split ride. The derived route needs no
custom move, no second planning variable and no Enterprise feature, and because each vehicle's route
depends on its own list alone, score calculation stays incremental per vehicle.

**Alternatives considered**: pairing as two hard constraints (rejected: FR-003, and poor search);
custom pair moves through the move selector configuration (rejected: far more code against API that
is not the SPI's business, and still needs the constraints); a list of pickups plus a basic variable
for each drop-off's place (rejected: a mixed model with a value range that depends on the list).

**What the build proves first**: the first task after setup is a spike test: three rides, two
vehicles, solved for a fixed step count, asserting through `RouteCheck` that every returned state is
a valid route. If Timefold 2.7 refuses the shape (a `Stop` shared as list value with a fact `Ride`
referring to both), the fallback is the same derivation with `Ride` as the list value appearing
through two wrapper stops; the contracts do not change.

## R2. Constraints are per vehicle, over the derived route

**Decision**: `Route` is an immutable value holding ids and figures, never `Stop` references. It is
computed from a vehicle's list and memoised on the `Vehicle` beside a copy of the list it came from, in one field. The cloner
copies the reference, but the memo is reused only while the list holds the very same stops in the
same order, and a clone's list holds the clone's own stops, so a best solution's `encode` and
`kpis` always derive from that solution's own list. The constraint provider's vehicle constraints are
`forEach(Vehicle.class)` filtered and penalised by one figure of `vehicle.route()` each. The three
ride constraints (committed unassigned, pinned on another vehicle, unassigned) are
`forEachIncludingUnassigned(Stop.class)` over pickups, using the stop's inverse relation shadow
variable.

**Rationale**: routes are tens of stops; recomputing a vehicle's route when its list changes is
cheap, and it keeps every figure consistent with what `encode` and `kpis` report, because they read
the same `Route`. No declarative shadow variable has to follow the derivation.

**Alternatives considered**: arrival-time shadow variables as vehicle routing has (rejected: they
follow the raw list, not the derived route).

**Known risks, and where each is met**: a figure read outside what the score director is told of
would corrupt the score, so the spike and the suites solve under `EnvironmentMode.FULL_ASSERT`; a
stale memo on a cloned solution, so the spike compares every best solution's encoded routes with a
`Route` computed from scratch; and stranded drop-offs are score-neutral, so some moves change
nothing, which is measured by a rough 200-ride probe straight after story 1's constraints rather
than at the end.

**The probe** (2026-12-04, after story 1's constraints, default search, one thread): 200 generated
rides and 8 vehicles around Lanchester, pickup windows of 30 minutes between 07:00 and 17:00,
fourteen-hour shifts. In 10 seconds: `0hard/0medium/-121302soft`, every ride assigned, 6 vehicles
used; in 30 seconds `-107746soft`. Feasible well inside SC-002's bound, so the search configuration
is left at Timefold's default.

## R3. Promises: `committed` and one set of windows

**Decision** (clarification 1): a ride has `committed: true|false`. A committed ride on no route is
a hard violation (`committedRideUnassigned`); an uncommitted one is a medium violation
(`unassignedRide`). The windows on its stops are the only windows; a consumer narrows them to what
it promised.

## R4. Pinning is a hard constraint, not Timefold's pin

**Decision**: a ride has `pinned: true|false` and an optional `pinnedVehicle`. The vehicle a pinned
ride is pinned to is the one `pinnedVehicle` names, or else, when it names none, the one whose input
route holds it. `PinnedRideWithoutVehicle` when it names a vehicle the dataset does not have,
wherever the ride sits, or names none and is on no route. `pinnedVehicle` on a ride that is not
pinned is ignored and not written back. Both decoders
resolve it, and the output always writes `pinnedVehicle` for a pinned ride, so an output with a
pinned ride left unassigned is still a valid input (FR-011). The model penalises, as the hard constraint `pinnedRideMoved`, a pinned ride assigned to any other
vehicle. An unassigned pinned ride is not penalised by this constraint (the edge case in the spec);
if it is also committed, `committedRideUnassigned` applies.

**Rationale**: Timefold pins a list entity whole or a prefix of its list by index; neither is "this
ride stays on this vehicle while its place may change" (FR-010). FR-004 and FR-010 are amended to
name the constraint.

## R5. Travel times: a sparse table over the estimate

**Decision** (clarification 2): the input may carry `travelTimes`, a list of `{ from, to, duration
}` with `from` and `to` as `[latitude, longitude]`, matched exactly against the dataset's locations
(every depot, pickup and drop-off). A given pair replaces the estimate for that direction only; all
other pairs use the estimate vehicle routing uses (great-circle at 50 km/h). `TravelTimeNegative`
and `TravelTimeUnknownLocation` are errors; a pair given twice is `TravelTimeDuplicate`, an error.
A ride's direct travel time follows the same rule.

**Rationale**: locations are coordinates everywhere else in the catalog; naming them by coordinates
adds no second identity. Durations are ISO-8601, as time at a stop is.

**Alternatives considered**: a `locations` list with ids (rejected: a second way to say where a stop
is); a dense matrix (rejected by the clarification).

## R6. Score type, levels, units and default weights

**Decision**: `HardMediumSoftScore`, as vehicle routing. Names, units and defaults are in
`contracts/constraints.md`. Hard constraints count what is over (people, minutes); the medium
constraint counts people left behind; soft constraints are in seconds, so their default weights are
exchange rates: driving 1, a used vehicle 3600 (an hour of driving), excess ride time 1 per person,
deviation 1 per person.

**Rationale**: one unit across the soft level makes a weight mean something a consumer can reason
about ("a minute of a passenger's detour is worth N minutes of driving").

## R7. Disruption

**Decision**: `disruptionPercentage`, as vehicle routing: of the rides that had a vehicle in the
input, the percentage now on another vehicle or on none. The input's routes are the starting point
(FR-011) and are remembered per ride as its previous vehicle.

## R8. Demo data

**Decision**: one dataset, `LANCHESTER`: 30 rides and 4 vehicles of 8 seats among Lanchester and the
villages around it, fixed
seed and date, windows of 30 minutes, ride limits of twice the direct time, half the rides with a
preferred time, a sparse set of travel times; recommended `spentLimit` `PT5S`. Sized so every ride
is assignable with one vehicle to spare.

## R9. Tests that do not depend on the clock

**Decision**: every solving test ends on a step count, except the four that are about time: the routes scenario
that solves the demo for its recommended time, and the three that measure SC-001 to SC-003. The rest end on a step count
with a fixed random seed, so a run is reproducible. `ModelRuntime` sets neither a seed nor an
environment mode, so `Fixtures.solveSteps` builds its own `SolverFactory` from `model.baseConfig()`
with the seed, the step count and `FULL_ASSERT`, and takes its problem and weights from
`ModelRuntime`: `runtime.problem` for a first solve and `runtime.solution` for a continuation, so
that disruption is measured against the plan continued from. The monotonicity scenario (SC-005) compares two such runs on each of ten seeds, the
same seed for the default and the raised-weight solve. A heuristic gives no proof
of monotonicity; the test fixes the dataset and step count at which it holds, and a change that
breaks it is looked at, not retried.

The four that end on the clock also run in the release job, which is where this repository's CI
first runs the model's suites (pull requests run only the documentation check), so they are not
excluded there. A red one on a release is a measure missed on a slow runner until shown otherwise:
the job is re-run once, and a second failure is looked at as a regression in search quality. The
reference page's two samples also stop on time, on a two-ride dataset a solver plans in its
construction phase.

## R10. Scenarios and their tests

**Decision**: one munit suite per feature file; each test's name is its scenario's title, with the
example's first cell appended for an outline. `ScenarioCoverageSuite` reads
`features/dial-a-ride/*.feature` and fails when a scenario has no test of its name, or a test in
one of the five feature suites names no scenario. Tests that are not scenarios (the model's round
trips, the derived route's units, the spec's edge cases, scale) live in `ModelSuite`, `RouteSuite`,
`EdgeCasesSuite` and `ScaleSuite`, which it does not read.

**Rationale**: the repository has no Gherkin runner and the model module must not gain ankka's; the
name is the link, and the coverage suite keeps it from drifting.

## R11. The independent check (SC-004)

**Decision**: `RouteCheck.scala` reads only the encoded output JSON and the input, never the domain
classes, and recomputes loads, order, windows, ride limits and shifts with its own arithmetic and
its own copy of the travel time rule. Every suite passes each solution it gets through it.

## R12. What v1 leaves out

One window per stop (clarification 4); empty driving as a KPI only (clarification 3); no reason per
unassigned ride; one kind of capacity; travel times fixed through the day. Each is on the
limitations page.

## Design finished

2026-12-02: the person proceeded after the third analyze round. Round one found 5 high and 9 medium
findings, round two 3 medium; every remediation was applied and none was declined. Round three found
nothing critical or high and 2 medium findings, both task ordering in `tasks.md`, both fixed after
the report and not analyzed again:

- T008 and the spike needed the schema files and a solution decoder that T011, T013 and T017 created
  (T008 now writes a first pair of schemas and `decodeSolution`; T011 completes the schemas).
- T007 was marked parallel before `Route`, which T006 creates (now after T006).

## Found during implementation

**The search: value tabu, not late acceptance** (2026-12-04, while building story 2). A ride added
beside a committed ride that must move to make room (`a committed ride may move to another vehicle`)
was never planned by Timefold's default local search. Every path to the answer passes through a
strictly worse state (the committed ride on the farther vehicle before the new one fits), and the
moves of stranded drop-offs (R1) change no score, so late acceptance, and simulated annealing with
four accepted moves per step, wander that plateau instead. List ruin-and-recreate did not help: it
reinserts what it ruined, and the ride waiting for a seat was never assigned. Value tabu (size 7,
1,000 accepted moves per step) finds it, and on the 200-ride probe of R2 does better than the
default in the same 10 seconds (`-112127soft` and `-110816soft` on two seeds, against `-122917soft`
and `-121128soft`), with the demo dataset as good (2 vehicles, every ride assigned in 5 seconds).
The phases are the model's, in `baseConfig()`; termination is still only the request's (FR-019).

Two consequences. Tabu on values can, on a dataset of a handful of stops, leave a step with every
move tabu; that step accepts nothing and is not counted, so a solver stopped by a step count never
stops, though one stopped by time (every request) does. The fixtures of R9 therefore end on a count
of moves evaluated (`withMoveCountLimit`), still with a fixed seed and still deterministic, not on a
step count. And a move tabu of the same size, tried as the safer choice, did not find the committed
ride's move.
