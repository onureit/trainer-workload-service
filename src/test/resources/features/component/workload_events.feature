@component @workload-events
Feature: Trainer workload is updated from Gym CRM training events
  As the trainer workload service
  I want to apply every training event that Gym CRM publishes to Kafka
  So that each trainer's monthly summary of training minutes stays correct

  Background:
    Given no trainer workload is stored

  @positive
  Scenario: The first training of a trainer creates the trainer's summary
    When Gym CRM publishes an "ADD" event for trainer "Jane.Doe" with 60 minutes on 2026-12-20
    Then the summary of "Jane.Doe" is stored with name "Jane Doe" and status "active"
    And "Jane.Doe" has 60 minutes in month 12 of 2026

  @positive
  Scenario: Trainings of the same month are added up
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes an "ADD" event for trainer "Jane.Doe" with 45 minutes on 2026-12-28
    Then "Jane.Doe" has 105 minutes in month 12 of 2026

  @positive
  Scenario Outline: A training in another month or year gets its own entry
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes an "ADD" event for trainer "Jane.Doe" with <minutes> minutes on <date>
    Then "Jane.Doe" has <minutes> minutes in month <month> of <year>
    And "Jane.Doe" has 60 minutes in month 12 of 2026

    Examples:
      | date       | minutes | month | year |
      | 2026-11-30 | 30      | 11    | 2026 |
      | 2027-01-01 | 90      | 1     | 2027 |

  @positive
  Scenario: A removed training is subtracted from its month
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes a "DELETE" event for trainer "Jane.Doe" with 20 minutes on 2026-12-20
    Then "Jane.Doe" has 40 minutes in month 12 of 2026

  @positive
  Scenario: A new event also updates the trainer's profile
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes an event with:
      | trainerUsername  | Jane.Doe   |
      | trainerFirstName | Jane       |
      | trainerLastName  | Smith      |
      | isActive         | false      |
      | trainingDate     | 2026-12-21 |
      | trainingDuration | 15         |
      | actionType       | ADD        |
    Then the summary of "Jane.Doe" is stored with name "Jane Smith" and status "inactive"
    And "Jane.Doe" has 75 minutes in month 12 of 2026

  @edge
  Scenario: Removing every minute of a month removes the month and the year
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes a "DELETE" event for trainer "Jane.Doe" with 60 minutes on 2026-12-20
    Then the summary of "Jane.Doe" has no months

  @edge
  Scenario: Removing more minutes than recorded never makes a month negative
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes a "DELETE" event for trainer "Jane.Doe" with 90 minutes on 2026-12-20
    Then the summary of "Jane.Doe" has no months

  @edge
  Scenario: Removing a training from a month without trainings changes nothing
    Given "Jane.Doe" already has 60 minutes on 2026-12-20
    When Gym CRM publishes a "DELETE" event for trainer "Jane.Doe" with 30 minutes on 2026-11-10
    Then "Jane.Doe" has 60 minutes in month 12 of 2026
    And "Jane.Doe" has 0 minutes in month 11 of 2026

  @edge
  Scenario: A removed training of an unknown trainer is ignored
    When Gym CRM publishes a "DELETE" event for trainer "Ghost.Trainer" with 30 minutes on 2026-12-20
    Then the event is skipped and nothing is stored for "Ghost.Trainer"

  @negative
  Scenario Outline: An invalid event is rejected and does not block the events after it
    When Gym CRM publishes an event for trainer "Bad.Event" where "<field>" is "<value>"
    Then the event is skipped and nothing is stored for "Bad.Event"

    Examples:
      | field            | value      |
      | trainerUsername  |            |
      | trainerFirstName | (missing)  |
      | trainerLastName  |            |
      | isActive         | (missing)  |
      | trainingDate     | (missing)  |
      | trainingDate     | 20-12-2026 |
      | trainingDuration | 0          |
      | trainingDuration | -15        |
      | trainingDuration | (missing)  |
      | actionType       | MOVE       |
      | actionType       | (missing)  |

  @negative
  Scenario: A message that is not JSON is skipped and does not block the events after it
    When Gym CRM publishes the message "{not json" for trainer "Bad.Event"
    Then the event is skipped and nothing is stored for "Bad.Event"
