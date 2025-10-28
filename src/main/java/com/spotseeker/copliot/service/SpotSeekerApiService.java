package com.spotseeker.copliot.service;

import com.spotseeker.copliot.dto.EventCreateDto;
import com.spotseeker.copliot.exception.ExternalApiException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;

import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class SpotSeekerApiService {

    private final RestTemplate restTemplate = new RestTemplate();

    @Value("${spotseeker.api.url:https://uatapi.spotseeker.lk}")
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
