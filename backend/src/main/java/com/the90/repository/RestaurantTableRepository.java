package com.the90.repository;

import com.the90.entity.RestaurantTable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RestaurantTableRepository extends JpaRepository<RestaurantTable, Integer> {
    Optional<RestaurantTable> findByQrToken(String qrToken);
    Optional<RestaurantTable> findByTableNumber(String tableNumber);
}
