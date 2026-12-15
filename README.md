# trainer-workload-service

Spring Boot microservice that keeps the monthly training minutes of every Gym CRM trainer.
Gym CRM publishes `ADD` / `DELETE` records (JSON) to the Kafka topic `trainer-workload` after a training is
created or removed; a `@KafkaListener` consumes them and the service keeps trainer → years → months → total minutes
in memory. It registers in Eureka as `trainer-workload-service`.

| Method | Path | Who |
|--------|------|-----|
| GET | `/api/v1/workloads/{username}` | the trainer or a service |
| GET | `/api/v1/workloads/{username}/years/{year}/months/{month}` | the trainer or a service |

Swagger UI: http://localhost:8081/swagger-ui/index.html, health: http://localhost:8081/actuator/health.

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

| Profile | Kafka | Consumer threads |
|---------|-------|------------------|
| `local` (default) | `localhost:9092` | 1 |
| `dev` | `KAFKA_BOOTSTRAP_SERVERS`, default `dev-kafka.gym.internal:9092` | 1 |
| `stg` | `KAFKA_BOOTSTRAP_SERVERS`, default `stg-kafka-1..3`, `SASL_SSL` | 2 |
| `prod` | `KAFKA_BOOTSTRAP_SERVERS` (required), `SASL_SSL` | 3 |
| `docker` | `kafka:9092` | 2 |

Tests use an embedded Kafka broker.

## Build and test

```
mvn verify
```
Runs the tests and checks JaCoCo line coverage (at least 80%).

## Run locally

Environment variables:

| Variable | Required | Default | Purpose |
|----------|----------|---------|---------|
| `JWT_SECRET` | yes | none | Shared with Gym CRM, at least 32 characters |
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
    -e KAFKA_BOOTSTRAP_SERVERS=kafka:9092 -e EUREKA_URL=http://eureka:8761/eureka/ gym-trainer-workload
```

## Full environment

The whole system (PostgreSQL, Kafka, Eureka, this service and Gym CRM) is started from
[gym-crm-system](https://github.com/onureit/gym-crm-system) with `docker compose up -d --build`.
Clone the three repositories side by side:

```
Epam_lab/
├── gym-crm-system/
├── trainer-workload-service/
└── eureka-server/
```
