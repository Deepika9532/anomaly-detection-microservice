# 🔍 AI-Powered Anomaly Detection Microservice

A **Spring Boot microservice** extended with a **Python ML sidecar** running an Isolation Forest model to detect anomalous API usage patterns in real time.

**Stack:** Java · Spring Boot · Python · Flask · scikit-learn · PostgreSQL · Docker Compose · GCP

---

## 🏗️ Architecture

```
API Gateway / Other Microservices
            │
            ▼ POST /api/v1/events
  ┌─────────────────────────┐
  │  Spring Boot Service    │  ──► PostgreSQL (store events)
  │  (Port 8080)            │
  └──────────┬──────────────┘
             │ POST /score
             ▼
  ┌─────────────────────────┐
  │  Python ML Sidecar      │  (Isolation Forest)
  │  (Port 5000)            │
  └─────────────────────────┘
             │
             ▼
    anomaly_score returned
    → if score < threshold → 🚨 Alert triggered
```

---

## ✨ Features

- ⚡ Real-time anomaly scoring on every API event
- 🌲 **Isolation Forest** ML model (unsupervised, no labelled data needed)
- 🔌 **Fail-open design** — if sidecar is down, events pass through normally
- 📊 REST endpoints for stats, anomaly history, and on-demand retraining
- 🐳 **Docker Compose** — spins up Spring Boot + Python sidecar + PostgreSQL in one command
- 📈 Spring Boot Actuator for health and metrics

---

## 🚀 Quick Start

### Run with Docker Compose (recommended)
```bash
git clone https://github.com/Deepika9532/anomaly-detection-microservice
cd anomaly-detection-microservice
docker-compose up --build
```

**Services start at:**
- Spring Boot API: `http://localhost:8080`
- Python ML Sidecar: `http://localhost:5000`
- PostgreSQL: `localhost:5432`

### Run locally (without Docker)
```bash
# Start sidecar
cd ml-sidecar
pip install -r requirements.txt
python sidecar.py

# Start Spring Boot (new terminal)
./mvnw spring-boot:run
```

---

## 📡 API Endpoints

| Method | Endpoint | Description |
|--------|----------|-------------|
| GET | `/api/v1/health` | Health check |
| POST | `/api/v1/events` | Submit event for scoring |
| GET | `/api/v1/events` | Get recent events |
| GET | `/api/v1/events/anomalies` | Get anomalous events only |
| GET | `/api/v1/stats` | Anomaly statistics |
| POST | `/api/v1/model/retrain` | Trigger model retraining |

### Example: Submit an Event
```bash
curl -X POST http://localhost:8080/api/v1/events \
  -H "Content-Type: application/json" \
  -d '{
    "endpoint": "/api/payments",
    "method": "POST",
    "statusCode": 500,
    "responseTimeMs": 8500,
    "ipAddress": "192.168.1.100"
  }'
```

### Example Response (Anomaly Detected)
```json
{
  "id": 42,
  "endpoint": "/api/payments",
  "statusCode": 500,
  "responseTimeMs": 8500,
  "anomaly": true,
  "anomalyScore": -0.342,
  "timestamp": "2025-10-15T14:23:11"
}
```

### Example: Get Stats
```bash
curl http://localhost:8080/api/v1/stats
```
```json
{
  "total_events": 1200,
  "anomaly_count": 38,
  "anomaly_rate_pct": 3.17,
  "ml_model": "IsolationForest (Python sidecar)",
  "threshold": -0.1
}
```

---

## 📁 Project Structure
```
anomaly-detection-microservice/
├── src/main/java/com/deepika/anomaly/
│   ├── AnomalyDetectionApplication.java
│   ├── controller/AnomalyController.java   # REST endpoints
│   ├── service/AnomalyService.java         # Calls ML sidecar
│   ├── service/EventService.java           # DB operations
│   └── model/ApiEvent.java                 # JPA entity
├── ml-sidecar/
│   ├── sidecar.py                          # Flask + Isolation Forest
│   ├── Dockerfile
│   └── requirements.txt
├── docker-compose.yml                      # Full stack in one command
├── pom.xml
└── README.md
```

---

## 👩‍💻 Author
**Lakshya Deepika P** — Backend & AI Engineer
- GitHub: [github.com/Deepika230995](https://github.com/Deepika9532)
- LinkedIn: [linkedin.com/in/lakshya-deepika](https://www.linkedin.com/in/deepika-p-7171052ba/)
"# anomaly-detection-microservice" 
