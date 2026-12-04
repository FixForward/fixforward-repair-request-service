# FixForward Repair Request Service

Repair request management microservice for FixForward. It will own repair request creation, fault details, customer request history, request status, and the mandatory AI assessment workflow.

## Current scaffold

K4.1 establishes the Spring Boot application baseline:

- Java 21
- Spring Boot 4.2.0
- Maven Wrapper 3.3.4 using Maven 3.10.1
- Spring MVC web application
- Spring Boot Actuator health and info endpoints
- Application context-load test

Database persistence, Flyway migrations, repair request entities, authentication, external service integrations, and RabbitMQ event processing are intentionally introduced in their assigned K4 tasks rather than in this initial scaffold.

## Prerequisites

- Java Development Kit 21
- Network access for the first Maven Wrapper run, so it can download the configured Maven distribution

## Build and verify

Windows PowerShell:

```powershell
.\mvnw.cmd clean verify
```

macOS / Linux:

```bash
./mvnw clean verify
```

## Run locally

Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

macOS / Linux:

```bash
./mvnw spring-boot:run
```

The default application port is `8080`. Override it by setting `SERVER_PORT`.

## Health endpoint

Once the application is running:

```text
GET http://localhost:8080/actuator/health
```

The endpoint returns the standard Spring Boot Actuator health response.

## Contribution workflow

See [CONTRIBUTING.md](CONTRIBUTING.md) for the repository branch, commit, and pull-request rules.
