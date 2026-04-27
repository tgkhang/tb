package com.digitalbank.account.application;

import com.digitalbank.account.domain.AccountRequest;
import com.digitalbank.account.infrastructure.http.CoreBankingClient;
import com.digitalbank.account.infrastructure.kafka.AccountEventProducer;
import com.digitalbank.account.infrastructure.kafka.events.AccountFailedEvent;
import com.digitalbank.account.infrastructure.kafka.events.AccountOpenedEvent;
import com.digitalbank.account.infrastructure.kafka.events.AccountRequestedEvent;
import com.digitalbank.account.infrastructure.persistence.AccountRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.HttpServerErrorException;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

@ExtendWith(MockitoExtension.class)
class AccountCreationServiceTest {

    @Mock AccountRequestRepository repository;
    @Mock CoreBankingClient coreBankingClient;
    @Mock AccountEventProducer producer;

    private AccountCreationService service;

    @BeforeEach
    void setUp() {
        service = new AccountCreationService(repository, coreBankingClient, producer);
    }

    private AccountRequestedEvent event() {
        return new AccountRequestedEvent(
                UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), "CUST-001",
                UUID.randomUUID().toString(), Instant.now());
    }

    @Test
    void processAccountRequest_success_publishesOpenedWithSortCode() {
        var evt = event();
        var req = AccountRequest.create(evt.sessionId(), evt.correlationId(), evt.customerId());
        when(repository.findById(evt.sessionId())).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(req);
        when(coreBankingClient.createAccount(any(), any(), any()))
                .thenReturn(new CoreBankingClient.CreateAccountResponse("GB12345678901234567890", "20-00-00"));

        service.processAccountRequest(evt);

        var captor = ArgumentCaptor.forClass(AccountOpenedEvent.class);
        verify(producer).publishOpened(captor.capture());
        var opened = captor.getValue();
        assertThat(opened.eventId()).isNotNull();
        assertThat(opened.accountNumber()).isEqualTo("GB12345678901234567890");
        assertThat(opened.sortCode()).isEqualTo("20-00-00");
        assertThat(opened.customerId()).isEqualTo(evt.customerId());
        assertThat(opened.sessionId()).isEqualTo(evt.sessionId());
    }

    @Test
    void processAccountRequest_coreBanking503_publishesFailedWithFailureReason() {
        var evt = event();
        var req = AccountRequest.create(evt.sessionId(), evt.correlationId(), evt.customerId());
        when(repository.findById(evt.sessionId())).thenReturn(Optional.empty());
        when(repository.save(any())).thenReturn(req);
        when(coreBankingClient.createAccount(any(), any(), any()))
                .thenThrow(new HttpServerErrorException(SERVICE_UNAVAILABLE, "Service Unavailable"));

        service.processAccountRequest(evt);

        var captor = ArgumentCaptor.forClass(AccountFailedEvent.class);
        verify(producer).publishFailed(captor.capture());
        var failed = captor.getValue();
        assertThat(failed.eventId()).isNotNull();
        assertThat(failed.sessionId()).isEqualTo(evt.sessionId());
        assertThat(failed.customerId()).isEqualTo(evt.customerId());
        assertThat(failed.failureReason()).isNotBlank();
        assertThat(failed.retryable()).isTrue();
        assertThat(failed.failedAt()).isNotNull();
    }

    @Test
    void processAccountRequest_idempotent_skipsIfAlreadyOpened() {
        var evt = event();
        var req = AccountRequest.create(evt.sessionId(), evt.correlationId(), evt.customerId());
        req.markOpened("GB99999999");
        when(repository.findById(evt.sessionId())).thenReturn(Optional.of(req));

        service.processAccountRequest(evt);

        verifyNoInteractions(coreBankingClient, producer);
    }
}
