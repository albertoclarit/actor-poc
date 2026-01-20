# Settlement Service

A mock Settlement Service built using the **Actor Programming Model** with **Akka**, **Spring Boot**, and **Kubernetes** deployment support via **Skaffold**.

## Architecture

### User Journey
1. User makes a POST request with a `SettlementItem` (settlementMid, transactionDatetime, amount)
2. Item is added to a `SettlementContext` bucket
3. When bucket reaches 5 items, state changes to `FOR_SETTLEMENT`
4. Settlement is automatically triggered, calling the fund-transfer-service (mocked)
5. After successful settlement, state changes to `SETTLED`

### SettlementContext States
- **CREATED** - Initial state when bucket is created
- **FOR_SETTLEMENT** - When bucket reaches 5 items
- **SETTLED** - After successful fund transfer

### Technology Stack
- **Spring Boot 3.2** - REST API framework
- **Akka 2.9** - Actor system with cluster sharding
- **Akka Persistence** - Event sourcing with MySQL
- **MySQL 8.0** - Database for persistence and audit logs
- **Gradle 8.5** - Build tool
- **Docker** - Containerization
- **Skaffold** - Kubernetes deployment

## Project Structure

```
settlement-service/
├── src/main/java/com/example/settlement/
│   ├── actor/                    # Akka actors
│   │   ├── SettlementContextActor.java
│   │   ├── SettlementContextCommand.java
│   │   ├── SettlementContextEvent.java
│   │   ├── SettlementContextState.java
│   │   └── SettlementBucketManager.java
│   ├── config/                   # Configuration
│   │   └── AkkaConfig.java
│   ├── controller/               # REST controllers
│   │   └── SettlementController.java
│   ├── domain/                   # Domain models
│   │   ├── SettlementItem.java
│   │   ├── SettlementContext.java
│   │   └── SettlementState.java
│   ├── dto/                      # Data Transfer Objects
│   ├── entity/                   # JPA entities
│   ├── repository/               # JPA repositories
│   └── service/                  # Business services
├── src/main/resources/
│   ├── application.yml           # Spring config
│   └── application.conf          # Akka config
├── k8s/                          # Kubernetes manifests
├── Dockerfile
├── skaffold.yaml
└── build.gradle
```

## API Endpoints

### Add Settlement Item
```bash
POST /api/v1/settlements/items
Content-Type: application/json

{
  "settlementMid": 123456789,
  "transactionDatetime": "2024-01-15T10:30:00Z",
  "amount": 100.50
}
```

### Get Settlement Context
```bash
GET /api/v1/settlements/contexts/{contextId}
```

### Trigger Manual Settlement
```bash
POST /api/v1/settlements/contexts/{contextId}/settle
```

### Get Current Bucket ID
```bash
GET /api/v1/settlements/current-bucket
```

### Get Audit Logs
```bash
GET /api/v1/settlements/audit/{entityId}
GET /api/v1/settlements/audit/context/{contextId}
```

## Local Development

### Prerequisites
- Java 17+
- Docker
- Kubernetes (minikube or Docker Desktop)
- Skaffold

### Running Locally

1. Ensure your local MySQL is running and create the database:
```bash
mysql -u root -p < scripts/schema.sql
```

2. Build and run the application:
```bash
./gradlew bootRun
```

### Running with Skaffold (Kubernetes)

1. Start your local Kubernetes cluster:
```bash
minikube start
# or use Docker Desktop Kubernetes
```

2. Deploy with Skaffold:
```bash
skaffold dev
```

This will:
- Build the Docker image
- Deploy the Settlement Service (connects to your local MySQL)
- Set up port forwarding to localhost:8080

### Testing the API

```bash
# Add settlement items (need 5 to trigger settlement)
for i in {1..5}; do
  curl -X POST http://localhost:8080/api/v1/settlements/items \
    -H "Content-Type: application/json" \
    -d '{
      "settlementMid": 123456789,
      "transactionDatetime": "2024-01-15T10:30:00Z",
      "amount": 100.50
    }'
done

# Get current bucket ID
curl http://localhost:8080/api/v1/settlements/current-bucket

# Get context details
curl http://localhost:8080/api/v1/settlements/contexts/{contextId}
```

## Configuration

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `MYSQL_HOST` | MySQL hostname | localhost |
| `MYSQL_PORT` | MySQL port | 3306 |
| `MYSQL_DATABASE` | Database name | settlement_db |
| `MYSQL_USERNAME` | Database username | root |
| `MYSQL_PASSWORD` | Database password | password |
| `AKKA_HOST` | Akka remoting hostname | 127.0.0.1 |
| `AKKA_PORT` | Akka remoting port | 2551 |

## Akka Features Used

- **Akka Typed Actors** - Type-safe actor programming
- **Akka Cluster** - Distributed actor system
- **Akka Cluster Sharding** - Automatic actor distribution
- **Akka Persistence** - Event sourcing with JDBC/MySQL
- **Akka Management** - Cluster bootstrap for Kubernetes

## Database Schema

The following tables are automatically created:

- `event_journal` - Akka persistence journal
- `event_snapshot` - Akka persistence snapshots
- `event_tag` - Event tags for projections
- `settlement_audit_log` - Application audit trail

## License

MIT
