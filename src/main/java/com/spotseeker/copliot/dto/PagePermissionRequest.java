package com.spotseeker.copliot.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.spotseeker.copliot.model.PageKey;

import java.util.HashMap;
import java.util.Map;

public class PagePermissionRequest {

    private final Map<PageKey, Boolean> permissions = new HashMap<>();

    @JsonAnySetter
    public void setPermission(String key, Boolean value) {
        try {
            PageKey pageKey = PageKey.valueOf(key);
            permissions.put(pageKey, value);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown page key: " + key);
        }
    }

    public Map<PageKey, Boolean> getPermissions() {
        return permissions;
    }
}