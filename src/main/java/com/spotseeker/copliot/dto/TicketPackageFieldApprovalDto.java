package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TicketPackageFieldApprovalDto {
    private Boolean nameApproved;
    private Boolean priceApproved;
    private Boolean releaseCountApproved;
    private Boolean dateTimeApproved;
    private String adminReviewNotes;
}
