package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.dto.*;
import com.spotseeker.copliot.exception.BadRequestException;
import com.spotseeker.copliot.model.Partner;
import com.spotseeker.copliot.model.PartnerApplicationStatus;
import com.spotseeker.copliot.model.PartnerRegistrationRequest;
import com.spotseeker.copliot.model.User;
import com.spotseeker.copliot.model.Event;
import com.spotseeker.copliot.model.TicketPackage;
import com.spotseeker.copliot.model.Withdrawal;
import com.spotseeker.copliot.repository.PartnerRepository;
import com.spotseeker.copliot.repository.UserRepository;
import com.spotseeker.copliot.repository.EventRepository;
import com.spotseeker.copliot.repository.TicketPackageRepository;
import com.spotseeker.copliot.repository.WithdrawalRepository;
import com.spotseeker.copliot.service.PartnerRegistrationService;
import com.spotseeker.copliot.service.PartnerApplicationService;
import com.spotseeker.copliot.service.EventService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;
    private final PartnerRepository partnerRepository;
    private final EventRepository eventRepository;
    private final TicketPackageRepository ticketPackageRepository;
    private final WithdrawalRepository withdrawalRepository;
    private final PartnerRegistrationService partnerRegistrationService;
    private final PartnerApplicationService partnerApplicationService;
    private final EventService eventService;

    @Value("${spotseeker.api.token}")
    private String apiToken;


    @GetMapping("/partners")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getPartners(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String applicationStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {

        Pageable pageable = PageRequest.of(page, limit);
        Page<Partner> partners;

        // Filter by application status if provided
        if (applicationStatus != null) {
            try {
                PartnerApplicationStatus appStatus = PartnerApplicationStatus.valueOf(applicationStatus.toUpperCase());
                partners = partnerRepository.findByApplicationStatus(appStatus, pageable);
            } catch (IllegalArgumentException ex) {
                partners = Page.empty(pageable);
            }
        } else if (status != null) {
            // Fallback to registration status for backward compatibility
            try {
                Partner.RegistrationStatus regStatus = Partner.RegistrationStatus.valueOf(status.toUpperCase());
                partners = partnerRepository.findByRegistrationStatus(regStatus, pageable);
            } catch (IllegalArgumentException ex) {
                partners = Page.empty(pageable);
            }
        } else {
            partners = partnerRepository.findAll(pageable);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("partners", partners.getContent());
        response.put("total", partners.getTotalElements());
        response.put("page", page);
        response.put("limit", limit);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/partners/{partnerId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> updatePartnerStatus(
            @PathVariable Long partnerId,
            @RequestBody Map<String, String> request) {

        User user = userRepository.findById(partnerId)
                .orElseThrow(() -> new RuntimeException("Partner not found"));

        User.UserStatus status = User.UserStatus.valueOf(request.get("status").toUpperCase());
        user.setStatus(status);
        userRepository.save(user);

        Map<String, String> response = new HashMap<>();
        response.put("message", "Partner status updated successfully");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/events")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getAllEvents(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {

        Pageable pageable = PageRequest.of(page, limit);
        Page<Event> events;

        if (status != null) {
            events = eventRepository.findByStatus(status, pageable);
        } else {
            events = eventRepository.findAll(pageable);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("events", events.getContent());
        response.put("total", events.getTotalElements());
        response.put("page", page);
        response.put("limit", limit);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/events/{eventId}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> reviewEvent(
            @PathVariable Long eventId,
            @RequestBody EventFieldApprovalDto approvalDto,
            Authentication authentication) {

        Long adminId = Long.parseLong(authentication.getName());
        Map<String, Object> result = eventService.reviewEvent(eventId, approvalDto, adminId);
        return ResponseEntity.ok(result);
    }

    @PutMapping("/events/{eventId}/mark-inactive")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> markEventInactive(
            @PathVariable Long eventId) {

        eventService.markEventAsInactive(eventId);

        Map<String, String> response = new HashMap<>();
        response.put("message", "Event marked as inactive successfully");
        return ResponseEntity.ok(response);
    }

    @PutMapping("/events/{eventId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> updateEventStatus(
            @PathVariable Long eventId,
            @RequestBody Map<String, String> request) {

        Event event = eventRepository.findById(eventId)
                .orElseThrow(() -> new RuntimeException("Event not found"));

        event.setStatus(request.get("status"));
        eventRepository.save(event);

        Map<String, String> response = new HashMap<>();
        response.put("message", "Event status updated successfully");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/ticket-packages")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getAllTicketPackages(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit) {

        Pageable pageable = PageRequest.of(page, limit);
        Page<TicketPackage> packages;

        if (status != null) {
            packages = ticketPackageRepository.findAll(pageable);
        } else {
            packages = ticketPackageRepository.findAll(pageable);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("packages", packages.getContent());
        response.put("total", packages.getTotalElements());
        response.put("page", page);
        response.put("limit", limit);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/ticket-packages/{packageId}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> approveTicketPackage(
            @PathVariable Long packageId,
            @RequestBody(required = false) Map<String, String> request) {

        TicketPackage ticketPackage = ticketPackageRepository.findById(packageId)
                .orElseThrow(() -> new RuntimeException("Ticket package not found"));

        ticketPackage.setStatus(TicketPackage.TicketStatus.ACTIVE);

        if (request != null && request.containsKey("adminNotes")) {
            ticketPackage.setAdminReviewNotes(request.get("adminNotes"));
        }

        ticketPackageRepository.save(ticketPackage);

        Map<String, String> response = new HashMap<>();
        response.put("message", "Ticket package approved successfully");
        return ResponseEntity.ok(response);
    }

    @PutMapping("/ticket-packages/{packageId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> rejectTicketPackage(
            @PathVariable Long packageId,
            @RequestBody Map<String, String> request) {

        TicketPackage ticketPackage = ticketPackageRepository.findById(packageId)
                .orElseThrow(() -> new RuntimeException("Ticket package not found"));

        ticketPackage.setStatus(TicketPackage.TicketStatus.INACTIVE);
        ticketPackage.setAdminReviewNotes(request.get("adminNotes"));
        ticketPackageRepository.save(ticketPackage);

        Map<String, String> response = new HashMap<>();
        response.put("message", "Ticket package rejected successfully");
        return ResponseEntity.ok(response);
    }

    @PutMapping("/ticket-packages/{packageId}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> updateTicketPackageStatus(
            @PathVariable Long packageId,
            @RequestBody Map<String, String> request) {

        TicketPackage ticketPackage = ticketPackageRepository.findById(packageId)
                .orElseThrow(() -> new RuntimeException("Ticket package not found"));

        TicketPackage.TicketStatus status = TicketPackage.TicketStatus.valueOf(request.get("status").toUpperCase());
        ticketPackage.setStatus(status);

        if (request.containsKey("adminNotes")) {
            ticketPackage.setAdminReviewNotes(request.get("adminNotes"));
        }

        ticketPackageRepository.save(ticketPackage);

        Map<String, String> response = new HashMap<>();
        response.put("message", "Ticket package status updated successfully");
        return ResponseEntity.ok(response);
    }

    @GetMapping("/partner-requests")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getPartnerRequests(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit,
            @RequestHeader(value = "spotseekerToken", required = false) String spotseekerToken) {

        if (spotseekerToken == null || !spotseekerToken.equals(apiToken)) {
            return ResponseEntity.status(403).build();
        }

        Pageable pageable = PageRequest.of(page, limit);
        Page<PartnerRegistrationRequest> requests;

        if (status != null && status.equals("PENDING_APPROVAL")) {
            requests = partnerRegistrationService.getPendingRequests(pageable);
        } else {
            requests = partnerRegistrationService.getAllRequests(pageable);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("requests", requests.getContent());
        response.put("total", requests.getTotalElements());
        response.put("page", page);
        response.put("limit", limit);

        return ResponseEntity.ok(response);
    }

    @PostMapping("/partner-requests/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PartnerRegistrationResponseDto> approvePartnerRequest(
            @Valid @RequestBody PartnerApprovalDto request,
            Authentication authentication,
            @RequestHeader(value = "spotseekerToken", required = false) String spotseekerToken) {

        if (spotseekerToken == null || !spotseekerToken.equals(apiToken)) {
            return ResponseEntity.status(403).build();
        }

        // Get admin user ID from authentication (subject contains user ID)
        Long adminId = Long.parseLong(authentication.getName());
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new RuntimeException("Admin user not found"));

        PartnerRegistrationResponseDto response;

        if ("approve".equalsIgnoreCase(request.getAction())) {
            response = partnerRegistrationService.approveRequest(
                    request.getRequestId(),
                    admin.getId(),
                    request.getNotes()
            );
        } else if ("reject".equalsIgnoreCase(request.getAction())) {
            response = partnerRegistrationService.rejectRequest(
                    request.getRequestId(),
                    admin.getId(),
                    request.getRejectionReason(),
                    request.getNotes()
            );
        } else {
            throw new RuntimeException("Invalid action. Must be 'approve' or 'reject'");
        }

        return ResponseEntity.ok(response);
    }

    /**
     * Review a partner application
     * Admin can approve or reject specific fields
     * If any field is rejected, the application status becomes REJECTED
     */
    @PostMapping("/partners/{partnerId}/review")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PartnerApplicationStatusDto> reviewPartnerApplication(
            @PathVariable Long partnerId,
            @Valid @RequestBody PartnerApplicationReviewDto reviewDto,
            Authentication authentication) {

        // Ensure the partnerId in path matches the one in request body
        reviewDto.setPartnerId(partnerId);

        Long adminId = Long.parseLong(authentication.getName());
        PartnerApplicationStatusDto result = partnerApplicationService.reviewApplication(reviewDto, adminId);

        return ResponseEntity.ok(result);
    }

    /**
     * Get partner application status (Admin view)
     */
    @GetMapping("/partners/{partnerId}/application-status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PartnerApplicationStatusDto> getPartnerApplicationStatus(
            @PathVariable Long partnerId) {

        Partner partner = partnerRepository.findById(partnerId)
                .orElseThrow(() -> new RuntimeException("Partner not found"));

        PartnerApplicationStatusDto status = partnerApplicationService.getApplicationStatus(partner.getUser().getId());
        return ResponseEntity.ok(status);
    }

    @GetMapping("/get-withdrawal-requests")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> getWithdrawalRequests(
            @RequestParam(required = false) String status, // kept for backward compatibility, but ignored
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int limit,
            @RequestHeader(value = "spotseekerToken", required = false) String spotseekerToken) {

        if (spotseekerToken == null || !spotseekerToken.equals(apiToken)) {
            return ResponseEntity.status(403).build();
        }

        Pageable pageable = PageRequest.of(page, limit);
        Page<Withdrawal> withdrawalsPage = withdrawalRepository.findAll(pageable);

        List<Withdrawal> withdrawalsList = withdrawalsPage.getContent();
        long total = withdrawalsPage.getTotalElements();

        Map<String, Object> response = new HashMap<>();
        response.put("withdrawals", withdrawalsList);
        response.put("total", total);
        response.put("page", page);
        response.put("limit", limit);

        return ResponseEntity.ok(response);
    }

    @PutMapping("/events/{eventId}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> rejectEvent(
            @PathVariable Long eventId,
            @RequestBody RejectEventRequestDto request) {

        if (request.getReason() == null || request.getReason().trim().isEmpty()) {
            throw new BadRequestException("Rejection reason is required");
        }

        if (request.getAdminId() == null) {
            throw new BadRequestException("Admin ID is required");
        }

        eventService.rejectEvent(eventId, request.getReason(), request.getAdminId());

        Map<String, String> response = new HashMap<>();
        response.put("message", "Event rejected successfully");
        return ResponseEntity.ok(response);
    }
}
