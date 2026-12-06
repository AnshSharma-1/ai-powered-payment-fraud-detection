"""
Authenticated idempotency/concurrency smoke test.

Set TEST_USERNAME and TEST_PASSWORD in your terminal before running.
Example PowerShell:
  $env:TEST_USERNAME="customer1"
  $env:TEST_PASSWORD="your-local-test-password"
  python concurrent_test.py

The script creates one payment using a fresh idempotency key. It does not
delete data or modify existing payments.
"""
import os
import sys
import uuid
from concurrent.futures import ThreadPoolExecutor
import requests

BASE_URL = os.getenv("BASE_URL", "http://localhost:8080").rstrip("/")
AUTH_URL = f"{BASE_URL}/api/auth/login"
PAYMENT_URL = f"{BASE_URL}/api/payments"
USERNAME = os.getenv("TEST_USERNAME", "")
PASSWORD = os.getenv("TEST_PASSWORD", "")
WORKERS = int(os.getenv("CONCURRENCY_WORKERS", "10"))

def fail(message):
    print(f"FAIL: {message}")
    raise SystemExit(1)

def main():
    if not USERNAME or not PASSWORD:
        fail("Set TEST_USERNAME and TEST_PASSWORD environment variables first.")

    try:
        login = requests.post(
            AUTH_URL,
            json={"username": USERNAME, "password": PASSWORD},
            timeout=15,
        )
    except requests.RequestException as exc:
        fail(f"Cannot reach login endpoint: {exc}")

    if login.status_code != 200:
        fail(f"Login failed: HTTP {login.status_code}: {login.text}")

    token = login.json().get("accessToken")
    if not token:
        fail("Login response did not contain accessToken.")

    headers = {"Authorization": f"Bearer {token}"}
    key = f"concurrency-{uuid.uuid4()}"
    payload = {
        "amount": 20000,
        "currency": "INR",
        "sender": "ConcurrencyTest",
        "receiver": "TestMerchant",
        "idempotencyKey": key,
    }

    def send(_):
        try:
            response = requests.post(
                PAYMENT_URL, json=payload, headers=headers, timeout=45
            )
            try:
                body = response.json()
            except ValueError:
                body = response.text
            return response.status_code, body
        except requests.RequestException as exc:
            return "ERROR", str(exc)

    print(f"Sending {WORKERS} concurrent requests with one idempotency key...")
    with ThreadPoolExecutor(max_workers=WORKERS) as pool:
        results = list(pool.map(send, range(WORKERS)))

    for index, (status, body) in enumerate(results, 1):
        print(f"Request {index}: HTTP {status}")

    successful = [
        body for status, body in results
        if status == 200 and isinstance(body, dict) and body.get("id") is not None
    ]
    if len(successful) != WORKERS:
        fail(f"Expected {WORKERS} HTTP 200 responses; received {len(successful)}.")

    ids = {body["id"] for body in successful}
    if len(ids) != 1:
        fail(f"Expected one shared payment ID; received IDs: {sorted(ids)}")

    print(f"PASS: all {WORKERS} requests returned the same payment ID: {next(iter(ids))}")

    conflict_payload = {**payload, "amount": 25000}
    conflict = requests.post(
        PAYMENT_URL, json=conflict_payload, headers=headers, timeout=30
    )
    if conflict.status_code != 409:
        fail(f"Expected HTTP 409 for same key/different details; got "
             f"{conflict.status_code}: {conflict.text}")

    print("PASS: same idempotency key with different details returned HTTP 409")
    print("ALL CONCURRENCY CHECKS PASSED")

if __name__ == "__main__":
    main()
