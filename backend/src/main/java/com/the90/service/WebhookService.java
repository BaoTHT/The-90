package com.the90.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.the90.dto.TableDto;
import com.the90.entity.*;
import com.the90.repository.OrderRepository;
import com.the90.repository.RestaurantTableRepository;
import com.the90.repository.TableSessionRepository;
import com.the90.repository.WebhookLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class WebhookService {

    private final WebhookLogRepository webhookLogRepository;
    private final OrderRepository orderRepository;
    private final TableSessionRepository tableSessionRepository;
    private final RestaurantTableRepository restaurantTableRepository;
    private final NotificationService notificationService;
    private final ObjectMapper objectMapper;

    @Value("${app.webhook.secret}")
    private String webhookSecret;

    @Value("${app.webhook.amount-mismatch-threshold:1000}")
    private long amountMismatchThreshold;

    @Transactional
    public void processBankingWebhook(String signature, String payloadBody) throws Exception {
        log.info("Received banking webhook with signature: {}", signature);

        // 1. Verify HMAC-SHA256 Signature
        if (!verifyHmacSha256(signature, payloadBody)) {
            log.error("Invalid Webhook Signature!");
            throw new SecurityException("Invalid webhook signature");
        }

        // 2. Parse Payload
        JsonNode root = objectMapper.readTree(payloadBody);
        
        // Flexible field extraction
        String eventId = extractField(root, "id", "eventId", "transactionId");
        long amount = extractLongField(root, "amountIn", "amount", "transferAmount");
        String content = extractField(root, "transactionContent", "content", "description", "body");

        if (eventId == null || content == null) {
            log.error("Webhook payload is missing required fields (id or content)");
            throw new IllegalArgumentException("Invalid webhook payload format");
        }

        // 3. Idempotency Check (Dedup)
        Optional<WebhookLog> existingLog = webhookLogRepository.findByEventId(eventId);
        if (existingLog.isPresent()) {
            log.warn("Duplicate webhook event received: {}. Skipping.", eventId);
            return;
        }

        // 4. Parse content for Order ID (e.g. THE90-a1b2c3d4)
        String orderIdPrefix = "THE90-";
        int index = content.toUpperCase().indexOf(orderIdPrefix);
        if (index == -1) {
            log.warn("Webhook transaction description does not contain reference: {}. Logged as FAILED.", content);
            saveFailedLog(eventId, amount, payloadBody, WebhookStatus.FAILED, null);
            return;
        }

        // Extract 8 chars after THE90-
        String shortOrderId = content.substring(index + orderIdPrefix.length());
        if (shortOrderId.length() > 8) {
            shortOrderId = shortOrderId.substring(0, 8);
        }
        shortOrderId = shortOrderId.toLowerCase();

        List<Order> matchingOrders = orderRepository.findByShortId(shortOrderId);
        if (matchingOrders.isEmpty()) {
            log.error("No matching order found for short ID prefix: {}", shortOrderId);
            saveFailedLog(eventId, amount, payloadBody, WebhookStatus.FAILED, null);
            return;
        }

        // Use the latest order that matches
        Order order = matchingOrders.get(0);
        TableSession session = order.getSession();
        RestaurantTable table = session.getTable();

        // 5. Compare amount
        long expectedAmount = order.getTotalAmount();
        long diff = Math.abs(expectedAmount - amount);

        if (diff > amountMismatchThreshold) {
            log.warn("Payment amount mismatch! Expected: {}, Received: {} (Diff: {})", expectedAmount, amount, diff);
            
            // Save webhook log as AMOUNT_MISMATCH
            saveWebhookLog(eventId, amount, payloadBody, WebhookStatus.AMOUNT_MISMATCH, order);
            
            // Alert staff
            TableDto tableDto = TableDto.builder()
                    .id(table.getId())
                    .tableNumber(table.getTableNumber())
                    .status(table.getStatus())
                    .capacity(table.getCapacity())
                    .build();
            notificationService.notifyStaffTableUpdate(tableDto);
            
            return;
        }

        // 6. Payment Succeeded: Process order completion
        // Update Order status to PAID
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(Instant.now());
        orderRepository.save(order);

        // Update Session status to CLOSED
        session.setStatus(SessionStatus.CLOSED);
        session.setClosedAt(Instant.now());
        tableSessionRepository.save(session);

        // Reset Table status to EMPTY
        table.setStatus(TableStatus.EMPTY);
        restaurantTableRepository.save(table);

        // Save webhook log as PROCESSED
        saveWebhookLog(eventId, amount, payloadBody, WebhookStatus.PROCESSED, order);

        // 7. Broadcast events
        // Notify guest privately
        notificationService.notifyCustomerPaymentResult(session.getSessionToken(), true);
        // Notify staff payment completed
        int tableNum = 0;
        try {
            tableNum = Integer.parseInt(table.getTableNumber().replaceAll("\\D+", ""));
        } catch (Exception e) {
            log.warn("Failed to parse table number to integer: {}", table.getTableNumber());
        }
        notificationService.notifyStaffPaymentDone(tableNum);
        // Notify staff table status updated
        TableDto tableDto = TableDto.builder()
                .id(table.getId())
                .tableNumber(table.getTableNumber())
                .status(table.getStatus())
                .capacity(table.getCapacity())
                .build();
        notificationService.notifyStaffTableUpdate(tableDto);

        log.info("Successfully processed payment webhook for table {}. Order {} status is now PAID.", 
                table.getTableNumber(), order.getId());
    }

    private void saveWebhookLog(String eventId, long amount, String rawPayload, WebhookStatus status, Order order) {
        WebhookLog log = WebhookLog.builder()
                .eventId(eventId)
                .amount(amount)
                .rawPayload(rawPayload)
                .status(status)
                .order(order)
                .build();
        webhookLogRepository.save(log);
    }

    private void saveFailedLog(String eventId, long amount, String rawPayload, WebhookStatus status, Order order) {
        saveWebhookLog(eventId, amount, rawPayload, status, order);
        log.error("Failed processing webhook event: {}", eventId);
    }

    private boolean verifyHmacSha256(String signatureHeader, String payload) {
        try {
            Mac sha256HMAC = Mac.getInstance("HmacSHA256");
            SecretKeySpec secretKey = new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            sha256HMAC.init(secretKey);
            byte[] hashBytes = sha256HMAC.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            
            // Convert to Hex
            StringBuilder hexString = new StringBuilder();
            for (byte b : hashBytes) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            
            return hexString.toString().equalsIgnoreCase(signatureHeader);
        } catch (Exception e) {
            log.error("Failed to verify HMAC SHA256", e);
            return false;
        }
    }

    private String extractField(JsonNode root, String... fieldNames) {
        for (String field : fieldNames) {
            if (root.has(field) && !root.get(field).isNull()) {
                return root.get(field).asText();
            }
        }
        return null;
    }

    private long extractLongField(JsonNode root, String... fieldNames) {
        for (String field : fieldNames) {
            if (root.has(field) && !root.get(field).isNull()) {
                return root.get(field).asLong();
            }
        }
        return 0L;
    }

    @Transactional
    public void confirmManual(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Order not found"));

        if (order.getStatus() == OrderStatus.PAID) {
            log.warn("Order {} is already PAID. Skipping manual confirmation.", orderId);
            return;
        }

        TableSession session = order.getSession();
        RestaurantTable table = session.getTable();

        // 1. Update Order status to PAID
        order.setStatus(OrderStatus.PAID);
        order.setPaidAt(Instant.now());
        order.setPaymentMethod("CASH");
        orderRepository.save(order);

        // 2. Update Session status to CLOSED
        session.setStatus(SessionStatus.CLOSED);
        session.setClosedAt(Instant.now());
        tableSessionRepository.save(session);

        // 3. Reset Table status to EMPTY
        table.setStatus(TableStatus.EMPTY);
        restaurantTableRepository.save(table);

        // 4. Save Webhook Log for manual cash transaction
        saveWebhookLog("MANUAL-" + UUID.randomUUID().toString().substring(0, 8), 
                order.getTotalAmount(), "{\"manual\": true}", WebhookStatus.PROCESSED, order);

        // 5. Broadcast events
        // Guest: notify client payment result is success
        notificationService.notifyCustomerPaymentResult(session.getSessionToken(), true);
        
        // Staff: notify payment completed
        int tableNum = 0;
        try {
            tableNum = Integer.parseInt(table.getTableNumber().replaceAll("\\D+", ""));
        } catch (Exception e) {
            log.warn("Failed to parse table number to integer: {}", table.getTableNumber());
        }
        notificationService.notifyStaffPaymentDone(tableNum);
        
        // Staff: notify table status updated
        TableDto tableDto = TableDto.builder()
                .id(table.getId())
                .tableNumber(table.getTableNumber())
                .status(table.getStatus())
                .capacity(table.getCapacity())
                .build();
        notificationService.notifyStaffTableUpdate(tableDto);

        log.info("Successfully confirmed manual cash payment for table {}. Order {} status is now PAID.", 
                table.getTableNumber(), order.getId());
    }
}
