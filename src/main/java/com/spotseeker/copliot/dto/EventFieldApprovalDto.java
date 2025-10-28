package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventFieldApprovalDto {
    private Boolean nameApproved;
    private Boolean organizerApproved;
    private Boolean venueApproved;
    private Boolean dateApproved;
    private Boolean typeApproved;
    private Boolean subTypeApproved;
    private Boolean descriptionApproved;
    private Boolean bannerImgApproved;
    private Boolean thumbnailImgApproved;
    private Boolean trailerUrlApproved;
}
