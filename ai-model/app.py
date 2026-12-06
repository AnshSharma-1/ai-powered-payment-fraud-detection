
from pathlib import Path
import hmac
import os

import joblib
import pandas as pd
from fastapi import FastAPI, Header, HTTPException, Depends
from pydantic import BaseModel, Field

BASE_DIR = Path(__file__).resolve().parent
model = joblib.load(BASE_DIR / "fraud_model.joblib")

app = FastAPI(title="AI Fraud Detection API")
AI_API_KEY = os.environ.get("FRAUD_AI_API_KEY")
if not AI_API_KEY:
    raise RuntimeError("FRAUD_AI_API_KEY environment variable is required")

def require_api_key(x_ai_api_key: str | None = Header(default=None, alias="X-AI-API-Key")):
    if x_ai_api_key is None or not hmac.compare_digest(x_ai_api_key, AI_API_KEY):
        raise HTTPException(status_code=401, detail="Invalid or missing AI service API key")



class Transaction(BaseModel):
    amount: float = Field(gt=0)
    hour: int = Field(ge=0, le=23)
    count: int = Field(ge=1)


@app.get("/health")
def health():
    return {"status": "AI service is running"}


@app.post("/predict")
def predict(transaction: Transaction, _auth: None = Depends(require_api_key)):
    data = pd.DataFrame([{
        "amount": transaction.amount,
        "hour": transaction.hour,
        "count": transaction.count
    }])

    prediction = int(model.predict(data)[0])
    probability = float(model.predict_proba(data)[0][1])

    return {
        "fraudPrediction": prediction,
        "fraudProbability": round(probability, 4),
        "riskLevel": "HIGH" if prediction == 1 else "LOW"
    }
