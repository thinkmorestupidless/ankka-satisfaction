# Data model: dial-a-ride v1

The wire shapes are in `contracts/dial-a-ride-v1.md`. This is what they mean and how the model
holds them.

## Vehicle

| Field | Type | Rule |
|---|---|---|
| `id` | string | unique (`DuplicateVehicleId`) |
| `seats` | integer ≥ 0 | the most people aboard between any two stops |
| `depot` | location | where its route starts and ends |
| `shiftStart`, `shiftEnd` | date-time | `shiftEnd` after `shiftStart` (`ShiftInverted`); the route leaves no earlier and returns no later |
| `route` | list of `{ ride, stop }` | optional; the starting point, and the output |

## Ride

| Field | Type | Rule |
|---|---|---|
| `id` | string | unique (`DuplicateRideId`) |
| `people` | integer ≥ 1 | 0 is `RideWithoutDemand` |
| `pickup`, `dropOff` | stop | both required |
| `rideLimit` | duration, optional | longest time from the end of the pickup to the start of the drop-off |
| `committed` | boolean, default false | must be assigned in a feasible solution |
| `pinned` | boolean, default false | may only be assigned to the vehicle whose input route holds it |
| `vehicle` | string or null | output only on read; ignored on input, where the routes say it |

## Stop

| Field | Type | Rule |
|---|---|---|
| `location` | location | |
| `minStartTime`, `maxEndTime` | date-time | the time window (`TimeWindowInverted`) |
| `serviceDuration` | duration | the time at the stop |
| `preferredTime` | date-time, optional | what deviation is measured from; expected inside the window |
| `arrivalTime` | date-time or null | output: when the vehicle reaches the stop |

## Travel times

A list of `{ from, to, duration }`. Sparse and directed. Lookup: the given duration for exactly
that ordered pair of coordinates, else the estimate; a location to itself is zero.

## The derived route

`Route.of(vehicle)` applies the five rules of research R1 to the vehicle's list and then walks the
result once from the depot at `shiftStart`:

- **arrival** at a stop = departure from the previous standstill + travel time;
- **start** = the later of arrival and `minStartTime` (the vehicle waits);
- **end** = start + `serviceDuration`; **late minutes** = minutes by which end passes `maxEndTime`, rounded up;
- **load** after a pickup rises by the ride's people, after a drop-off falls; **people over** = the sum, over legs, of load above seats;
- **ride time** = drop-off start − pickup end; **over limit minutes** against `rideLimit`; **excess** = ride time − direct travel time, never below zero, times people;
- **deviation** = for each stop with a `preferredTime`, the absolute difference from its start, times people;
- **driving seconds** = every leg including the return to the depot; **empty driving** = legs with load zero;
- **shift overrun minutes** = minutes by which the return passes `shiftEnd`;
- **used** = the route has at least one ride.

A vehicle with no ride has an empty route, drives nothing and is not used.

## Lifecycle

None of its own. A dataset's statuses are the service's; the model is a function from an input to
routes. Continuation: an output decoded as a solution remembers each ride's vehicle as its previous
vehicle (for disruption) and, for a pinned ride, as the vehicle it is pinned to.
