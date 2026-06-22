package com.the90.controller;

import com.the90.entity.*;
import com.the90.repository.*;
import com.the90.service.CloudinaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class AdminController {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final RestaurantTableRepository restaurantTableRepository;
    private final OrderRepository orderRepository;
    private final PasswordEncoder passwordEncoder;
    private final CloudinaryService cloudinaryService;

    // --- REVENUE REPORTS ---
    @GetMapping("/revenue")
    public ResponseEntity<Long> getRevenue() {
        return ResponseEntity.ok(orderRepository.getTotalRevenue());
    }

    // --- IMAGE UPLOAD ---
    @PostMapping("/upload")
    public ResponseEntity<String> uploadImage(@RequestParam("file") MultipartFile file) {
        String url = cloudinaryService.uploadImage(file);
        return ResponseEntity.ok(url);
    }

    // --- USER CRUD ---
    @GetMapping("/users")
    public ResponseEntity<List<User>> getUsers() {
        return ResponseEntity.ok(userRepository.findAll());
    }

    @PostMapping("/users")
    public ResponseEntity<User> createUser(@RequestBody User user) {
        user.setPasswordHash(passwordEncoder.encode(user.getPasswordHash()));
        return ResponseEntity.ok(userRepository.save(user));
    }

    @PutMapping("/users/{id}")
    public ResponseEntity<User> updateUser(@PathVariable("id") UUID id, @RequestBody User userDetails) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        
        user.setFullName(userDetails.getFullName());
        user.setRole(userDetails.getRole());
        user.setIsActive(userDetails.getIsActive());
        
        if (userDetails.getPasswordHash() != null && !userDetails.getPasswordHash().isEmpty()) {
            user.setPasswordHash(passwordEncoder.encode(userDetails.getPasswordHash()));
        }
        
        return ResponseEntity.ok(userRepository.save(user));
    }

    @DeleteMapping("/users/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable("id") UUID id) {
        userRepository.deleteById(id);
        return ResponseEntity.ok("User deleted");
    }

    // --- PRODUCT CRUD ---
    @GetMapping("/products")
    public ResponseEntity<List<Product>> getProducts() {
        return ResponseEntity.ok(productRepository.findAll());
    }

    @PostMapping("/products")
    public ResponseEntity<Product> createProduct(@RequestBody Product product) {
        return ResponseEntity.ok(productRepository.save(product));
    }

    @PutMapping("/products/{id}")
    public ResponseEntity<Product> updateProduct(@PathVariable("id") UUID id, @RequestBody Product productDetails) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Product not found"));

        product.setName(productDetails.getName());
        product.setCategory(productDetails.getCategory());
        product.setPrice(productDetails.getPrice());
        product.setImageUrl(productDetails.getImageUrl());
        product.setToppingOptions(productDetails.getToppingOptions());
        product.setIsAvailable(productDetails.getIsAvailable());
        product.setDisplayOrder(productDetails.getDisplayOrder());
        product.setDescription(productDetails.getDescription());

        return ResponseEntity.ok(productRepository.save(product));
    }

    @DeleteMapping("/products/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable("id") UUID id) {
        productRepository.deleteById(id);
        return ResponseEntity.ok("Product deleted");
    }

    // --- CATEGORY CRUD ---
    @GetMapping("/categories")
    public ResponseEntity<List<Category>> getCategories() {
        return ResponseEntity.ok(categoryRepository.findAll());
    }

    @PostMapping("/categories")
    public ResponseEntity<Category> createCategory(@RequestBody Category category) {
        return ResponseEntity.ok(categoryRepository.save(category));
    }

    @PutMapping("/categories/{id}")
    public ResponseEntity<Category> updateCategory(@PathVariable("id") Integer id, @RequestBody Category catDetails) {
        Category category = categoryRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Category not found"));

        category.setName(catDetails.getName());
        category.setDisplayOrder(catDetails.getDisplayOrder());
        category.setIsActive(catDetails.getIsActive());

        return ResponseEntity.ok(categoryRepository.save(category));
    }

    @DeleteMapping("/categories/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable("id") Integer id) {
        categoryRepository.deleteById(id);
        return ResponseEntity.ok("Category deleted");
    }

    // --- TABLE CRUD ---
    @GetMapping("/tables")
    public ResponseEntity<List<RestaurantTable>> getTables() {
        return ResponseEntity.ok(restaurantTableRepository.findAll());
    }

    @PostMapping("/tables")
    public ResponseEntity<RestaurantTable> createTable(@RequestBody RestaurantTable table) {
        return ResponseEntity.ok(restaurantTableRepository.save(table));
    }

    @PutMapping("/tables/{id}")
    public ResponseEntity<RestaurantTable> updateTable(@PathVariable("id") Integer id, @RequestBody RestaurantTable tableDetails) {
        RestaurantTable table = restaurantTableRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Table not found"));

        table.setTableNumber(tableDetails.getTableNumber());
        table.setCapacity(tableDetails.getCapacity());
        table.setQrToken(tableDetails.getQrToken());
        table.setPositionX(tableDetails.getPositionX());
        table.setPositionY(tableDetails.getPositionY());
        table.setStatus(tableDetails.getStatus());

        return ResponseEntity.ok(restaurantTableRepository.save(table));
    }

    @DeleteMapping("/tables/{id}")
    public ResponseEntity<?> deleteTable(@PathVariable("id") Integer id) {
        restaurantTableRepository.deleteById(id);
        return ResponseEntity.ok("Table deleted");
    }
}
