package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.service.EventService;
import com.spotseeker.copliot.service.SpotSeekerApiService;
import lombok.RequiredArgsConstructor;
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
            MultipartHttpServletRequest request) {
        Long userId = Long.parseLong(authentication.getName());
        Map<String, Object> result = eventService.updateEvent(userId, id, request);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/partner")
    public ResponseEntity<Map<String, Object>> getEventByPartnerId(
            Authentication authentication,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer limit,
            @RequestHeader(value = "partnerToken", required = false) String partnerToken) {

        Long userId = Long.parseLong(authentication.getName());

        // 1. Get internal events (already paginated by DB)
        Map<String, Object> internalResp = eventService.getEvents(userId, status, page, limit);
        List<Map<String, Object>> internalEvents = (List<Map<String, Object>>) internalResp.get("events");

        // 2. Get external events (full list)
        Map<String, Object> externalResp = eventService.getEventsByManagerTokenFromExternalApi(partnerToken);
        List<Map<String, Object>> externalEvents = (List<Map<String, Object>>) externalResp.get("events");

        // 3. Merge: internal first, then external
        List<Map<String, Object>> allEvents = Stream.concat(
                internalEvents.stream(),
                externalEvents.stream()
        ).collect(Collectors.toList());

        // 4. Apply unified pagination
        int currentPage = page != null ? page : 0;
        int pageSize = limit != null ? limit : 10;
        int start = currentPage * pageSize;
        int end = Math.min(start + pageSize, allEvents.size());

        List<Map<String, Object>> pagedEvents = start < allEvents.size()
                ? allEvents.subList(start, end)
                : Collections.emptyList();

        // 5. Build final response
        Map<String, Object> response = new HashMap<>();
        response.put("events", pagedEvents);
        response.put("total", allEvents.size());
        response.put("page", currentPage);
        response.put("limit", pageSize);

        return ResponseEntity.ok(response);
    }
}
