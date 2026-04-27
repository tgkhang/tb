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
public class CisServiceClient {

    private static final Logger log = LoggerFactory.getLogger(CisServiceClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public CisServiceClient(RestTemplate restTemplate,
                             @Value("${services.cis.url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @CircuitBreaker(name = "cis-service")
    @Retry(name = "cis-service")
    @RateLimiter(name = "downstream")
    public CreateCustomerResponse createCustomer(UUID sessionId, UUID correlationId,
                                                  String firstName, String lastName,
                                                  String dateOfBirth, String email) {
        log.info("Calling CIS create customer sessionId={}", sessionId);
        var headers = new HttpHeaders();
        headers.set("X-Correlation-ID", correlationId.toString());
        headers.set("X-Idempotency-Key", sessionId.toString());
        var body = Map.of(
                "sessionId", sessionId.toString(),
                "firstName", firstName,
                "lastName", lastName,
                "dateOfBirth", dateOfBirth,
                "email", email
        );
        var response = restTemplate.exchange(
                baseUrl + "/customers",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                CreateCustomerResponse.class
        );
        return response.getBody();
    }

    @CircuitBreaker(name = "cis-service")
    @Retry(name = "cis-service")
    @RateLimiter(name = "downstream")
    public CustomerResponse getCustomer(UUID customerId, UUID correlationId) {
        log.info("Calling CIS get customer customerId={}", customerId);
        var headers = new HttpHeaders();
        headers.set("X-Correlation-ID", correlationId.toString());
        var response = restTemplate.exchange(
                baseUrl + "/customers/" + customerId,
                HttpMethod.GET,
                new HttpEntity<>(headers),
                CustomerResponse.class
        );
        return response.getBody();
    }

    public record CreateCustomerResponse(UUID customerId, String customerRef) {}
    public record CustomerResponse(UUID customerId, String customerRef, String status) {}
}
