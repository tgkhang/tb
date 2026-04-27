package com.digitalbank.account.infrastructure.persistence;

import com.digitalbank.account.domain.AccountRequest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AccountRequestRepository extends JpaRepository<AccountRequest, UUID> {}
