package com.the90.controller.admin;

import com.the90.dto.PeakHourProjection;
import com.the90.dto.RevenueReportProjection;
import com.the90.dto.TopProductProjection;
import com.the90.entity.WebhookLog;
import com.the90.entity.WebhookStatus;
import com.the90.repository.OrderDetailRepository;
import com.the90.repository.OrderRepository;
import com.the90.repository.WebhookLogRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Slf4j
public class ReportController {

    private final OrderRepository orderRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final WebhookLogRepository webhookLogRepository;

    @GetMapping("/reports/revenue")
    public ResponseEntity<List<RevenueReportProjection>> getRevenueReport(
            @RequestParam(value = "from", required = false) String fromStr,
            @RequestParam(value = "to", required = false) String toStr,
            @RequestParam(value = "groupBy", defaultValue = "day") String groupBy) {

        if (!"day".equalsIgnoreCase(groupBy) && !"week".equalsIgnoreCase(groupBy) && !"month".equalsIgnoreCase(groupBy)) {
            throw new IllegalArgumentException("groupBy must be 'day', 'week', or 'month'");
        }

        Instant from = parseInstant(fromStr);
        Instant to = parseInstant(toStr);

        return ResponseEntity.ok(orderRepository.getRevenueReport(groupBy.toLowerCase(), from, to));
    }

    @GetMapping("/reports/top-products")
    public ResponseEntity<List<TopProductProjection>> getTopProductsReport(
            @RequestParam(value = "limit", defaultValue = "10") int limit,
            @RequestParam(value = "from", required = false) String fromStr,
            @RequestParam(value = "to", required = false) String toStr) {

        Instant from = parseInstant(fromStr);
        Instant to = parseInstant(toStr);

        return ResponseEntity.ok(orderDetailRepository.getTopProductsReport(limit, from, to));
    }

    @GetMapping("/reports/peak-hours")
    public ResponseEntity<List<PeakHourProjection>> getPeakHoursReport() {
        return ResponseEntity.ok(orderRepository.getPeakHoursReport());
    }

    @GetMapping("/webhook-logs")
    public ResponseEntity<Page<WebhookLog>> getWebhookLogs(
            @RequestParam(value = "page", defaultValue = "0") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "status", required = false) WebhookStatus status) {

        Pageable pageable = PageRequest.of(page, size, Sort.by("receivedAt").descending());
        return ResponseEntity.ok(webhookLogRepository.findByStatusOptional(status, pageable));
    }

    private Instant parseInstant(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        try {
            return Instant.parse(dateStr);
        } catch (Exception e1) {
            try {
                return LocalDate.parse(dateStr)
                        .atStartOfDay(ZoneOffset.UTC)
                        .toInstant();
            } catch (Exception e2) {
                log.error("Failed to parse date string: {}", dateStr, e2);
                throw new IllegalArgumentException("Invalid date format. Use ISO-8601 (e.g. YYYY-MM-DDTHH:mm:ssZ) or YYYY-MM-DD.");
            }
        }
    }
}
