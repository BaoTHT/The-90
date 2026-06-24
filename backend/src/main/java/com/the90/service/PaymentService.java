package com.the90.service;

import com.the90.dto.TableDto;
import com.the90.dto.PaymentResponse;
import com.the90.entity.*;
import com.the90.repository.OrderRepository;
import com.the90.repository.RestaurantTableRepository;
import com.the90.repository.TableSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final TableSessionRepository tableSessionRepository;
    private final OrderRepository orderRepository;
    private final RestaurantTableRepository restaurantTableRepository;
    private final NotificationService notificationService;

    @Value("${app.vietqr.bank-code}")
    private String bankCode;

    @Value("${app.vietqr.account-no}")
    private String accountNo;

    @Value("${app.vietqr.account-name}")
    private String accountName;

    @Transactional
    public PaymentResponse requestPayment(String sessionToken) {
        TableSession session = tableSessionRepository.findBySessionToken(sessionToken)
                .orElseThrow(() -> new IllegalArgumentException("Invalid session token"));

        if (session.getStatus() != SessionStatus.ACTIVE && session.getStatus() != SessionStatus.WAITING_PAYMENT) {
            throw new IllegalStateException("Session is not in a payable state");
        }
        if (session.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalStateException("Session has expired");
        }

        // Sum up total from PENDING orders
        List<Order> orders = orderRepository.findBySessionIdOrderByCreatedAtDesc(session.getId());
        List<Order> pendingOrders = orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING)
                .toList();

        if (pendingOrders.isEmpty()) {
            throw new IllegalStateException("No pending orders found for this session");
        }

        long totalAmount = pendingOrders.stream()
                .mapToLong(Order::getTotalAmount)
                .sum();

        // Get the latest pending order to derive payment reference (first 8 chars of order UUID)
        Order latestOrder = pendingOrders.get(0);
        String shortOrderId = latestOrder.getId().toString().substring(0, 8);
        String paymentContent = ("THE90-" + shortOrderId).toUpperCase();

        // Generate VietQR URL: https://img.vietqr.io/image/{BANK_CODE}-{ACCOUNT_NO}-compact.png?amount={total}&addInfo={content}
        String encodedContent = URLEncoder.encode(paymentContent, StandardCharsets.UTF_8);
        String qrUrl = String.format("https://img.vietqr.io/image/%s-%s-compact.png?amount=%d&addInfo=%s",
                bankCode, accountNo, totalAmount, encodedContent);

        // Transition session and table to WAITING_PAYMENT
        session.setStatus(SessionStatus.WAITING_PAYMENT);
        tableSessionRepository.save(session);

        RestaurantTable table = session.getTable();
        table.setStatus(TableStatus.WAITING_PAYMENT);
        restaurantTableRepository.save(table);

        // Notify Staff using TableDto
        TableDto tableDto = TableDto.builder()
                .id(table.getId())
                .tableNumber(table.getTableNumber())
                .status(table.getStatus())
                .capacity(table.getCapacity())
                .build();
        notificationService.notifyStaffTableUpdate(tableDto);

        log.info("Payment requested for table {}. Total amount: {}, Content: {}", 
                table.getTableNumber(), totalAmount, paymentContent);

        return PaymentResponse.builder()
                .qrUrl(qrUrl)
                .totalAmount(totalAmount)
                .content(paymentContent)
                .orderId(latestOrder.getId())
                .build();
    }

    @Transactional(readOnly = true)
    public OrderStatus getPaymentStatus(java.util.UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));
        return order.getStatus();
    }

    @Transactional(readOnly = true)
    public String getTableQrUrl(Integer tableId) {
        RestaurantTable table = restaurantTableRepository.findById(tableId)
                .orElseThrow(() -> new IllegalArgumentException("Table not found"));

        TableSession session = tableSessionRepository.findAll().stream()
                .filter(s -> s.getTable().getId().equals(tableId) 
                        && (s.getStatus() == SessionStatus.ACTIVE || s.getStatus() == SessionStatus.WAITING_PAYMENT)
                        && s.getExpiresAt().isAfter(Instant.now()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("No active session found for this table"));

        List<Order> orders = orderRepository.findBySessionIdOrderByCreatedAtDesc(session.getId());
        List<Order> pendingOrders = orders.stream()
                .filter(o -> o.getStatus() == OrderStatus.PENDING)
                .toList();

        long totalAmount = pendingOrders.stream()
                .mapToLong(Order::getTotalAmount)
                .sum();

        String paymentContent;
        if (!pendingOrders.isEmpty()) {
            paymentContent = "THE90-" + pendingOrders.get(0).getId().toString().substring(0, 8).toUpperCase();
        } else {
            paymentContent = "THE90-T" + table.getTableNumber().toUpperCase();
        }

        String encodedContent = URLEncoder.encode(paymentContent, StandardCharsets.UTF_8);
        return String.format("https://img.vietqr.io/image/%s-%s-compact.png?amount=%d&addInfo=%s",
                bankCode, accountNo, totalAmount, encodedContent);
    }
}
