package com.spotseeker.copliot.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spotseeker.copliot.dto.*;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.*;
import com.spotseeker.copliot.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class EventService {

    private final EventRepository eventRepository;
    private final PartnerRepository partnerRepository;
    private final TicketPackageRepository ticketPackageRepository;
    private final S3FileService s3FileService;
    private final SpotSeekerApiService spotSeekerApiService;
    private final ObjectMapper objectMapper;
    private final WithdrawalRepository withdrawalRepository;

    @Value("${spotseeker.api.token}")
    private String apiToken;

    /**
     * Get events for a partner (using external API structure)
     */
    public Map<String, Object> getEvents(Long userId, String status, Integer page, Integer limit) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found"));

        Pageable pageable = PageRequest.of(page != null ? page : 0, limit != null ? limit : 10);
        Page<Event> eventPage;

        if (status != null && !status.equals("all")) {
            eventPage = eventRepository.findByPartnerAndStatus(partner, status, pageable);
        } else {
            eventPage = eventRepository.findByPartner(partner, pageable);
        }

        List<Map<String, Object>> events = eventPage.getContent().stream()
                .map(this::mapEventToResponse)
                .collect(Collectors.toList());

        Map<String, Object> response = new HashMap<>();
        response.put("events", events);
        response.put("total", eventPage.getTotalElements());
        response.put("page", page != null ? page : 0);
        response.put("limit", limit != null ? limit : 10);

        return response;
    }

    /**
     * Pulls events from the external SpotSeeker API using the manager token,
     * creates / updates ONLY the local Event records (no ticket packages),
     * and returns the same payload that the original method returned.
     */
    @Transactional
    public Map<String, Object> getEventsByManagerTokenFromExternalApi(String managerToken, Long userId) {

        // 1. Pull raw events
        List<Map<String, Object>> rawEvents = spotSeekerApiService.getEventByManagerToken(managerToken);
        log.info("Received {} events from external API for managerToken {}", rawEvents.size(), managerToken);

        // *** NEW: dump the whole payload once ***
        logFullPayload(rawEvents, managerToken);

        // 2. Resolve Partner
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found for userId " + userId));

        int created = 0, updated = 0, skipped = 0;

        for (Map<String, Object> raw : rawEvents) {
            try {
                // ---------------------------------------------------------
                // 3.1 Identify the event
                // ---------------------------------------------------------
                String externalEventId = extractString(raw, "id");          // logs
                String externalUid = extractString(raw, "uid");         // logs

                if (externalEventId == null && externalUid == null) {
                    log.warn("Event without id/uid – skipping: {}", raw.get("name"));
                    skipped++;
                    continue;
                }

                // ---------------------------------------------------------
                // 3.2 Existing event lookup
                // ---------------------------------------------------------
                Event event;
                boolean isNew;
                Optional<Event> optEvent = Optional.empty();

                if (externalEventId != null) {
                    optEvent = eventRepository.findByExternalEventId(externalEventId);
                }

                if (optEvent.isPresent()) {
                    event = optEvent.get();
                    isNew = false;
                    updated++;
                    log.debug("Updating existing event externalId={}", externalEventId);
                } else {
                    event = new Event();
                    isNew = true;
                    created++;
                    log.debug("Creating new event externalId={}", externalEventId);
                }

                // ---------------------------------------------------------
                // 3.3 Map fields – every call now logs key/value
                // ---------------------------------------------------------
                event.setPartner(partner);
                event.setExternalEventId(externalEventId);
                event.setUid(externalUid);

                event.setName(extractString(raw, "name"));
                event.setOrganizer(extractString(raw, "organizer"));
                event.setManager(extractNestedString(raw, "manager", "name"));
                event.setVenueId(extractNestedString(raw, "venue", "id"));
                event.setStartDate(extractString(raw, "start_date"));
                event.setEndDate(extractString(raw, "end_date"));
                event.setType(extractString(raw, "type"));
                event.setSubType(extractString(raw, "sub_type"));
                event.setBannerImg(extractString(raw, "banner_img"));
                event.setThumbnailImg(extractString(raw, "thumbnail_img"));
                event.setTrailerUrl(extractString(raw, "trailer_url"));
                event.setCurrency(extractString(raw, "currency"));
                event.setHandlingCost(extractString(raw, "handling_cost"));
                event.setMessage(extractString(raw, "message"));
                event.setAnalyticsIds(extractString(raw, "analytics_ids"));

                // Booleans
                event.setFeatured(extractBoolean(raw, "featured"));
                event.setFreeSeating(extractBoolean(raw, "free_seating"));
                event.setHandlingCostPerc(extractBoolean(raw, "handling_cost_perc"));
                event.setInvitationFeature(extractBoolean(raw, "invitation_feature"));
                event.setAddonsFeature(extractBoolean(raw, "addons_feature"));

                // Description JSON
                String descJson = extractString(raw, "description");
                if (descJson != null) {
                    event.setDescription(descJson);
                    event.setJsonDesc(descJson);
                }

                // Invitation count
                String invCount = extractString(raw, "invitation_count");
                event.setInvitationCount(invCount != null ? invCount : "0");

                // Status mapping
                String externalStatus = extractString(raw, "status");
                if (externalStatus != null) {
                    String localStatus = mapExternalStatusToLocal(externalStatus);
                    if (localStatus != null) {
                        event.setStatus(localStatus);
                    }
                }

                // ---------------------------------------------------------
                // 3.4 Persist
                // ---------------------------------------------------------
                event = eventRepository.save(event);
                log.info("{} event {} (externalId={})",
                        isNew ? "Created" : "Updated",
                        event.getId(),
                        externalEventId != null ? externalEventId : externalUid);

            } catch (Exception e) {
                // *** SAFE LOGGING – only the identifier fields ***
                String summary = String.format("id=%s, uid=%s, name=%s",
                        raw.get("id"), raw.get("uid"), raw.get("name"));
                log.error("Failed to import event: {}", summary, e);
            }
        }

        // ---------------------------------------------------------
        // 4. Response
        // ---------------------------------------------------------
        Map<String, Object> response = new HashMap<>();
        response.put("data", rawEvents);
        response.put("total", rawEvents.size());
        response.put("import_summary", Map.of(
                "created", created,
                "updated", updated,
                "skipped", skipped
        ));

        log.info("Import finished – created={}, updated={}, skipped={}", created, updated, skipped);
        return response;
    }

    /* -------------------------------------------------------------------------
       Helper extractors – keep them inside EventService
       ------------------------------------------------------------------------- */
    /* 1. Print the whole raw payload once (before the loop) */
    private void logFullPayload(List<Map<String, Object>> rawEvents, String managerToken) {
        log.info("=== START OF RAW PAYLOAD (managerToken={}) ===", managerToken);
        for (int i = 0; i < rawEvents.size(); i++) {
            log.info("--- Event #{} ---", i + 1);
            log.info("{}", rawEvents.get(i));   // SLF4J will call toString() safely
        }
        log.info("=== END OF RAW PAYLOAD ===");
    }

    private String extractString(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v == null) {
//            log.info("extractString | key='{}' | value=NULL", key);
            return null;
        }
//        log.info("extractString | key='{}' | value={} | type={}",key, v, v.getClass().getSimpleName());
        return v instanceof String ? (String) v : String.valueOf(v);
    }

    private Boolean extractBoolean(Map<String, Object> map, String key) {
        Object v = map.get(key);
        if (v == null) {
//            log.info("extractBoolean | key='{}' | value=NULL", key);
            return null;
        }
//        log.info("extractBoolean | key='{}' | value={} | type={}",
//                key, v, v.getClass().getSimpleName());
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof String) return Boolean.parseBoolean((String) v);
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        return null;
    }

    private String extractNestedString(Map<String, Object> map, String parentKey, String childKey) {
        Object parent = map.get(parentKey);
        if (parent == null) {
            log.info("extractNestedString | parentKey='{}' | parent=NULL", parentKey);
            return null;
        }
        if (!(parent instanceof Map<?, ?> parentMap)) {
            log.info("extractNestedString | parentKey='{}' | not a Map, type={}", parentKey, parent.getClass().getSimpleName());
            return null;
        }
        Object child = parentMap.get(childKey);
        if (child == null) {
            log.info("extractNestedString | childKey='{}' | child=NULL", childKey);
            return null;
        }
        log.info("extractNestedString | childKey='{}' | child={} | type={}",
                childKey, child, child.getClass().getSimpleName());
        return String.valueOf(child);
    }

    /**
     * Get event by ID
     */
    public Map<String, Object> getEventById(Long userId, Long eventId) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found"));

        Event event = eventRepository.findByIdAndPartner(eventId, partner)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        return mapEventToResponse(event);
    }

    /**
     * Delete event
     */
    @Transactional
    public void deleteEvent(Long userId, Long eventId) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found"));

        Event event = eventRepository.findByIdAndPartner(eventId, partner)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        // If event is in an active/syncable state and has externalEventId, delete from external API
        if (isEventStatusActive(event.getStatus()) && event.getExternalEventId() != null) {
            try {
                spotSeekerApiService.deleteEvent(event.getExternalEventId());
            } catch (Exception e) {
                log.error("Failed to delete event from external API", e);
            }
        }

        eventRepository.delete(event);
    }

    /**
     * Update event - merges changes with existing data
     */
    @Transactional
    public Map<String, Object> updateEvent(Long userId, Long eventId, org.springframework.web.multipart.MultipartHttpServletRequest request, String spotseekerToken) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found"));

        Event event = eventRepository.findByIdAndPartner(eventId, partner)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        // Parse parameters - only update if provided
        String name = request.getParameter("name");
        String description = """
                {
                  "blocks": [
                    {
                      "key": "1sgva",
                      "text": "%s",
                      "type": "unstyled",
                      "depth": 0,
                      "inlineStyleRanges": [],
                      "entityRanges": [],
                      "data": {}
                    }
                  ],
                  "entityMap": {}
                }
                """.formatted(request.getParameter("description"));
        String organizer = request.getParameter("organizer");
        String manager = request.getParameter("manager");
        String startDate = request.getParameter("start_date");
        String endDate = request.getParameter("end_date");
        String type = request.getParameter("type");
        String subType = request.getParameter("sub_type");
        String venue = request.getParameter("venue");
        String trailerUrl = request.getParameter("trailer_url");
        String featured = request.getParameter("featured");
        String freeSeating = request.getParameter("free_seating");
        String soldOutMsg = request.getParameter("sold_out_msg");
        String handlingCost = request.getParameter("handling_cost");
        String handlingCostPerc = request.getParameter("handling_cost_perc");
        String currency = request.getParameter("currency");
        String invitationFeature = request.getParameter("invitation_feature");
        String invitationCount = request.getParameter("invitation_count");
        String addonsFeature = request.getParameter("addons_feature");
        String analyticsIds = request.getParameter("analytics_ids");
        String invoiceJson = request.getParameter("invoice");
        String status = request.getParameter("status");

        // Update only fields that are provided
        if (name != null) event.setName(name);
        if (organizer != null) event.setOrganizer(organizer);
        if (manager != null) event.setManager(manager);
        if (venue != null) event.setVenueId(venue);
        if (startDate != null) event.setStartDate(startDate);
        if (endDate != null) event.setEndDate(endDate);
        if (type != null) event.setType(type);
        if (subType != null) event.setSubType(subType);
        if (description != null) {
            event.setDescription(description);
            event.setJsonDesc(description);
        }
        if (trailerUrl != null) event.setTrailerUrl(trailerUrl);
        if (featured != null) event.setFeatured(Boolean.parseBoolean(featured));
        if (freeSeating != null) event.setFreeSeating(Boolean.parseBoolean(freeSeating));
        if (soldOutMsg != null) event.setMessage(soldOutMsg);
        if (handlingCost != null) event.setHandlingCost(handlingCost);
        if (handlingCostPerc != null) event.setHandlingCostPerc(Boolean.parseBoolean(handlingCostPerc));
        if (currency != null) event.setCurrency(currency);
        if (invitationFeature != null) event.setInvitationFeature(Boolean.parseBoolean(invitationFeature));
        if (invitationCount != null) event.setInvitationCount(invitationCount);
        if (addonsFeature != null) event.setAddonsFeature(Boolean.parseBoolean(addonsFeature));
        if (analyticsIds != null) event.setAnalyticsIds(analyticsIds);
        if (status != null) event.setStatus(status);

        // Handle banner and thumbnail image updates
        String bannerImgUrl = request.getParameter("banner_img");
        String thumbnailImgUrl = request.getParameter("thumbnail_img");

        if (bannerImgUrl != null && !bannerImgUrl.isEmpty()) {
            event.setBannerImg(bannerImgUrl);
        }
        if (thumbnailImgUrl != null && !thumbnailImgUrl.isEmpty()) {
            event.setThumbnailImg(thumbnailImgUrl);
        }

        // Handle ticket package updates if invoice JSON is provided
        if (invoiceJson != null && !invoiceJson.isEmpty()) {
            try {
                log.info("Parsing invoice JSON for update: {}", invoiceJson);
                JsonNode invoiceArray = objectMapper.readTree(invoiceJson);

                if (invoiceArray.isArray()) {
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

                    // Get existing packages
                    List<TicketPackage> existingPackages = ticketPackageRepository.findByEvent(event);
                    Map<Long, TicketPackage> packageMap = existingPackages.stream()
                            .collect(Collectors.toMap(TicketPackage::getId, pkg -> pkg));

                    for (JsonNode packageNode : invoiceArray) {
                        // Skip if package is marked as deleted
                        if (packageNode.has("deleted") && packageNode.get("deleted").asBoolean()) {
                            // If packageId exists, delete from DB
                            if (packageNode.has("packageId")) {
                                Long packageId = packageNode.get("packageId").asLong();
                                TicketPackage existingPkg = packageMap.get(packageId);
                                if (existingPkg != null) {
                                    ticketPackageRepository.delete(existingPkg);
                                    log.info("Deleted ticket package: {}", packageId);
                                }
                            }
                            continue;
                        }

                        // Skip if package is inactive
                        if (packageNode.has("active") && !packageNode.get("active").asBoolean()) {
                            continue;
                        }

                        TicketPackage ticketPackage;

                        // Check if this is an existing package (has packageId) or new package
                        if (packageNode.has("packageId")) {
                            Long packageId = packageNode.get("packageId").asLong();
                            ticketPackage = packageMap.get(packageId);

                            if (ticketPackage == null) {
                                log.warn("Package ID {} not found, creating new package", packageId);
                                ticketPackage = new TicketPackage();
                                ticketPackage.setEvent(event);
                            }
                        } else {
                            // New package
                            ticketPackage = new TicketPackage();
                            ticketPackage.setEvent(event);
                        }

                        // Update package fields
                        String packageName = packageNode.get("packageName").asText();
                        String packagePrice = packageNode.get("packagePrice").asText();
                        String packageQty = packageNode.has("packageQty") ? packageNode.get("packageQty").asText() : "0";

                        ticketPackage.setName(packageName);
                        ticketPackage.setPrice(new BigDecimal(packagePrice));
                        ticketPackage.setReleaseCount(Integer.parseInt(packageQty));

                        // Parse and set start/end date times if not already set
                        if (ticketPackage.getStartDateTime() == null) {
                            ticketPackage.setStartDateTime(LocalDateTime.parse(event.getStartDate(), formatter));
                        }
                        if (ticketPackage.getEndDateTime() == null) {
                            ticketPackage.setEndDateTime(LocalDateTime.parse(event.getEndDate(), formatter));
                        }

                        ticketPackageRepository.save(ticketPackage);
                        log.info("Updated/Created ticket package: {}", packageName);
                    }
                }
            } catch (Exception e) {
                log.error("Error processing invoice JSON during update", e);
                throw new RuntimeException("Failed to process ticket packages: " + e.getMessage());
            }
        }

        // Reset field approvals since event was modified
        event.resetFieldApprovals();

        event = eventRepository.save(event);

        // Sync to external API if event is in an active/syncable state
        if (isEventStatusActive(event.getStatus())) {
            try {
                if (event.getExternalEventId() != null) {
                    // Update existing event in external API
                    Map<String, Object> externalResponse = spotSeekerApiService.updateEventInExternalApi(event.getExternalEventId(), event, spotseekerToken);
                    log.info("Event updated in external API: {}", event.getExternalEventId());

                    // Verify and update externalEventId if returned
                    if (externalResponse != null && externalResponse.containsKey("id")) {
                        String returnedId = externalResponse.get("id").toString();
                        if (!returnedId.equals(event.getExternalEventId())) {
                            event.setExternalEventId(returnedId);
                            eventRepository.save(event);
                            log.info("Updated externalEventId from response: {}", returnedId);
                        }
                    }
                } else {
                    // Create new event in external API if it doesn't exist yet
                    Map<String, Object> externalResponse = spotSeekerApiService.createEventInExternalApi(event);
                    log.info("Event created in external API (was missing externalEventId)");

                    // Save the external event ID
                    if (externalResponse != null && externalResponse.containsKey("id")) {
                        event.setExternalEventId(externalResponse.get("id").toString());
                        eventRepository.save(event);
                        log.info("Saved externalEventId: {}", event.getExternalEventId());
                    }
                }
            } catch (Exception e) {
                log.error("Failed to sync event to external API", e);
                // Continue anyway - local update succeeded
            }
        }

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Event updated successfully");
        response.put("event", mapEventToResponse(event));

        return response;
    }

    /**
     * Create event from external API format
     */
    @Transactional
    public Map<String, Object> createEventFromExternalFormat(Long userId, org.springframework.web.multipart.MultipartHttpServletRequest request) {
        Partner partner = partnerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found"));

        // Parse all external API format parameters
        String name = request.getParameter("name");
        String description = """
                {
                  "blocks": [
                    {
                      "key": "1sgva",
                      "text": "%s",
                      "type": "unstyled",
                      "depth": 0,
                      "inlineStyleRanges": [],
                      "entityRanges": [],
                      "data": {}
                    }
                  ],
                  "entityMap": {}
                }
                """.formatted(request.getParameter("description"));
        String organizer = request.getParameter("organizer");
        String manager = request.getParameter("manager");
        String startDate = request.getParameter("start_date");
        String endDate = request.getParameter("end_date");
        String type = request.getParameter("type");
        String subType = request.getParameter("sub_type");
        String venue = request.getParameter("venue");
        String trailerUrl = request.getParameter("trailer_url");
        String featured = request.getParameter("featured");
        String freeSeating = request.getParameter("free_seating");
        String soldOutMsg = request.getParameter("sold_out_msg");
        String handlingCost = request.getParameter("handling_cost");
        String handlingCostPerc = request.getParameter("handling_cost_perc");
        String currency = request.getParameter("currency");
        String invitationFeature = request.getParameter("invitation_feature");
        String invitationCount = request.getParameter("invitation_count");
        String addonsFeature = request.getParameter("addons_feature");
        String analyticsIds = request.getParameter("analytics_ids");
        String invoiceJson = request.getParameter("invoice");

        // Create Event entity with exact external API structure
        Event event = new Event();
        event.setPartner(partner);
        event.setName(name);
        event.setOrganizer(organizer);
        event.setManager(manager);
        event.setVenueId(venue);
        event.setStartDate(startDate);
        event.setEndDate(endDate);
        event.setType(type);
        event.setSubType(subType);
        event.setDescription(description);
        event.setJsonDesc(description);
        event.setTrailerUrl(trailerUrl);
        event.setFeatured(Boolean.parseBoolean(featured));
        event.setFreeSeating(Boolean.parseBoolean(freeSeating));
        event.setMessage(soldOutMsg);
        event.setHandlingCost(handlingCost);
        event.setHandlingCostPerc(Boolean.parseBoolean(handlingCostPerc));
        event.setCurrency(currency != null ? currency : "LKR");
        event.setInvitationFeature(Boolean.parseBoolean(invitationFeature));
        event.setInvitationCount(invitationCount);
        event.setAddonsFeature(Boolean.parseBoolean(addonsFeature));
        event.setAnalyticsIds(analyticsIds);
        event.setStatus("pending");

        // Handle file uploads
        log.info("Processing multipart request, file map: {}", request.getFileMap().keySet());

        try {
            // Handle banner_img
            org.springframework.web.multipart.MultipartFile bannerImg = request.getFile("banner_img");
            if (bannerImg != null && !bannerImg.isEmpty()) {
                log.info("Uploading banner_img: {} (size: {} bytes)", bannerImg.getOriginalFilename(), bannerImg.getSize());
                FileUploadResponseDto upload = s3FileService.uploadFile(
                        bannerImg,
                        FileUpload.FileType.IMAGE,
                        FileUpload.FilePurpose.EVENT_FLYER,
                        userId
                );
                event.setBannerImg(upload.getUrl());
                log.info("Banner image uploaded to: {}", upload.getUrl());
            } else {
                log.warn("banner_img is null or empty");
            }

            // Handle thumbnail_img
            org.springframework.web.multipart.MultipartFile thumbnailImg = request.getFile("thumbnail_img");
            if (thumbnailImg != null && !thumbnailImg.isEmpty()) {
                log.info("Uploading thumbnail_img: {} (size: {} bytes)", thumbnailImg.getOriginalFilename(), thumbnailImg.getSize());
                FileUploadResponseDto upload = s3FileService.uploadFile(
                        thumbnailImg,
                        FileUpload.FileType.IMAGE,
                        FileUpload.FilePurpose.EVENT_FLYER,
                        userId
                );
                event.setThumbnailImg(upload.getUrl());
                log.info("Thumbnail image uploaded to: {}", upload.getUrl());
            } else {
                log.warn("thumbnail_img is null or empty");
            }
        } catch (Exception e) {
            log.error("Error uploading images", e);
            // Continue without images - don't fail the entire request
        }

        // Save event first to get ID for ticket packages
        event = eventRepository.save(event);

        // Parse and create ticket packages from invoice parameter
        List<TicketPackage> ticketPackages = new ArrayList<>();
        if (invoiceJson != null && !invoiceJson.trim().isEmpty() && !invoiceJson.equals("[]")) {
            try {
                log.info("Parsing invoice JSON: {}", invoiceJson);
                JsonNode invoiceArray = objectMapper.readTree(invoiceJson);

                if (invoiceArray.isArray()) {
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

                    for (JsonNode packageNode : invoiceArray) {
                        // Skip if package is marked as deleted
                        if (packageNode.has("deleted") && packageNode.get("deleted").asBoolean()) {
                            continue;
                        }

                        // Skip if package is inactive
                        if (packageNode.has("active") && !packageNode.get("active").asBoolean()) {
                            continue;
                        }

                        String packageName = packageNode.has("packageName") ? packageNode.get("packageName").asText() : null;
                        String packagePriceStr = packageNode.has("packagePrice") ? packageNode.get("packagePrice").asText() : "0";
                        String packageQtyStr = packageNode.has("packageQty") ? packageNode.get("packageQty").asText() : "0";

                        // Skip packages with empty or invalid data
                        if (packageName == null || packageName.trim().isEmpty()) {
                            continue;
                        }

                        TicketPackage ticketPackage = new TicketPackage();
                        ticketPackage.setEvent(event);
                        ticketPackage.setName(packageName);

                        // Parse price
                        try {
                            BigDecimal price = new BigDecimal(packagePriceStr);
                            ticketPackage.setPrice(price);
                        } catch (NumberFormatException e) {
                            log.warn("Invalid package price: {}, defaulting to 0", packagePriceStr);
                            ticketPackage.setPrice(BigDecimal.ZERO);
                        }

                        // Parse quantity
                        try {
                            Integer quantity = Integer.parseInt(packageQtyStr);
                            ticketPackage.setReleaseCount(quantity);
                        } catch (NumberFormatException e) {
                            log.warn("Invalid package quantity: {}, defaulting to 0", packageQtyStr);
                            ticketPackage.setReleaseCount(0);
                        }

                        ticketPackage.setSoldCount(0);

                        // Use event start and end dates for ticket package dates
                        try {
                            LocalDateTime start = LocalDateTime.parse(startDate, formatter);
                            LocalDateTime end = LocalDateTime.parse(endDate, formatter);
                            ticketPackage.setStartDateTime(start);
                            ticketPackage.setEndDateTime(end);
                        } catch (Exception e) {
                            log.error("Error parsing dates for ticket package", e);
                            // Use current time as fallback
                            ticketPackage.setStartDateTime(LocalDateTime.now());
                            ticketPackage.setEndDateTime(LocalDateTime.now().plusDays(1));
                        }

                        ticketPackage.setStatus(TicketPackage.TicketStatus.PENDING_APPROVAL);

                        ticketPackages.add(ticketPackage);
                        log.info("Created ticket package: {} - Price: {} - Quantity: {}",
                                packageName, ticketPackage.getPrice(), ticketPackage.getReleaseCount());
                    }
                }

                // Save all ticket packages
                if (!ticketPackages.isEmpty()) {
                    ticketPackageRepository.saveAll(ticketPackages);
                    log.info("Saved {} ticket packages for event {}", ticketPackages.size(), event.getId());
                }

            } catch (Exception e) {
                log.error("Error parsing invoice JSON", e);
                // Continue without ticket packages - don't fail the entire request
            }
        } else {
            log.info("No invoice data provided or empty array");
        }

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", "Event created successfully");
        response.put("event", mapEventToResponse(event));
        response.put("ticket_packages_created", ticketPackages.size());

        return response;
    }

    /**
     * Sync approved event to external API
     */
    @Transactional
    public void syncEventToExternalApi(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        if (!isEventStatusActive(event.getStatus())) {
            throw new IllegalStateException("Only ACTIVE (ongoing/presale/soldout) events can be synced to external API");
        }

        // Check if event already has an external ID
        if (event.getExternalEventId() != null && !event.getExternalEventId().isEmpty()) {
            log.info("Event {} already has externalEventId: {}. Updating existing external event instead of creating new one.",
                    eventId, event.getExternalEventId());

            // Update the existing external event
            Map<String, Object> response = spotSeekerApiService.updateEventInExternalApi(
                    event.getExternalEventId(), event, apiToken);

            if (response != null) {
                log.info("✅ Successfully updated external event {} for local event {}", event.getExternalEventId(), eventId);
                log.info("External API update response: {}", response);

                // If external response contains a status, map it to local status and persist
                try {
                    Object dataObj = response.get("data");
                    if (dataObj instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> data = (Map<String, Object>) dataObj;
                        Object extStatusObj = data.get("status");
                        if (extStatusObj != null) {
                            String mapped = mapExternalStatusToLocal(extStatusObj.toString());
                            if (mapped != null && !mapped.equals(event.getStatus())) {
                                event.setStatus(mapped);
                                event = eventRepository.save(event);
                                log.info("Updated local event status to '{}' based on external status '{}'", mapped, extStatusObj.toString());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("Failed to map external status on update response", e);
                }

                // Extract and save ticket package IDs from response
                extractAndSavePackageIds(response, event);
            } else {
                log.warn("⚠️ External API returned null response when updating event {}", eventId);
            }

            // No need to update externalEventId as it remains the same
            return;
        }

        // If no external event ID exists, create a new event in external API
        log.info("Event {} has no externalEventId. Creating new event in external API.", eventId);
        Map<String, Object> response = spotSeekerApiService.createEventInExternalApi(event);

        if (response != null) {
            log.info("External API response keys: {}", response.keySet());
            log.info("Full external API response: {}", response);

            // Try to find the event ID in various possible response structures
            String externalEventId = null;

            // Check direct 'id' field
            if (response.containsKey("id")) {
                externalEventId = response.get("id").toString();
                log.info("Found ID in direct field: {}", externalEventId);
            }
            // Check 'data.id' nested structure (SpotSeeker API format)
            else if (response.containsKey("data")) {
                Object dataObj = response.get("data");
                log.info("Found 'data' field, type: {}", dataObj != null ? dataObj.getClass().getName() : "null");

                if (dataObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> data = (Map<String, Object>) dataObj;
                    log.info("Data map keys: {}", data.keySet());

                    if (data.containsKey("id")) {
                        externalEventId = data.get("id").toString();
                        log.info("Found ID in data.id field: {}", externalEventId);
                    }
                }
            }
            // Check 'event.id' nested structure
            else if (response.containsKey("event")) {
                Object eventObj = response.get("event");
                if (eventObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> eventData = (Map<String, Object>) eventObj;
                    if (eventData.containsKey("id")) {
                        externalEventId = eventData.get("id").toString();
                        log.info("Found ID in event.id field: {}", externalEventId);
                    }
                }
            }
            // Check 'result.id' nested structure
            else if (response.containsKey("result")) {
                Object resultObj = response.get("result");
                if (resultObj instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> result = (Map<String, Object>) resultObj;
                    if (result.containsKey("id")) {
                        externalEventId = result.get("id").toString();
                        log.info("Found ID in result.id field: {}", externalEventId);
                    }
                }
            }

            if (externalEventId != null && !externalEventId.isEmpty()) {
                event.setExternalEventId(externalEventId);
                event = eventRepository.save(event);
                log.info("✅ Successfully created external event with ID {} for local event {}", externalEventId, eventId);

                // If external response contains a status, map it to local status and persist
                try {
                    Object dataObj = response.get("data");
                    if (dataObj instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> data = (Map<String, Object>) dataObj;
                        Object extStatusObj = data.get("status");
                        if (extStatusObj != null) {
                            String mapped = mapExternalStatusToLocal(extStatusObj.toString());
                            if (mapped != null && !mapped.equals(event.getStatus())) {
                                event.setStatus(mapped);
                                event = eventRepository.save(event);
                                log.info("Updated local event status to '{}' based on external status '{}'", mapped, extStatusObj.toString());
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("Failed to map external status on create response", e);
                }

                // Extract and save ticket package IDs from response
                extractAndSavePackageIds(response, event);
            } else {
                log.error("❌ Could not extract event ID from external API response. Response structure: {}", response);
                throw new IllegalStateException("Failed to get external event ID from API response");
            }
        } else {
            log.error("❌ External API returned null response for event {}", eventId);
            throw new IllegalStateException("External API returned null response");
        }
    }

    /**
     * Extract ticket package IDs from external API response and save them to local database
     */
    private void extractAndSavePackageIds(Map<String, Object> response, Event event) {
        try {
            // Get the data object from response
            Object dataObj = response.get("data");
            if (!(dataObj instanceof Map)) {
                log.warn("Response does not contain 'data' map, cannot extract package IDs");
                return;
            }

            @SuppressWarnings("unchecked")
            Map<String, Object> data = (Map<String, Object>) dataObj;

            // Get the packages array - try both 'ticket_packages' and 'invoice' field names
            Object packagesObj = data.get("ticket_packages");
            if (packagesObj == null) {
                packagesObj = data.get("invoice");
            }

            if (!(packagesObj instanceof List)) {
                log.warn("Response data does not contain 'ticket_packages' or 'invoice' array, cannot extract package IDs");
                log.warn("Available keys in data: {}", data.keySet());
                return;
            }

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> externalPackages = (List<Map<String, Object>>) packagesObj;

            // Get local ticket packages for this event (only ACTIVE ones)
            List<TicketPackage> localPackages = ticketPackageRepository.findByEvent(event).stream()
                    .filter(pkg -> pkg.getStatus() == TicketPackage.TicketStatus.ACTIVE)
                    .toList();

            log.info("Processing {} external packages and {} local packages",
                    externalPackages.size(), localPackages.size());

            // Match external packages with local packages by name and update external IDs
            int matchedCount = 0;
            int skippedCount = 0;

            for (Map<String, Object> externalPkg : externalPackages) {
                // Try both 'name' and 'packageName' fields
                String externalPackageName = (String) externalPkg.get("name");
                if (externalPackageName == null) {
                    externalPackageName = (String) externalPkg.get("packageName");
                }

                Object externalIdObj = externalPkg.get("id");

                if (externalPackageName == null || externalIdObj == null) {
                    log.warn("External package missing name or id: {}", externalPkg);
                    continue;
                }

                String externalPackageId = externalIdObj.toString();

                // Find matching local package by name
                for (TicketPackage localPkg : localPackages) {
                    if (localPkg.getName().equals(externalPackageName)) {
                        // Only update if external ID is not already set
                        if (localPkg.getExternalPackageId() == null || localPkg.getExternalPackageId().isEmpty()) {
                            localPkg.setExternalPackageId(externalPackageId);
                            ticketPackageRepository.save(localPkg);
                            matchedCount++;
                            log.info("✅ Saved NEW external package ID {} for local package: {}",
                                    externalPackageId, localPkg.getName());
                        } else if (localPkg.getExternalPackageId().equals(externalPackageId)) {
                            // ID matches - this is expected for updates
                            skippedCount++;
                            log.info("⏭️ External package ID already correct for: {} (ID: {})",
                                    localPkg.getName(), externalPackageId);
                        } else {
                            // ID mismatch - this might indicate a problem
                            log.warn("⚠️ External package ID mismatch for: {}. Local: {}, External: {}",
                                    localPkg.getName(), localPkg.getExternalPackageId(), externalPackageId);
                        }
                        break; // Found match, move to next external package
                    }
                }
            }

            log.info("✅ Package ID sync complete: {} new IDs saved, {} already correct, {} total external packages",
                    matchedCount, skippedCount, externalPackages.size());

        } catch (Exception e) {
            log.error("Error extracting package IDs from response", e);
            // Don't throw exception - package ID sync is not critical enough to fail the whole operation
        }
    }

    /**
     * Map external API event status to local event status strings used in this system.
     * Returns null if no sensible mapping exists.
     */
    private String mapExternalStatusToLocal(String externalStatus) {
        if (externalStatus == null) return null;
        String s = externalStatus.trim().toLowerCase();
        switch (s) {
            case "pending":
            case "draft":
                return "pending"; // not published yet

            case "presale":
            case "on_sale":
                return "presale";

            case "ongoing":
                return "ongoing"; // event active / tickets selling

            case "soldout":
            case "sold_out":
                return "soldout";

            case "complete":
                return "complete"; // finished

            case "closed":
                return "closed";

            case "cancelled":
            case "canceled":
                return "cancelled";

            case "postponed":
                return "postponed"; // requires re-approval / reschedule

            default:
                // Unknown external status - do not change local state by default
                log.debug("Unmapped external status '{}' received; leaving local status unchanged", externalStatus);
                return null;
        }
    }

    /**
     * Return true when the given local status represents an "active/syncable" event state
     * (i.e. events that should be synced to the external API).
     */
    private boolean isEventStatusActive(String status) {
        if (status == null) return false;
        String s = status.trim().toLowerCase();
        return "ongoing".equals(s) || "presale".equals(s) || "soldout".equals(s) || "on_sale".equals(s);
    }

    /**
     * Admin reviews event with field-level approvals
     */
    @Transactional
    public Map<String, Object> reviewEvent(Long eventId, EventFieldApprovalDto approvalDto, Long adminId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        // Set field approvals
        if (approvalDto.getNameApproved() != null) event.setNameApproved(approvalDto.getNameApproved());
        if (approvalDto.getOrganizerApproved() != null) event.setOrganizerApproved(approvalDto.getOrganizerApproved());
        if (approvalDto.getVenueApproved() != null) event.setVenueApproved(approvalDto.getVenueApproved());
        if (approvalDto.getDateApproved() != null) event.setDateApproved(approvalDto.getDateApproved());
        if (approvalDto.getTypeApproved() != null) event.setTypeApproved(approvalDto.getTypeApproved());
        if (approvalDto.getSubTypeApproved() != null) event.setSubTypeApproved(approvalDto.getSubTypeApproved());
        if (approvalDto.getDescriptionApproved() != null)
            event.setDescriptionApproved(approvalDto.getDescriptionApproved());
        if (approvalDto.getBannerImgApproved() != null) event.setBannerImgApproved(approvalDto.getBannerImgApproved());
        if (approvalDto.getThumbnailImgApproved() != null)
            event.setThumbnailImgApproved(approvalDto.getThumbnailImgApproved());
        if (approvalDto.getTrailerUrlApproved() != null)
            event.setTrailerUrlApproved(approvalDto.getTrailerUrlApproved());

        event.setReviewedAt(LocalDateTime.now());
        event.setReviewedBy(adminId);

        // Get all ticket packages for this event
        List<TicketPackage> ticketPackages = ticketPackageRepository.findByEvent(event);

        // Check if event has at least one ticket package
        if (ticketPackages.isEmpty()) {
            // mark as pending since it needs ticket packages
            event.setStatus("pending");
            event = eventRepository.save(event);

            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("message", "Event must have at least one ticket package before approval");
            response.put("event", mapEventToResponse(event));
            response.put("ticket_packages_count", 0);
            return response;
        }

        // Auto-approve all ticket packages when event is approved
        boolean allEventFieldsApproved = event.areAllFieldsApproved();
        if (allEventFieldsApproved) {
            for (TicketPackage pkg : ticketPackages) {
                // Only auto-approve packages that are still pending approval
                // Skip packages that are already ACTIVE (already synced to external API)
                if (pkg.getStatus() == TicketPackage.TicketStatus.PENDING_APPROVAL) {
                    pkg.setNameApproved(true);
                    pkg.setPriceApproved(true);
                    pkg.setReleaseCountApproved(true);
                    pkg.setDateTimeApproved(true);
                    pkg.setStatus(TicketPackage.TicketStatus.ACTIVE);
                    pkg.setReviewedAt(LocalDateTime.now());
                    pkg.setReviewedBy(adminId);
                    log.info("Auto-approved ticket package: {} (was PENDING_APPROVAL)", pkg.getName());
                } else {
                    log.info("Skipping auto-approval for package: {} (status: {})", pkg.getName(), pkg.getStatus());
                }
            }
            ticketPackageRepository.saveAll(ticketPackages);
            log.info("Auto-approved {} ticket packages for event {}", ticketPackages.size(), eventId);
        }

        // Check if all required fields are approved and all ticket packages are approved
        boolean allTicketPackagesApproved = ticketPackages.stream()
                .allMatch(TicketPackage::areAllFieldsApproved);

        if (allEventFieldsApproved && allTicketPackagesApproved) {
            // mark event as an active/ongoing event
            event.setStatus("ongoing");
            try {
                syncEventToExternalApi(eventId);
            } catch (Exception e) {
                log.error("Failed to sync event to external API", e);
                throw e; // Re-throw to indicate failure
            }
        } else {
            event.setStatus("pending");
        }

        event = eventRepository.save(event);

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", isEventStatusActive(event.getStatus())
                ? "Event approved and synced to external API successfully"
                : "Event marked as pending changes");
        response.put("event", mapEventToResponse(event));
        response.put("ticket_packages_count", ticketPackages.size());
        response.put("ticket_packages_approved", allTicketPackagesApproved);
        return response;
    }

    /**
     * Mark event as inactive
     */
    @Transactional
    public void markEventAsInactive(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        event.setStatus("inactive");
        eventRepository.save(event);
    }

    /**
     * Reject event
     */
    @Transactional
    public void rejectEvent(Long eventId, String reason, Long adminId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        event.setStatus("rejected");
        event.setRejectionReason(reason);
        event.setReviewedAt(LocalDateTime.now());
        event.setReviewedBy(adminId);

        eventRepository.save(event);
    }

    /**
     * Map Event entity to response map
     */
    private Map<String, Object> mapEventToResponse(Event event) {
        Map<String, Object> response = new HashMap<>();
        response.put("id", event.getId());
        response.put("name", event.getName());
        response.put("organizer", event.getOrganizer());
        response.put("manager", event.getManager());
        response.put("venue_id", event.getVenueId());
        response.put("start_date", event.getStartDate());
        response.put("end_date", event.getEndDate());
        response.put("status", event.getStatus());
        response.put("type", event.getType());
        response.put("sub_type", event.getSubType());
        response.put("banner_img", event.getBannerImg());
        response.put("thumbnail_img", event.getThumbnailImg());
        response.put("description", event.getDescription());
        response.put("featured", event.getFeatured());
        response.put("free_seating", event.getFreeSeating());
        response.put("trailer_url", event.getTrailerUrl());
        response.put("currency", event.getCurrency());
        response.put("handling_cost", event.getHandlingCost());
        response.put("handling_cost_perc", event.getHandlingCostPerc());
        response.put("message", event.getMessage());
        response.put("uid", event.getUid());
        response.put("json_desc", event.getJsonDesc());
        response.put("invitation_feature", event.getInvitationFeature());
        response.put("invitation_count", event.getInvitationCount());
        response.put("addons_feature", event.getAddonsFeature());
        response.put("analytics_ids", event.getAnalyticsIds());
        response.put("external_event_id", event.getExternalEventId());
        response.put("created_at", event.getCreatedAt());
        response.put("updated_at", event.getUpdatedAt());
        response.put("deleted_at", event.getDeletedAt());
        return response;
    }

    /*
    //event status
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getEventStatusById(Long eventId) {
        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));

        Map<String, Object> result = new HashMap<>();
        result.put("eventId", event.getId());
        result.put("status", event.getStatus());
        result.put("rejectionReason", event.getRejectionReason()); // may be null

        return result;
    }

    /*
    //event withdrawals
     */
    public List<Map<String, Object>> getWithdrawalsByEventId(Long eventId) {
        List<Withdrawal> withdrawals = withdrawalRepository.findByEventId(eventId);

        if (withdrawals.isEmpty()) {
            return List.of();
        }

        return withdrawals.stream()
                .map(w -> Map.<String, Object>of(
                        "withdrawalId", w.getId(),
                        "amount", w.getAmount(),
                        "status", w.getStatus(),
                        "note", w.getNote(),
                        "receiptId", w.getReceiptId(),
                        "receiptUrl", w.getReceiptUrl(),
                        "createdAt", w.getCreatedAt(),
                        "updatedAt", w.getUpdatedAt()
                ))
                .collect(Collectors.toList());
    }

    public EventApplicationStatusDto reviewApplication(EventApplicationReviewDto reviewDto, Long adminId) {
        Event event = eventRepository.findById(reviewDto.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Event not found with ID: " + reviewDto.getEventId()));

        List<String> rejectedFields;
        String status;

        if (reviewDto.getApplicationStatus() != null) {
            // Handle simplified format
            status = reviewDto.getApplicationStatus();
            rejectedFields = reviewDto.getFieldsToResolve() != null ? reviewDto.getFieldsToResolve() : new ArrayList<>();
        } else {
            // Handle individual field format (backward compatibility)
            rejectedFields = collectRejectedFields(reviewDto);

            // Determine application status based on rejected fields
            if (rejectedFields.isEmpty()) {
                status = "ACCEPTED";
            } else {
                status = "REJECTED";
            }
        }

        event.setStatus(status);
        event.setReviewedBy(adminId);
        event.setReviewedAt(LocalDateTime.now());

        if (reviewDto.getAdminNotes() != null) {
            if (status.equals("REJECTED")) {

                event.setRejectionReason(reviewDto.getAdminNotes());


            }

            if (rejectedFields.isEmpty()) {
                event.setRejectedFields(null);
            } else {
                try {
                    event.setRejectedFields(objectMapper.writeValueAsString(rejectedFields));
                } catch (JsonProcessingException e) {
                    throw new RuntimeException("Failed to serialize rejected fields", e);
                }
            }




        }


        event = eventRepository.save(event);

        return buildApplicationStatusDto(event, rejectedFields);


    }



    private EventApplicationStatusDto buildApplicationStatusDto(Event event, List<String> rejectedFields) {

        return EventApplicationStatusDto.builder()
                .eventId(event.getId())
                .status(event.getStatus())
                .adminNotes(event.getRejectionReason())
                .fieldsToResolve(rejectedFields)
                .reviewedAt(event.getReviewedAt())
                .reviewedBy(event.getReviewedBy())
                .submittedAt(event.getCreatedAt())
                .lastUpdatedAt(event.getUpdatedAt())
                .build();
    }

    private List<String> collectRejectedFields(EventApplicationReviewDto reviewDto) {

        List<String>  rejectedFields = new ArrayList<>();



        if(Boolean.FALSE.equals(reviewDto.getEventName())) {
            rejectedFields.add("eventName");
        }
        if(Boolean.FALSE.equals(reviewDto.getEventDescription())) {
            rejectedFields.add("eventDescription");
        }
        if(Boolean.FALSE.equals(reviewDto.getEventDate())) {
            rejectedFields.add("eventDate");
        }
        if(Boolean.FALSE.equals(reviewDto.getOrganizationDetails())) {
            rejectedFields.add("organizationDetails");
        }
        if(Boolean.FALSE.equals(reviewDto.getOrganizerDetails())) {
            rejectedFields.add("organizerDetails");
        }

        return rejectedFields;
    }

}


