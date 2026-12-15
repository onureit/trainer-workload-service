@component @workload-api
Feature: Trainer workload is read over REST
  As a trainer or another Gym service
  I want to read the training minutes stored for a trainer
  So that the trainer's work can be shown and reported

  Background:
    Given no trainer workload is stored
    And trainer "Jane.Doe" named "Jane Doe" has these trainings:
      | date       | minutes |
      | 2026-12-20 | 60      |
      | 2026-12-28 | 45      |
      | 2027-01-05 | 30      |

  @get-workload @positive
  Scenario: A trainer reads their own summary
    When trainer "Jane.Doe" requests the workload of "Jane.Doe"
    Then the response status is 200
    And the workload of "Jane.Doe" named "Jane Doe" contains:
      | year | month | minutes |
      | 2026 | 12    | 105     |
      | 2027 | 1     | 30      |

  @get-workload @positive
  Scenario: Another Gym service reads a trainer's summary
    When a Gym service requests the workload of "Jane.Doe"
    Then the response status is 200
    And the workload of "Jane.Doe" named "Jane Doe" contains:
      | year | month | minutes |
      | 2026 | 12    | 105     |
      | 2027 | 1     | 30      |

  @get-workload @negative
  Scenario: The summary of a trainer without trainings is not found
    When a Gym service requests the workload of "Nobody.Here"
    Then the response status is 404
    And the error message contains "Nobody.Here"

  @get-monthly-workload @positive
  Scenario Outline: A trainer reads the minutes of one month
    When trainer "Jane.Doe" requests the workload of "Jane.Doe" for month <month> of <year>
    Then the response status is 200
    And the month summary of "Jane.Doe" for month <month> of <year> is <minutes> minutes

    Examples:
      | month | year | minutes |
      | 12    | 2026 | 105     |
      | 1     | 2027 | 30      |
      | 6     | 2026 | 0       |

  @get-monthly-workload @negative
  Scenario Outline: A month or year outside the allowed range is rejected
    When a Gym service requests the workload of "Jane.Doe" for month <month> of <year>
    Then the response status is 400

    Examples:
      | month | year |
      | 0     | 2026 |
      | 13    | 2026 |
      | 12    | 1999 |
      | 12    | 2101 |
      | dec   | 2026 |

  @search-by-name @positive
  Scenario: A Gym service finds every trainer with a first and last name
    Given trainer "Jane.Doe1" named "Jane Doe" has these trainings:
      | date       | minutes |
      | 2026-12-01 | 20      |
    And trainer "John.Doe" named "John Doe" has these trainings:
      | date       | minutes |
      | 2026-12-01 | 50      |
    When a Gym service searches for trainers named "Jane" "Doe"
    Then the response status is 200
    And the search returns the trainers "Jane.Doe, Jane.Doe1"

  @search-by-name @edge
  Scenario: Searching for a name nobody has returns an empty list
    When a Gym service searches for trainers named "Nobody" "Here"
    Then the response status is 200
    And the search returns no trainers

  @search-by-name @negative
  Scenario: Searching without a last name is rejected
    When a Gym service searches for trainers with only the first name "Jane"
    Then the response status is 400

  @security @negative @get-workload
  Scenario: A trainer cannot read another trainer's summary
    When trainer "John.Doe" requests the workload of "Jane.Doe"
    Then the response status is 403

  @security @negative @get-monthly-workload
  Scenario: A trainer cannot read another trainer's monthly minutes
    When trainer "John.Doe" requests the workload of "Jane.Doe" for month 12 of 2026
    Then the response status is 403

  @security @negative @search-by-name
  Scenario: Only Gym services may search trainers by name
    When trainer "Jane.Doe" searches for trainers named "Jane" "Doe"
    Then the response status is 403

  @security @negative @get-workload
  Scenario Outline: A request without a valid token is rejected
    When the workload of "Jane.Doe" is requested with <token>
    Then the response status is 401

    Examples:
      | token                          |
      | no token                       |
      | a malformed token              |
      | a token signed with another key |
      | an expired token               |
