package com.the90.dto;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class QuantityRequest {
    @Min(1)
    private Integer quantity;
}
