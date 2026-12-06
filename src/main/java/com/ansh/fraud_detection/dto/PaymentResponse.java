
package com.ansh.fraud_detection.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        BigDecimal amount,
        String currency,
        String sender,
        String receiver,
        String status,
        LocalDateTime createdAt,
        String idempotencyKey,
        Integer fraudPrediction,
        Double fraudProbability,
        String riskLevel
) {}
