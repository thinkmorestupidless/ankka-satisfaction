Feature: Dial-a-ride weights
  The soft constraints trade the time of the people carried against the cost of carrying them. Each
  has a weight a request may override; zero disables it.

  Background:
    Given the dial-a-ride model
    And a dataset with "4" vehicles and "30" rides that all fit

  Scenario Outline: raising a soft constraint's weight does not make what it penalises worse
    Given a solution with every weight at its default
    When the dataset is solved with the weight of "<constraint>" raised
    Then "<KPI>" is no greater than in the default solution

    Examples:
      | constraint                  | KPI                         |
      | minimizeVehiclesUsed        | vehiclesUsed                |
      | minimizeTravelTime          | totalDrivingTimeSeconds     |
      | minimizeRideTimeOverDirect  | totalExcessRideTimeSeconds  |
      | minimizeDeviationFromPreferredTime | totalDeviationSeconds |

  Scenario: a weight of zero disables its constraint
    When the dataset is solved with the weight of "minimizeVehiclesUsed" at zero
    Then the score analysis gives that constraint no part of the score

  Scenario: the parts of a score analysis add up to the score
    When the dataset is solved
    Then the constraints' parts in the score analysis add up to the solution's score

  Scenario: no weight makes a hard constraint worth breaking
    When the dataset is solved with every soft weight raised
    Then the solution is feasible

  Scenario: a ride with no preferred time is not penalised for when it is made
    Given a ride with no preferred time
    When the dataset is solved
    Then that ride adds nothing to "totalDeviationSeconds"
