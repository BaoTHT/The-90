package com.the90.dto;

import lombok.*;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MenuCategoryDto {
    private Integer id;
    private String name;
    private Integer displayOrder;
    private List<MenuProductDto> products;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MenuProductDto {
        private UUID id;
        private String name;
        private Long price;
        private String imageUrl;
        private List<com.the90.entity.ToppingOption> toppingOptions;
        private String description;
        private Integer displayOrder;
    }
}
