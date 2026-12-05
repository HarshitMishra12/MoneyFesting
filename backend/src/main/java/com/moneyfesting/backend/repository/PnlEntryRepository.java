package com.moneyfesting.backend.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.moneyfesting.backend.model.PnlEntry;

public interface PnlEntryRepository extends JpaRepository<PnlEntry, Long> {
    List<PnlEntry> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);
}
