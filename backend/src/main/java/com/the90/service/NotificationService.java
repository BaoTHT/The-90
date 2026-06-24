package com.the90.service;

import com.the90.dto.ItemStatusDto;
import com.the90.dto.OrderDto;
import com.the90.dto.TableDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final SimpMessagingTemplate messagingTemplate;

    public void notifyKitchenNewOrder(OrderDto order) {
        String destination = "/topic/kitchen/new-order";
        log.info("Sending real-time notification for new order {} to {}", order.getId(), destination);
        messagingTemplate.convertAndSend(destination, order);
    }

    public void notifyStaffTableUpdate(TableDto table) {
        String destination = "/topic/staff/table-update";
        log.info("Sending real-time notification for table {} status update to {}", table.getTableNumber(), destination);
        messagingTemplate.convertAndSend(destination, table);
    }

    public void notifyStaffPaymentDone(int tableNumber) {
        String destination = "/topic/staff/payment-done";
        log.info("Sending real-time notification for table {} payment completed to {}", tableNumber, destination);
        messagingTemplate.convertAndSend(destination, tableNumber);
    }

    public void notifyCustomerItemStatus(String sessionToken, ItemStatusDto dto) {
        String destination = "/user/" + sessionToken + "/order-status";
        log.info("Sending real-time notification for item status to guest session {} via {}", sessionToken, destination);
        messagingTemplate.convertAndSend(destination, dto);
    }

    public void notifyCustomerPaymentResult(String sessionToken, boolean success) {
        String destination = "/user/" + sessionToken + "/payment-result";
        log.info("Sending real-time notification for payment result to guest session {} via {}", sessionToken, destination);
        messagingTemplate.convertAndSend(destination, success);
    }

    public void notifyCustomerSessionExpired(String sessionToken) {
        String destination = "/user/" + sessionToken + "/queue/session-expired";
        log.info("Sending session expired notification to guest session {} via {}", sessionToken, destination);
        messagingTemplate.convertAndSend(destination, "Session Expired");
    }

    public void notifyMenuUpdate() {
        String destination = "/topic/menu-update";
        log.info("Sending real-time notification for menu update to {}", destination);
        messagingTemplate.convertAndSend(destination, "Menu Updated");
    }
}
