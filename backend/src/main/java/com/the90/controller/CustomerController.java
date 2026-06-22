package com.the90.controller;

import com.the90.dto.OrderRequest;
import com.the90.dto.OrderResponse;
import com.the90.dto.PaymentResponse;
import com.the90.entity.Category;
import com.the90.entity.Product;
import com.the90.repository.CategoryRepository;
import com.the90.repository.ProductRepository;
import com.the90.service.OrderService;
import com.the90.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/customer")
@RequiredArgsConstructor
public class CustomerController {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final OrderService orderService;
    private final PaymentService paymentService;

    @GetMapping("/categories")
    public ResponseEntity<List<Category>> getCategories() {
        return ResponseEntity.ok(categoryRepository.findAllByIsActiveTrueOrderByDisplayOrderAsc());
    }

    @GetMapping("/products")
    public ResponseEntity<List<Product>> getProducts(@RequestParam(value = "categoryId", required = false) Integer categoryId) {
        if (categoryId != null) {
            return ResponseEntity.ok(productRepository.findByCategoryIdAndIsAvailableTrueOrderByDisplayOrderAsc(categoryId));
        }
        return ResponseEntity.ok(productRepository.findAllByIsAvailableTrueOrderByDisplayOrderAsc());
    }

    @GetMapping("/orders")
    public ResponseEntity<List<OrderResponse>> getOrders(Principal principal) {
        String sessionToken = principal.getName();
        return ResponseEntity.ok(orderService.getOrdersBySession(sessionToken));
    }

    @PostMapping("/orders")
    public ResponseEntity<OrderResponse> placeOrder(@Valid @RequestBody OrderRequest orderRequest, Principal principal) {
        String sessionToken = principal.getName();
        OrderResponse response = orderService.createOrder(orderRequest, sessionToken);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/payment-request")
    public ResponseEntity<PaymentResponse> requestPayment(Principal principal) {
        String sessionToken = principal.getName();
        PaymentResponse response = paymentService.requestPayment(sessionToken);
        return ResponseEntity.ok(response);
    }
}
