package com.spotseeker.copliot.model;

import lombok.Getter;

import java.util.List;

@Getter
public enum PageKey {
    DASHBOARD_OVERVIEW("Overview", null,null),
    DASHBOARD_EVENT_PREVIEW("Event Preview", null,List.of("/api/event/**")),
    DASHBOARD_LIVE_STAT("Live Stat", null,null),
    DASHBOARD_ACHIEVEMENTS("Achievements", null,null),

    FINANCE_SALES("Sales", null,null),
    FINANCE_BREAKAOWN("Finance Breakdown", null,null),
    FINANCE_WITHDRAW("Withdraw Funds", null,null),

    QR_SCAN("QR Scan", null,null),

    MARKETING_INVITATIONS("Invitations", null,null),
    MARKETING_OVERVIEW("Overview", null,null),
    MARKETING_SPOTSEEKER("Spotseeker Invites", null,null),
    MARKETING_SPECIAL("Special Invites", null,null),
    MARKETING_CREATE("Create Invitation", null,null),
    MARKETING_BULK("Bulk Upload", null,null),
    MARKETING_SMS("SMS Campaign", null,null),
    MARKETING_EMAIL("Email Campaign", null,null),

    SERVICES("Services", null,null);

    private final String displayName;
    private final List<String> frontEndPaths;
    private final List<String> backEndPaths;

    PageKey(String displayName, List<String> frontEndPaths, List<String> backEndPaths) {
        this.displayName = displayName;
        this.frontEndPaths = frontEndPaths;
        this.backEndPaths = backEndPaths;
    }
}