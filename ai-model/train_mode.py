
from pathlib import Path

import joblib
import numpy as np
import pandas as pd

from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import classification_report, confusion_matrix, roc_auc_score
from sklearn.model_selection import train_test_split

# 1. Generate synthetic transaction data
rng = np.random.default_rng(42)
n = 5000

df = pd.DataFrame({
    "amount": rng.lognormal(mean=5.5, sigma=1.2, size=n).round(2),
    "hour": rng.integers(0, 24, size=n),
    "count": rng.integers(1, 16, size=n)
})

# 2. Create illustrative fraud labels
fraud_rule = (
    (df["amount"] > 2500)
    | ((df["hour"] <= 4) & (df["count"] >= 7))
    | ((df["amount"] > 1000) & (df["count"] >= 10))
)

df["fraud"] = fraud_rule.astype(int)

# Add a small amount of label noise for a less-perfect example
noise = rng.random(n) < 0.02
df.loc[noise, "fraud"] = 1 - df.loc[noise, "fraud"]

print("Class distribution:")
print(df["fraud"].value_counts().rename(index={0: "Legitimate", 1: "Fraud"}))

# 3. Split data into training and testing sets
features = ["amount", "hour", "count"]
X = df[features]
y = df["fraud"]

X_train, X_test, y_train, y_test = train_test_split(
    X, y, test_size=0.25, random_state=42, stratify=y
)

# 4. Train the model
model = RandomForestClassifier(
    n_estimators=200,
    min_samples_leaf=3,
    class_weight="balanced",
    random_state=42
)
model.fit(X_train, y_train)

# 5. Evaluate fraud detection
predictions = model.predict(X_test)
probabilities = model.predict_proba(X_test)[:, 1]

print("\nConfusion matrix:")
print(confusion_matrix(y_test, predictions))

print("\nClassification report:")
print(classification_report(
    y_test, predictions, labels=[0, 1],
    target_names=["Legitimate", "Fraud"],
    zero_division=0
))

print("ROC-AUC:", round(roc_auc_score(y_test, probabilities), 3))

# 6. Save the trained model
output_path = Path(__file__).resolve().parent / "fraud_model.joblib"
joblib.dump(model, output_path)
print(f"\nModel saved to: {output_path}")
