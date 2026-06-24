package com.the90.controller.admin;

import com.the90.entity.RestaurantTable;
import com.the90.repository.RestaurantTableRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/admin/tables")
@RequiredArgsConstructor
@Slf4j
public class TableController {

    private final RestaurantTableRepository restaurantTableRepository;

    @GetMapping
    public ResponseEntity<List<RestaurantTable>> getAllTables() {
        return ResponseEntity.ok(restaurantTableRepository.findAll());
    }

    @GetMapping("/{id}")
    public ResponseEntity<RestaurantTable> getTableById(@PathVariable("id") Integer id) {
        RestaurantTable table = restaurantTableRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Table not found"));
        return ResponseEntity.ok(table);
    }

    @PostMapping
    public ResponseEntity<RestaurantTable> createTable(@RequestBody RestaurantTable table) {
        if (table.getQrToken() == null || table.getQrToken().isEmpty()) {
            table.setQrToken(UUID.randomUUID().toString());
        }
        return ResponseEntity.ok(restaurantTableRepository.save(table));
    }

    @PutMapping("/{id}")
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

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteTable(@PathVariable("id") Integer id) {
        restaurantTableRepository.deleteById(id);
        return ResponseEntity.ok(Map.of("message", "Table deleted successfully"));
    }

    @PostMapping("/{id}/regenerate-qr")
    public ResponseEntity<RestaurantTable> regenerateQrToken(@PathVariable("id") Integer id) {
        RestaurantTable table = restaurantTableRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Table not found"));

        table.setQrToken(UUID.randomUUID().toString());
        return ResponseEntity.ok(restaurantTableRepository.save(table));
    }

    @PatchMapping("/{id}/position")
    public ResponseEntity<RestaurantTable> updatePosition(
            @PathVariable("id") Integer id,
            @RequestBody Map<String, Integer> position) {
        RestaurantTable table = restaurantTableRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Table not found"));

        if (position.containsKey("x")) {
            table.setPositionX(position.get("x"));
        }
        if (position.containsKey("y")) {
            table.setPositionY(position.get("y"));
        }

        return ResponseEntity.ok(restaurantTableRepository.save(table));
    }
}
