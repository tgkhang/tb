package com.digitalbank.onboarding.infrastructure.http;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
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
public class ComplianceServiceClient {

    private static final Logger log = LoggerFactory.getLogger(ComplianceServiceClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public ComplianceServiceClient(RestTemplate restTemplate,
                                    @Value("${services.compliance.url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    // Fire-and-continue: 202 Accepted, no response body consumed
    @CircuitBreaker(name = "compliance-service")
    @Retry(name = "compliance-service")
    @RateLimiter(name = "downstream")
    public void triggerCheck(UUID sessionId, UUID correlationId, UUID customerId) {
        log.info("Calling compliance check sessionId={}", sessionId);
        var headers = new HttpHeaders();
        headers.set("X-Correlation-ID", correlationId.toString());
        var body = Map.of(
                "sessionId", sessionId.toString(),
                "customerId", customerId.toString()
        );
        restTemplate.exchange(
                baseUrl + "/compliance/check",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                Void.class
        );
    }
}
