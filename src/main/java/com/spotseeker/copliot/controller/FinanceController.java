package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.service.EventService;
import com.spotseeker.copliot.service.FinanceService;
import com.spotseeker.copliot.service.SpotSeekerApiService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.util.Map;

@RestController
@RequestMapping("/api/finance")
@RequiredArgsConstructor
@Slf4j
public class FinanceController {

    private final FinanceService financeService; // Add this

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getEventById(
            Authentication authentication,
            @PathVariable Long id,
            @RequestHeader(value = "partnerToken", required = false) String partnerToken) {

        Map<String, Object> event = financeService.getBasicFinanceByID(id.toString(), partnerToken);
        return ResponseEntity.ok(event);
    }
}