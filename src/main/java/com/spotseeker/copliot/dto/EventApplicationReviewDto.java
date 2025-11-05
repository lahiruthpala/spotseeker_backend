package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventApplicationReviewDto {

    private Long eventId;
    private Long partnerId;
    private String applicationStatus;
    private List<String> fieldsToResolve;
    private String adminNotes;


    private Boolean eventName;
    private Boolean eventDescription;
    private Boolean eventDate;
    private  Boolean organizationDetails;
    private Boolean organizerDetails;





}
