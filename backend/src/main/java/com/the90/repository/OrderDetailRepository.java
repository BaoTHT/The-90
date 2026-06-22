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
}
