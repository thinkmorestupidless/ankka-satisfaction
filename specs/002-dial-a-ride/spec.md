# Feature Specification: A dial-a-ride model

**Feature Branch**: `002-dial-a-ride`

**Created**: 2026-12-01

**Status**: Clarified

**Input**: User description: "A third model in the catalog for shared transport on request: people ask to be carried from one place to another around a time, and vehicles' routes are built from what was asked. Each ride is a pickup and a drop-off on one vehicle. The model must satisfy the people a vehicle can carry and the times people need, and trade the time passengers spend against the number of vehicles on the road, the driving and the fuel. A consumer plans again as rides arrive, and what it has already told a passenger must hold. Its first consumer is ankka-bus, a demonstration of rural buses that follow demand."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Routes for rides (Priority: P1)

A developer submits vehicles (seats, a depot, a shift) and rides (a number of people, a pickup and a
drop-off, each with a location, a time window and a time at the stop) to the dial-a-ride model, and
gets routes back: every ride's pickup and drop-off on one vehicle with the pickup first, no vehicle
over its seats between any two stops, every stop inside its window, no ride longer than its ride
limit, every route out from its depot and back inside its shift. A ride that fits nowhere is left
unassigned and the rest are planned. A demo dataset shows it working with nothing else to hand.

**Why this priority**: It is the model. Vehicle routing cannot express it: a visit is one stop whose
demand only accumulates, where a ride is two stops in order on one vehicle with the load rising at
the first and falling at the second.

**Independent Test**: Solve the demo dataset for its recommended time and read a feasible solution
with every ride assigned, then check each rule above against the routes it returned.

**Acceptance Scenarios** *(each names a scenario in a living feature; none is written here)*:

- added `features/dial-a-ride/routes.feature`: a solved dataset puts each ride's pickup and drop-off on one vehicle, pickup first
- added `features/dial-a-ride/routes.feature`: no vehicle carries more than its seats between any two stops
- added `features/dial-a-ride/routes.feature`: a seat freed at a drop-off is used by a later pickup
- added `features/dial-a-ride/routes.feature`: every stop is made inside its time window
- added `features/dial-a-ride/routes.feature`: a vehicle waits when it reaches a stop before its window opens
- added `features/dial-a-ride/routes.feature`: no ride lasts longer than its ride limit
- added `features/dial-a-ride/routes.feature`: every route starts and ends at its vehicle's depot inside its shift
- added `features/dial-a-ride/routes.feature`: a ride that fits no vehicle is left unassigned and the rest are planned
- added `features/dial-a-ride/routes.feature`: leaving a ride unassigned is worse than any amount of driving
- added `features/dial-a-ride/routes.feature`: the demo dataset solves feasibly in its recommended time

---

### User Story 2 - Planning again without breaking what was promised (Priority: P2)

A consumer solves, tells its passengers when they will be collected, and then more rides arrive. It
derives a new dataset from the solution: the rides it has made promises about are marked committed
and carry the narrower time windows it promised; new rides are added by patch. The model plans
everything again. A committed ride is never the one left out, although it may move to another
vehicle or another minute inside its windows; a ride pinned to its vehicle stays there. The solution
says how many assignments changed.

**Why this priority**: Shared transport is planned continuously, not once. Without this a consumer
must choose between never replanning and breaking its word, and would have to enforce its promises
outside the model, where the solver cannot see them.

**Independent Test**: Solve the demo dataset, mark every assigned ride committed, add more rides
than the vehicles can also carry, solve again: every committed ride is assigned and only new rides
are unassigned.

**Acceptance Scenarios** *(each names a scenario in a living feature; none is written here)*:

- added `features/dial-a-ride/commitments.feature`: the output of a solve is accepted unchanged as an input
- added `features/dial-a-ride/commitments.feature`: rides added to a solved dataset are planned around the rides already there
- added `features/dial-a-ride/commitments.feature`: a committed ride is never left unassigned
- added `features/dial-a-ride/commitments.feature`: a solution that leaves a committed ride unassigned is not feasible
- added `features/dial-a-ride/commitments.feature`: a committed ride may move to another vehicle
- added `features/dial-a-ride/commitments.feature`: a pinned ride stays on its vehicle
- added `features/dial-a-ride/commitments.feature`: a ride pinned to no vehicle is a validation error

---

### User Story 3 - Passengers' time against the cost of carrying them (Priority: P3)

The model's soft constraints pull in different directions: fewer vehicles on the road and less
driving on one side; rides close to the time people preferred and close to the direct ride on the
other. Each has a weight a request may override, so the consumer, not the model, decides the trade.
Raising a weight does not make what it penalises worse; zero disables it; no soft weight makes a
hard constraint worth breaking; and the score analysis says what each contributed.

**Why this priority**: This is the question a transport operator actually has, and the reason to
use a solver rather than a rule. It needs story 1 and is independent of story 2.

**Independent Test**: Solve one dataset with default weights and again with the vehicles-used weight
raised; the second uses no more vehicles than the first.

**Acceptance Scenarios** *(each names a scenario in a living feature; none is written here)*:

- added `features/dial-a-ride/weights.feature`: raising a soft constraint's weight does not make what it penalises worse
- added `features/dial-a-ride/weights.feature`: a weight of zero disables its constraint
- added `features/dial-a-ride/weights.feature`: the parts of a score analysis add up to the score
- added `features/dial-a-ride/weights.feature`: no weight makes a hard constraint worth breaking
- added `features/dial-a-ride/weights.feature`: a ride with no preferred time is not penalised for when it is made

---

### User Story 4 - Travel times the dataset brings (Priority: P4)

A dataset may carry the travel time between its locations, in each direction, for as many pairs as
it has. For a pair it gives, the model plans by that time; for a pair it does not, it estimates from
coordinates, as vehicle routing does. A dataset whose travel times are negative or about unknown
locations is invalid.

**Why this priority**: On rural roads the straight line between two villages can be a third of the
drive. A consumer that has road times can now use them, and satisfactory still needs no map
provider. The model is usable without this.

**Independent Test**: Submit a dataset in which two locations close on the map are given a long
travel time; the arrival times on the solved routes follow the given time, not the estimate.

**Acceptance Scenarios** *(each names a scenario in a living feature; none is written here)*:

- added `features/dial-a-ride/travel-times.feature`: a dataset with travel times is planned by them
- added `features/dial-a-ride/travel-times.feature`: a dataset without travel times is planned by estimate
- added `features/dial-a-ride/travel-times.feature`: travel times may differ by direction
- added `features/dial-a-ride/travel-times.feature`: a pair of locations with no travel time is planned by estimate
- added `features/dial-a-ride/travel-times.feature`: travel times that cannot be used are a validation error

---

### User Story 5 - Issues and measures (Priority: P5)

A developer who submits a dataset the schema accepts but the model cannot plan is told what is
wrong, as typed issues. Every solution carries KPIs, and every dataset its input metrics, in the
same form as the other models'. The model has its reference page, appears in the catalog and the
skills, and the limitations page says what it does not do.

**Why this priority**: It is what makes the model a member of the catalog rather than code beside
it; nothing in stories 1 to 4 depends on it.

**Independent Test**: Submit one dataset for each issue and read that issue; read the KPIs of a
solved dataset and find each one the reference page lists.

**Acceptance Scenarios** *(each names a scenario in a living feature; none is written here)*:

- added `features/dial-a-ride/validation.feature`: a dataset that cannot be planned is invalid
- added `features/dial-a-ride/validation.feature`: a dataset that can be planned only in part is valid with a warning
- added `features/dial-a-ride/validation.feature`: a solution reports its KPIs
- added `features/dial-a-ride/validation.feature`: a dataset reports its input metrics

---

### Edge Cases

- A ride whose pickup and drop-off are the same location is valid: the vehicle stays for both stops'
  times; its direct travel time is zero.
- Two rides share a location and overlapping windows: the vehicle makes both stops there one after
  the other, each with its own time at the stop.
- A vehicle given no rides does not leave its depot, and does not count as used.
- A committed ride whose windows no longer fit any vehicle (the consumer narrowed them too far, or
  removed a vehicle) makes the solution infeasible rather than silently unassigned; the score
  analysis names the constraint.
- A pinned ride whose vehicle is not in the dataset is a validation error, as a route naming an
  unknown ride is.
- A ride pinned to a vehicle but not committed: it may be left unassigned; if assigned, only to
  that vehicle. Its output still names the vehicle it is pinned to, so the output is a valid input.
- A dataset gives travel times for some pairs of locations and not others: valid. Each leg uses the
  given time where there is one and the estimate where there is not, so one route may mix the two.
  A time given for one direction says nothing about the other.
- A ride limit shorter than the ride's direct travel time can never be met: a warning when
  submitted, and the ride is left unassigned.
- A ride of more people than any vehicle seats: a warning, and the ride is left unassigned, as
  vehicle routing does for demand over any capacity.
- A drop-off whose window closes before its pickup's opens plus the direct travel time: the ride can
  never be made; it is left unassigned without a separate issue.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: The catalog MUST offer a model `dial-a-ride`, version `v1`, with its own entity,
  input, output and constraint schemas, registered explicitly beside the existing two.
- **FR-002**: The input MUST describe vehicles, each with an id, a number of seats, a depot and a
  shift; and rides, each with an id, a number of people, and a pickup and a drop-off that each have
  a location, a time window and a time at the stop.
- **FR-003**: Every solution MUST place both stops of an assigned ride on one vehicle's route with
  the pickup before the drop-off. This holds by construction; no weight can relax it.
- **FR-004**: The model MUST treat as hard constraints, each weighable and each named in the
  constraint list: a vehicle's load exceeding its seats between any two stops; a stop ending after
  its time window closes; a ride lasting longer than its ride limit; a route returning to its depot
  after its shift ends; a committed ride left unassigned; a pinned ride assigned to a vehicle other
  than the one it is pinned to.
- **FR-005**: A stop MUST NOT start before its time window opens; a vehicle that arrives early waits.
  A route MUST NOT leave its depot before its shift starts.
- **FR-006**: A ride MAY carry a ride limit; a ride without one has none.
- **FR-007**: The model MUST treat an unassigned ride that is not committed as a medium constraint,
  so that it is worse than any soft cost and better than any hard violation.
- **FR-008**: The model MUST offer as soft constraints, each weighable, with a default weight and
  disabled by zero: each vehicle used; driving time over every route; ride time over the direct
  travel time; and deviation of a ride's pickup or drop-off from its preferred time, for rides that
  state one.
- **FR-009**: A ride MAY be marked committed. A committed ride MUST be assigned in every feasible
  solution and MAY move between vehicles and within its time windows.
- **FR-010**: A ride MAY be pinned to a vehicle: the one it names, or else the one its input assigns
  it to. The solver MUST NOT move a pinned ride to another vehicle; its place in that vehicle's
  route MAY change. The output MUST name the vehicle every pinned ride is pinned to.
- **FR-011**: The output MUST be accepted unchanged as an input, starting every ride on the vehicle
  it was assigned to; rides and vehicles MUST be addressable by id in a patch.
- **FR-012**: A solution continued from another MUST report the share of assignments that changed.
- **FR-013**: The input MAY carry travel times between its locations, per direction, for any of its
  pairs. A travel time the dataset gives MUST be used in place of the estimate, for that pair and
  direction only; for every other pair the model MUST estimate from coordinates as vehicle routing
  does. The same rule gives a ride's direct travel time.
- **FR-014**: The model MUST report as errors: no vehicles; nothing to plan; a duplicate vehicle id;
  a duplicate ride id; an inverted time window; an inverted shift; a ride of no people; a route
  naming an unknown ride; a route with a drop-off before its pickup; a route with one of a ride's
  two stops, or a stop twice; a pinned ride that names a vehicle the dataset does not have, or names none and is on no route; and travel times that are negative or about an unknown
  location, or given twice for one pair and direction.
- **FR-015**: The model MUST report as warnings: a ride of more people than any vehicle seats; a
  ride limit shorter than the ride's direct travel time.
- **FR-016**: Every solution MUST carry KPIs for: rides assigned and unassigned; vehicles used;
  driving time; driving time with nobody aboard; ride time over direct; deviation from preferred
  times; and the share of assignments changed. Computing them MUST NOT put ride or route bodies in
  the result.
- **FR-017**: Every dataset MUST carry input metrics for its vehicles, rides, people and seats.
- **FR-018**: The model MUST offer at least one deterministic demo dataset with a recommended time
  to solve it for, in which every ride can be assigned.
- **FR-019**: The model MUST set no termination of its own; termination comes from the request.
- **FR-020**: The documentation MUST gain a reference page for the model in the form of the other
  models' pages, and the limitations page MUST state that the catalog has three models and what
  this one does not do. The models skill MUST list the page.
- **FR-021**: The existing models, their schemas and their paths MUST be unchanged.

### Key Entities *(include if feature involves data; each a term in the project glossary)*

- **Vehicle**: an id, seats, a depot (a location) and a shift; in a solution, its route.
- **Ride**: an id, a number of people, a pickup and a drop-off; optionally a ride limit, committed,
  pinned and the vehicle it is pinned to; in a solution, its vehicle and the arrival time at each stop.
- **Stop**: a location, a time window and the time the vehicle stays; optionally a preferred time.
- **Route**: one vehicle's stops in order, each naming its ride and whether it is the pickup or the
  drop-off.
- **Travel times**: for any ordered pair of the dataset's locations, a duration; a pair without one
  is estimated.
- **Constraint**, **KPI**, **input metric**, **issue**: as for every model.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: The demo dataset as delivered reaches a feasible solution with every ride assigned
  within its recommended time on one thread, on every one of ten runs.
- **SC-002**: A dataset of 200 rides and 8 vehicles in which every ride can be assigned reaches a
  feasible solution within 10 seconds on one thread.
- **SC-003**: The same dataset continued with 20 rides added and every earlier ride committed
  reaches a feasible solution with every committed ride assigned within 5 seconds.
- **SC-004**: In every solution the model produces in its test suite, a check written apart from the
  constraints finds no ride split across vehicles, no drop-off before its pickup, no load over the
  seats and no stop outside its window.
- **SC-005**: For each of the four soft constraints, raising its weight tenfold on the demo dataset
  never worsens the KPI it penalises, on every one of ten runs, each with its own random seed used
  for both solves.
- **SC-006**: The parts of the score analysis sum to the score exactly, for every weight setting the
  suite tries.
- **SC-007**: A developer who knows vehicle routing's page can submit a valid dial-a-ride dataset
  from the reference page alone.
- **SC-008**: Every existing suite of the two existing models passes unchanged.

## Clarifications

### Session 2026-12-02

- Q: Is a promise carried as "committed" plus the narrowed time windows on the ride's two stops, or does the model need a separate promised window? → A: One set of windows. A committed ride carries the windows the consumer promised; the original request stays with the consumer, and the preferred time is what deviation is measured against.
- Q: Are travel times all or nothing, or may a dataset give some pairs and leave the rest to the estimate? → A: Partial. A pair the dataset gives is planned by its time; every other pair is estimated.
- Q: Is driving with nobody aboard only a KPI, or also a soft constraint of its own? → A: A KPI only. Driving time already penalises it.
- Q: May a stop offer several time windows for the solver to choose between? → A: No. One window per stop in v1; a consumer that could meet several chooses before it asks.
- Q: Do the glossary terms the spec proposed stand? → A: All accepted as written.
- Q: What is the demo dataset called? → A: `LANCHESTER`, as its scenario says.
- Q: How is a pinned ride that is left unassigned still a valid input? → A: A pinned ride names its vehicle on the wire, and the output writes it.
- Q: Is a travel time given twice for one pair and direction an error? → A: Yes, `TravelTimeDuplicate`, with its example in the scenario.
- Q: Is a pinned ride naming a vehicle the dataset does not have an error when a route holds it? → A: Always an error. The name is ignored on a ride that is not pinned.
- Q: Do the glossary's "pinned" and "preferred time" follow the design? → A: Both reworded: a pinned ride names its vehicle; a preferred time need not be inside the window.
- Q: What are the ten runs of SC-005? → A: Ten random seeds, each used for both solves.

## Assumptions

- The first consumer is ankka-bus; what it asked for is in that repository's
  `notes/satisfactory-requests.md`. The model is generic: it knows vehicles and rides, not buses,
  bus stops, timetables or passengers.
- One kind of capacity: seats. Wheelchair spaces and other kinds of capacity are a later version.
- A ride is made by one vehicle. Rides that change vehicle part way are out of scope.
- A stop has one time window. A stop that may be made in any one of several windows is a later
  version; the limitations page says so.
- Travel times do not vary with the time of day.
- Vehicles are alike except for seats, depot and shift: no driver breaks, no cost per vehicle other
  than the one fixed cost of using it, no fuel or range.
- The service's own behaviour (submitting, streaming, leases, tenancy) is unchanged; this feature
  adds a model and its pages.
- Bringing satisfactory onto a released ankka and a tagged docs tool is separate work the consumer
  also waits on; this feature does not include it.
- A reason for each unassigned ride is not reported; a consumer derives it.
