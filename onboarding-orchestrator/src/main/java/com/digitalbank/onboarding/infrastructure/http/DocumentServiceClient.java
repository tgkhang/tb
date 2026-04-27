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
public class DocumentServiceClient {

    private static final Logger log = LoggerFactory.getLogger(DocumentServiceClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public DocumentServiceClient(RestTemplate restTemplate,
                                  @Value("${services.document.url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @CircuitBreaker(name = "document-service")
    @Retry(name = "document-service")
    @RateLimiter(name = "downstream")
    public String uploadDocument(UUID sessionId, UUID correlationId, String documentType, byte[] content) {
        log.info("Calling document service upload documentType={}", documentType);
        var headers = new HttpHeaders();
        headers.set("X-Correlation-ID", correlationId.toString());
        headers.set("X-Session-ID", sessionId.toString());
        var body = Map.of("sessionId", sessionId.toString(), "documentType", documentType);
        var response = restTemplate.exchange(
                baseUrl + "/document/upload",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                DocumentUploadResponse.class
        );
        return response.getBody().documentRef();
    }

    public record DocumentUploadResponse(String documentRef) {}
}
