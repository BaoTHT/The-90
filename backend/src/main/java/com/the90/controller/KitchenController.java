package com.the90.controller;

import com.the90.dto.ItemStatusRequest;
import com.the90.dto.KitchenTableQueueDto;
import com.the90.dto.OrderResponse;
import com.the90.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/kitchen")
@RequiredArgsConstructor
public class KitchenController {

    private final OrderService orderService;

    @GetMapping("/orders")
    public ResponseEntity<List<KitchenTableQueueDto>> getKitchenQueue() {
        return ResponseEntity.ok(orderService.getKitchenQueueGrouped());
    }

    @PatchMapping("/item/{id}/status")
    public ResponseEntity<OrderResponse> updateItemStatus(
            @PathVariable("id") UUID detailId,
            @RequestBody ItemStatusRequest statusRequest) {
        
        OrderResponse response = orderService.updateOrderDetailStatus(detailId, statusRequest.getStatus());
        return ResponseEntity.ok(response);
    }
}
