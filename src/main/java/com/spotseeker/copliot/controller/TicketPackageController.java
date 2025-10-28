package com.spotseeker.copliot.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/events/{eventId}/ticket-packages")
@RequiredArgsConstructor
public class TicketPackageController {

    @PostMapping
    public ResponseEntity<Map<String, Object>> createTicketPackage() {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", "Ticket packages are now created through the event creation API. Please include ticket package information in the 'invoice' field when creating an event.");
        return ResponseEntity.badRequest().body(response);
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getTicketPackages() {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", "Ticket package management is now handled through the external SpotSeeker API.");
        return ResponseEntity.badRequest().body(response);
    }

    @PutMapping("/{packageId}")
    public ResponseEntity<Map<String, Object>> updateTicketPackage() {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", "Ticket package updates are now handled through the external SpotSeeker API.");
        return ResponseEntity.badRequest().body(response);
    }

    @DeleteMapping("/{packageId}")
    public ResponseEntity<Map<String, Object>> deleteTicketPackage() {
        Map<String, Object> response = new HashMap<>();
        response.put("success", false);
        response.put("message", "Ticket package deletion is now handled through the external SpotSeeker API.");
        return ResponseEntity.badRequest().body(response);
    }
}
