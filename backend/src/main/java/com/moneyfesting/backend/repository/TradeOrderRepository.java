package com.moneyfesting.backend.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.moneyfesting.backend.model.OrderStatus;
import com.moneyfesting.backend.model.TradeOrder;

public interface TradeOrderRepository extends JpaRepository<TradeOrder, Long> {
    List<TradeOrder> findTop200ByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    List<TradeOrder> findByStatus(OrderStatus status);
    Optional<TradeOrder> findByIdAndUserId(Long id, Long userId);
}
