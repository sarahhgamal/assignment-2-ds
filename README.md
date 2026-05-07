# On-Demand Home Services Marketplace
**DS Assignment 2 | Group S4 (G4) | ID: 20226045**

---

## System Overview

A distributed microservices platform where customers can book skilled professionals (plumbers, carpenters, electricians, etc.). Each service is completely independent with its own codebase and database. Services communicate exclusively through REST API calls.

```
user-service         →  user_db         (port 8080/user-service)
offer-service        →  offer_db        (port 8080/offer-service)
notification-service →  notification_db (port 8080/notification-service)
booking-service      →  booking_db      (port 8082)
rabbitMQ             ->                 http://localhost:15672
```

---

## Tech Stack Per Service

### user-service — Jakarta EE + EJBs + JPA
The most critical service — handles authentication and wallet transactions. Uses two EJB types as required by the assignment:
- `@Stateless` (UserStatelessBean) — handles all user operations: register, login, wallet deduction, refund, balance queries. Stateless is the right fit because each operation is completely independent — no memory needed between calls. WildFly automatically manages transactions and thread safety.
- `@Singleton` (CategorySingletonBean) — stores service categories in memory. Created once on WildFly startup (`@Startup`), shared across all requests. Avoids repeated database queries for data that rarely changes.

JPA via Hibernate handles database mapping. Uses JTA transactions managed by WildFly — best fit for EJBs since WildFly handles rollback automatically if anything fails.

### offer-service — Plain Java + JAX-RS + JPA (Hibernate)
Manages service offers created by providers. Simple CRUD operations with no complex transaction requirements — plain Java with JAX-RS REST endpoints and Hibernate (RESOURCE_LOCAL transactions) is sufficient. Deployed on WildFly alongside user-service.

### notification-service — Plain Java + JAX-RS + JPA (Hibernate) + EJB Singleton (RabbitMQ Consumer)
Stores and exposes notifications via REST. Also acts as a **RabbitMQ consumer** using a `@Singleton @Startup` EJB:

```
How it works:
1. On WildFly startup → @PostConstruct runs automatically
2. Connects to RabbitMQ and subscribes to two queues:
   - customer.notifications (routing key: notification.customer)
   - provider.notifications (routing key: notification.provider)
3. When booking-service publishes a message → RabbitMQ delivers it here
4. Consumer parses the message → saves it to notification_db
5. Users can then GET /notifications/{userId} to read them
```

`@Singleton` is the perfect fit — only ONE listener should exist for the entire application. `@Startup` ensures it connects to RabbitMQ automatically when WildFly starts, without needing any manual trigger.

### booking-service — Spring Boot + RabbitMQ
The most complex service — orchestrates calls to all other services. Handles the full booking workflow:
1. Checks offer availability (REST → offer-service)
2. Deducts wallet (REST → user-service)
3. Saves booking to booking_db
4. Marks offer as completed (REST → offer-service)
5. Publishes async confirmation to RabbitMQ
6. Saves notifications (REST → notification-service)

Spring Boot is the best fit because it provides `RestTemplate` for REST calls, `Spring AMQP` for RabbitMQ integration, and `Spring Data JPA` all with minimal configuration. Runs standalone with embedded Tomcat — no WildFly needed.

---

## RabbitMQ Flow

```
booking-service (Producer)
        ↓
booking.exchange (Topic Exchange)
        ↓                    ↓
notification.customer    notification.provider
        ↓                    ↓
customer.notifications   provider.notifications
        ↓                    ↓
notification-service (Consumer) reads both queues
        ↓
saves to notification_db
        ↓
GET /notification-service/api/notifications/{userId}
```

A **Topic Exchange** was chosen because it allows flexible routing — one booking event fans out to multiple queues using routing key patterns, and new queues can be added in future without changing the producer.

---

## Booking Workflow

```
POST /api/bookings
      ↓
Check offer is ACTIVE (REST → offer-service)
      ↓ not active → REJECTED (no money touched)
      ↓ active
Deduct wallet (REST → user-service)
      ↓ insufficient → REJECTED (nothing to refund)
      ↓ success
Save booking as CONFIRMED
      ↓
Mark offer COMPLETED (REST → offer-service)
      ↓
Send async messages via RabbitMQ to customer + provider queues
      ↓
Save notifications (REST → notification-service)
      ↓
Return CONFIRMED booking

If booking save fails after deduction → ROLLBACK:
refund wallet → save as REJECTED → notify customer
```

---

## Infrastructure

- **WildFly 39** — Application server hosting user, offer, and notification services
- **PostgreSQL (Docker)** — One separate database per service
- **RabbitMQ (Docker)** — Async message broker for booking confirmations and rejections
- **Docker** — Runs PostgreSQL and RabbitMQ in isolated containers
- **Maven** — Builds and packages each service into WAR or JAR files
- **Hibernate** — JPA implementation used by all services for database access

---

## Decisions & Assumptions

- No JWT/token authentication — role is sent in the request body (CUSTOMER, PROVIDER, ADMIN)
- Wallet balance cannot go negative — insufficient balance immediately rejects the booking
- A COMPLETED offer cannot be booked again
- Dates use ISO format: YYYY-MM-DD
- All services run on localhost

---

## How to Run

### Prerequisites
- JDK 17+
- Maven 3.9+
- Docker Desktop
- WildFly 39.0.1.Final

### Step 1 — Start Docker
```bash
docker start postgres
docker start rabbitmq
```

First time only — create containers and databases:
```bash
docker run -d --name postgres -p 5432:5432 -e POSTGRES_PASSWORD=admin postgres
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management

docker exec -it postgres psql -U postgres -c "CREATE DATABASE user_db;"
docker exec -it postgres psql -U postgres -c "CREATE DATABASE offer_db;"
docker exec -it postgres psql -U postgres -c "CREATE DATABASE booking_db;"
docker exec -it postgres psql -U postgres -c "CREATE DATABASE notification_db;"
```

### Step 2 — Configure WildFly (First Time Only)
Download `postgresql-42.7.11.jar` and create module at:
```
WILDFLY_HOME/modules/org/postgresql/main/
```

With `module.xml`:
```xml
<?xml version="1.0" encoding="UTF-8"?>
<module name="org.postgresql" xmlns="urn:jboss:module:1.5">
    <resources>
        <resource-root path="postgresql-42.7.11.jar"/>
    </resources>
    <dependencies>
        <module name="jakarta.transaction.api"/>
    </dependencies>
</module>
```

Connect CLI and run:
```
/subsystem=datasources/jdbc-driver=postgresql:add(driver-name=postgresql,driver-module-name=org.postgresql,driver-class-name=org.postgresql.Driver)

data-source add --name=PostgresDS --driver-name=postgresql --jndi-name=java:/PostgresDS --connection-url=jdbc:postgresql://localhost:5432/user_db --user-name=postgres --password=admin
```

### Step 3 — Start WildFly
```bash
WILDFLY_HOME/bin/standalone.bat
```
Wait for: `WildFly 39.0.1.Final started`

### Step 4 — Build and Deploy WAR Services
```bash
cd user-service && mvn clean package -DskipTests
cd offer-service && mvn clean package -DskipTests
cd notification-service && mvn clean package -DskipTests
```

Deploy via WildFly CLI (`jboss-cli.bat --connect`):
```
deploy "path/to/user-service/target/user-service.war"
deploy "path/to/offer-service/target/offer-service.war"
deploy "path/to/notification-service/target/notification-service.war"
```

### Step 5 — Run Booking Service
```bash
cd booking-service
mvn spring-boot:run
```
Wait for: `Started BookingServiceApplication on port 8082`

### Step 6 — Verify All Services
| Service | URL |
|---|---|
| user-service | http://localhost:8080/user-service/api/categories |
| offer-service | http://localhost:8080/offer-service/api/offers |
| notification-service | http://localhost:8080/notification-service/api/notifications |
| booking-service | http://localhost:8082/api/bookings |

All should return `[]` or a list. Import `assignment2.postman_collection.json` in Postman to test all endpoints.
