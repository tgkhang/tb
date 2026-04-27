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
public class IdvServiceClient {

    private static final Logger log = LoggerFactory.getLogger(IdvServiceClient.class);

    private final RestTemplate restTemplate;
    private final String baseUrl;

    public IdvServiceClient(RestTemplate restTemplate,
                             @Value("${services.idv.url}") String baseUrl) {
        this.restTemplate = restTemplate;
        this.baseUrl = baseUrl;
    }

    @CircuitBreaker(name = "idv-service")
    @Retry(name = "idv-service")
    @RateLimiter(name = "downstream")
    public VerificationResult verify(UUID sessionId, UUID correlationId, String idFrontRef, String idBackRef, String selfieRef) {
        log.info("Calling IDV service verify sessionId={}", sessionId);
        var headers = new HttpHeaders();
        headers.set("X-Correlation-ID", correlationId.toString());
        var body = Map.of(
                "sessionId", sessionId.toString(),
                "idFrontRef", idFrontRef,
                "idBackRef", idBackRef,
                "selfieRef", selfieRef
        );
        var response = restTemplate.exchange(
                baseUrl + "/idv/verify",
                HttpMethod.POST,
                new HttpEntity<>(body, headers),
                VerificationResult.class
        );
        return response.getBody();
    }

    public record VerificationResult(String verificationStatus) {
        public boolean isVerified()           { return "VERIFIED".equals(verificationStatus); }
        public boolean isFaceMismatch()       { return "FACE_MISMATCH".equals(verificationStatus); }
        public boolean isDocumentExpired()    { return "DOCUMENT_EXPIRED".equals(verificationStatus); }
        public boolean isLivenessFailed()     { return "LIVENESS_FAILED".equals(verificationStatus); }
        public boolean isLowQuality()         { return "LOW_QUALITY".equals(verificationStatus); }
        public boolean needsManualReview()    { return "NEEDS_MANUAL_REVIEW".equals(verificationStatus); }

        // Terminal IDV failures — session goes to IDV_FAILED
        public boolean isTerminalFailure() {
            return isFaceMismatch() || isDocumentExpired() || isLivenessFailed();
        }
    }
}
