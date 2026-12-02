# Contract: constraints

In the provider's order. `name` is both the constraint's name and its key; the request's field is
`<name>Weight`.

| Name | Level | Penalised per | Default weight |
|---|---|---|---|
| `vehicleSeats` | hard | person over the seats, on each leg | 1 |
| `stopEndsAfterTimeWindow` | hard | minute a stop ends after its window closes | 1 |
| `rideLongerThanLimit` | hard | minute a ride lasts over its ride limit | 1 |
| `routeEndsAfterShift` | hard | minute a route returns after its shift ends | 1 |
| `committedRideUnassigned` | hard | committed ride on no route | 1 |
| `pinnedRideMoved` | hard | pinned ride assigned to another vehicle | 1 |
| `unassignedRide` | medium | person of a ride on no route that is not committed | 1 |
| `minimizeVehiclesUsed` | soft | vehicle with at least one ride | 3600 |
| `minimizeTravelTime` | soft | second driven, every route, return included | 1 |
| `minimizeRideTimeOverDirect` | soft | person-second a ride lasts over its direct travel time | 1 |
| `minimizeDeviationFromPreferredTime` | soft | person-second a stop starts away from its preferred time | 1 |

Not constraints: pickup and drop-off on one vehicle with the pickup first (the derived route); a
stop starting before its window opens and a route leaving before its shift starts (the vehicle
waits).
