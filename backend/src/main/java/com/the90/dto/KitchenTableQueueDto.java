package com.the90.dto;

import lombok.*;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class KitchenTableQueueDto {
    private Integer tableId;
    private String tableNumber;
    private List<OrderResponse.OrderDetailResponse> items;
}
