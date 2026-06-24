package com.the90.controller;

import com.the90.dto.ItemStatusRequest;
import com.the90.dto.KitchenTableQueueDto;
import com.the90.dto.OrderResponse;
import com.the90.service.OrderService;
import com.the90.entity.ItemStatus;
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
        
        ItemStatus status = statusRequest.getStatus();
        if (status != ItemStatus.COOKING && status != ItemStatus.SERVED && status != ItemStatus.CANCELLED) {
            throw new IllegalArgumentException("Kitchen can only update status to COOKING, SERVED, or CANCELLED");
        }
        
        OrderResponse response = orderService.updateOrderDetailStatus(detailId, status);
        return ResponseEntity.ok(response);
    }
}
