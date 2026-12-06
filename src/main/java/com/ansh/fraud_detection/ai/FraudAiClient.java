
package com.ansh.fraud_detection.ai;

import java.util.Map;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.beans.factory.annotation.Value;
import java.time.Duration;

@Component
public class FraudAiClient {

    private final WebClient webClient;

    private final Duration timeout;
    private final String apiKey;

    public FraudAiClient(
            @Value("${app.ai.base-url}") String baseUrl,
            @Value("${app.ai.timeout-seconds}") long timeoutSeconds,
            @Value("${app.ai.api-key}") String apiKey) {
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .build();
        this.timeout = Duration.ofSeconds(timeoutSeconds);
        if (apiKey == null || apiKey.isBlank()) throw new IllegalStateException("FRAUD_AI_API_KEY must be configured");
        this.apiKey = apiKey;
    }

    public Map<String, Object> predictFraud(
            double amount, int hour, int count) {

        Map<String, Object> request = Map.of(
                "amount", amount,
                "hour", hour,
                "count", count
        );

        try {
            Map<String, Object> response = webClient.post()
                    .uri("/predict")
                    .header("X-AI-API-Key", apiKey)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(
                            new ParameterizedTypeReference<Map<String, Object>>() {})
                    .block(timeout);

            if (response == null
                    || !response.containsKey("fraudPrediction")
                    || !response.containsKey("fraudProbability")) {
                throw new IllegalStateException(
                        "AI service returned an invalid response");
            }

            return response;

        } catch (WebClientRequestException
                | WebClientResponseException ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Fraud detection service is unavailable. Please retry later.",
                    ex
            );
        } catch (RuntimeException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Fraud detection service returned an invalid response.",
                    ex
            );
        }
    }
}
