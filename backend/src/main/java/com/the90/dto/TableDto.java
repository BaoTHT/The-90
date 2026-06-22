package com.the90.dto;

import com.the90.entity.TableStatus;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TableDto {
    private Integer id;
    private String tableNumber;
    private TableStatus status;
    private Integer capacity;
}
