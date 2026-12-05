package com.moneyfesting.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.moneyfesting.backend.model.WatchlistItem;

public interface WatchlistRepository extends JpaRepository<WatchlistItem, Long> {
    List<WatchlistItem> findByUserIdOrderByIdAsc(Long userId);
    Optional<WatchlistItem> findByUserIdAndSymbol(Long userId, String symbol);
}
