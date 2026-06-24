package com.the90.dto;

import com.the90.entity.ItemStatus;
import lombok.*;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ItemStatusDto {
    private UUID orderDetailId;
    private UUID orderId;
    private String productName;
    private ItemStatus status;
}
