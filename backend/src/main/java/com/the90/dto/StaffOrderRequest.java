package com.the90.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffOrderRequest {
    @NotNull
    private UUID sessionId;
    
    private String note;

    @NotEmpty
    @Valid
    private List<OrderRequest.OrderItemRequest> items;
}
