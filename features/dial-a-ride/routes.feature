Feature: Dial-a-ride routes
  The dial-a-ride model plans rides: each ride is a pickup and a drop-off made by one vehicle, pickup
  first, within each stop's time window and the vehicle's seats.

  Background:
    Given the dial-a-ride model

  Scenario: a solved dataset puts each ride's pickup and drop-off on one vehicle, pickup first
    Given a dataset with "3" vehicles and "20" rides that all fit
    When the dataset is solved
    Then the solution is feasible
    And every ride's pickup and drop-off are on the same vehicle's route, the pickup earlier

  Scenario: no vehicle carries more than its seats between any two stops
    Given a dataset whose rides together need more seats than one vehicle has
    When the dataset is solved
    Then the solution is feasible
    And the load of every vehicle after every stop is no more than its seats

  Scenario: a seat freed at a drop-off is used by a later pickup
    Given a dataset with one vehicle of "4" seats and "2" rides of "4" people whose time windows do not overlap
    When the dataset is solved
    Then both rides are assigned to that vehicle

  Scenario: every stop is made inside its time window
    Given a dataset in which every stop has a time window shorter than the day
    When the dataset is solved
    Then every pickup and every drop-off starts no earlier than its window opens and ends no later than it closes

  Scenario: a vehicle waits when it reaches a stop before its window opens
    Given a ride whose pickup window opens after the vehicle can reach it
    When the dataset is solved
    Then the pickup starts when its window opens

  Scenario: no ride lasts longer than its ride limit
    Given a dataset in which every ride has a ride limit
    When the dataset is solved
    Then the solution is feasible
    And every ride's time from pickup to drop-off is no more than its ride limit

  Scenario: every route starts and ends at its vehicle's depot inside its shift
    Given a dataset in which every vehicle has a shift shorter than the day
    When the dataset is solved
    Then every route leaves its depot no earlier than its shift starts and returns no later than it ends

  Scenario: a ride that fits no vehicle is left unassigned and the rest are planned
    Given a dataset with one ride no vehicle can make inside its time windows
    When the dataset is solved
    Then the solution is feasible
    And that ride is unassigned
    And every other ride is assigned

  Scenario: leaving a ride unassigned is worse than any amount of driving
    Given a dataset in which every ride fits only with a long detour
    When the dataset is solved
    Then every ride is assigned

  Scenario: the demo dataset solves feasibly in its recommended time
    Given the demo dataset "LANCHESTER"
    When the dataset is solved for its recommended time
    Then the solution is feasible
    And every ride is assigned
