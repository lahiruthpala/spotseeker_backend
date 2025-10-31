package com.spotseeker.copliot.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spotseeker.copliot.dto.*;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.*;
import com.spotseeker.copliot.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FinanceService {

    private final EventRepository eventRepository;
    private final PartnerRepository partnerRepository;
    private final TicketPackageRepository ticketPackageRepository;
    private final S3FileService s3FileService;
    private final SpotSeekerApiService spotSeekerApiService;
    private final ObjectMapper objectMapper;

    /**
     * Get basic finance stat (using external API structure)
     */
    public Map<String, Object> getBasicFinanceByID(String id, String managerToken) {
        Map<String, Object> response = spotSeekerApiService.getBasicStats(id, managerToken);
        return response;
    }

    /**
     * Get basic finance of a manager (using external API structure)
     */
    public List<Map<String, Object>> getBasicFinanceByManager(String managerToken) {
        List<Map<String, Object>> response = spotSeekerApiService.getBasicFinanceByManager(managerToken);
        return response;
    }

}
