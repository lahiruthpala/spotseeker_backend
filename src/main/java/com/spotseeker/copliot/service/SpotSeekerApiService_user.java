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
public class SpotSeekerApiService_user {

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
    public Map<String, Object> createUser(String name, String email, String role, String pwd, String spotseekerToken) {
        try {
            String url = apiUrl + "/api/users";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");
            headers.set("authorization", "Bearer " + spotseekerToken);

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("name", name);
            body.add("email", email);
            body.add("role", role); // Can be customized
            body.add("password", pwd);
            body.add("password_confirmation", pwd);

            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("User created successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to create user in external API");
            }

        } catch (Exception e) {
            log.error("Error creating user in external API", e);
            throw new ExternalApiException("Failed to create user: " + e.getMessage());
        }
    }

    public Map<String, Object> userLogin(String email, String pwd) {
        try {
            String url = apiUrl + "/api/login";

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.set("accept", "application/json");

            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("email", email);
            body.add("password", pwd);
            HttpEntity<MultiValueMap<String, Object>> request = new HttpEntity<>(body, headers);

            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.POST, request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                log.info("User login successfully in external API");
                return (Map<String, Object>) response.getBody();
            } else {
                throw new ExternalApiException("Failed to create user in external API");
            }

        } catch (Exception e) {
            log.error("Error creating user in external API", e);
            throw new ExternalApiException("Failed to create user: " + e.getMessage());
        }
    }
}
