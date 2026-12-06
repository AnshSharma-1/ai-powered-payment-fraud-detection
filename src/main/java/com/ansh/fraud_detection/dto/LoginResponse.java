package com.ansh.fraud_detection.dto;

public record LoginResponse(
    String accessToken,
    String tokenType,
    long expiresIn
) {}