package com.the90.controller;

import com.the90.dto.SessionResponse;
import com.the90.service.SessionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/session")
@RequiredArgsConstructor
public class SessionController {

    private final SessionService sessionService;

    @GetMapping("/init")
    public ResponseEntity<SessionResponse> initSession(@RequestParam("tableToken") String tableToken) {
        SessionResponse response = sessionService.initSession(tableToken);
        return ResponseEntity.ok(response);
    }
}
