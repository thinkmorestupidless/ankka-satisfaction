Feature: Dial-a-ride travel times
  A dataset may carry the travel time between some or all of its locations. For a pair it gives,
  the model uses that time; for a pair it does not, it estimates from coordinates.

  Background:
    Given the dial-a-ride model

  Scenario: a dataset with travel times is planned by them
    Given a dataset whose travel times make two near locations far apart
    When the dataset is solved
    Then the arrival times on every route follow the dataset's travel times

  Scenario: a dataset without travel times is planned by estimate
    Given a dataset with no travel times
    When the dataset is solved
    Then the arrival times on every route follow the estimate from coordinates

  Scenario: travel times may differ by direction
    Given a dataset whose travel time from one location to another is longer than the way back
    When the dataset is solved
    Then each leg uses the travel time of its own direction

  Scenario: a pair of locations with no travel time is planned by estimate
    Given a dataset with travel times for some pairs of locations and not others
    When the dataset is solved
    Then each leg of a pair with a travel time uses it
    And each leg of a pair with no travel time uses the estimate from coordinates

  Scenario Outline: travel times that cannot be used are a validation error
    When a dataset with travel times <that are> is submitted
    Then the dataset is invalid with the issue "<issue>"

    Examples:
      | that are                                        | issue                    |
      | negative                                        | TravelTimeNegative       |
      | naming a location the dataset does not have     | TravelTimeUnknownLocation |
      | given twice for one pair and direction          | TravelTimeDuplicate       |
