package com.the90.dto;

import lombok.*;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentResponse {
    private String qrUrl;
    private Long amount;
    private String paymentContent;
    private UUID orderId;
}
