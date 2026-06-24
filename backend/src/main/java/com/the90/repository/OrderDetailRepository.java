package com.the90.repository;

import com.the90.entity.OrderDetail;
import com.the90.entity.ItemStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface OrderDetailRepository extends JpaRepository<OrderDetail, UUID> {
    
    List<OrderDetail> findByOrderId(UUID orderId);
    
    List<OrderDetail> findByStatusIn(List<ItemStatus> statuses);
    
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT od FROM OrderDetail od WHERE od.id = :id")
    Optional<OrderDetail> findByIdForUpdate(@Param("id") UUID id);

    @Query(value = 
        "SELECT CAST(p.id AS varchar) as id, p.name as name, p.price as price, p.image_url as imageUrl, COUNT(od.id) as orderCount, SUM(od.quantity) as quantitySold " +
        "FROM order_details od " +
        "JOIN orders o ON od.order_id = o.id " +
        "JOIN products p ON od.product_id = p.id " +
        "WHERE (CAST(:from AS timestamp) IS NULL OR o.created_at >= :from) " +
        "  AND (CAST(:to AS timestamp) IS NULL OR o.created_at <= :to) " +
        "GROUP BY p.id, p.name, p.price, p.image_url " +
        "ORDER BY COUNT(od.id) DESC " +
        "LIMIT :limit", nativeQuery = true)
    List<com.the90.dto.TopProductProjection> getTopProductsReport(
            @Param("limit") int limit,
            @Param("from") java.time.Instant from,
            @Param("to") java.time.Instant to);
}
