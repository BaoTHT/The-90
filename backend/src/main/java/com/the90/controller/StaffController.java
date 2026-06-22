package com.the90.controller;

import com.the90.dto.*;
import com.the90.service.OrderService;
import com.the90.service.PaymentService;
import com.the90.service.SessionService;
import com.the90.service.WebhookService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/staff")
@RequiredArgsConstructor
public class StaffController {

    private final SessionService sessionService;
    private final OrderService orderService;
    private final PaymentService paymentService;
    private final WebhookService webhookService;

    @GetMapping("/tables")
    public ResponseEntity<List<StaffTableResponse>> getTables() {
        return ResponseEntity.ok(sessionService.getStaffTables());
    }

    @GetMapping("/orders/active")
    public ResponseEntity<List<OrderResponse>> getActiveOrders() {
        return ResponseEntity.ok(orderService.getActiveOrders());
    }

    @PostMapping("/orders")
    public ResponseEntity<OrderResponse> placeOrderOnBehalf(@Valid @RequestBody StaffOrderRequest request) {
        OrderResponse response = orderService.createOrderOnBehalf(request);
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/order-detail/{id}/status")
    public ResponseEntity<OrderResponse> updateOrderDetailStatus(
            @PathVariable("id") UUID detailId,
            @RequestBody ItemStatusRequest statusRequest) {
        OrderResponse response = orderService.updateOrderDetailStatus(detailId, statusRequest.getStatus());
        return ResponseEntity.ok(response);
    }

    @DeleteMapping("/order-detail/{id}")
    public ResponseEntity<Map<String, String>> deleteOrderDetail(@PathVariable("id") UUID detailId) {
        orderService.deleteOrderDetail(detailId);
        return ResponseEntity.ok(Map.of("message", "Order detail deleted successfully"));
    }

    @PostMapping("/payment/manual/{orderId}")
    public ResponseEntity<Map<String, String>> confirmManualPayment(@PathVariable("orderId") UUID orderId) {
        webhookService.confirmManual(orderId);
        return ResponseEntity.ok(Map.of("message", "Manual cash payment confirmed successfully"));
    }

    @GetMapping("/qr/{tableId}")
    public ResponseEntity<Map<String, String>> getTableQr(@PathVariable("tableId") Integer tableId) {
        String qrUrl = paymentService.getTableQrUrl(tableId);
        return ResponseEntity.ok(Map.of("qrUrl", qrUrl));
    }

    @PostMapping("/sessions/{id}/close")
    public ResponseEntity<?> closeSession(@PathVariable("id") UUID sessionId) {
        sessionService.closeSession(sessionId);
        return ResponseEntity.ok(Map.of("message", "Session closed successfully"));
    }

    @PutMapping("/order-detail/{id}/quantity")
    public ResponseEntity<OrderResponse> updateQuantity(
            @PathVariable("id") UUID detailId,
            @Valid @RequestBody QuantityRequest quantityRequest) {
        OrderResponse response = orderService.updateOrderDetailQuantity(detailId, quantityRequest.getQuantity());
        return ResponseEntity.ok(response);
    }
}
