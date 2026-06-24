package com.the90.dto;

import com.the90.entity.ItemStatus;
import com.the90.entity.OrderStatus;
import com.the90.entity.ToppingOption;
import lombok.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderResponse {
    private UUID id;
    private UUID sessionId;
    private String tableNumber;
    private Long totalAmount;
    private OrderStatus status;
    private String paymentMethod;
    private String note;
    private Instant createdAt;
    private List<OrderDetailResponse> details;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class OrderDetailResponse {
        private UUID id;
        private UUID productId;
        private String productName;
        private String productImageUrl;
        private Integer quantity;
        private Long unitPrice;
        private List<ToppingOption> toppings;
        private ItemStatus status;
        private String note;
    }
}
