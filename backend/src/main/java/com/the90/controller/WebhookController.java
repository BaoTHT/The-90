package com.the90.controller;

import com.the90.service.WebhookService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/webhook")
@RequiredArgsConstructor
@Slf4j
public class WebhookController {

    private final WebhookService webhookService;

    @PostMapping("/banking")
    public ResponseEntity<?> handleBankingWebhook(
            @RequestHeader(value = "X-Webhook-Signature", required = false) String signature,
            @RequestBody String rawPayload) {
        
        log.info("Received banking webhook callback.");

        if (signature == null || signature.isEmpty()) {
            log.error("Missing X-Webhook-Signature header!");
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Missing signature");
        }

        try {
            webhookService.processBankingWebhook(signature, rawPayload);
            return ResponseEntity.ok("Processed successfully");
        } catch (SecurityException se) {
            log.error("Signature verification failed: {}", se.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid signature");
        } catch (IllegalArgumentException iae) {
            log.error("Validation error: {}", iae.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(iae.getMessage());
        } catch (Exception e) {
            log.error("Unexpected error handling webhook", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Processing failed");
        }
    }
}
