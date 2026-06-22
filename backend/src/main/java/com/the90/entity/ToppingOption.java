package com.the90.entity;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ToppingOption {
    private String name;
    private Long price;
}
