package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;

/**
 * DTO for reviewing partner applications
 * Supports both individual field approval format and simplified format with applicationStatus and fieldsToResolve
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PartnerApplicationReviewDto {
    // Partner ID is set from path variable, not from request body
    private Long partnerId;

    // Simplified format fields
    private String applicationStatus;  // "ACCEPTED" or "REJECTED"
    private List<String> fieldsToResolve;  // Array of field names that need to be resolved

    // Company Profile fields (for backward compatibility)
    private Boolean organizationNameApproved;
    private Boolean businessEmailApproved;
    private Boolean registeredAddressApproved;
    private Boolean businessRegistrationFileApproved;
    private Boolean instagramUrlApproved;
    private Boolean facebookUrlApproved;

    // Bank Details fields (for backward compatibility)
    private Boolean bankNameApproved;
    private Boolean accountNumberApproved;
    private Boolean accountHolderNameApproved;
    private Boolean branchApproved;

    // Organizer Information fields (for backward compatibility)
    private Boolean organizerNameApproved;
    private Boolean organizerMobileApproved;
    private Boolean organizerAddressApproved;
    private Boolean organizerNicApproved;
    private Boolean idTypeApproved;
    private Boolean idFrontFileApproved;
    private Boolean idBackFileApproved;

    // Partnership Agreement fields (for backward compatibility)
    private Boolean agreementAcceptedApproved;
    private Boolean signatureFileApproved;

    // Optional admin notes
    private String adminNotes;
}
