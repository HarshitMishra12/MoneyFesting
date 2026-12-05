package com.moneyfesting.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.moneyfesting.backend.model.FundTransaction;

public interface FundTransactionRepository extends JpaRepository<FundTransaction, Long> {
    List<FundTransaction> findTop50ByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
