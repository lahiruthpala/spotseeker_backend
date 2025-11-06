package com.spotseeker.copliot.dto;

import com.spotseeker.copliot.model.PartnerApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * DTO for returning partner application status to partners
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerApplicationStatusDto {
    private Long partnerId;
    private PartnerApplicationStatus applicationStatus;
    private String adminNotes;
    private List<String> fieldsToResolve;
    private LocalDateTime reviewedAt;
    private Long reviewedBy;
    private LocalDateTime submittedAt;
    private LocalDateTime lastUpdatedAt;

    // New field
    private Map<String, Object> partnerAgreement;
}