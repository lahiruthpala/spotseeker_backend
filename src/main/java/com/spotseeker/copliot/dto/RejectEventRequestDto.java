package com.spotseeker.copliot.dto;

import lombok.Data;
import lombok.Getter;

@Data
@Getter
public class RejectEventRequestDto {
    private String reason;
    private Long adminId;

    public String getReason() {
        return reason;
    }

    public Long getAdminId() {
        return adminId;
    }
}
