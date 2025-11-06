package com.spotseeker.copliot.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EventApplicationStatusDto {


    private Long eventId;
    private String eventApplicationStatus;
    private String adminNotes;
    private List<String> fieldsToResolve;
    private LocalDateTime reviewedAt;
    private Long reviewedBy;
    private String status;

    // Additional information
    private LocalDateTime submittedAt;
    private LocalDateTime lastUpdatedAt;

}
