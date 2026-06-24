package com.the90.dto;

import com.the90.entity.OrderStatus;
import lombok.*;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDto {
    private UUID id;
    private UUID sessionId;
    private String tableNumber;
    private Long totalAmount;
    private OrderStatus status;
    private String note;
    private Instant createdAt;
    private List<OrderDetailDto> details;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class OrderDetailDto {
        private UUID id;
        private UUID productId;
        private String productName;
        private String productImageUrl;
        private Integer quantity;
        private Long unitPrice;
        private com.the90.entity.ItemStatus status;
        private String note;
    }
}
