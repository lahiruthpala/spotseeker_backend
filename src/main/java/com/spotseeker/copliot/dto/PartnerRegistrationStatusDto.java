package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PartnerRegistrationStatusDto {
    private Long requestId;
    private String status;
    private Boolean requiresOtp;
    private Boolean requiresApproval;
}
