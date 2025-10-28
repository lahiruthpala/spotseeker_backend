package com.spotseeker.copliot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class TicketService {

    private final SpotSeekerApiService spotSeekerApiService;

    /**
     * Verify ticket using external SpotSeeker API
     * Calls: POST https://uatapi.spotseeker.lk/api/booking/verify
     */
    public Map<String, Object> verifyTicket(String orderId) {
        log.info("Verifying ticket with orderId: {}", orderId);
        return spotSeekerApiService.verifyTicket(orderId);
    }
}
