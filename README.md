# trainer-workload-service

Spring Boot microservice that keeps the monthly training minutes of every Gym CRM trainer.
Gym CRM sends `ADD` / `DELETE` events after a training is created or removed; the service keeps
trainer → years → months → total minutes in memory. It registers in Eureka as `trainer-workload-service`.

| Method | Path | Who |
|--------|------|-----|
| POST | `/api/v1/workloads` | Gym CRM (JWT with role `SERVICE`) |
| GET | `/api/v1/workloads/{username}` | the trainer or a service |
| GET | `/api/v1/workloads/{username}/years/{year}/months/{month}` | the trainer or a service |

Swagger UI: http://localhost:8081/swagger-ui/index.html, health: http://localhost:8081/actuator/health.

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
| `EUREKA_URL` | no | `http://localhost:8761/eureka/` | Eureka server |
| `SERVER_PORT` | no | `8081` | HTTP port |

They can also be put in `.env` in this folder or in `../gym-crm-system/.env`.

```
mvn spring-boot:run
```

## Docker

```
docker build -t gym-trainer-workload .
docker run -p 8081:8081 -e JWT_SECRET=... -e EUREKA_URL=http://host.docker.internal:8761/eureka/ gym-trainer-workload
```

## Full environment

The whole system (PostgreSQL, Eureka, this service and Gym CRM) is started from
[gym-crm-system](https://github.com/onureit/gym-crm-system) with `docker compose up -d --build`.
Clone the three repositories side by side:

```
Epam_lab/
├── gym-crm-system/
├── trainer-workload-service/
└── eureka-server/
```
