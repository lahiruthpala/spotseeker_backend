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
public class EventService {

    private final EventRepository eventRepository;
    private final PartnerRepository partnerRepository;
    private final TicketPackageRepository ticketPackageRepository;
    private final S3FileService s3FileService;
    private final SpotSeekerApiService spotSeekerApiService;
    private final ObjectMapper objectMapper;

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

        // If event is ACTIVE and has externalEventId, delete from external API
        if ("active".equals(event.getStatus()) && event.getExternalEventId() != null) {
            try {
                spotSeekerApiService.deleteEvent(event.getExternalEventId());
            } catch (Exception e) {
                log.error("Failed to delete event from external API", e);
            }
        }

        eventRepository.delete(event);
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
        String description = request.getParameter("description");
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
        event.setStatus("pending_approval");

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

        if (!"active".equals(event.getStatus())) {
            throw new IllegalStateException("Only ACTIVE events can be synced to external API");
        }

        Map<String, Object> response = spotSeekerApiService.createEventInExternalApi(event);

        if (response.containsKey("id")) {
            event.setExternalEventId(response.get("id").toString());
            eventRepository.save(event);
        }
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
        if (approvalDto.getDescriptionApproved() != null) event.setDescriptionApproved(approvalDto.getDescriptionApproved());
        if (approvalDto.getBannerImgApproved() != null) event.setBannerImgApproved(approvalDto.getBannerImgApproved());
        if (approvalDto.getThumbnailImgApproved() != null) event.setThumbnailImgApproved(approvalDto.getThumbnailImgApproved());
        if (approvalDto.getTrailerUrlApproved() != null) event.setTrailerUrlApproved(approvalDto.getTrailerUrlApproved());

        event.setReviewedAt(LocalDateTime.now());
        event.setReviewedBy(adminId);

        // Get all ticket packages for this event
        List<TicketPackage> ticketPackages = ticketPackageRepository.findByEvent(event);

        // Auto-approve all ticket packages when event is approved
        boolean allEventFieldsApproved = event.areAllFieldsApproved();
        if (allEventFieldsApproved && !ticketPackages.isEmpty()) {
            for (TicketPackage pkg : ticketPackages) {
                pkg.setNameApproved(true);
                pkg.setPriceApproved(true);
                pkg.setReleaseCountApproved(true);
                pkg.setDateTimeApproved(true);
                pkg.setStatus(TicketPackage.TicketStatus.ACTIVE);
                pkg.setReviewedAt(LocalDateTime.now());
                pkg.setReviewedBy(adminId);
            }
            ticketPackageRepository.saveAll(ticketPackages);
            log.info("Auto-approved {} ticket packages for event {}", ticketPackages.size(), eventId);
        }

        // Check if all required fields are approved and all ticket packages are approved
        boolean allTicketPackagesApproved = ticketPackages.isEmpty() ||
                ticketPackages.stream().allMatch(TicketPackage::areAllFieldsApproved);

        if (allEventFieldsApproved && allTicketPackagesApproved) {
            event.setStatus("active");
            try {
                syncEventToExternalApi(eventId);
            } catch (Exception e) {
                log.error("Failed to sync event to external API", e);
                throw e; // Re-throw to indicate failure
            }
        } else {
            event.setStatus("requires_changes");
        }

        event = eventRepository.save(event);
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("message", event.getStatus().equals("active") 
                ? "Event approved and synced to external API successfully"
                : "Event marked as requires changes");
        response.put("event", mapEventToResponse(event));
        response.put("ticket_packages_count", ticketPackages.size());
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
}
