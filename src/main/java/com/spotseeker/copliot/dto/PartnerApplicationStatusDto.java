package com.spotseeker.copliot.dto;

import com.spotseeker.copliot.model.PartnerApplicationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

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
    
    // Additional information
    private LocalDateTime submittedAt;
    private LocalDateTime lastUpdatedAt;
}
