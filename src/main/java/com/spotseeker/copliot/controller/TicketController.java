package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.service.TicketService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @PostMapping("/verify")
    public ResponseEntity<Map<String, Object>> verifyTicket(
            @Valid @RequestBody Map<String, String> request) {
        String orderId = request.get("orderId");
        Map<String, Object> response = ticketService.verifyTicket(orderId);
        return ResponseEntity.ok(response);
    }
}
