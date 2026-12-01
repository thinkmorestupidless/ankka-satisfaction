# Glossary

The words this project's features use, each in exactly one sense. The documentation's glossary
(`docs/reference/glossary.md`) defines the service's own terms for its readers; a term here that is
also there means the same.

### model
A planning problem type with its own interface, schemas and constraints, versioned in its path.

### dial-a-ride model
*Proposed.* The model that plans rides: each a pickup and a drop-off made by one vehicle.

Avoid: pickup-and-delivery model, DARP

### dataset
One submitted planning problem and everything that happens to it: input, validation, solving and
its solutions. A solved dataset is one whose solve has ended with a solution.

### demo dataset
A dataset the model generates deterministically, with a recommended time to solve it for.

### solution
The model's answer to a dataset: every route, every assignment and the score.

### feasible
Of a solution: no hard constraint is violated.

### score
The solver's measure of a solution, one number per level: hard, medium and soft.

### score analysis
A solution's score split into the part each constraint contributed.

### constraint
One rule of a model, hard, medium or soft, with a name and a weight.

### weight
How much one constraint counts in the score. A request may override it; zero disables the constraint.

### KPI
A typed, titled number the model computes about a solution.

Avoid: statistic

### input metric
A typed, titled number the model computes about a dataset's input.

### issue
*Proposed.* Something wrong with a dataset that its schema cannot catch, with a code. An error makes
the dataset invalid; a warning does not.

### valid
Of a dataset: accepted for solving. An invalid dataset has an issue that is an error.

### patch
A list of additions, removals and replacements that derives a new dataset from an existing one.

### vehicle
*Proposed.* What carries rides: its seats, its depot and its shift.

Avoid: bus, car, driver

### seat
*Proposed.* The unit of a vehicle's capacity and of a ride's demand: room for one person.

### load
*Proposed.* The people aboard a vehicle between two stops.

### depot
*Proposed.* The location where a vehicle's route starts and ends.

Avoid: home location, garage

### shift
*Proposed.* The earliest a vehicle may leave its depot and the latest it may return.

### ride
*Proposed.* A number of people to be carried from a pickup to a drop-off by one vehicle.

Avoid: trip, booking, request, order

### pickup
*Proposed.* The first stop of a ride, where its people come aboard.

### drop-off
*Proposed.* The second stop of a ride, where its people leave.

Avoid: delivery

### stop
*Proposed.* A pickup or a drop-off: a location, a time window and how long the vehicle stays.

Avoid: visit

### location
A latitude and longitude pair.

### time window
*Proposed.* The earliest a stop may start and the latest it may end. A window opens and closes.

### ride limit
*Proposed.* The longest a ride may last from the end of its pickup to the start of its drop-off.

### direct
*Proposed.* Of a ride: from its pickup straight to its drop-off with no stop between.

### preferred time
*Proposed.* The time a ride would ideally be picked up at or dropped off at, inside its time window.

### deviation
*Proposed.* How far a ride's pickup or drop-off is from its preferred time.

### route
*Proposed.* One vehicle's stops in order, from its depot and back.

### leg
*Proposed.* The drive from one stop of a route to the next.

### assigned
*Proposed.* Of a ride: on a vehicle's route. A ride on no route is unassigned. An assignment is one
ride's vehicle.

### committed
*Proposed.* Of a ride: one that must stay assigned, whatever else is added. Leaving it unassigned
violates a hard constraint.

Avoid: promised, confirmed, locked

### pinned
Of a ride: fixed to the vehicle it is assigned to; the solver may not move it to another.

### travel time
*Proposed.* How long a vehicle takes from one location to another. Given by the dataset, or
estimated from coordinates.

Avoid: distance, duration matrix

### estimate
*Proposed.* The travel time the model computes from two locations' coordinates when the dataset
gives none.

### detour
*Proposed.* What a vehicle drives beyond the direct way so as to share rides.

## Everyday words

aboard, add, added, adds, apart, arrival, back, better, carry, changed, closes, coordinates, day,
default, direction, driving, earlier, ends, far, fit, fits, follow, give, gives, greater, how, id,
inside, invalid, later, leaves, long, longer, make, many, missing, moved, moves, names, naming,
near, need, negative, new, nobody, nothing, opens, overlap, own, pair, part, parts, people, raised,
reach, read, recommended, reports, returns, share, shorter, soft, solved, starts, submitted,
together, violated, warning, way, which, whose, zero,
assignment, assignments, unassigned
