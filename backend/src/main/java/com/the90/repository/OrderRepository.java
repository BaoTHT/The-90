package com.the90.repository;

import com.the90.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface OrderRepository extends JpaRepository<Order, UUID> {
    List<Order> findBySessionIdOrderByCreatedAtDesc(UUID sessionId);
    List<Order> findBySessionSessionTokenOrderByCreatedAtDesc(String sessionToken);

    @org.springframework.data.jpa.repository.Query("SELECT o FROM Order o WHERE CAST(o.id AS string) LIKE :prefix%")
    List<Order> findByShortId(@org.springframework.data.repository.query.Param("prefix") String prefix);

    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status = com.the90.entity.OrderStatus.PAID")
    Long getTotalRevenue();
}
