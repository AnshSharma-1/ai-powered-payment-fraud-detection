package com.ansh.fraud_detection.dto;

public record LoginRequest(
    String username,
    String password
) {}