package com.spotseeker.copliot.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.spotseeker.copliot.dto.PartnerApplicationReviewDto;
import com.spotseeker.copliot.dto.PartnerApplicationStatusDto;
import com.spotseeker.copliot.exception.ResourceNotFoundException;
import com.spotseeker.copliot.model.Partner;
import com.spotseeker.copliot.model.PartnerApplicationStatus;
import com.spotseeker.copliot.repository.PartnerRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;


import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PartnerApplicationService {

    private final PartnerRepository partnerRepository;
    private final ObjectMapper objectMapper;
    private final PdfGenerationService pdfGenerationService;

    /**
     * Review a partner application
     * Supports both simplified format (applicationStatus + fieldsToResolve) and individual field format
     */
    @Transactional
    public PartnerApplicationStatusDto reviewApplication(PartnerApplicationReviewDto reviewDto, Long adminId) {
        Partner partner = partnerRepository.findById(reviewDto.getPartnerId())
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found with ID: " + reviewDto.getPartnerId()));

        List<String> rejectedFields;
        PartnerApplicationStatus status;

        // Check if using simplified format (applicationStatus + fieldsToResolve)
        if (reviewDto.getApplicationStatus() != null) {
            // Handle simplified format
            try {
                status = PartnerApplicationStatus.valueOf(reviewDto.getApplicationStatus().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid application status: " + reviewDto.getApplicationStatus());
            }

            rejectedFields = reviewDto.getFieldsToResolve() != null ? reviewDto.getFieldsToResolve() : new ArrayList<>();
        } else {
            // Handle individual field format (backward compatibility)
            rejectedFields = collectRejectedFields(reviewDto);

            // Determine application status based on rejected fields
            if (rejectedFields.isEmpty()) {
                status = PartnerApplicationStatus.ACCEPTED;
            } else {
                status = PartnerApplicationStatus.REJECTED;
            }
        }

        // Update partner entity
        partner.setApplicationStatus(status);
        partner.setReviewedBy(adminId);
        partner.setReviewedAt(LocalDateTime.now());
        
        if (reviewDto.getAdminNotes() != null) {
            partner.setAdminNotes(reviewDto.getAdminNotes());
        }

        // Handle rejected fields
        if (rejectedFields.isEmpty()) {
            partner.setRejectedFields(null);
        } else {
            try {
                partner.setRejectedFields(objectMapper.writeValueAsString(rejectedFields));
            } catch (JsonProcessingException e) {
                throw new RuntimeException("Failed to serialize rejected fields", e);
            }
        }

        partner = partnerRepository.save(partner);

        return buildApplicationStatusDto(partner, rejectedFields);
    }

    /**
     * Get application status for a partner
     */
    public PartnerApplicationStatusDto getApplicationStatus(Long partnerId) {
        Partner partner = partnerRepository.findByUserId(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Partner not found"));

        List<String> rejectedFields = new ArrayList<>();
        if (partner.getRejectedFields() != null) {
            try {
                String[] fields = objectMapper.readValue(partner.getRejectedFields(), String[].class);
                rejectedFields = Arrays.asList(fields);
            } catch (JsonProcessingException e) {
                rejectedFields = new ArrayList<>();
            }
        }

        // ✅ Convert the entire Partner object into a Map
        Map<String, Object> partnerAgreement = objectMapper.convertValue(
                partner,
                new TypeReference<Map<String, Object>>() {}
        );

        // ✅ Return the DTO
        return PartnerApplicationStatusDto.builder()
                .partnerId(partner.getUser().getId())
                .applicationStatus(partner.getApplicationStatus())
                .adminNotes(partner.getAdminNotes())
                .fieldsToResolve(rejectedFields)
                .reviewedAt(partner.getReviewedAt())
                .reviewedBy(partner.getReviewedBy())
                .submittedAt(partner.getCreatedAt())
                .lastUpdatedAt(partner.getUpdatedAt())
                .partnerAgreement(partnerAgreement)
                .build();
    }

    /**
     * Collect all fields that are explicitly marked as false (not approved)
     */
    private List<String> collectRejectedFields(PartnerApplicationReviewDto reviewDto) {
        List<String> rejectedFields = new ArrayList<>();

        // Company Profile fields
        if (Boolean.FALSE.equals(reviewDto.getOrganizationNameApproved())) {
            rejectedFields.add("organizationName");
        }
        if (Boolean.FALSE.equals(reviewDto.getBusinessEmailApproved())) {
            rejectedFields.add("businessEmail");
        }
        if (Boolean.FALSE.equals(reviewDto.getRegisteredAddressApproved())) {
            rejectedFields.add("registeredAddress");
        }
        if (Boolean.FALSE.equals(reviewDto.getBusinessRegistrationFileApproved())) {
            rejectedFields.add("businessRegistrationFile");
        }
        if (Boolean.FALSE.equals(reviewDto.getInstagramUrlApproved())) {
            rejectedFields.add("instagramUrl");
        }
        if (Boolean.FALSE.equals(reviewDto.getFacebookUrlApproved())) {
            rejectedFields.add("facebookUrl");
        }

        // Bank Details fields
        if (Boolean.FALSE.equals(reviewDto.getBankNameApproved())) {
            rejectedFields.add("bankName");
        }
        if (Boolean.FALSE.equals(reviewDto.getAccountNumberApproved())) {
            rejectedFields.add("accountNumber");
        }
        if (Boolean.FALSE.equals(reviewDto.getAccountHolderNameApproved())) {
            rejectedFields.add("accountHolderName");
        }
        if (Boolean.FALSE.equals(reviewDto.getBranchApproved())) {
            rejectedFields.add("branch");
        }

        // Organizer Information fields
        if (Boolean.FALSE.equals(reviewDto.getOrganizerNameApproved())) {
            rejectedFields.add("organizerName");
        }
        if (Boolean.FALSE.equals(reviewDto.getOrganizerMobileApproved())) {
            rejectedFields.add("organizerMobile");
        }
        if (Boolean.FALSE.equals(reviewDto.getOrganizerAddressApproved())) {
            rejectedFields.add("organizerAddress");
        }
        if (Boolean.FALSE.equals(reviewDto.getOrganizerNicApproved())) {
            rejectedFields.add("organizerNic");
        }
        if (Boolean.FALSE.equals(reviewDto.getIdTypeApproved())) {
            rejectedFields.add("idType");
        }
        if (Boolean.FALSE.equals(reviewDto.getIdFrontFileApproved())) {
            rejectedFields.add("idFrontFile");
        }
        if (Boolean.FALSE.equals(reviewDto.getIdBackFileApproved())) {
            rejectedFields.add("idBackFile");
        }

        // Partnership Agreement fields
        if (Boolean.FALSE.equals(reviewDto.getAgreementAcceptedApproved())) {
            rejectedFields.add("agreementAccepted");
        }
        if (Boolean.FALSE.equals(reviewDto.getSignatureFileApproved())) {
            rejectedFields.add("signatureFile");
        }

        return rejectedFields;
    }

    /**
     * Build PartnerApplicationStatusDto from Partner entity
     */
    private PartnerApplicationStatusDto buildApplicationStatusDto(Partner partner, List<String> rejectedFields) {
        return PartnerApplicationStatusDto.builder()
                .partnerId(partner.getId())
                .applicationStatus(partner.getApplicationStatus())
                .adminNotes(partner.getAdminNotes())
                .fieldsToResolve(rejectedFields)
                .reviewedAt(partner.getReviewedAt())
                .reviewedBy(partner.getReviewedBy())
                .submittedAt(partner.getCreatedAt())
                .lastUpdatedAt(partner.getUpdatedAt())
                .build();
    }

    /**
     * Generate partner application PDF - delegates to PdfGenerationService
     */
    public byte[] generateApplicationPdf(Long userId) {
        return pdfGenerationService.generatePartnerApplicationPdf(userId);
    }
}
