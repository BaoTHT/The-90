package com.the90.controller;

import com.the90.dto.PaymentResponse;
import com.the90.entity.OrderStatus;
import com.the90.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/payment")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/request")
    public ResponseEntity<PaymentResponse> requestPayment(
            @RequestHeader("X-Session-Token") String sessionToken) {
        PaymentResponse response = paymentService.requestPayment(sessionToken);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/status/{orderId}")
    public ResponseEntity<Map<String, String>> getPaymentStatus(
            @PathVariable("orderId") UUID orderId) {
        OrderStatus status = paymentService.getPaymentStatus(orderId);
        return ResponseEntity.ok(Map.of("status", status.name()));
    }
}
