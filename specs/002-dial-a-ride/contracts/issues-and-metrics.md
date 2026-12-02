# Contract: issues, KPIs and input metrics

## Issues

| Code | Severity | When |
|---|---|---|
| `EmptyPlan` | error | no rides and no vehicles, or no rides |
| `NoVehicles` | error | rides and no vehicles |
| `DuplicateVehicleId` | error | two vehicles share an id |
| `DuplicateRideId` | error | two rides share an id |
| `TimeWindowInverted` | error | a stop's window closes before it opens |
| `ShiftInverted` | error | a shift ends before it starts |
| `RideWithoutDemand` | error | a ride of no people |
| `RideUnknownInRoute` | error | a route names a ride the dataset does not have |
| `DropoffBeforePickup` | error | a route has a ride's drop-off before its pickup |
| `RideSplitAcrossRoutes` | error | a route has only one of a ride's two stops, or a stop twice |
| `PinnedRideWithoutVehicle` | error | a pinned ride names a vehicle the dataset does not have, or names none and is on no input route |
| `TravelTimeNegative` | error | a travel time below zero |
| `TravelTimeUnknownLocation` | error | a travel time names a location no depot or stop has |
| `TravelTimeDuplicate` | error | one ordered pair is given twice |
| `DemandOverAnyCapacity` | warning | a ride of more people than any vehicle has seats |
| `RideLimitUnderDirect` | warning | a ride limit shorter than the ride's direct travel time |

## KPIs

`assignedRides`, `unassignedRides`, `vehiclesUsed`, `totalDrivingTimeSeconds`,
`emptyDrivingTimeSeconds`, `totalExcessRideTimeSeconds`, `totalDeviationSeconds` (all integer) and
`disruptionPercentage` (number). No ride or route body.

`vehiclesUsed`, `totalDrivingTimeSeconds`, `totalExcessRideTimeSeconds` and `totalDeviationSeconds`
each equal the unweighted penalty of the soft constraint that penalises them, so the last two are
in person-seconds.

## Input metrics

`vehicles`, `rides`, `people`, `seats` (all integer).
