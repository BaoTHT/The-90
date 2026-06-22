package com.the90.controller;

import com.the90.dto.OrderResponse;
import com.the90.dto.QuantityRequest;
import com.the90.entity.RestaurantTable;
import com.the90.repository.RestaurantTableRepository;
import com.the90.service.OrderService;
import com.the90.service.SessionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffController {

    private final RestaurantTableRepository restaurantTableRepository;
    private final SessionService sessionService;
    private final OrderService orderService;

    @GetMapping("/tables")
    public ResponseEntity<List<RestaurantTable>> getTables() {
        List<RestaurantTable> tables = restaurantTableRepository.findAll(Sort.by(Sort.Direction.ASC, "tableNumber"));
        return ResponseEntity.ok(tables);
    }

    @PostMapping("/sessions/{id}/close")
    public ResponseEntity<?> closeSession(@PathVariable("id") UUID sessionId) {
        sessionService.closeSession(sessionId);
        return ResponseEntity.ok("Session closed successfully");
    }

    @PutMapping("/order-detail/{id}/quantity")
    public ResponseEntity<OrderResponse> updateQuantity(
            @PathVariable("id") UUID detailId,
            @Valid @RequestBody QuantityRequest quantityRequest) {
        
        OrderResponse response = orderService.updateOrderDetailQuantity(detailId, quantityRequest.getQuantity());
        return ResponseEntity.ok(response);
    }
}
