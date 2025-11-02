package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO for reviewing partner applications
 * Each field represents whether that field is approved (true) or has issues (false/null)
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerApplicationReviewDto {
    // Partner ID is set from path variable, not from request body
    private Long partnerId;

    // Company Profile fields
    private Boolean organizationNameApproved;
    private Boolean businessEmailApproved;
    private Boolean registeredAddressApproved;
    private Boolean businessRegistrationFileApproved;
    private Boolean instagramUrlApproved;
    private Boolean facebookUrlApproved;

    // Bank Details fields
    private Boolean bankNameApproved;
    private Boolean accountNumberApproved;
    private Boolean accountHolderNameApproved;
    private Boolean branchApproved;

    // Organizer Information fields
    private Boolean organizerNameApproved;
    private Boolean organizerMobileApproved;
    private Boolean organizerAddressApproved;
    private Boolean organizerNicApproved;
    private Boolean idTypeApproved;
    private Boolean idFrontFileApproved;
    private Boolean idBackFileApproved;

    // Partnership Agreement fields
    private Boolean agreementAcceptedApproved;
    private Boolean signatureFileApproved;

    // Optional admin notes
    private String adminNotes;
}
