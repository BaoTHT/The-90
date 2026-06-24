package com.the90.controller;

import com.the90.dto.OrderRequest;
import com.the90.dto.OrderResponse;
import com.the90.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(
            @RequestHeader("X-Session-Token") String sessionToken,
            @Valid @RequestBody OrderRequest orderRequest) {
        OrderResponse response = orderService.createOrder(orderRequest, sessionToken);
        return ResponseEntity.ok(response);
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getOrders(
            @RequestHeader("X-Session-Token") String sessionToken) {
        List<OrderResponse> response = orderService.getOrdersBySession(sessionToken);
        return ResponseEntity.ok(response);
    }
}
