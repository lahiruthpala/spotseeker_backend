package com.spotseeker.copliot.controller;

import com.spotseeker.copliot.dto.*;
import com.spotseeker.copliot.dto.PartnerRegistrationDto;
import com.spotseeker.copliot.dto.PartnerUpdateDto;
import com.spotseeker.copliot.dto.PartnerApplicationStatusDto;
import com.spotseeker.copliot.dto.WithdrawalRequestDto;
import com.spotseeker.copliot.dto.WithdrawalResponseDto;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.Partner;
import com.spotseeker.copliot.service.*;
import jakarta.validation.Valid;

import java.util.HashMap;

import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/partners")
public class PartnerController {

    private final PartnerService partnerService;
    private final FinanceService financeService;
    private final PartnerApplicationService partnerApplicationService;
    private final WithdrawalService withdrawalService;
    private final AuthService authService;

    public PartnerController(PartnerService partnerService, FinanceService financeService, PartnerApplicationService partnerApplicationService, WithdrawalService withdrawalService, AuthService authService) {
        this.partnerService = partnerService;
        this.financeService = financeService;
        this.partnerApplicationService = partnerApplicationService; 
        this.withdrawalService = withdrawalService;
        this.authService = authService;
    }

    @PostMapping("/register")
    public ResponseEntity<Partner> register(
            @Valid @ModelAttribute PartnerRegistrationDto dto,
            @RequestParam(value = "logo", required = false) MultipartFile logo) {
        Partner partner = partnerService.register(dto, logo);
        return ResponseEntity.status(HttpStatus.CREATED).body(partner);
    }

    @GetMapping("/profile")
    public ResponseEntity<Partner> getProfile(Authentication authentication) {
        Long partnerId = Long.parseLong(authentication.getName());
        Partner partner = partnerService.getProfile(partnerId);
        return ResponseEntity.ok(partner);
    }

    @PutMapping("/profile")
    public ResponseEntity<Partner> updateProfile(
            Authentication authentication,
            @Valid @ModelAttribute PartnerUpdateDto dto,
            @RequestParam(value = "logo", required = false) MultipartFile logo) {
        Long partnerId = Long.parseLong(authentication.getName());
        Partner partner = partnerService.updateProfile(partnerId, dto, logo);
        return ResponseEntity.ok(partner);
    }


    @GetMapping("/application-status")
    public ResponseEntity<PartnerApplicationStatusDto> getApplicationStatus(Authentication authentication) {
        Long userId = Long.parseLong(authentication.getName());
        PartnerApplicationStatusDto status = partnerApplicationService.getApplicationStatus(userId);
        return ResponseEntity.ok(status);
    }

    @GetMapping("/application-download")
    public ResponseEntity<byte[]> downloadApplication(Authentication authentication) {
        try {
            Long userId = Long.parseLong(authentication.getName());
            byte[] pdfData = partnerApplicationService.generateApplicationPdf(userId);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDisposition(
                    ContentDisposition.attachment()
                            .filename("partner_application_" + userId + ".pdf")
                            .build()
            );
            headers.setContentLength(pdfData.length);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(pdfData);

        } catch (ResourceNotFoundException e) {
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/finance")
    public ResponseEntity<Map<String, Object>> getManagerFinanceById(
            Authentication authentication,
            @RequestHeader(value = "spotseekerToken", required = false) String spotseekerToken) {

        List<Map<String, Object>> data = financeService.getBasicFinanceByManager(spotseekerToken);
        Map<String, Object> response = new HashMap<>();
        response.put("data", data);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/withdraw/{id}")
    public ResponseEntity<Map<String, Object>> withdrawFunds(
            Authentication authentication,
            @PathVariable("id") Long eventId,
            @Valid @RequestBody WithdrawalRequestDto dto) {
        Long userId = Long.parseLong(authentication.getName());
        WithdrawalResponseDto responseDto = withdrawalService.requestWithdrawal(userId, eventId, dto);
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("data", responseDto);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/coordinator/register")
    public ResponseEntity<LoginResponseDto> registerAdmin(
            @RequestParam Long eventId,
            @Valid @RequestBody RegisterRequestDto request,
            Authentication authentication) {
        Long managerId = Long.parseLong(authentication.getName());
        LoginResponseDto response = authService.registerCoordinator(request, managerId, eventId);
        return ResponseEntity.ok(response);
    }
}
