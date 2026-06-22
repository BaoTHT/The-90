package com.the90.service;

import com.the90.dto.PaymentResponse;
import com.the90.entity.*;
import com.the90.repository.OrderRepository;
import com.the90.repository.RestaurantTableRepository;
import com.the90.repository.TableSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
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
    private final SimpMessagingTemplate messagingTemplate;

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
        String paymentContent = "THE90-" + shortOrderId;

        // Generate VietQR URL: https://img.vietqr.io/image/<BANK_ID>-<ACCOUNT_NO>-<TEMPLATE>.png?amount=<AMOUNT>&addInfo=<DESCRIPTION>&accountName=<ACCOUNT_NAME>
        String encodedAccountName = URLEncoder.encode(accountName, StandardCharsets.UTF_8);
        String encodedContent = URLEncoder.encode(paymentContent, StandardCharsets.UTF_8);
        String qrUrl = String.format("https://img.vietqr.io/image/%s-%s-compact2.png?amount=%d&addInfo=%s&accountName=%s",
                bankCode, accountNo, totalAmount, encodedContent, encodedAccountName);

        // Transition session and table to WAITING_PAYMENT
        session.setStatus(SessionStatus.WAITING_PAYMENT);
        tableSessionRepository.save(session);

        RestaurantTable table = session.getTable();
        table.setStatus(TableStatus.WAITING_PAYMENT);
        restaurantTableRepository.save(table);

        // Notify Staff
        messagingTemplate.convertAndSend("/topic/staff/table-update", "Table " + table.getTableNumber() + " requested payment");

        log.info("Payment requested for table {}. Total amount: {}, Content: {}", 
                table.getTableNumber(), totalAmount, paymentContent);

        return PaymentResponse.builder()
                .qrUrl(qrUrl)
                .amount(totalAmount)
                .paymentContent(paymentContent)
                .orderId(latestOrder.getId())
                .build();
    }
}
