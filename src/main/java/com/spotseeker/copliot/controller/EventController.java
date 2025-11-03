package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.service.EventService;
import com.spotseeker.copliot.service.SpotSeekerApiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@Slf4j
public class EventController {

    private final EventService eventService;
    private final SpotSeekerApiService spotSeekerApiService;


    @PostMapping
    public ResponseEntity<?> createEvent(
            Authentication authentication,
            MultipartHttpServletRequest request) {
        Long userId = Long.parseLong(authentication.getName());

        // Check if request contains external API format (start_date, end_date, type, sub_type)
        String startDate = request.getParameter("start_date");

        // If external API format detected, create event using that format
        if (startDate != null) {
            Map<String, Object> result = eventService.createEventFromExternalFormat(userId, request);
            return ResponseEntity.ok(result);
        }

        // Otherwise, return error
        return ResponseEntity.badRequest().body(Map.of(
            "error", Map.of(
                "code", "VALIDATION_001",
                "message", "Invalid request format. Use external API format with start_date, end_date, type, sub_type fields."
            )
        ));
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> getEvents(
            Authentication authentication,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit) {
        Long userId = Long.parseLong(authentication.getName());
        Map<String, Object> events = eventService.getEvents(userId, status, page, limit);
        return ResponseEntity.ok(events);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getEventById(
            Authentication authentication,
            @PathVariable Long id) {
        Long userId = Long.parseLong(authentication.getName());
        Map<String, Object> event = eventService.getEventById(userId, id);
        return ResponseEntity.ok(event);
    }

    @GetMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> getEventStatusById(@PathVariable Long id) {
        Map<String, Object> statusInfo = eventService.getEventStatusById(id);
        return ResponseEntity.ok(statusInfo);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, Object>> deleteEvent(
            Authentication authentication,
            @PathVariable Long id) {
        Long userId = Long.parseLong(authentication.getName());
        eventService.deleteEvent(userId, id);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Event deleted successfully");
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> updateEvent(
            Authentication authentication,
            @PathVariable Long id,
            MultipartHttpServletRequest request,
            @RequestHeader(value = "spotseekerToken", required = false) String spotseekerToken
    ) {
        Long userId = Long.parseLong(authentication.getName());
        Map<String, Object> result = eventService.updateEvent(userId, id, request, spotseekerToken);
        return ResponseEntity.ok(result);
    }



    @GetMapping("/partner")
    public ResponseEntity<Map<String, Object>> getEventByPartnerId(
            Authentication authentication,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit,
            @RequestHeader(value = "spotseekerToken", required = false) String spotseekerToken) {

        Long userId = Long.parseLong(authentication.getName());
        log.info("At the entry point");

        // 1. Import external events into local DB (if token provided)
        if (spotseekerToken != null && !spotseekerToken.isBlank()) {
            try {
                Map<String, Object> summary = eventService.getEventsByManagerTokenFromExternalApi(spotseekerToken, Long.parseLong(authentication.getName()));
                log.info("External import completed: {}", summary);
            } catch (Exception e) {
                log.error("Failed to import external events", e);
                // Continue — local events still available
            }
        }

        // 2. Get ALL events (local + imported) from DB with FULL PAGINATION
        Map<String, Object> response = eventService.getEvents(userId, status, page, limit);

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{eventId}/withdrawals")
    public ResponseEntity<Map<String, Object>> getWithdrawalsByEventId(@PathVariable Long eventId) {

        log.info("Fetching withdrawals for event ID: {}", eventId);

        // Retrieve withdrawals (may be empty)
        List<Map<String, Object>> withdrawals = eventService.getWithdrawalsByEventId(eventId);

        // Always return a valid response, even if no withdrawals exist
        Map<String, Object> response = new HashMap<>();
        response.put("eventId", eventId);
        response.put("count", withdrawals != null ? withdrawals.size() : 0);
        response.put("withdrawals", withdrawals != null ? withdrawals : List.of());

        return ResponseEntity.ok(response);
    }
}
