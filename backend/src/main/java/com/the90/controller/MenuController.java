package com.the90.controller;

import com.the90.dto.MenuCategoryDto;
import com.the90.entity.Category;
import com.the90.entity.Product;
import com.the90.repository.CategoryRepository;
import com.the90.repository.ProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/menu")
@RequiredArgsConstructor
public class MenuController {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    @GetMapping
    public ResponseEntity<List<MenuCategoryDto>> getMenu() {
        List<Category> categories = categoryRepository.findAllByIsActiveTrueOrderByDisplayOrderAsc();
        List<MenuCategoryDto> menu = new ArrayList<>();

        for (Category cat : categories) {
            List<Product> products = productRepository.findByCategoryIdAndIsAvailableTrueOrderByDisplayOrderAsc(cat.getId());
            
            List<MenuCategoryDto.MenuProductDto> productDtos = products.stream()
                    .map(p -> MenuCategoryDto.MenuProductDto.builder()
                            .id(p.getId())
                            .name(p.getName())
                            .price(p.getPrice())
                            .imageUrl(p.getImageUrl())
                            .toppingOptions(p.getToppingOptions())
                            .description(p.getDescription())
                            .displayOrder(p.getDisplayOrder())
                            .build())
                    .toList();

            menu.add(MenuCategoryDto.builder()
                    .id(cat.getId())
                    .name(cat.getName())
                    .displayOrder(cat.getDisplayOrder())
                    .products(productDtos)
                    .build());
        }

        return ResponseEntity.ok(menu);
    }
}
