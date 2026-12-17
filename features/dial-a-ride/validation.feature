Feature: Dial-a-ride validation and measures
  The model reports what its schema cannot catch as typed issues, and describes every solution with
  KPIs that do not grow with the dataset.

  Background:
    Given the dial-a-ride model

  Scenario Outline: a dataset that cannot be planned is invalid
    When a dataset <that has> is submitted
    Then the dataset is invalid with the issue "<issue>"

    Examples:
      | that has                                          | issue                 |
      | no vehicles                                       | NoVehicles            |
      | no rides and no vehicles                          | EmptyPlan             |
      | two vehicles with one id                          | DuplicateVehicleId    |
      | two rides with one id                             | DuplicateRideId       |
      | a time window that closes before it opens         | TimeWindowInverted    |
      | a shift that ends before it starts                | ShiftInverted         |
      | a ride with no people                             | RideWithoutDemand     |
      | a route naming a ride the dataset does not have   | RideUnknownInRoute    |
      | a route with a ride's drop-off before its pickup  | DropoffBeforePickup   |
      | a route with only one of a ride's two stops       | RideSplitAcrossRoutes |

  Scenario Outline: a dataset that can be planned only in part is valid with a warning
    When a dataset <that has> is submitted
    Then the dataset is valid with the warning "<issue>"

    Examples:
      | that has                                               | issue                  |
      | a ride of more people than any vehicle has seats       | DemandOverAnyCapacity  |
      | a ride whose direct travel time is over its ride limit | RideLimitUnderDirect   |

  Scenario: a solution reports its KPIs
    Given a solved dataset
    When the solution's KPIs are read
    Then they give the rides assigned and unassigned, the vehicles used, the driving time, the driving time with nobody aboard, the ride time over direct, the deviation from preferred times and the share of assignments changed

  Scenario: a dataset reports its input metrics
    When a dataset with "3" vehicles and "20" rides is submitted
    Then its input metrics give the vehicles, the rides, the people and the seats
