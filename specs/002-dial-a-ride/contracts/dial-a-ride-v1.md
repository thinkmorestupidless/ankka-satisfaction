# Contract: dial-a-ride v1

Catalog entry: key `dial-a-ride`, version `v1`, entity `ride-plans`
(`/api/models/dial-a-ride/v1/ride-plans`), maturity `PREVIEW`, features `time windows`,
`capacities`, `pinning`, `real-time planning`, `weights`.

## Input

```json
{
  "vehicles": [
    { "id": "bus-1", "seats": 8, "depot": [54.82, -1.74],
      "shiftStart": "2026-12-07T06:00", "shiftEnd": "2026-12-07T14:00",
      "route": [ { "ride": "r1", "stop": "PICKUP" }, { "ride": "r1", "stop": "DROP_OFF" } ] }
  ],
  "rides": [
    { "id": "r1", "people": 2, "rideLimit": "PT40M", "committed": false, "pinned": false, "pinnedVehicle": null,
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

Required: `vehicles`, `rides`; on a vehicle `id`, `seats`, `depot`, `shiftStart`, `shiftEnd`; on a
ride `id`, `people`, `pickup`, `dropOff`; on a stop `location`, `minStartTime`, `maxEndTime`,
`serviceDuration`. Everything else is optional. Locations, date-times and durations are written as
vehicle routing writes them. `additionalProperties` is not refused, as in the other models.

## Output

The input, with every vehicle's `route` as planned, every ride's `vehicle` (an id or `null`) an
`arrivalTime` on both stops of an assigned ride (absent on an unassigned one), and `pinnedVehicle`
on every pinned ride. The output schema is
the input schema with those members allowed. The output is accepted unchanged as an input.

## Patch paths

`/vehicles` by `id`, `/rides` by `id`.

## Weight overrides

One field per constraint, `<key>Weight`, derived from the constraint list
(`contracts/constraints.md`).
