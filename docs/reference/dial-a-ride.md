---
title: Dial-a-ride
description: The dial-a-ride model, version v1 — rides that are each a pickup and a drop-off on one vehicle; its input and output, constraints and weight fields, KPIs, validation issues, patch paths and demo dataset.
kind: reference
models: [dial-a-ride]
languages: [scala, java]
related: [build/submit-and-poll.md, build/models.md, reference/model-api.md, reference/vehicle-routing.md]
---

# Dial-a-ride

Dial-a-ride plans vehicles' routes from the rides people ask for. A ride is a number of people carried
from a pickup to a drop-off, and both stops are made by one vehicle, pickup first. Every route stays
within the vehicle's seats between any two stops, every stop within its time window, every ride within
its ride limit and every route within its vehicle's shift; then the soft constraints trade the
passengers' time against the vehicles and the driving it takes. It is a `PREVIEW` model: it works as
documented, and its API may still change within `v1`.

| | |
|---|---|
| Registration key | `dial-a-ride` |
| Version | `v1` |
| Base path | `/api/models/dial-a-ride/v1` |
| Entity | `ride-plans`, so a dataset is `/v1/ride-plans/{id}` |
| Score | `HardMediumSoftScore`, written `0hard/0medium/-25066soft` |
| Features | time windows, capacities, pinning, real-time planning, weights |

## Input

The input is a `RidePlanInput`: vehicles, rides and, optionally, travel times. A location is a latitude
and longitude pair, times are ISO-8601 local date-times and durations ISO-8601 durations.

```json
{
  "vehicles": [
    { "id": "bus-1", "seats": 8, "depot": [54.82, -1.74],
      "shiftStart": "2026-12-07T06:00", "shiftEnd": "2026-12-07T14:00" }
  ],
  "rides": [
    { "id": "r1", "people": 2, "rideLimit": "PT40M",
      "pickup":  { "location": [54.83, -1.75], "minStartTime": "2026-12-07T08:00",
                   "maxEndTime": "2026-12-07T08:30", "serviceDuration": "PT1M",
                   "preferredTime": "2026-12-07T08:10" },
      "dropOff": { "location": [54.87, -1.70], "minStartTime": "2026-12-07T08:10",
                   "maxEndTime": "2026-12-07T09:10", "serviceDuration": "PT1M" } }
  ],
  "travelTimes": [
    { "from": [54.83, -1.75], "to": [54.87, -1.70], "duration": "PT14M" }
  ]
}
```

| Field | Required | Meaning |
|---|---|---|
| `vehicles[].id` | yes | Unique |
| `vehicles[].seats` | yes | The most people aboard between any two stops |
| `vehicles[].depot` | yes | Where the route starts and ends |
| `vehicles[].shiftStart`, `shiftEnd` | yes | The route leaves its depot no earlier and returns no later |
| `vehicles[].route` | no | `{ "ride": "r1", "stop": "PICKUP" }` entries in order (`PICKUP` or `DROP_OFF`); kept as the starting point |
| `rides[].id` | yes | Unique |
| `rides[].people` | yes | People carried; zero is the issue `RideWithoutDemand` |
| `rides[].pickup`, `dropOff` | yes | The two stops |
| `rides[].rideLimit` | no | The longest time from the end of the pickup to the start of the drop-off; absent, no limit |
| `rides[].committed` | no | `true`: the ride must be assigned in a feasible solution; it may still move between vehicles and within its windows |
| `rides[].pinned` | no | `true`: the ride may be assigned only to the vehicle it is pinned to; its place in that route may change |
| `rides[].pinnedVehicle` | no | The vehicle a pinned ride is pinned to; absent or `null`, the vehicle whose `route` holds it; ignored when the ride is not pinned |
| stop `location` | yes | Where the stop is |
| stop `minStartTime`, `maxEndTime` | yes | The time window: the stop starts no earlier and ends no later. A vehicle that arrives early waits |
| stop `serviceDuration` | yes | The time the vehicle stays at the stop |
| stop `preferredTime` | no | The time the passenger would like the stop to start; it may lie outside the window, and then can never be met exactly |
| `travelTimes[]` | no | `{ from, to, duration }` for any ordered pairs of the dataset's locations |

**Travel times.** For a pair of locations the dataset gives, in that direction, the model plans by the
given duration; a time given one way says nothing about the way back. For every other pair it estimates
from coordinates at 50 km/h along the great circle, as vehicle routing does, and a location to itself is
zero; a time given from a location to itself is ignored. `from` and `to` must each be exactly the location of a depot, a pickup or a drop-off. A ride's direct
travel time, which ride time over direct is measured against, follows the same rule.

**Promises.** A consumer that has told a passenger when they will be collected marks the ride
`committed` and narrows its windows to what it promised; the windows are the only windows. A committed
ride left on no route makes the solution infeasible, and the score analysis names
`committedRideUnassigned`. A ride that is pinned but not committed may be left unassigned; when it is
assigned, it is on its vehicle.

## Output

The output is a `RidePlan`: the input, with each vehicle's `route` as planned, each ride's `vehicle` (an
id, or `null` when the ride is unassigned), an `arrivalTime` on both stops of each assigned ride, and
`pinnedVehicle` on every pinned ride. A stop starts at the later of its arrival and its window's
opening. The output is accepted unchanged as an input, every ride starting on the vehicle it was
assigned to, so a consumer continues a plan by adding rides to it.

The model also runs in memory, without the service or a database: check the input against the schema
and the model's validation, as the service does before it accepts a dataset, decode it with the
model's runtime, solve it with the model's own solver configuration and a time limit, and encode the result
as the output above. The whole of it, from a test that runs it:

/// tab | Scala

<!-- include: modules/models/dial-a-ride/src/test/scala/satisfactory/models/dialaride/sample/scaladsl/SolveInMemory.scala#solve -->
```scala
import ai.timefold.solver.core.api.solver.SolverFactory
import ai.timefold.solver.core.config.solver.termination.TerminationConfig
import com.fasterxml.jackson.databind.JsonNode
import satisfactory.models.dialaride.DialARide
import satisfactory.models.dialaride.domain.RidePlan
import satisfactory.spi.{Json, ModelRuntime}

import java.time.Duration
import scala.jdk.CollectionConverters.*

/** Validates and plans a dial-a-ride dataset in memory, with no service and no database. */
object SolveInMemory:

  def plan(input: String, limit: Duration): JsonNode =
    val runtime      = ModelRuntime.of(DialARide.V1)
    val json         = Json.parse(input)
    val schemaErrors = runtime.validateInput(json).asScala // what the service answers 400 to
    require(schemaErrors.isEmpty, schemaErrors.mkString("; "))
    val problem    = runtime.problem(json, java.util.Map.of()).asInstanceOf[RidePlan]
    val validation = runtime.validate(problem) // the model's own issues, by code
    require(!validation.hasErrors, validation.issues().asScala.mkString("; "))
    val config =
      DialARide.V1.baseConfig().withTerminationConfig(TerminationConfig().withSpentLimit(limit))
    val solved = SolverFactory.create[RidePlan](config).buildSolver().solve(problem)
    runtime.encode(solved) // the output: routes, each ride's vehicle, arrival times
```

///

/// tab | Java

<!-- include: modules/models/dial-a-ride/src/test/java/satisfactory/models/dialaride/sample/javadsl/SolveInMemory.java#solve -->
```java
import ai.timefold.solver.core.api.solver.SolverFactory;
import ai.timefold.solver.core.config.solver.termination.TerminationConfig;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import satisfactory.models.dialaride.DialARide;
import satisfactory.models.dialaride.domain.RidePlan;
import satisfactory.spi.InvalidDataset;
import satisfactory.spi.Json;
import satisfactory.spi.ModelRuntime;

/** Validates and plans a dial-a-ride dataset in memory, with no service and no database. */
public final class SolveInMemory {

    public static JsonNode plan(String input, Duration limit) throws InvalidDataset {
        var runtime = ModelRuntime.of(DialARide.V1);
        JsonNode json = Json.parse(input);
        List<String> schemaErrors = runtime.validateInput(json); // what the service answers 400 to
        if (!schemaErrors.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", schemaErrors));
        }
        var problem = (RidePlan) runtime.problem(json, Map.of());
        var validation = runtime.validate(problem); // the model's own issues, by code
        if (validation.hasErrors()) {
            throw new IllegalArgumentException(validation.issues().toString());
        }
        var config = DialARide.V1.baseConfig()
                .withTerminationConfig(new TerminationConfig().withSpentLimit(limit));
        RidePlan solved = SolverFactory.<RidePlan>create(config).buildSolver().solve(problem);
        return runtime.encode(solved); // the output: routes, each ride's vehicle, arrival times
    }
}
```

///

## Constraints

| Constraint | Weight field | Level | Penalised per | Default weight |
|---|---|---|---|---|
| `vehicleSeats` | `vehicleSeatsWeight` | hard | person over the seats, on each leg | 1 |
| `stopEndsAfterTimeWindow` | `stopEndsAfterTimeWindowWeight` | hard | minute a stop ends after its window closes | 1 |
| `rideLongerThanLimit` | `rideLongerThanLimitWeight` | hard | minute a ride lasts over its ride limit | 1 |
| `routeEndsAfterShift` | `routeEndsAfterShiftWeight` | hard | minute a route returns after its shift ends | 1 |
| `committedRideUnassigned` | `committedRideUnassignedWeight` | hard | committed ride on no route | 1 |
| `pinnedRideMoved` | `pinnedRideMovedWeight` | hard | pinned ride on another vehicle | 1 |
| `unassignedRide` | `unassignedRideWeight` | medium | person of a ride on no route that is not committed | 1 |
| `minimizeVehiclesUsed` | `minimizeVehiclesUsedWeight` | soft | vehicle with at least one ride | 3600 |
| `minimizeTravelTime` | `minimizeTravelTimeWeight` | soft | second driven, every route, each return included | 1 |
| `minimizeRideTimeOverDirect` | `minimizeRideTimeOverDirectWeight` | soft | person-second a ride lasts over its direct travel time | 1 |
| `minimizeDeviationFromPreferredTime` | `minimizeDeviationFromPreferredTimeWeight` | soft | person-second a stop starts away from its preferred time | 1 |

Minutes are rounded up, per stop, per ride or per route. A weight of 0 disables its constraint. The
medium level makes an unassigned ride worse than any amount of driving and better than any hard
violation. Every soft constraint counts seconds, so its weight is an exchange rate: by default a vehicle
used costs as much as an hour of driving, and a minute of a passenger's detour or of their wait away from
the time they preferred costs as much as a minute of driving. Raise `minimizeRideTimeOverDirectWeight`
to carry people more directly at the price of more driving.

Pickup before drop-off on one vehicle is not a constraint and has no weight: no solution the model
returns places a ride's two stops otherwise. A stop starting before its window opens and a route leaving
before its shift starts are not constraints either: the vehicle waits.

## KPIs and input metrics

| KPI | Type | Meaning |
|---|---|---|
| `assignedRides`, `unassignedRides` | integer | Rides on a route, and rides on none |
| `vehiclesUsed` | integer | Vehicles with at least one ride |
| `totalDrivingTimeSeconds` | integer | Driving time over every route, each return included |
| `emptyDrivingTimeSeconds` | integer | The part of it with nobody aboard |
| `totalExcessRideTimeSeconds` | integer | Ride time over the direct travel time, in person-seconds |
| `totalDeviationSeconds` | integer | Distance of stops from their preferred times, in person-seconds |
| `disruptionPercentage` | number | Of the rides that had a vehicle in the plan this one continues, the percentage on another or on none |

`vehiclesUsed`, `totalDrivingTimeSeconds`, `totalExcessRideTimeSeconds` and `totalDeviationSeconds` each
equal the unweighted penalty of the soft constraint that penalises them.

| Input metric | Meaning |
|---|---|
| `vehicles`, `rides`, `people`, `seats` | Counts and sums from the input |

## Validation issues

| Code | Severity | When |
|---|---|---|
| `EmptyPlan` | error | No rides |
| `NoVehicles` | error | Rides and no vehicles |
| `DuplicateVehicleId` | error | Two vehicles share an id |
| `DuplicateRideId` | error | Two rides share an id |
| `TimeWindowInverted` | error | A stop's window closes before it opens |
| `ShiftInverted` | error | A shift ends before it starts |
| `RideWithoutDemand` | error | A ride of no people |
| `RideUnknownInRoute` | error | A route names a ride the dataset does not have |
| `DropoffBeforePickup` | error | A route has a ride's drop-off before its pickup |
| `RideSplitAcrossRoutes` | error | A route has only one of a ride's two stops, or a stop twice |
| `PinnedRideWithoutVehicle` | error | A pinned ride names a vehicle the dataset does not have, or names none and is on no route |
| `TravelTimeNegative` | error | A travel time below zero |
| `TravelTimeUnknownLocation` | error | A travel time names a location no depot or stop has |
| `TravelTimeDuplicate` | error | One ordered pair is given twice |
| `DemandOverAnyCapacity` | warning | A ride of more people than any vehicle has seats; it is left unassigned |
| `RideLimitUnderDirect` | warning | A ride limit shorter than the ride's direct travel time; it is left unassigned |

A ride whose drop-off window closes before it can be reached from its pickup is left unassigned with no
issue of its own.

## Patch paths

A `from-patch` request may address `/vehicles` by `id` and `/rides` by `id`: adding rides to a solved
plan is a patch that appends to `/rides`.

## Demo datasets

| Id | Description | Recommended `spentLimit` | Tags |
|---|---|---|---|
| `LANCHESTER` | 30 rides, 4 vehicles | `PT5S` | `small`, `rural` |

Rides on request among Lanchester and the villages around it in County Durham on 2026-12-07: windows of
30 minutes, ride limits of twice the direct time, half the rides with a preferred pickup time, road times
for some pairs of places, and minibuses of 8 seats. It is generated deterministically, and every ride can
be assigned with a vehicle to spare.
