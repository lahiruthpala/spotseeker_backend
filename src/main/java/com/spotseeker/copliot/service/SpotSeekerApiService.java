package com.spotseeker.copliot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.spotseeker.copliot.dto.EventCreateDto;
import com.spotseeker.copliot.exception.ExternalApiException;
import com.spotseeker.copliot.model.Event;
import com.spotseeker.copliot.model.TicketPackage;
import com.spotseeker.copliot.repository.TicketPackageRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SpotSeekerApiService {

    private final RestTemplate restTemplate = new RestTemplate();
    private final TicketPackageRepository ticketPackageRepository;
    private final ObjectMapper objectMapper;

    @Value("${spotseeker.api.url}")
    private String apiUrl;

    @Value("${spotseeker.api.token}")
    private String apiToken;

    /**
     * Create event in external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> createEvent(EventCreateDto dto, Long managerId) {
        try {
            String url = apiUrl + "/api/events";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("name", dto.getName());
            body.add("description", dto.getDescription() != null ? dto.getDescription() : "");
            body.add("organizer", "Event Organizer"); // Can be customized
            body.add("manager", managerId.toString());

            // Combine date and time for start_date and end_date
            String startDateTime = dto.getDate() + " " + dto.getStartTime();
            String endDateTime = dto.getDate() + " " + dto.getEndTime();
            body.add("start_date", startDateTime);
            body.add("end_date", endDateTime);

            body.add("type", dto.getEventType());
            body.add("sub_type", dto.getEventCategory());
            body.add("featured", "false");
            body.add("free_seating", "true");
            body.add("venue", dto.getVenue());

            // Invoice field will be empty array as ticket packages are created separately in the external API
            body.add("invoice", "[]");

            // Add flyer images if provided
            if (dto.getFlyerImages() != null && !dto.getFlyerImages().isEmpty()) {
                MultipartFile bannerImg = dto.getFlyerImages().get(0);
                body.add("banner_img", new MultipartFileResource(bannerImg));

                if (dto.getFlyerImages().size() > 1) {
                    MultipartFile thumbnailImg = dto.getFlyerImages().get(1);
                    body.add("thumbnail_img", new MultipartFileResource(thumbnailImg));
                } else {
                    body.add("thumbnail_img", new MultipartFileResource(bannerImg));
                }
            }

            body.add("sold_out_msg", "");
            body.add("handling_cost", "");
            body.add("handling_cost_perc", "false");
            body.add("currency", "LKR");
            body.add("invitation_feature", "false");
            body.add("invitation_count", "");
            body.add("invitation_packages", "[{\"packageName\":\"\",\"packageDesc\":\"\",\"packageQty\":\"\",\"packageAvailQty\":\"\",\"packageSoldQty\":\"\",\"packageAllocSeats\":\"\",\"active\":true,\"deleted\":false,\"packageFreeSeating\":true}]");
            body.add("addons_feature", "false");
            body.add("addons", "[{\"addonName\":\"\",\"addonCategory\":\"\",\"addonPrice\":\"\",\"deleted\":false}]");
            body.add("trailer_url", dto.getTrailerVideoUrl() != null ? dto.getTrailerVideoUrl() : "");
            body.add("payment_gateways", "[]");
            body.add("analytics_ids", "[]");

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Event created successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to create event in external API");
            }

        } catch (Exception e) {
            log.error("Error creating event in external API", e);
            throw new ExternalApiException("Failed to create event: " + e.getMessage());
        }
    }

    /**
     * Create event in external SpotSeeker API by forwarding raw request
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> createEventFromRequest(Long managerId, HttpServletRequest request) {
        try {
            String url = apiUrl + "/api/events";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();

            if (request instanceof MultipartHttpServletRequest multipartRequest) {
                // Forward all form parameters
                Map<String, String[]> parameterMap = multipartRequest.getParameterMap();
                for (Map.Entry<String, String[]> entry : parameterMap.entrySet()) {
                    String key = entry.getKey();
                    String[] values = entry.getValue();
                    if (values != null && values.length > 0) {
                        body.add(key, values[0]);
                    }
                }

                // Forward all files
                Map<String, MultipartFile> fileMap = multipartRequest.getFileMap();
                for (Map.Entry<String, MultipartFile> entry : fileMap.entrySet()) {
                    String key = entry.getKey();
                    MultipartFile file = entry.getValue();
                    if (file != null && !file.isEmpty()) {
                        body.add(key, new MultipartFileResource(file));
                    }
                }
            }

            // Override manager with the authenticated user ID
            body.set("manager", managerId.toString());

            HttpEntity<MultiValueMap<String, Object>> httpRequest = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, httpRequest, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Event created successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to create event in external API");
            }

        } catch (Exception e) {
            log.error("Error creating event in external API", e);
            throw new ExternalApiException("Failed to create event: " + e.getMessage());
        }
    }

    /**
     * Create event in external SpotSeeker API from Event entity
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> createEventInExternalApi(Event event) {
        try {
            String url = apiUrl + "/api/events";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("name", event.getName());
            body.add("description", event.getDescription() != null ? event.getDescription() : "");
            body.add("organizer", event.getOrganizer());
            body.add("manager", event.getManager());
            body.add("start_date", event.getStartDate());
            body.add("end_date", event.getEndDate());
            body.add("type", event.getType());
            body.add("sub_type", event.getSubType());
            body.add("featured", event.getFeatured() != null ? event.getFeatured().toString() : "false");
            body.add("free_seating", event.getFreeSeating() != null ? event.getFreeSeating().toString() : "true");
            body.add("venue", event.getVenueId());

            // Build invoice JSON from ticket packages
            List<TicketPackage> ticketPackages = ticketPackageRepository.findByEvent(event);
            String invoiceJson = buildInvoiceJson(ticketPackages);
            body.add("invoice", invoiceJson);
            log.info("Including {} ticket packages in invoice for external API", ticketPackages.size());

            body.add("sold_out_msg", event.getMessage() != null ? event.getMessage() : "");
            body.add("handling_cost", event.getHandlingCost() != null ? event.getHandlingCost() : "");
            body.add("handling_cost_perc", event.getHandlingCostPerc() != null ? event.getHandlingCostPerc().toString() : "false");
            body.add("currency", event.getCurrency() != null ? event.getCurrency() : "LKR");
            body.add("invitation_feature", event.getInvitationFeature() != null ? event.getInvitationFeature().toString() : "false");
            body.add("invitation_count", event.getInvitationCount() != null ? event.getInvitationCount() : "");
            body.add("invitation_packages", "[{\"packageName\":\"\",\"packageDesc\":\"\",\"packageQty\":\"\",\"packageAvailQty\":\"\",\"packageSoldQty\":\"\",\"packageAllocSeats\":\"\",\"active\":true,\"deleted\":false,\"packageFreeSeating\":true}]");
            body.add("addons_feature", event.getAddonsFeature() != null ? event.getAddonsFeature().toString() : "false");
            body.add("addons", "[{\"addonName\":\"\",\"addonCategory\":\"\",\"addonPrice\":\"\",\"deleted\":false}]");
            body.add("trailer_url", event.getTrailerUrl() != null ? event.getTrailerUrl() : "");
            body.add("payment_gateways", "[]");
            body.add("analytics_ids", event.getAnalyticsIds() != null ? event.getAnalyticsIds() : "[]");

            // Handle banner_img - download from S3 URL if available
            if (event.getBannerImg() != null && !event.getBannerImg().isEmpty()) {
                try {
                    ByteArrayResource imageResource = downloadImageFromUrl(event.getBannerImg());
                    body.add("banner_img", imageResource);
                    log.info("Added banner_img from S3 URL: {}", event.getBannerImg());
                } catch (Exception e) {
                    log.error("Failed to download banner_img from S3, using placeholder", e);
                    body.add("banner_img", createPlaceholderImage("banner.jpg"));
                }
            } else {
                log.warn("Banner image is null, using placeholder");
                body.add("banner_img", createPlaceholderImage("banner.jpg"));
            }

            // Handle thumbnail_img - download from S3 URL if available
            if (event.getThumbnailImg() != null && !event.getThumbnailImg().isEmpty()) {
                try {
                    ByteArrayResource imageResource = downloadImageFromUrl(event.getThumbnailImg());
                    body.add("thumbnail_img", imageResource);
                    log.info("Added thumbnail_img from S3 URL: {}", event.getThumbnailImg());
                } catch (Exception e) {
                    log.error("Failed to download thumbnail_img from S3, using placeholder", e);
                    body.add("thumbnail_img", createPlaceholderImage("thumbnail.jpg"));
                }
            } else {
                log.warn("Thumbnail image is null, using placeholder");
                body.add("thumbnail_img", createPlaceholderImage("thumbnail.jpg"));
            }

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Event created successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to create event in external API");
            }

        } catch (Exception e) {
            log.error("Error creating event in external API", e);
            throw new ExternalApiException("Failed to create event: " + e.getMessage());
        }
    }

    /**
     * Build invoice JSON from ticket packages
     */
    private String buildInvoiceJson(List<TicketPackage> ticketPackages) {
        try {
            ArrayNode invoiceArray = objectMapper.createArrayNode();

            for (TicketPackage pkg : ticketPackages) {
                if (pkg.getStatus() == TicketPackage.TicketStatus.ACTIVE) {
                    ObjectNode packageNode = objectMapper.createObjectNode();
                    
                    // If package has external ID, include it so external API updates instead of creates
                    if (pkg.getExternalPackageId() != null && !pkg.getExternalPackageId().isEmpty()) {
                        packageNode.put("id", pkg.getExternalPackageId());
                        log.info("Including external package ID {} for package: {}", 
                                pkg.getExternalPackageId(), pkg.getName());
                    } else {
                        log.info("No external package ID for package: {} - will be created", pkg.getName());
                    }
                    
                    packageNode.put("packageName", pkg.getName());
                    packageNode.put("packageDesc", "");
                    packageNode.put("packagePrice", pkg.getPrice().toString());
                    packageNode.put("packageQty", pkg.getReleaseCount().toString());
                    packageNode.put("packageAvailQty", pkg.getAvailableCount().toString());
                    packageNode.put("packageResQty", "0");
                    packageNode.put("packageAllocSeats", "");
                    packageNode.put("packageAvailSeats", "");
                    packageNode.put("packageFreeSeating", true);
                    packageNode.put("sold_out", false);
                    packageNode.put("promotions", false);
                    packageNode.set("promotion", objectMapper.createArrayNode().add(
                        objectMapper.createObjectNode()
                            .put("promoCode", "")
                            .put("discAmount", "")
                            .put("discAmtIsPercentage", true)
                            .put("isPerTicket", false)
                            .put("minTickets", "")
                            .put("minAmount", "")
                            .put("maxTickets", "")
                            .put("maxAmount", "")
                            .put("startDateTime", "")
                            .put("endDateTime", "")
                            .put("isAutoApply", false)
                            .put("redeems", "")
                    ));
                    packageNode.put("active", true);
                    packageNode.put("deleted", false);
                    packageNode.put("maxBuyTickets", 0);

                    invoiceArray.add(packageNode);
                }
            }

            return objectMapper.writeValueAsString(invoiceArray);
        } catch (Exception e) {
            log.error("Error building invoice JSON", e);
            return "[]";
        }
    }

    /**
     * Download image from URL and convert to ByteArrayResource for multipart upload
     */
    private ByteArrayResource downloadImageFromUrl(String imageUrl) throws IOException {
        try {
            ResponseEntity<byte[]> response = restTemplate.getForEntity(imageUrl, byte[].class);
            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                byte[] imageBytes = response.getBody();
                return new ByteArrayResource(imageBytes) {
                    @Override
                    public String getFilename() {
                        // Extract filename from URL or use default
                        String[] parts = imageUrl.split("/");
                        return parts[parts.length - 1];
                    }
                };
            }
            throw new IOException("Failed to download image from URL: " + imageUrl);
        } catch (Exception e) {
            log.error("Error downloading image from URL: {}", imageUrl, e);
            throw new IOException("Failed to download image", e);
        }
    }

    /**
     * Create a small placeholder image when actual image is not available
     */
    private ByteArrayResource createPlaceholderImage(String filename) {
        // Create a minimal 1x1 pixel transparent PNG
        byte[] placeholderBytes = new byte[]{
            (byte)0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, (byte)0xC4,
            (byte)0x89, 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
            0x78, (byte)0x9C, 0x63, 0x00, 0x01, 0x00, 0x00, 0x05,
            0x00, 0x01, 0x0D, 0x0A, 0x2D, (byte)0xB4, 0x00, 0x00,
            0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, (byte)0xAE, 0x42,
            0x60, (byte)0x82
        };

        return new ByteArrayResource(placeholderBytes) {
            @Override
            public String getFilename() {
                return filename;
            }
        };
    }

    /**
     * Get events from external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getEventsFromExternalApi(Integer page, Integer limit) {
        try {
            String url = apiUrl + "/api/events?page=" + (page != null ? page : 0) + "&limit=" + (limit != null ? limit : 10);

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Events retrieved successfully from external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to get events from external API");
            }

        } catch (Exception e) {
            log.error("Error getting events from external API", e);
            throw new ExternalApiException("Failed to get events: " + e.getMessage());
        }
    }

    /**
     * Get event by ID from external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getEventByIdFromExternalApi(String externalEventId) {
        try {
            String url = apiUrl + "/api/events/" + externalEventId;

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Event retrieved successfully from external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to get event from external API");
            }

        } catch (Exception e) {
            log.error("Error getting event from external API", e);
            throw new ExternalApiException("Failed to get event: " + e.getMessage());
        }
    }

    /**
     * Update event in external SpotSeeker API (comprehensive update with all fields)
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateEventInExternalApi(String externalEventId, Event event, String spotseekerToken) {
        try {
            String url = apiUrl + "/api/updateEvent/" + externalEventId;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + spotseekerToken);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            
            // Basic event information
            body.add("name", event.getName());
            body.add("status", event.getStatus() != null ? event.getStatus() : "draft");
            body.add("description", event.getJsonDesc() != null ? event.getJsonDesc() : (event.getDescription() != null ? event.getDescription() : ""));
            body.add("organizer", event.getOrganizer());
            body.add("manager", event.getManager());
            body.add("start_date", event.getStartDate());
            body.add("end_date", event.getEndDate());
            body.add("type", event.getType());
            body.add("sub_type", event.getSubType());
            body.add("featured", event.getFeatured() != null ? event.getFeatured().toString() : "false");
            body.add("free_seating", event.getFreeSeating() != null ? event.getFreeSeating().toString() : "true");
            body.add("venue", event.getVenueId());

            // Build invoice JSON from ticket packages
            List<TicketPackage> ticketPackages = ticketPackageRepository.findByEvent(event);
            String invoiceJson = buildInvoiceJson(ticketPackages);
            body.add("invoice", invoiceJson);
            log.info("Including {} ticket packages in invoice for external API update", ticketPackages.size());

            // Images
            if (event.getBannerImg() != null && !event.getBannerImg().isEmpty()) {
                body.add("banner_img", event.getBannerImg());
            }
            if (event.getThumbnailImg() != null && !event.getThumbnailImg().isEmpty()) {
                body.add("thumbnail_img", event.getThumbnailImg());
            }

            // Additional fields
            body.add("message", event.getMessage() != null ? event.getMessage() : "null");
            body.add("handling_cost", event.getHandlingCost() != null ? event.getHandlingCost() : "1");
            body.add("handling_cost_perc", event.getHandlingCostPerc() != null ? event.getHandlingCostPerc().toString() : "true");
            body.add("currency", event.getCurrency() != null ? event.getCurrency() : "LKR");
            body.add("invitation_feature", event.getInvitationFeature() != null ? event.getInvitationFeature().toString() : "false");
            body.add("invitation_count", event.getInvitationCount() != null ? event.getInvitationCount() : "0");
            body.add("invitation_packages", "[{\"packageName\":\"\",\"packageDesc\":\"\",\"packageQty\":\"\",\"packageAvailQty\":\"\",\"packageSoldQty\":\"\",\"packageAllocSeats\":\"\",\"active\":true,\"deleted\":false,\"packageFreeSeating\":true}]");
            body.add("addons_feature", event.getAddonsFeature() != null ? event.getAddonsFeature().toString() : "0");
            body.add("addons", "[{\"addonName\":\"\",\"addonPrice\":\"\",\"addonCategory\":\"\",\"deleted\":false}]");
            body.add("trailer_url", event.getTrailerUrl() != null ? event.getTrailerUrl() : "");
            body.add("payment_gateways", "[]");
            body.add("analytics_ids", event.getAnalyticsIds() != null ? event.getAnalyticsIds() : "[]");

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> responseBody = (Map<String, Object>) response.getBody();
                if (responseBody.containsKey("id")) {
                    log.info("Event created successfully in external API with ID: {}", responseBody.get("id"));
                } else {
                    log.warn("Event created in external API but response missing 'id' field. Response keys: {}", responseBody.keySet());
                }
                return responseBody;
            } else {
                throw new ExternalApiException("Failed to create event in external API");
            }

        } catch (Exception e) {
            log.error("Error creating event in external API", e);
            throw new ExternalApiException("Failed to create event: " + e.getMessage());
        }
    }

    /**
     * Update event in external SpotSeeker API (basic update - deprecated, use updateEventInExternalApi)
     * @deprecated Use {@link #updateEventInExternalApi(String, Event)} instead for comprehensive updates
     */
    @Deprecated
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateEvent(String externalEventId, Event event) {
        try {
            String url = apiUrl + "/api/events/" + externalEventId;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("name", event.getName());
            body.add("description", event.getDescription() != null ? event.getDescription() : "");
            body.add("organizer", event.getOrganizer());
            body.add("manager", event.getManager());
            body.add("start_date", event.getStartDate());
            body.add("end_date", event.getEndDate());
            body.add("type", event.getType());
            body.add("sub_type", event.getSubType());
            body.add("venue", event.getVenueId());
            body.add("trailer_url", event.getTrailerUrl() != null ? event.getTrailerUrl() : "");

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> responseBody = (Map<String, Object>) response.getBody();
                if (responseBody.containsKey("id")) {
                    log.info("Event updated successfully in external API with ID: {}", responseBody.get("id"));
                } else {
                    log.warn("Event updated in external API but response missing 'id' field. Response keys: {}", responseBody.keySet());
                }
                return responseBody;
            } else {
                throw new ExternalApiException("Failed to update event in external API");
            }

        } catch (Exception e) {
            log.error("Error updating event in external API", e);
            throw new ExternalApiException("Failed to update event: " + e.getMessage());
        }
    }

    /**
     * Delete event from external SpotSeeker API
     */
    public void deleteEvent(String externalEventId) {
        try {
            String url = apiUrl + "/api/events/" + externalEventId;

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.DELETE, request, Void.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Event deleted successfully from external API");
            } else {
                throw new ExternalApiException("Failed to delete event from external API");
            }

        } catch (Exception e) {
            log.error("Error deleting event from external API", e);
            throw new ExternalApiException("Failed to delete event: " + e.getMessage());
        }
    }

    /**
     * Verify ticket in external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> verifyTicket(String orderId) {
        try {
            String url = apiUrl + "/api/booking/verify";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            Map<String, String> body = Map.of("orderId", orderId);

            HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Ticket verified successfully");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to verify ticket in external API");
            }

        } catch (Exception e) {
            log.error("Error verifying ticket in external API", e);
            throw new ExternalApiException("Failed to verify ticket: " + e.getMessage());
        }
    }

    /**
     * Create ticket package in external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> createTicketPackage(String externalEventId, TicketPackage ticketPackage) {
        try {
            String url = apiUrl + "/api/events/" + externalEventId + "/packages";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            Map<String, Object> body = new java.util.HashMap<>();
            body.put("name", ticketPackage.getName());
            body.put("price", ticketPackage.getPrice());
            body.put("quantity", ticketPackage.getReleaseCount());
            body.put("startDateTime", ticketPackage.getStartDateTime().toString());
            body.put("endDateTime", ticketPackage.getEndDateTime().toString());

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Ticket package created successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to create ticket package in external API");
            }

        } catch (Exception e) {
            log.error("Error creating ticket package in external API", e);
            throw new ExternalApiException("Failed to create ticket package: " + e.getMessage());
        }
    }

    /**
     * Update ticket package in external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> updateTicketPackage(String externalPackageId, TicketPackage ticketPackage) {
        try {
            String url = apiUrl + "/api/packages/" + externalPackageId;

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            Map<String, Object> body = new java.util.HashMap<>();
            body.put("name", ticketPackage.getName());
            body.put("price", ticketPackage.getPrice());
            body.put("quantity", ticketPackage.getReleaseCount());
            body.put("startDateTime", ticketPackage.getStartDateTime().toString());
            body.put("endDateTime", ticketPackage.getEndDateTime().toString());

            HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.PUT, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("Ticket package updated successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to update ticket package in external API");
            }

        } catch (Exception e) {
            log.error("Error updating ticket package in external API", e);
            throw new ExternalApiException("Failed to update ticket package: " + e.getMessage());
        }
    }

    /**
     * Delete ticket package from external SpotSeeker API
     */
    public void deleteTicketPackage(String externalPackageId) {
        try {
            String url = apiUrl + "/api/packages/" + externalPackageId;

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + apiToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Void> response = restTemplate.exchange(url, HttpMethod.DELETE, request, Void.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("Ticket package deleted successfully from external API");
            } else {
                throw new ExternalApiException("Failed to delete ticket package from external API");
            }

        } catch (Exception e) {
            log.error("Error deleting ticket package from external API", e);
            throw new ExternalApiException("Failed to delete ticket package: " + e.getMessage());
        }
    }

    /**
     * Get event related to manager by token from external SpotSeeker API
     */
    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getEventByManagerToken(String managerToken) {
        try {
            String url = apiUrl + "/api/manager/events";

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + managerToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Map<String, Object>> response =
                    restTemplate.exchange(url, HttpMethod.GET, request,
                            new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();

                // Extract the actual list from the key "events"
                Object eventsObj = body.get("data");

                if (eventsObj instanceof List<?>) {
                    return (List<Map<String, Object>>) eventsObj;
                } else {
                    log.warn("External API response does not contain 'events' list: {}", body);
                    return Collections.emptyList();
                }
            } else {
                throw new ExternalApiException("Failed to get event from external API: " + response.getStatusCode());
            }

        } catch (Exception e) {
            log.error("Error getting event from external API", e);
            throw new ExternalApiException("Failed to get event: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> getBasicStats(String id, String managerToken) {
        try {
            String url = apiUrl + "/api/event/stats/" + id;

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + managerToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Map<String, Object>> response =
                    restTemplate.exchange(url, HttpMethod.GET, request,
                            new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();

                // Extract the actual list from the key "events"
                Object eventsObj = body.get("data");

                if (eventsObj instanceof Map<?,?>) {
                    return (Map<String, Object>) eventsObj;
                } else {
                    log.warn("External API response does not contain 'data' map: {}", body);
                    return Collections.emptyMap();
                }
            } else {
                throw new ExternalApiException("Failed to get event from external API: " + response.getStatusCode());
            }

        } catch (Exception e) {
            log.error("Error getting event from external API", e);
            throw new ExternalApiException("Failed to get event: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    public List<Map<String, Object>> getBasicFinanceByManager(String managerToken) {
        try {
            String url = apiUrl + "/api/manager/sales" ;

            HttpHeaders headers = new HttpHeaders();
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + managerToken);

            HttpEntity<String> request = new HttpEntity<>(headers);

            ResponseEntity<Map<String, Object>> response =
                    restTemplate.exchange(url, HttpMethod.GET, request,
                            new ParameterizedTypeReference<Map<String, Object>>() {});

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Map<String, Object> body = response.getBody();

                // Extract the actual list from the key "events"
                Object eventsObj = body.get("data");

                if (eventsObj instanceof List<?>) {
                    return (List<Map<String, Object>>) eventsObj;
                } else {
                    log.warn("External API response does not contain 'events' list: {}", body);
                    return Collections.emptyList();
                }
            } else {
                throw new ExternalApiException("Failed to get event from external API: " + response.getStatusCode());
            }

        } catch (Exception e) {
            log.error("Error getting event from external API", e);
            throw new ExternalApiException("Failed to get event: " + e.getMessage());
        }
    }

    /**
     * Helper class to wrap MultipartFile for RestTemplate
     */
    private static class MultipartFileResource extends ByteArrayResource {
        private final String filename;

        public MultipartFileResource(MultipartFile file) throws IOException {
            super(file.getBytes());
            this.filename = file.getOriginalFilename();
        }

        @Override
        public String getFilename() {
            return this.filename;
        }
    }
}
