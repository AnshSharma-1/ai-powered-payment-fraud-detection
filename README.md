# AI-Powered Payment Processing & Fraud Detection System

A full-stack backend project combining Java Spring Boot and Python Machine Learning to simulate secure payment processing and fraud detection.

## Overview

This project demonstrates a payment processing workflow with authentication, authorization, payment lifecycle management, audit logging, idempotency, and AI-based fraud risk prediction.

## Technology Stack

- **Java 21**
- **Spring Boot 4.1.2**
- Spring Security and JWT
- Spring Data JPA and Hibernate
- PostgreSQL
- Python
- FastAPI
- Pandas and Scikit-learn
- Joblib
- Maven

## Key Features

- JWT-based authentication
- Role-based access control
- BCrypt password hashing
- Payment creation and lifecycle management
- Idempotency to prevent duplicate payment processing
- Payment audit history
- AI-based fraud risk prediction
- Java-to-Python REST API communication
- API-key protection for the AI prediction service
- Request rate limiting
- Automated unit and integration tests

## Architecture

The Spring Boot backend handles authentication, authorization, payment operations, and database interactions. It communicates with a separate Python FastAPI service that uses a trained machine-learning model to predict fraud risk.

## Project Structure

- `src/` – Java Spring Boot application and tests
- `ai-model/` – Python AI service, model training script, and trained model
- `database/` – Database migration files
- `pom.xml` – Maven dependencies and build configuration
- `requirements-test.txt` – Python test dependencies
- `.env.example` – Environment configuration template

## Running the Project

1. Configure PostgreSQL and the required environment variables.
2. Install Python dependencies from `ai-model/requirements.txt`.
3. Start the FastAPI service.
4. Start the Spring Boot application using Maven.

See `.env.example`, `.env.security.example`, and `SECURITY_PATCH_NOTES.md` for configuration and security guidance.

## Testing

The project has previously passed 18 automated Maven tests with zero failures or errors.

## Important Limitations

- The machine-learning model uses synthetic training data and is intended for demonstration, not real-world fraud decisions.
- This is a demonstration payment system, not an integration with an actual payment gateway.
- Production deployment requires additional security, monitoring, and infrastructure hardening.