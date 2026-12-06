
package com.ansh.fraud_detection.controller;

import com.ansh.fraud_detection.ai.FraudAiClient;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import java.util.Map;

@RestController
@RequestMapping("/api/ai")
public class FraudTestController {

    private final FraudAiClient fraudAiClient;

    public FraudTestController(FraudAiClient fraudAiClient) {
        this.fraudAiClient = fraudAiClient;
    }

    @GetMapping("/test")
    @PreAuthorize("hasAnyRole('REVIEWER', 'ADMIN')")
    public Map<String, Object> testPrediction() {
        return fraudAiClient.predictFraud(15000, 2, 12);
    }
}
