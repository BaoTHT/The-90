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

    @org.springframework.data.jpa.repository.Query(value = 
        "SELECT " +
        "  CASE " +
        "    WHEN :groupBy = 'day' THEN DATE_TRUNC('day', o.paid_at) " +
        "    WHEN :groupBy = 'week' THEN DATE_TRUNC('week', o.paid_at) " +
        "    ELSE DATE_TRUNC('month', o.paid_at) " +
        "  END AS period, " +
        "  SUM(o.total_amount) AS revenue " +
        "FROM orders o " +
        "WHERE o.status = 'PAID' " +
        "  AND (CAST(:from AS timestamp) IS NULL OR o.paid_at >= :from) " +
        "  AND (CAST(:to AS timestamp) IS NULL OR o.paid_at <= :to) " +
        "GROUP BY " +
        "  CASE " +
        "    WHEN :groupBy = 'day' THEN DATE_TRUNC('day', o.paid_at) " +
        "    WHEN :groupBy = 'week' THEN DATE_TRUNC('week', o.paid_at) " +
        "    ELSE DATE_TRUNC('month', o.paid_at) " +
        "  END " +
        "ORDER BY period ASC", nativeQuery = true)
    List<com.the90.dto.RevenueReportProjection> getRevenueReport(
            @org.springframework.data.repository.query.Param("groupBy") String groupBy,
            @org.springframework.data.repository.query.Param("from") java.time.Instant from,
            @org.springframework.data.repository.query.Param("to") java.time.Instant to);

    @org.springframework.data.jpa.repository.Query(value = 
        "SELECT EXTRACT(HOUR FROM o.created_at) AS hour, COUNT(o.id) AS orderCount, SUM(o.total_amount) AS totalAmount " +
        "FROM orders o " +
        "GROUP BY EXTRACT(HOUR FROM o.created_at) " +
        "ORDER BY hour ASC", nativeQuery = true)
    List<com.the90.dto.PeakHourProjection> getPeakHoursReport();
}
