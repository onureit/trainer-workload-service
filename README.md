# trainer-workload-service

Spring Boot microservice that keeps the monthly training minutes of every Gym CRM trainer.
Gym CRM publishes `ADD` / `DELETE` records (JSON) to the Kafka topic `trainer-workload` after a training is
created or removed; a `@KafkaListener` consumes them and the service keeps trainer → years → months → total minutes
in MongoDB. It registers in Eureka as `trainer-workload-service`.

| Method | Path | Who |
|--------|------|-----|
| GET | `/api/v1/workloads/{username}` | the trainer or a service |
| GET | `/api/v1/workloads/{username}/years/{year}/months/{month}` | the trainer or a service |
| GET | `/api/v1/workloads?firstName=&lastName=` | a service |

Swagger UI: http://localhost:8081/swagger-ui/index.html, health: http://localhost:8081/actuator/health.

## Storage (MongoDB)

One document per trainer in the collection `trainer_workloads` of the database `trainer_workload`:

```
{
  "trainerUsername": "Jane.Doe",          // unique index trainer_username_unique
  "trainerFirstName": "Jane",             // compound index trainer_first_name_last_name
  "trainerLastName": "Doe",               //   (trainerFirstName, trainerLastName)
  "trainerStatus": true,                  // Boolean
  "years": [
    { "year": 2026,
      "months": [ { "month": 12, "trainingsSummaryDuration": 90 } ] }   // number (minutes)
  ],
  "version": 3                            // optimistic locking
}
```

- **Repository:** `TrainerWorkloadRepository.findByUsername` (search, then `save` to update) and
  `findByFirstNameAndLastName` (served by the compound index).
- **Processing an event** (`TrainerWorkloadService.process`): find the trainer by username; if there is none,
  create a document with the year and month of the training date and the training duration; otherwise find (or add)
  that year and month and add the duration (`DELETE` subtracts it, empty months and years are removed); save.
- **Validation, three layers:** the Kafka message (`@NotBlank`, `@NotNull`, `@Positive`), the document before every
  save (Bean Validation through `ValidatingMongoEventListener`: required names, `month` 1-12, duration ≥ 0), and a
  `$jsonSchema` validator on the collection itself (`MongoSchemaInitializer`, strict, rejects writes that bypass the
  application).
- **Indexes** are created at startup by `MongoSchemaInitializer` from the `@Indexed` / `@CompoundIndex` annotations,
  before the Kafka listener starts.
- **Concurrency:** records are keyed by trainer username, so one trainer is updated by one consumer at a time;
  `@Version` additionally rejects a lost update, and the record is then retried.

## Logging

Every line carries `[txId=...] [op=...]`.

- **Transaction level** (`WorkloadMessageListener`): one Kafka record is one transaction. Its `transactionId`
  header (set by Gym CRM) goes into the MDC; the listener logs `Transaction started`, `Transaction completed in N ms`,
  `Transaction rejected` (invalid message) or `Transaction failed`.
- **Operation level** (`OperationLoggingAspect`): every service and repository call inside the transaction is logged
  with its name and duration (`Operation TrainerWorkloadRepository.save completed in 4 ms`, WARN on failure).

```
[txId=749101f9-...] [op=none] Transaction started: ADD workload event of trainer Nora.Mongo
[txId=749101f9-...] [op=TrainerWorkloadRepository.findByUsername] Operation ... completed in 6 ms
[txId=749101f9-...] [op=TrainerWorkloadService.process] Added 50 minutes on 2026-12-28 to trainer Nora.Mongo; month total is 50
[txId=749101f9-...] [op=TrainerWorkloadRepository.save] Operation ... completed in 7 ms
[txId=749101f9-...] [op=none] Transaction completed in 18 ms
```

## Messaging

- Consumer group `trainer-workload-service`; records are keyed by trainer username, so one trainer's changes are
  processed in order by one consumer.
- Consumer threads per instance: `spring.kafka.listener.concurrency`. More instances join the same group and Kafka
  spreads the partitions (3 by default, 6 in `prod`) over all of them.
- A failed record is retried with exponential back-off (`workload.messaging.retry.*`: 3 retries from 1 s, 5 from 2 s
  in `prod`), then logged at ERROR and skipped so the partition keeps moving.
- Values are read by `ErrorHandlingDeserializer` + `JsonDeserializer`: unreadable JSON is logged and skipped without
  retries. Messages with a required field missing fail bean validation and are logged at WARN and discarded.
- The `transactionId` header is put in the logging MDC, so one id appears in the logs of both services.

| Profile | MongoDB | Kafka | Consumer threads |
|---------|---------|-------|------------------|
| `local` (default) | `localhost:27017/trainer_workload` | `localhost:9092` | 1 |
| `dev` | `MONGO_URI`, default `dev-mongo.gym.internal:27017/trainer_workload_dev` | `KAFKA_BOOTSTRAP_SERVERS`, default `dev-kafka.gym.internal:9092` | 1 |
| `stg` | `MONGO_URI`, default replica set `stg-mongo-1..3`, TLS | `KAFKA_BOOTSTRAP_SERVERS`, default `stg-kafka-1..3`, `SASL_SSL` | 2 |
| `prod` | `MONGO_URI` (required) | `KAFKA_BOOTSTRAP_SERVERS` (required), `SASL_SSL` | 3 |
| `docker` | `mongo:27017/trainer_workload` (Compose service) | `kafka:9092` | 2 |

Tests use an embedded Kafka broker and MongoDB 7 in Testcontainers.

## Build and test

```
mvn verify
```
Runs the tests and checks JaCoCo line coverage (at least 80%). Docker must be running (Testcontainers starts
`mongo:7.0`).

| Layer | What runs | Where |
|-------|-----------|-------|
| Unit | Model, service, listener, aspect, security (JUnit 5, Mockito, AssertJ); repository against MongoDB in Testcontainers | `src/test/java/kz/olzhas/workload/**` |
| Component (Cucumber) | The whole service over real HTTP and Kafka: embedded Kafka broker in place of Gym CRM, MongoDB in Testcontainers | [features/component](src/test/resources/features/component), glue in `kz.olzhas.workload.component` |

The cross-service integration scenarios (Gym CRM → Kafka → this service → MongoDB) are in
[gym-crm-system](https://github.com/onureit/gym-crm-system) (`mvn verify -Pintegration`), next to the Docker
environment they run against.

Selecting component scenarios by tag (report: `target/cucumber/component.html`):

```
mvn test -Dtest=ComponentTest                                                  # all component scenarios
mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@workload-events"        # Kafka events
mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@get-monthly-workload"   # one endpoint
mvn test -Dtest=ComponentTest -Dcucumber.filter.tags="@security or @negative"  # security and negative scenarios
```

| Tag | Scenarios |
|-----|-----------|
| `@workload-events` | `ADD` / `DELETE` events from Kafka, invalid and unreadable messages |
| `@workload-api`: `@get-workload`, `@get-monthly-workload`, `@search-by-name` | `GET /api/v1/workloads/{username}`, `.../years/{year}/months/{month}`, `GET /api/v1/workloads?firstName&lastName` |
| `@positive`, `@negative`, `@edge`, `@security` | kind of scenario |

## Run locally

Environment variables:

| Variable | Required | Default | Purpose |
|----------|----------|---------|---------|
| `JWT_SECRET` | yes | none | Shared with Gym CRM, at least 32 characters |
| `MONGO_USER`, `MONGO_PASSWORD` | yes (or `MONGO_URI`) | none | MongoDB credentials |
| `MONGO_URI` | `prod` only | per profile | Full MongoDB connection string |
| `KAFKA_BOOTSTRAP_SERVERS` | `prod` only | per profile | Kafka brokers |
| `KAFKA_USERNAME`, `KAFKA_PASSWORD` | `stg`, `prod` | none | Kafka SASL credentials |
| `WORKLOAD_TOPIC` | no | `trainer-workload` | Topic to consume |
| `SPRING_PROFILES_ACTIVE` | no | `local` | Environment |
| `EUREKA_URL` | no | `http://localhost:8761/eureka/` | Eureka server |
| `SERVER_PORT` | no | `8081` | HTTP port |

With the `local` profile they can also be put in `.env` in this folder or in `../gym-crm-system/.env`.

```
mvn spring-boot:run
```

## Docker

```
docker build -t gym-trainer-workload .
docker run -p 8081:8081 --network gym-crm_gym-net -e SPRING_PROFILES_ACTIVE=docker -e JWT_SECRET=... \
    -e MONGO_USER=... -e MONGO_PASSWORD=... -e EUREKA_URL=http://eureka:8761/eureka/ gym-trainer-workload
```

## Full environment

The whole system (PostgreSQL, MongoDB, Kafka, Eureka, this service and Gym CRM) is started from
[gym-crm-system](https://github.com/onureit/gym-crm-system) with `docker compose up -d --build`.
Clone the three repositories side by side:

```
Epam_lab/
├── gym-crm-system/
├── trainer-workload-service/
└── eureka-server/
```
