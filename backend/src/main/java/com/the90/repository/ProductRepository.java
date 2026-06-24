package com.the90.repository;

import com.the90.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.UUID;

@Repository
public interface ProductRepository extends JpaRepository<Product, UUID> {
    List<Product> findAllByIsAvailableTrueOrderByDisplayOrderAsc();
    List<Product> findByCategoryIdAndIsAvailableTrueOrderByDisplayOrderAsc(Integer categoryId);
}
