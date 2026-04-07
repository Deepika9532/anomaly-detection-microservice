"""
ML Sidecar — Isolation Forest Anomaly Detection
Runs as a separate lightweight Flask service alongside the Spring Boot microservice.
Author: Lakshya Deepika P
"""

from flask import Flask, request, jsonify
from sklearn.ensemble import IsolationForest
from sklearn.preprocessing import StandardScaler
import numpy as np
import joblib
import os
import logging

logging.basicConfig(level=logging.INFO)
logger = logging.getLogger(__name__)

app = Flask(__name__)

MODEL_PATH = "models/isolation_forest.pkl"
SCALER_PATH = "models/scaler.pkl"

model: IsolationForest = None
scaler: StandardScaler = None


def extract_features(data: dict) -> np.ndarray:
    """
    Feature engineering:
    - response_time_ms: raw latency
    - status_code_encoded: 0=2xx, 1=3xx, 2=4xx, 3=5xx
    - is_error: 1 if status >= 400
    """
    response_time = float(data.get("response_time_ms", 200))
    status_code = int(data.get("status_code", 200))
    status_class = status_code // 100 - 2        # 0,1,2,3 for 2xx–5xx
    is_error = 1 if status_code >= 400 else 0

    return np.array([[response_time, status_class, is_error]])


def generate_training_data(n=500) -> np.ndarray:
    """Generate synthetic normal API traffic for initial model training."""
    rng = np.random.default_rng(42)
    normal_times = rng.normal(loc=200, scale=50, size=(n, 1)).clip(10, 800)
    normal_status = rng.choice([0, 0, 0, 1, 2], size=(n, 1), p=[0.7, 0.1, 0.1, 0.05, 0.05])
    normal_errors = (normal_status >= 2).astype(float)
    return np.hstack([normal_times, normal_status, normal_errors])


def train_model():
    global model, scaler
    os.makedirs("models", exist_ok=True)
    logger.info("Training Isolation Forest model...")

    X = generate_training_data(500)

    scaler = StandardScaler()
    X_scaled = scaler.fit_transform(X)

    model = IsolationForest(
        n_estimators=100,
        contamination=0.05,  # expect ~5% anomalies
        random_state=42
    )
    model.fit(X_scaled)

    joblib.dump(model, MODEL_PATH)
    joblib.dump(scaler, SCALER_PATH)
    logger.info("Model trained and saved")


def load_model():
    global model, scaler
    if os.path.exists(MODEL_PATH) and os.path.exists(SCALER_PATH):
        model = joblib.load(MODEL_PATH)
        scaler = joblib.load(SCALER_PATH)
        logger.info("Model loaded from disk")
    else:
        train_model()


# ── Endpoints ─────────────────────────────────────────────────────────────────

@app.route("/health")
def health():
    return jsonify({"status": "ok", "model_loaded": model is not None})


@app.route("/score", methods=["POST"])
def score():
    """Score a single API event. Returns anomaly_score (negative = anomaly)."""
    if model is None:
        return jsonify({"error": "Model not loaded"}), 503

    data = request.get_json()
    features = extract_features(data)
    features_scaled = scaler.transform(features)

    # decision_function: negative = anomaly, positive = normal
    anomaly_score = float(model.decision_function(features_scaled)[0])
    is_anomaly = bool(model.predict(features_scaled)[0] == -1)

    logger.info(f"Scored: score={anomaly_score:.4f} anomaly={is_anomaly}")

    return jsonify({
        "anomaly_score": round(anomaly_score, 4),
        "is_anomaly": is_anomaly,
        "features": {
            "response_time_ms": data.get("response_time_ms"),
            "status_code": data.get("status_code")
        }
    })


@app.route("/retrain", methods=["POST"])
def retrain():
    """Retrain the model — call this endpoint to refresh on new data."""
    train_model()
    return jsonify({"status": "retrained", "message": "Model retrained successfully"})


if __name__ == "__main__":
    load_model()
    app.run(host="0.0.0.0", port=5000)
