package com.ansh.fraud_detection.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

/**
 * Public request contract for creating a payment.
 * Server-managed fields (id, status, owner, timestamps and fraud scores)
 * are intentionally excluded.
 */
public record PaymentRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        BigDecimal amount,

        @NotBlank(message = "Currency is required")
        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter uppercase code")
        String currency,

        @NotBlank(message = "Sender is required")
        @Size(max = 100, message = "Sender must not exceed 100 characters")
        String sender,

        @NotBlank(message = "Receiver is required")
        @Size(max = 100, message = "Receiver must not exceed 100 characters")
        String receiver,

        @NotBlank(message = "Idempotency key is required")
        @Size(max = 255, message = "Idempotency key must not exceed 255 characters")
        String idempotencyKey
) {}
