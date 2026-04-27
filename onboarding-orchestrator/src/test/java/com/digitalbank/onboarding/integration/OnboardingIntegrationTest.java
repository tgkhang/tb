package com.digitalbank.onboarding.integration;

import com.digitalbank.onboarding.domain.OnboardingStatus;
import com.digitalbank.onboarding.infrastructure.persistence.OnboardingSessionRepository;
import com.digitalbank.onboarding.web.dto.CreateSessionResponse;
import com.digitalbank.onboarding.web.dto.PersonalDetailsRequest;
import com.digitalbank.onboarding.web.dto.SessionResultResponse;
import com.digitalbank.onboarding.web.dto.SessionStatusResponse;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.*;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.Map;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static java.util.concurrent.TimeUnit.SECONDS;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
class OnboardingIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("onboarding")
            .withUsername("onboarding")
            .withPassword("onboarding");

    @Container
    static KafkaContainer kafka = new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.7.0"));

    static WireMockServer wireMock = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        registry.add("services.document.url", () -> "http://localhost:" + wireMock.port());
        registry.add("services.idv.url",       () -> "http://localhost:" + wireMock.port());
        registry.add("services.cis.url",       () -> "http://localhost:" + wireMock.port());
        registry.add("services.compliance.url",() -> "http://localhost:" + wireMock.port());
    }

    @BeforeAll
    static void startWireMock() { wireMock.start(); }

    @AfterAll
    static void stopWireMock() { wireMock.stop(); }

    @BeforeEach
    void resetWireMock() { wireMock.resetAll(); }

    @Autowired TestRestTemplate rest;
    @Autowired OnboardingSessionRepository sessionRepo;
    @LocalServerPort int port;

    @Test
    void happyPath_sessionReachesAccountCreating() {
        stubHappyPath();

        // 1. Create session
        var headers = new HttpHeaders();
        headers.set("X-Idempotency-Key", "idem-happy-" + UUID.randomUUID());
        var created = rest.exchange("/onboarding/sessions", HttpMethod.POST,
                new HttpEntity<>(Map.of("productType", "CURRENT_ACCOUNT"), headers),
                CreateSessionResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        var sessionId = created.getBody().sessionId();

        // 2. Submit details
        var details = new PersonalDetailsRequest("John", "Test", "1990-01-01",
                "john.test@example.com", "+44700000001");
        var detailsResp = rest.exchange("/onboarding/sessions/" + sessionId + "/details",
                HttpMethod.PUT, new HttpEntity<>(details), SessionStatusResponse.class);
        assertThat(detailsResp.getBody().status()).isEqualTo(OnboardingStatus.DOCS_UPLOADED);

        // 3. Trigger IDV
        var idvResp = rest.postForEntity("/onboarding/sessions/" + sessionId + "/identity",
                null, SessionStatusResponse.class);
        assertThat(idvResp.getBody().status()).isEqualTo(OnboardingStatus.ACCOUNT_CREATING);

        // 4. Verify correlation ID propagated to downstream calls
        wireMock.verify(postRequestedFor(urlEqualTo("/document/upload"))
                .withHeader("X-Correlation-ID", matching(".+")));
        wireMock.verify(postRequestedFor(urlEqualTo("/idv/verify"))
                .withHeader("X-Correlation-ID", matching(".+")));
        wireMock.verify(postRequestedFor(urlEqualTo("/customers"))
                .withHeader("X-Correlation-ID", matching(".+")));
    }

    @Test
    void idvFailed_sessionGoesToIdvFailed() {
        stubDocumentUpload();
        wireMock.stubFor(post(urlEqualTo("/idv/verify")).willReturn(
                aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"verificationStatus\":\"FACE_MISMATCH\"}")));

        var headers = new HttpHeaders();
        headers.set("X-Idempotency-Key", "idem-idv-fail-" + UUID.randomUUID());
        var created = rest.exchange("/onboarding/sessions", HttpMethod.POST,
                new HttpEntity<>(Map.of("productType", "CURRENT_ACCOUNT"), headers),
                CreateSessionResponse.class);
        var sessionId = created.getBody().sessionId();

        rest.exchange("/onboarding/sessions/" + sessionId + "/details",
                HttpMethod.PUT,
                new HttpEntity<>(new PersonalDetailsRequest("John", "Test", "1990-01-01",
                        "john.test@example.com", "+44700000002")),
                SessionStatusResponse.class);

        var result = rest.postForEntity("/onboarding/sessions/" + sessionId + "/identity",
                null, SessionStatusResponse.class);

        assertThat(result.getBody().status()).isEqualTo(OnboardingStatus.IDV_FAILED);
        assertThat(result.getBody().failureReason()).isEqualTo("FACE_MISMATCH");
    }

    @Test
    void idempotency_duplicatePostReturnsExistingSession() {
        String idemKey = "idem-dedup-" + UUID.randomUUID();
        var headers = new HttpHeaders();
        headers.set("X-Idempotency-Key", idemKey);
        var body = new HttpEntity<>(Map.of("productType", "CURRENT_ACCOUNT"), headers);

        var first  = rest.exchange("/onboarding/sessions", HttpMethod.POST, body, CreateSessionResponse.class);
        var second = rest.exchange("/onboarding/sessions", HttpMethod.POST, body, CreateSessionResponse.class);

        assertThat(first.getBody().sessionId()).isEqualTo(second.getBody().sessionId());
        assertThat(sessionRepo.findByIdempotencyKey(idemKey)).isPresent();
    }

    // --- helpers ---

    private void stubHappyPath() {
        stubDocumentUpload();
        wireMock.stubFor(post(urlEqualTo("/idv/verify")).willReturn(
                aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"verificationStatus\":\"VERIFIED\"}")));
        wireMock.stubFor(post(urlEqualTo("/customers")).willReturn(
                aResponse().withStatus(201).withHeader("Content-Type", "application/json")
                        .withBody("{\"customerId\":\"550e8400-e29b-41d4-a716-446655440000\",\"customerRef\":\"CUST-001\"}")));
        wireMock.stubFor(post(urlEqualTo("/compliance/check")).willReturn(aResponse().withStatus(202)));
    }

    private void stubDocumentUpload() {
        wireMock.stubFor(post(urlEqualTo("/document/upload")).willReturn(
                aResponse().withStatus(200).withHeader("Content-Type", "application/json")
                        .withBody("{\"documentRef\":\"doc-ref-test-001\"}")));
    }
}
