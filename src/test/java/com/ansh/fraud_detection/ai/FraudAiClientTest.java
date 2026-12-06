package com.ansh.fraud_detection.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

class FraudAiClientTest {
    @Test
    void mapsUnavailableAiServiceToServiceUnavailable() {
        FraudAiClient client = new FraudAiClient("http://127.0.0.1:1", 1, "test-api-key");

        ResponseStatusException error = assertThrows(ResponseStatusException.class,
                () -> client.predictFraud(100, 12, 1));

        assertEquals(503, error.getStatusCode().value());
    }
}
