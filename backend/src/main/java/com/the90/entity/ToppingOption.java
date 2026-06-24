package com.the90.entity;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ToppingOption {
    private String name;
    private Long price;
}
