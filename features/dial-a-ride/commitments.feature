Feature: Dial-a-ride commitments
  A solved dataset is continued as rides arrive. A ride marked committed must stay served within the
  time windows it now carries, and a ride pinned to a vehicle stays on it.

  Background:
    Given the dial-a-ride model
    And a solved dataset

  Scenario: the output of a solve is accepted unchanged as an input
    When the solution is submitted as a new dataset
    Then the dataset is valid
    And every ride starts on the vehicle it was assigned to

  Scenario: rides added to a solved dataset are planned around the rides already there
    When "5" rides are added by patch and the dataset is solved
    Then the solution is feasible
    And the solution reports how many assignments changed

  Scenario: a committed ride is never left unassigned
    Given every ride of the solved dataset is committed
    And more rides are added than the vehicles can also carry
    When the dataset is solved
    Then every committed ride is assigned
    And only rides that are not committed are unassigned

  Scenario: a solution that leaves a committed ride unassigned is not feasible
    Given a committed ride no vehicle can make
    When the dataset is solved
    Then the solution is not feasible
    And the committed-ride constraint is the one violated

  Scenario: a committed ride may move to another vehicle
    Given a committed ride that is not pinned
    And an added ride that fits only if the committed ride moves
    When the dataset is solved
    Then both rides are assigned
    And the committed ride is inside its time windows

  Scenario: a pinned ride stays on its vehicle
    Given a ride pinned to its vehicle
    And an added ride that would fit better if the pinned ride moved
    When the dataset is solved
    Then the pinned ride is on the same vehicle

  Scenario: a ride pinned to no vehicle is a validation error
    When a dataset with a pinned ride that names no vehicle is submitted
    Then the dataset is invalid with the issue "PinnedRideWithoutVehicle"
