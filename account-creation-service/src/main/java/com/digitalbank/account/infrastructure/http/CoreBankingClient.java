package com.digitalbank.account.infrastructure.http;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;
import java.util.UUID;

@Component
public class CoreBankingClient {

    private static final Logger log = LoggerFactory.getLogger(CoreBankingClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public CoreBankingClient(RestTemplate restTemplate,
                              @Value("${services.core-banking.url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @CircuitBreaker(name = "core-banking")
    @Retry(name = "core-banking")
    public CreateAccountResponse createAccount(UUID sessionId, UUID correlationId, UUID customerId) {
        log.info("Calling core-banking createAccount sessionId={} customerId={}", sessionId, customerId);
        var headers = new HttpHeaders();
        headers.set("X-Correlation-ID", correlationId.toString());
        headers.set("X-Idempotency-Key", sessionId.toString());
        var body = Map.of(
                "sessionId", sessionId.toString(),
                "customerId", customerId.toString()
        );
        var response = restTemplate.exchange(
                baseUrl + "/accounts",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                CreateAccountResponse.class
        );
        return response.getBody();
    }

    public record CreateAccountResponse(String accountNumber, String sortCode) {}
}
